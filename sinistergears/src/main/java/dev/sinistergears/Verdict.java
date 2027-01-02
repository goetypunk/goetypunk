package dev.sinistergears;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;

/** The same shapes drive chess squares, impact effects and server damage.
 * The targets lock before the warning. No hitboxes follow a player after that point. */
public final class Verdict {
    public static final int SCYTHE=1, LANES=2, FORK=3, BELL=4, SWEEP=5, VOLLEY=6;
    // Contact ticks are shared by the animation, ground telegraph, client
    // impact and authoritative damage. Every interval exceeds vanilla's
    // hurt cooldown, so no reset of an entity's invulnerability is needed.
    private record Beat(int tick,float damage){}
    private record Cadence(int end,List<Beat> beats) {
        Cadence(int end,Beat... beats){this(end,List.of(beats));}
    }
    private static final Cadence[] REIGN={
        new Cadence(54,new Beat(34,24)),
        new Cadence(58,new Beat(40,18)),
        new Cadence(60,new Beat(28,19),new Beat(43,16)),
        new Cadence(68,new Beat(50,24)),
        new Cadence(58,new Beat(38,22)),
        new Cadence(45,new Beat(28,16))
    };
    private static final Cadence[] MADNESS={
        new Cadence(66,new Beat(18,14),new Beat(31,14),new Beat(50,24)),
        new Cadence(50,new Beat(16,12),new Beat(27,12),new Beat(38,14)),
        new Cadence(57,new Beat(16,14),new Beat(28,14),new Beat(43,20)),
        new Cadence(58,new Beat(24,20),new Beat(44,24)),
        new Cadence(54,new Beat(22,20),new Beat(38,18)),
        new Cadence(60,new Beat(16,12),new Beat(29,12),new Beat(42,16))
    };
    public record Zone(Vec3 at,double start,double arc,double inner,double outer,double width){
        public boolean lane(){return width>0;}
        public boolean tile(){return lane() && arc<0;}
        public boolean contains(Vec3 pos){
            double x=pos.x-at.x,z=pos.z-at.z;
            if(tile())return x>=-outer && x<outer && z>=-width && z<width;
            if(lane()){
                double c=Math.cos(start),s=Math.sin(start);
                return Math.abs(x*c+z*s)<=outer && Math.abs(z*c-x*s)<=width;
            }
            double d=x*x+z*z;
            if(d<inner*inner || d>outer*outer) return false;
            if(arc>=2*Math.PI || d<.01) return true;
            return (x*Math.cos(start)+z*Math.sin(start))/Math.sqrt(d)>=Math.cos(arc/2);
        }
        // Intersect the actual light cylinder with the vertical segment at a
        // target's feet. A ledge wholly above the beam provides real cover.
        boolean beamHits(LivingEntity e){
            if(!contains(e.position()))return false;
            double offset=(e.getZ()-at.z)*Math.cos(start)-(e.getX()-at.x)*Math.sin(start);
            double center=at.y+.12+width;
            double dy=Math.max(0,Math.max(e.getY()-center,center-e.getBoundingBox().maxY));
            return offset*offset+dy*dy<=width*width;
        }
        Vec3 point(double a,double b){
            if(lane()){
                double c=Math.cos(start),s=Math.sin(start);
                double x=(a*2-1)*outer,y=(b*2-1)*width;
                return at.add(x*c-y*s,.12,x*s+y*c);
            }
            double theta=start+(a-.5)*arc;
            double radius=inner+b*(outer-inner);
            return at.add(Math.cos(theta)*radius,.12,Math.sin(theta)*radius);
        }
    }
    public final int kind, hit, again, form;
    public final boolean late, traced;
    public final long at;
    public final Vec3 source,aim,trace;
    private final SunkenCourt court;
    public final float yaw;
    private final Cadence rhythm;
    private final boolean rookFirst;

    static Verdict playerOrder(long at, Vec3 square) {
        return new Verdict(BELL,true,at,square,square,0,4,null,null,0,0,true);
    }
    boolean bishopAt(int beat) { return late && beat==(rookFirst ? 1 : 0); }
    private final List<List<Zone>> waves;
    // Both distances are fixed at cast. A new obstacle can only shorten
    // the second one. Retaining the first keeps completed footsteps intact.
    private final double stride,limit;
    Verdict(int kind,boolean late,long at,Vec3 source,Vec3 aim,float yaw){
        this(kind,late,at,source,aim,yaw,0);
    }
    Verdict(int kind,boolean late,long at,Vec3 source,Vec3 aim,float yaw,int form){
        this(kind,late,at,source,aim,yaw,form,null,null);
    }
    private Verdict(int kind,boolean late,long at,Vec3 source,Vec3 aim,float yaw,int form,Vec3 trace,SunkenCourt court){
        this(kind,late,at,source,aim,yaw,form,trace,court,0,0);
    }
    private Verdict(int kind,boolean late,long at,Vec3 source,Vec3 aim,float yaw,int form,Vec3 trace,SunkenCourt court,
                    double step,double stop){
        this(kind,late,at,source,aim,yaw,form,trace,court,step,stop,false);
    }
    private Verdict(int kind,boolean late,long at,Vec3 source,Vec3 aim,float yaw,int form,Vec3 trace,SunkenCourt court,
                    double step,double stop,boolean rookFirst){
        this.rookFirst=rookFirst;
        this.court=court;
        this.kind=Mth.clamp(kind,1,form==4?VOLLEY:BELL);this.late=late;this.at=at;this.source=source;this.aim=aim;this.yaw=yaw;
        this.form=form;this.traced=trace!=null;this.trace=traced?trace:aim;
        // The player calls the rook first. Keep each piece's damage and the boss's original timing.
        rhythm=rookFirst ? new Cadence(58,new Beat(24,24),new Beat(44,20))
                : form==4?(late?MADNESS:REIGN)[this.kind-1]:legacyCadence();
        hit=contact(0);
        again=pulses()>1?contact(1):-1;
        stride=combo() && Double.isFinite(step)?Mth.clamp(step,0,.54):0;
        limit=Double.isFinite(stop)?Mth.clamp(stop,0,stride*pulses()):0;
        var plan=new ArrayList<List<Zone>>(pulses());
        for(int i=0;i<pulses();i++)plan.add(form==4?decree(i):make(i!=0));
        waves=List.copyOf(plan);
    }
    private Cadence legacyCadence(){
        int first=switch(form){
            case 1->switch(kind){case SCYTHE->26;case LANES->34;case FORK->32;default->43;};
            case 3->switch(kind){case SCYTHE->26;case LANES->34;case FORK->36;default->50;};
            case 2->switch(kind){case SCYTHE->21;case LANES->29;case FORK->30;default->38;};
            default->switch(kind){case SCYTHE->19;case FORK->29;case LANES->34;default->40;};
        };
        int rest=form==1?50:14;
        float amount=16*legacyFactor();
        var opening=new Beat(first,amount);
        if(!late || (form==0 && kind==SCYTHE))return new Cadence(first+rest,opening);
        int second=first+(form==3 && kind==BELL?32:23);
        return new Cadence(second+rest,opening,new Beat(second,amount*.8f));
    }
    Verdict thread(Vec3 anchor){
        return new Verdict(kind,late,at,source,aim,yaw,form,anchor,court);
    }
    Verdict board(SunkenCourt grid){
        return new Verdict(kind,late,at,source,aim,yaw,form,null,grid);
    }
    private boolean combo(){return form==4 && late && (kind==SCYTHE || kind==SWEEP);}
    boolean stepping(){return stride>0;}
    private Verdict steps(double step,double stop){
        return new Verdict(kind,late,at,source,aim,yaw,form,null,court,step,stop);
    }
    Verdict planAdvance(Horologist h){
        if(!combo())return this;
        // Leave room for the original target and the king's chassis. For
        // shorter approaches distribute the available floor over all cuts.
        double gap=Math.hypot(source.x-aim.x,source.z-aim.z)-h.getBbWidth()*.5-.3;
        double length=Math.min(pulses()*.54,gap);
        for(;length>=.15;length-=.125){
            if(h.passage(source,shift(source,angle(),length))){
                h.setDeltaMovement(h.getDeltaMovement().multiply(0,1,0));
                return steps(length/pulses(),length);
            }
        }
        return this;
    }
    // The leading tripod starts two ticks before the chassis, then bites
    // into the stone two ticks before impact. One tick of compression
    // remains before the blade hits. No further tracking during the cut.
    double distanceAt(double age){
        if(!stepping())return 0;
        double d=0;
        for(int i=0;i<pulses();i++){
            double f=Mth.clamp((age-contact(i)+9)/8,0,1);
            d+=stride*f*f*(3-2*f);
        }
        return Math.min(limit,d);
    }
    Vec3 originAt(double age){
        return stepping()?shift(source,angle(),distanceAt(age)):source;
    }
    Verdict advance(Horologist h,int age){
        if(!stepping() || age<1 || age>lastHit())return this;
        double previous=distanceAt(age-1),now=distanceAt(age);
        if(now<=previous)return this;
        Vec3 dest=originAt(age);
        // Recheck each short segment. A block placed during the wind-up
        // or a broken floor ends the advance and resyncs outstanding marks.
        if(h.position().distanceToSqr(dest)>.25 || !h.passage(h.position(),dest))
            return steps(stride,previous);
        h.setPos(dest);
        return this;
    }
    public int age(long now){return (int)(now-at);}
    public int pulses(){return rhythm.beats.size();}
    public int contact(int i){return rhythm.beats.get(i).tick;}
    public float damageAt(int i){return rhythm.beats.get(i).damage;}
    public List<Zone> wave(int i){return waves.get(i);}
    public int upcoming(int age){
        for(int i=0;i<pulses();i++)if(age<=contact(i))return i;
        return -1;
    }
    public int lastHit(){return contact(pulses()-1);}
    public boolean venting(long now){
        int since=age(now)-lastHit();
        return form==1 && since>=4 && since<44;
    }
    public int duration(){return rhythm.end;}
    public int next(int age){int i=upcoming(age);return i<0?-1:contact(i);}
    public List<Zone> zones(boolean echo){return echo?(pulses()>1?wave(1):List.of()):wave(0);}
    private static Zone ring(Vec3 center,double in,double out){
        return new Zone(center,0,Math.PI*2,in,out,0);
    }
    private static Zone lane(Vec3 center,double angle,double length,double width){
        return new Zone(center,angle,0,0,length,width);
    }
    private static Vec3 shift(Vec3 v,double angle,double distance){
        return v.add(Math.cos(angle)*distance,0,Math.sin(angle)*distance);
    }
    private static double direction(Vec3 a,Vec3 b){
        return Math.atan2(b.z-a.z,b.x-a.x);
    }
    private static void span(List<Zone> areas,Vec3 a,Vec3 b,double radius){
        double d=Math.hypot(b.x-a.x,b.z-a.z);
        if(d>.15) areas.add(lane(a.lerp(b,.5),direction(a,b),d*.5,radius));
    }
    private double angle(){
        return Math.hypot(aim.x-source.x,aim.z-source.z)<.03?Math.toRadians(yaw+90):direction(source,aim);
    }
    private List<Zone> siege(boolean echo){
        var areas=new ArrayList<Zone>();
        double a=angle(),across=a+Math.PI*.5;
        switch(kind){
            case SCYTHE -> {
                if(echo) areas.add(lane(shift(source,a,4.35),a,4.35,1.31));
                else {
                    Vec3 anvil=shift(source,a,2.65);
                    for(int i:new int[]{-1,1}) areas.add(ring(shift(anvil,across,1.63*i),0,2.38));
                }
            }
            case LANES -> {
                for(int i=echo?-1:-2;i<=2;i+=2) areas.add(lane(shift(aim,across,i*2.1),a,10,.88));
            }
            case FORK -> {
                if(!echo) areas.add(ring(aim,0,2.12));
                for(int i=0;i<4;i++) areas.add(ring(shift(aim,a+i*Math.PI*.5+(echo?Math.PI*.25:0),4.6),0,1.97));
            }
            case BELL -> {
                if(echo) areas.add(ring(aim,2.85,7.3));
                else {
                    areas.add(ring(aim,0,2.8));
                    span(areas,source,aim,1.52);
                }
            }
        }
        return List.copyOf(areas);
    }
    private List<Zone> strings(boolean echo){
        var areas=new ArrayList<Zone>();
        if(echo){
            // The thread joins two points fixed at cast and first impact. The
            // witness can dodge at any time after the second point is marked.
            if(!traced) return List.of();
            areas.add(ring(trace,0,1.69));
            if(aim.distanceToSqr(trace)>.12) areas.add(ring(aim,0,1.69));
            span(areas,aim,trace,.84);
            return List.copyOf(areas);
        }
        double a=angle(),across=a+Math.PI*.5;
        switch(kind){
            case SCYTHE -> {
                Vec3 crossing=shift(source,a,3.3);
                for(int i:new int[]{-1,1}) areas.add(lane(crossing,a+i*.53,4.7,1.03));
            }
            case LANES -> {
                // Three converging cords meet at the marked square.
                for(int i=-1;i<=1;i++) {
                    var grip=shift(source,across,i*4.4);
                    var end=shift(aim,direction(grip,aim),3.7);
                    span(areas,grip,end,.79);
                }
            }
            case FORK -> {
                areas.add(ring(aim,0,1.97));
                for(int i:new int[]{-1,1}){
                    areas.add(ring(shift(aim,across+.61,4.45*i),0,1.82));
                    areas.add(ring(shift(aim,across-.61,4.45*i),0,1.82));
                }
            }
            case BELL -> {
                for(int i=-1;i<=1;i++){
                    areas.add(lane(shift(aim,across,i*3.85),a,7.45,.59));
                    areas.add(lane(shift(aim,a,i*3.85),across,7.45,.59));
                }
            }
        }
        return List.copyOf(areas);
    }
    // World +Z is forward at yaw 0. The left foot and palm are on +X.
    // None of the follow-up marks reacquire the target after cast.
    private List<Zone> decree(int beat){
        var out=new ArrayList<Zone>();
        double a=angle(),left=a-Math.PI/2;
        Vec3 stance=originAt(contact(beat));
        switch(kind){
            case SCYTHE -> {
                if(late && beat<2){
                    // Two opposing cuts leave the rear open. The third drives
                    // a fissure straight through the former overlap.
                    out.add(new Zone(stance,a+(beat==0?.33:-.33),Math.toRadians(150),0,6.5,0));
                }else{
                    double reach=late?9.2:7.6;
                    out.add(lane(shift(stance,a,reach/2),a,reach/2,1.55));
                }
            }
            case LANES -> {
                double d=Math.hypot(source.x-aim.x,source.z-aim.z);
                double length=Math.max(15,d+5);
                if(!late){
                    for(int i=-1;i<=1;i++){
                        Vec3 foot=shift(source,left,4.2*i);
                        out.add(lane(shift(foot,a,length/2),a,length/2,.93));
                    }
                }else{
                    // Sweep the three gates from the king's left to his right.
                    // At each beat one ray passes through the *original* target.
                    // The initial gap prevents three converging rays forming
                    // a single unavoidable close-range hit underneath the palm.
                    for(int i=-1;i<=1;i++){
                        double rad=a+Math.toRadians((i+beat-1)*21);
                        span(out,shift(source,rad,1.72),shift(source,rad,length),.71);
                    }
                }
            }
            case FORK -> {
                if(!late)out.add(beat==0?ring(source,0,5.2):ring(source,5.2,10.8));
                else if(beat==2)out.add(ring(source,0,6.6));
                else{
                    // The front foot, outer shoe and heel produce a staggered
                    // triplet. Stand on the opposite flank, then pull out.
                    int side=beat==0?1:-1;
                    out.add(ring(shift(shift(source,a,3.8),left,side*1.63),0,2.77));
                    out.add(ring(shift(shift(source,a,.4),left,side*4.28),0,2.34));
                    out.add(ring(shift(shift(source,a,-3.3),left,side*2.7),0,2.05));
                }
            }
            case BELL -> {
                boolean diagonal=bishopAt(beat);
                Vec3 middle=throne();
                int lo=court==null?-2:-4,hi=court==null?2:3;
                double pitch=court==null?3:SunkenCourt.PITCH;
                int col=court==null?0:Mth.floor((middle.x-court.origin().x)/pitch);
                int row=court==null?0:Mth.floor((middle.z-court.origin().z)/pitch);
                for(int x=lo;x<=hi;x++)for(int z=lo;z<=hi;z++){
                    int dx=x-col,dz=z-row;
                    if(diagonal?Math.abs(dx)==Math.abs(dz):dx==0 || dz==0)
                        out.add(new Zone(middle.add(dx*pitch,0,dz*pitch),0,-1,0,pitch/2,pitch/2));
                }
                if(court!=null && !court.inside(aim) && beat==0)out.add(ring(aim,0,2.6));
            }
            case SWEEP -> {
                if(!late)out.add(new Zone(stance,a,Math.toRadians(200),0,7.4,0));
                else out.add(beat==0?ring(stance,0,5.7):ring(stance,5.7,10.5));
            }
        }
        return List.copyOf(out);
    }
    Vec3 throne(){
        if(court==null)return aim;
        var o=court.origin();
        double edge=SunkenCourt.PITCH;
        int x=Mth.clamp(Mth.floor((aim.x-o.x)/edge),-4,3);
        int z=Mth.clamp(Mth.floor((aim.z-o.z)/edge),-4,3);
        return o.add(edge*(x+.5),0,edge*(z+.5));
    }
    private List<Zone> spiral(boolean echo){
        var out=new ArrayList<Zone>();
        var bearing=angle();
        switch(kind){
            case SCYTHE -> {
                // Both jaws converge from the sides. The return stroke passes
                // behind the hinge, opening a safe space at the front.
                out.add(new Zone(source,bearing+(echo?Math.PI:0),Math.toRadians(echo?200:156),
                        0,echo?6.05:5.72,0));
            }
            case LANES -> {
                // A fixed kinked ray. Its return is the mirror image of the
                // zigzag, with a second branch at the far end.
                double len=Math.max(6,Math.hypot(source.x-aim.x,source.z-aim.z));
                double twist=echo?-1:1;
                Vec3 end=shift(aim,bearing,5.6);
                Vec3 a=shift(shift(aim,bearing,-len*.59),bearing+Math.PI/2,3.8*twist);
                Vec3 b=shift(shift(aim,bearing,-len*.27),bearing+Math.PI/2,-3.15*twist);
                Vec3 c=shift(aim,bearing+Math.PI/2,echo?-2.8:0);
                Vec3 d=shift(end,bearing+Math.PI/2,twist*2.7);
                span(out,source,a,1.05);span(out,a,b,1.05);span(out,b,c,1.05);span(out,c,d,1.05);
                out.add(ring(c,0,1.60));
                if(echo)span(out,c,shift(end,bearing+Math.PI/2,4.2),.95);
            }
            case FORK -> {
                // A fossil whorl. The farther the rivets are from the eye,
                // the longer the interval along the arc. On return the whorl
                // unwinds into the gaps and leaves the old centre clear.
                if(!echo)out.add(ring(aim,0,1.91));
                for(int i=0;i<8;i++){
                    double a=bearing-.96+(echo?-1:1)*(.78*i+(echo?.52:0));
                    out.add(ring(shift(aim,a,3+i*.72),0,1.24+.062*i));
                }
            }
            case BELL -> {
                // Half-open tiles. Every point on a seam belongs to exactly
                // one side, including the origin of a rotated court.
                if(court!=null){
                    int ax=Mth.floor((aim.x-court.origin().x)/5);
                    int az=Mth.floor((aim.z-court.origin().z)/5);
                    int parity=(ax+az+(echo?1:0))&1;
                    for(int x=-4;x<4;x++)for(int z=-4;z<4;z++)
                        if(((x+z)&1)==parity)out.add(new Zone(court.origin().add(x*5+2.5,0,z*5+2.5),0,-1,0,2.5,2.5));
                    // A player on the brass apron still has to dodge. The
                    // spill is a single marked square, never an invisible hit.
                    if(!court.inside(aim) && !echo)out.add(ring(aim,0,2.6));
                }else {
                    for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)if(((x+z)&1)==(echo?1:0))
                        out.add(new Zone(aim.add(x*3,0,z*3),0,-1,0,1.5,1.5));
                }
            }
        }
        return List.copyOf(out);
    }
    private List<Zone> make(boolean echo){
        if(form==3)return spiral(echo);
        if(form==1) return siege(echo);
        if(form==2) return strings(echo);
        var areas=new ArrayList<Zone>();
        switch(kind){
            case SCYTHE -> {
                double angle=source.distanceToSqr(aim)<.001?Math.toRadians(yaw+90):Math.atan2(aim.z-source.z,aim.x-source.x);
                areas.add(new Zone(source,angle,Math.toRadians(late?202:155),0,late?5.25:4.85,0));
            }
            case LANES -> {
                for(int i=0;i<2;i++) areas.add(new Zone(aim,i*Math.PI/2+(echo?Math.PI/4:0),0,0,10,.92));
            }
            case FORK -> {
                if(!echo){
                    areas.add(ring(aim,0,2.4));
                    areas.add(ring(aim.add(4,0,2),0,1.8));
                    areas.add(ring(aim.add(-4,0,-2),0,1.8));
                }else for(int sign:new int[]{1,-1}){
                    areas.add(ring(aim.add(2*sign,0,-4),0,2.05));
                    areas.add(ring(aim.add(2*sign,0,4),0,2.05));
                }
            }
            case BELL -> areas.add(echo?ring(source,0,3.55):ring(source,3.15,10.6));
        }
        return List.copyOf(areas);
    }
    void royalEffects(net.minecraft.world.entity.Entity caster,ServerLevel world,int beat,int left){
        boolean finalHit=beat==pulses()-1;
        if(left==2 && stepping() && caster instanceof Horologist boss && distanceAt(contact(beat))>distanceAt(contact(beat)-9))
            Ceremony.footfall(boss,world,beat);
        // Keep the anticipation on the mechanism. Only chess moves can paint
        // a future danger square. The remaining effects begin on contact.
        if(left==7 && kind!=LANES)caster.playSound(late?SoundEvents.CHAIN_BREAK:SoundEvents.CHAIN_PLACE,1.26f,late?1.31f+beat*.17f:.75f);
        if(left==3 && (kind==SCYTHE || kind==SWEEP))
            caster.playSound(SoundEvents.PLAYER_ATTACK_SWEEP,1.58f,late?.88f+beat*.11f:.53f);
        if(left==0){
            caster.playSound(switch(kind){
                case SCYTHE -> finalHit?RoyalSounds.IMPACT.get():SoundEvents.IRON_GOLEM_ATTACK;
                case LANES -> RoyalSounds.BEAM.get();
                case FORK -> finalHit?RoyalSounds.IMPACT.get():SoundEvents.IRON_GOLEM_ATTACK;
                case BELL -> late && !finalHit?SoundEvents.RESPAWN_ANCHOR_DEPLETE.value():SoundEvents.BELL_BLOCK;
                default -> late && finalHit?SoundEvents.TRIDENT_THUNDER:SoundEvents.PLAYER_ATTACK_KNOCKBACK;
            },1.42f,kind==LANES ? (late ? 1.06f : 1f) : (late && !finalHit?.87f+.15f*beat:.57f));
            if((kind==SCYTHE || kind==FORK) && finalHit)
                caster.playSound(SoundEvents.IRON_GOLEM_ATTACK,1.14f,.59f);
        }else if(kind!=BELL || (left!=5 && left!=10 && left!=20 && left!=30))return;
        var hot=late?ParticleTypes.FLAME:ParticleTypes.SOUL_FIRE_FLAME;
        for(var area:wave(beat)){
            Vec3 p=area.at;
            if(area.tile()){
                world.sendParticles(left==0?hot:ParticleTypes.ELECTRIC_SPARK,
                        p.x,p.y+.25,p.z,left==0?20:4,area.outer*.48,.18,area.width*.48,.045);
                continue;
            }
            if(left!=0)continue;
            if(kind==LANES){
                for(int spot=1;spot<7;spot++){
                    Vec3 c=area.point(spot/7.,.5);
                    world.sendParticles(ParticleTypes.SMOKE,c.x,c.y+.03,c.z,4,.34,.038,.34,.038);
                }
            }
            // Shared cues for clients with reduced effects, even for long
            // rays. Broad ground slashes kick up a separate burst at the tip.
            int n=left==0?(area.lane() || wave(beat).size()>1?18:38):7;
            for(int i=0;i<n;i++){
                var v=area.point((i+.5)/n,area.lane()?.5:1);
                world.sendParticles(left==0?hot:ParticleTypes.ELECTRIC_SPARK,
                        v.x,v.y+.01,v.z,left==0?3:1,.09,left==0?.23:.04,.09,left==0?.07:.02);
            }
            if(kind==SCYTHE && finalHit){
                for(int k=1;k<7;k++){
                    Vec3 impact=area.point(k/7.,.5);
                    BlockPos below=BlockPos.containing(impact.add(0,-.28,0));
                    var state=world.getBlockState(below);
                    if(!state.isAir())world.sendParticles(new net.minecraft.core.particles.BlockParticleOption(
                            ParticleTypes.BLOCK,state),impact.x,impact.y,impact.z,7,.28,.05,.28,.14);
                    world.sendParticles(ParticleTypes.CLOUD,impact.x,impact.y+.03,impact.z,3,.44,.04,.32,.068);
                }
                Vec3 tip=shift(originAt(contact(beat)),angle(),4);
                world.sendParticles(ParticleTypes.POOF,tip.x,tip.y+.18,tip.z,22,.58,.11,.63,.089);
            }
            if(left==0 && kind==FORK && area.inner==0)
                world.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,p.x,p.y+.19,p.z,9,.63,.05,.67,.011);
        }
    }
    void tick(Horologist caster,ServerLevel world){
        int age=age(world.getGameTime());
        int beat=upcoming(age);
        if(beat<0 || age<0)return;
        boolean echo=beat!=0;
        int left=contact(beat)-age;
        if(form==4 && kind==VOLLEY){
            if(left==6 && beat>0)caster.playSound(RoyalSounds.WIND.get(),1.42f,1.64f);
            if(left==0){
                caster.playSound(RoyalSounds.BOLT.get(),2.55f,late?1.1f+.09f*beat:.82f);
                CrownBolt.fire(caster,world,this,beat,(float)(caster.getAttributeValue(Attributes.ATTACK_DAMAGE)*damageAt(beat)/16.0));
            }
            return;
        }
        List<Zone> areas=wave(beat);
        if(areas.isEmpty()) return;
        if(form==4)royalEffects(caster,world,beat,left);
        else if(left==7) caster.playSound(SoundEvents.CHAIN_PLACE,1.4f,1.42f);
        if(form!=4 && (left==0 || left%5==0)){
            for(var area:areas){
                if(area.tile()){
                    // Batch a tile into one packet. The client draws its exact outline.
                    if(left==0 || left==10 || left==20)
                        world.sendParticles(echo?ParticleTypes.FLAME:ParticleTypes.SOUL_FIRE_FLAME,
                                area.at.x,area.at.y+.25,area.at.z,left==0?23:4,area.outer*.48,.18,area.width*.48,.045);
                    continue;
                }
                int n=form>=3?(left==0?21:6):left==0?50:16;
                for(int i=0;i<n;i++){
                    var v=area.point(i/(double)n,left==0?caster.getRandom().nextFloat():1);
                    world.sendParticles(left!=0?ParticleTypes.ELECTRIC_SPARK:
                            form==3?(echo?ParticleTypes.FLAME:ParticleTypes.SCULK_SOUL):
                            form==1?(echo?ParticleTypes.LAVA:ParticleTypes.FLAME):
                            form==2?(echo?ParticleTypes.CRIMSON_SPORE:ParticleTypes.END_ROD):
                            echo?ParticleTypes.FLAME:ParticleTypes.SOUL_FIRE_FLAME,v.x,v.y,v.z,1,.04,.05,.04,.04);
                }
            }
        }
        if(left!=0) return;
        if(form==3) caster.playSound(switch(kind){
            case SCYTHE -> SoundEvents.IRON_GOLEM_ATTACK;
            case LANES -> SoundEvents.BEACON_DEACTIVATE;
            case FORK -> SoundEvents.SCULK_SHRIEKER_SHRIEK;
            default -> SoundEvents.RESPAWN_ANCHOR_DEPLETE.value();
        },1.65f,echo?.91f:.65f);
        else if(form==1) caster.playSound(kind==BELL?SoundEvents.PISTON_EXTEND:SoundEvents.ANVIL_LAND,1.66f,echo?.95f:.57f);
        else if(form==2) caster.playSound(echo?SoundEvents.AMETHYST_CLUSTER_BREAK:
                kind==SCYTHE?SoundEvents.SHEEP_SHEAR:SoundEvents.TRIDENT_THROW,1.65f,echo?.88f:1.26f);
        else if(form==0)caster.playSound(switch(kind){
            case SCYTHE -> SoundEvents.PLAYER_ATTACK_SWEEP;
            case BELL -> SoundEvents.BELL_RESONATE;
            case FORK -> SoundEvents.ANVIL_LAND;
            default -> SoundEvents.IRON_GOLEM_ATTACK;
        },1.65f,echo?1.32f:.75f);
        var center=areas.get(0).at;
        double base=caster.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float amount=(float)(base*damageAt(beat)/16.0);
        var volume=new AABB(center,center);
        if(form!=0) for(var z:areas) volume=volume.minmax(new AABB(z.at,z.at).inflate(z.outer+z.width,0,z.outer+z.width));
        // One attack per wave, even at the crossing or overlap of two lanes.
        for(var foe:world.getEntitiesOfClass(LivingEntity.class,volume.inflate(form==0?16:1,5,form==0?16:1),
                e->e!=caster && e.isAlive() && !e.isSpectator() && e.isAttackable() && !caster.isAlliedTo(e))){
            if(foe.getY()>center.y+2.75 || foe.getY()+foe.getBbHeight()<center.y-1.6
                    || !caster.hasLineOfSight(foe) || areas.stream().noneMatch(a->
                    form==4 && kind==LANES?a.beamHits(foe):a.contains(foe.position()))) continue;
            // The final vertical cut breaks a raised shield from the front only.
            // Use the active item so modded shields get their own cooldown.
            if(form==4 && late && kind==SCYTHE && beat==2 && foe instanceof net.minecraft.world.entity.player.Player guard
                    && guard.isBlocking() && !guard.getAbilities().invulnerable
                    && guard.getViewVector(1).dot(caster.position().subtract(guard.position()).multiply(1,0,1))>0){
                var shield=guard.getUseItem().getItem();
                guard.getCooldowns().addCooldown(shield,100);
                guard.stopUsingItem();
                // Vanilla event 30 already plays item.shield.break on each tracking client.
                world.broadcastEntityEvent(guard,(byte)30);
            }
            if(foe.hurt(caster.damageSources().mobAttack(caster),amount)){
                if(form==4)foe.knockback(impulse(beat),caster.getX()-foe.getX(),caster.getZ()-foe.getZ());
                else if(form==2 && kind==LANES && !echo)
                    foe.knockback(1.11,foe.getX()-caster.getX(),foe.getZ()-caster.getZ());
                else foe.knockback(kind==BELL?1.08:.56,caster.getX()-foe.getX(),caster.getZ()-foe.getZ());
            }
        }
    }
    private float legacyFactor(){
        return switch(form){
            case 1->switch(kind){case SCYTHE->1.375f;case FORK->1.125f;case BELL->1.25f;default->1;};
            case 2->switch(kind){case SCYTHE->1;case LANES->.75f;case FORK->.875f;default->.9375f;};
            case 3->switch(kind){case SCYTHE->1.25f;case LANES->1;case FORK->1.125f;default->1.375f;};
            default->switch(kind){case BELL->1.125f;case LANES->.875f;case FORK->.9375f;default->1;};
        };
    }
    double impulse(int beat){
        // Keep the first two cuts short. Only the finishing blow hurls a
        // victim out of the follow-up, and knockback resistance still applies.
        if(beat+1<pulses())return kind==SWEEP || kind==FORK?.44:.21;
        return switch(kind){case LANES->.48;case BELL->1.0;case SWEEP->1.23;default->1.15;};
    }
    CompoundTag save(){
        var t=new CompoundTag();
        t.putInt("Kind",kind);t.putBoolean("Late",late);t.putLong("At",at);
        t.putDouble("X",source.x);t.putDouble("Y",source.y);t.putDouble("Z",source.z);
        t.putDouble("A",aim.x);t.putDouble("B",aim.y);t.putDouble("C",aim.z);
        t.putFloat("Yaw",yaw);
        t.putInt("Court",form);
        if(stepping()){
            t.putDouble("Stride",stride);
            t.putDouble("Stop",limit);
        }
        if(court!=null){
            t.putDouble("BoardX",court.origin().x);t.putDouble("BoardY",court.origin().y);t.putDouble("BoardZ",court.origin().z);
            t.putInt("Facing",court.south().get2DDataValue());
        }
        if(traced){
            t.putDouble("ThreadX",trace.x);t.putDouble("ThreadY",trace.y);t.putDouble("ThreadZ",trace.z);
        }
        return t;
    }
    static Verdict load(CompoundTag t){
        return new Verdict(t.getInt("Kind"),t.getBoolean("Late"),t.getLong("At"),
                new Vec3(t.getDouble("X"),t.getDouble("Y"),t.getDouble("Z")),
                new Vec3(t.getDouble("A"),t.getDouble("B"),t.getDouble("C")),t.getFloat("Yaw"),t.getInt("Court"),
                t.contains("ThreadX")?new Vec3(t.getDouble("ThreadX"),t.getDouble("ThreadY"),t.getDouble("ThreadZ")):null,
                t.contains("Facing")?new SunkenCourt(new Vec3(t.getDouble("BoardX"),t.getDouble("BoardY"),t.getDouble("BoardZ")),
                        Direction.from2DDataValue(t.getInt("Facing"))):null,t.getDouble("Stride"),t.getDouble("Stop"));
    }
}
