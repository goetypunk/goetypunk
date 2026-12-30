package dev.sinistergears;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import java.util.List;
import static dev.sinistergears.CourtMotion.*;

public final class HorologistRenderer extends MobRenderer<Horologist,HorologistRenderer.Dial> {
    private static final String[] STYLES={Gambit.ID,"bastion_duke","string_madonna",EclipseRig.ID,RegentRig.ID};
    private static ResourceLocation[] skins(String ending){
        var textures=new ResourceLocation[STYLES.length];
        for(int i=0;i<STYLES.length;i++)textures[i]=SinisterGears.id("textures/entity/"+STYLES[i]+ending+".png");
        return textures;
    }
    private static final ResourceLocation[] FIRST=skins(""), SECOND=skins("_cracked");
    private static final ResourceLocation[] LIT=skins("_glow"), HOT=skins("_red_glow");
    static final ResourceLocation BOARD=SinisterGears.id("textures/gui/gambit/table.png");
    static final ResourceLocation FLAT=SinisterGears.id("textures/gui/gambit/plain.png");
    HorologistRenderer(EntityRendererProvider.Context ctx){
        super(ctx,new Dial(CourtRenderer.bake(Gambit.ID).bakeRoot()),1.12f);
        addLayer(new Hands(this));
    }
    @Override public ResourceLocation getTextureLocation(Horologist h){return (h.round()==2?SECOND:FIRST)[h.guise()];}
    @Override protected int getBlockLightLevel(Horologist h,net.minecraft.core.BlockPos pos){
        int old=super.getBlockLightLevel(h,pos);
        if(h.sleeping())return Math.max(6,old);
        return h.grand() || h.guise()>=3?Math.max(h.playing()?13:11,old):old;
    }
    @Override protected void setupRotations(Horologist h,PoseStack ms,float age,float yaw,float partial){
        if(h.guise()==4 && h.playing()){
            // BodyRotationControl otherwise keeps the walking yaw until well
            // after the last step. Sample the same path as the camera and IK.
            Vec3 delta=h.ceremonialPosition(partial).subtract(h.getPosition(partial));
            ms.translate(delta.x,delta.y,delta.z);
            yaw=h.ceremonialYaw(partial);
        }else if(h.guise()==4 && h.verdict()!=null && h.verdict().stepping()){
            // Mob interpolation trails short server steps. Keep the planted
            // tripod, edge trail and body on the same sub-tick trajectory.
            Verdict v=h.verdict();
            Vec3 delta=v.originAt(v.age(h.level().getGameTime())+partial).subtract(h.getPosition(partial));
            if(delta.lengthSqr()<1)ms.translate(delta.x,0,delta.z);
            yaw=v.yaw;
        }
        super.setupRotations(h,ms,age,yaw,partial);
    }
    @Override protected float getFlipDegrees(Horologist boss){return 0;}
    private static final class Hands extends RenderLayer<Horologist,Dial>{
        Hands(HorologistRenderer h){super(h);}
        @Override public void render(PoseStack stack,MultiBufferSource buffers,int lightmap,Horologist boss,float a,float b,
                                    float t,float age,float yaw,float pitch){
            float f=boss.guise()!=4 || boss.deathTime==0?1:1-ease((boss.deathTime+t-31)/24f);
            if(boss.sleeping())f=.065f;
            else if(boss.guise()==4 && boss.round()==1)
                f*=.065f+.935f*ease((boss.entrance(t)-4)/18);
            if(!boss.isInvisible() && f>0) getParentModel().renderToBuffer(stack,buffers.getBuffer(RenderType.eyes((boss.round()==2 || boss.venting()?HOT:LIT)[boss.guise()])),
                    LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,.78f*f,.81f*f,.81f*f,1);
        }
    }
    /** Separate joint trees prevent a trial body or pose leaking between
     * successive entities rendered by the same mob renderer. */
    private static final class TrialRig {
        private final CourtMotion motion;
        private final ModelPart body,head,front,back;
        private final ModelPart[] rods=new ModelPart[4],feet=new ModelPart[4],cogs=new ModelPart[4];
        private final List<ModelPart> parts;
        private final boolean siege;
        private static final String[] SWINGS={"","strike1","strike2","strike3","strike4"};
        TrialRig(int style){
            siege=style==1;
            var id=STYLES[style];
            var root=CourtRenderer.bake(id).bakeRoot();
            motion=new CourtMotion(root,CourtRenderer.data(id));
            body=root.getChild("body");
            parts=root.getAllParts().toList();
            if(siege){
                var base=body.getChild("carriage");
                var keep=base.getChild("vault");
                head=keep.getChild("collar").getChild("helm");
                front=keep.getChild("impeller");back=keep.getChild("flywheel");
                int i=0;
                for(var s:new String[]{"RF","LF","RH","LH"}){
                    rods[i]=base.getChild("strut"+s);
                    feet[i]=rods[i].getChild("boot"+s);
                    cogs[i]=rods[i].getChild("wheel"+s);
                    i++;
                }
            }else{
                var base=body.getChild("suspended");
                var vest=base.getChild("bodice");
                head=vest.getChild("nun");
                front=base.getChild("rose");back=base.getChild("bobbin");
                for(int i=0;i<3;i++) cogs[i]=vest.getChild("spine"+i);
                cogs[3]=head.getChild("facial");
                int i=0;
                for(String s:new String[]{"R","L"}){
                    rods[i]=vest.getChild("high"+s).getChild("elbowhigh"+s).getChild("palmhigh"+s)
                            .getChild("control"+s).getChild("marionette"+s);
                    feet[i]=head.getChild("veil"+s);
                    i++;
                }
            }
        }
        ModelPart pose(Horologist h,float stride,float strength,float age,float yaw,float pitch){
            for(var part:parts) part.resetPose();
            float t=age-h.tickCount;
            long time=h.level().getGameTime();
            var board=h.frame();
            var v=h.verdict();
            float tick=v==null?0:v.age(time)+t;
            float since=board==null?0:board.age(time,t);
            float phase=h.round()==2?1:0;
            if(board!=null && board.board.ply==0 && board.move==0)phase*=ease(since/15);
            float heat=0;
            if(siege && v!=null){
                float at=tick-v.lastHit();
                heat=cycle(at,4,43,50);
            }
            motion.play("change",Math.max(phase,heat));
            float tooth=ratchet(age/14,.7f);
            if(siege){
                front.zRot+=age*.074f+tooth*Mth.PI/10;
                back.zRot-=tooth*Mth.PI/6;
                for(int i=0;i<4;i++){
                    float a=ratchet(stride*.34f,.23f)*Mth.TWO_PI+Mth.HALF_PI*(i==0?0:i==1?2:i==2?3:1);
                    float step=Mth.cos(a)*strength;
                    float lift=Math.max(0,Mth.sin(a))*strength;
                    rods[i].xRot+=.29f*step;
                    feet[i].xRot-=.29f*step;
                    feet[i].y-=3.9f*lift;
                    feet[i].z+=2.6f*step;
                    cogs[i].xRot+=stride*.76f;
                }
                head.xRot+=.22f*heat;
            }else{
                body.y-=1.1f+.95f*Mth.sin(age*.072f);
                front.zRot+=tooth*Mth.PI/7;
                back.yRot-=ratchet(age/9,.65f)*Mth.PI/8;
                for(int i=0;i<4;i++) cogs[i].zRot+=tooth*(i%2==0?1:-1)*Mth.PI/6;
                for(int i=0;i<2;i++){
                    rods[i].zRot+=.07f*Mth.sin(age*.073f+i*2.7f);
                    feet[i].xRot+=strength*.11f+.038f*Mth.sin(age*.05f+i*.65f);
                }
            }
            if(h.deathTime>0) motion.play("fall",h.deathTime+t);
            else if(board!=null){
                head.xRot+=siege?.2f:.25f;
                if(board.move!=0) motion.play("court",since*(board.victim<0?3.11f:1.04f));
            }else if(v!=null){
                // First strike reaches frame 24 on its hit tick. Let the body
                // settle for 12 ticks, then wind up again if a second mark exists.
                boolean second=v.again>0 && tick>v.hit+12;
                float due=second?v.again:v.hit;
                float start=second?v.hit+12:0;
                float key=tick<=due?24*(tick-start)/(due-start):24+tick-due;
                motion.play(second && !siege?"needle":SWINGS[v.kind],key);
            }else{
                head.yRot+=Mth.clamp(yaw*Mth.DEG_TO_RAD,-.62f,.62f);
                head.xRot+=Mth.clamp(pitch*Mth.DEG_TO_RAD,-.35f,.35f);
            }
            return body;
        }
    }
    static final class Dial extends EntityModel<Horologist>{
        private final EclipseRig fossil=new EclipseRig();
        private final RegentRig ancestor=new RegentRig();
        private final TrialRig[] trials={null,new TrialRig(1),new TrialRig(2)};
        private ModelPart display;
        private boolean clearHurtTint;
        private final ModelPart body,bust,head,orbital,clock,heart,back,minute,hour,skullL,skullR,wingL,wingR,sand;
        private final ModelPart legL,legR,trainL,trainR;
        private final ModelPart[] weights=new ModelPart[6];
        private final List<ModelPart> parts;
        private final CourtMotion motion;
        Dial(ModelPart root){
            motion=new CourtMotion(root,CourtRenderer.data(Gambit.ID));
            parts=root.getAllParts().toList();
            body=root.getChild("body");
            display=body;
            var hip=body.getChild("root");
            legL=hip.getChild("thighL");legR=hip.getChild("thighR");
            trainL=hip.getChild("trainL");trainR=hip.getChild("trainR");
            bust=hip.getChild("bust");head=bust.getChild("head");
            clock=bust.getChild("aureole");orbital=clock.getChild("orbital");
            heart=bust.getChild("heart");back=bust.getChild("back");
            minute=head.getChild("minute");hour=head.getChild("hour");
            skullL=head.getChild("porcelainL");skullR=head.getChild("porcelainR");
            wingL=bust.getChild("pipesL");wingR=bust.getChild("pipesR");
            sand=bust.getChild("armL").getChild("foreL").getChild("palmL").getChild("sand");
            for(int i=0;i<3;i++){
                weights[i]=wingL.getChild("weightL"+i);
                weights[i+3]=wingR.getChild("weightR"+i);
            }
        }
        @Override public void setupAnim(Horologist h,float stride,float strength,float age,float yaw,float pitch){
            clearHurtTint=h.guise()==4 && h.deathTime>6;
            if(h.guise()==4){display=ancestor.pose(h,stride,strength,age,yaw,pitch);return;}
            if(h.guise()==3){display=fossil.pose(h,stride,strength,age,yaw,pitch);return;}
            if(h.guise()!=0){
                display=trials[h.guise()].pose(h,stride,strength,age,yaw,pitch);
                return;
            }
            display=body;
            for(var part:parts) part.resetPose();
            float t=age-h.tickCount;
            long time=h.level().getGameTime();
            float phase=h.round()==2?1:0;
            var frame=h.frame();
            if(frame!=null && frame.board.ply==0 && frame.move==0) phase*=ease(frame.age(time,t)/14);
            float tooth=ratchet(age/15,.76f);
            orbital.zRot+=tooth*Mth.PI/12;
            heart.zRot-=tooth*Mth.PI/6;
            back.zRot+=tooth*Mth.PI/6;
            sand.y-=.53f*Mth.sin(age*.075f);
            minute.zRot+=ratchet(age/10,.7f)*Mth.PI/6;
            hour.zRot-=ratchet(age/120,.97f)*Mth.PI/6;
            for(int i=0;i<weights.length;i++){
                weights[i].zRot+=Mth.sin(age*(.113f+.013f*(i%3))+i*.61f)*.143f;
            }
            skullL.yRot-=.82f*phase;skullL.x+=5*phase;skullL.z-=1.7f*phase;
            skullR.yRot+=.82f*phase;skullR.x-=5*phase;skullR.z-=1.7f*phase;
            wingL.zRot-=phase*.297f;wingR.zRot+=phase*.297f;
            if(h.deathTime>0){motion.play("fall",h.deathTime+t);return;}
            if(frame!=null){
                float since=frame.age(time,t);
                float rise=h.round()==2 && frame.move==0 && frame.board.ply==0?cycle(since,7,10,19):0;
                clock.y-=rise*2.9;
                head.xRot+=.17f;
                if(frame.move!=0) motion.play("court",since*(frame.victim<0?3.56f:1.19f));
            }else if(h.verdict()!=null){
                Verdict v=h.verdict();
                float tick=v.age(time)+t;
                if(v.kind==Verdict.SCYTHE) motion.play("reap",tick);
                else if(v.kind==Verdict.BELL) motion.play("toll",tick>44 && v.again>0?Math.max(0,tick-v.again+40):tick);
                else {
                    float windup=v.hit;
                    float a=tick>windup+8 && v.again>0?(tick-windup-8)*28/15:tick*28/windup;
                    motion.play("sentence",a);
                }
            }else{
                float step=Mth.cos(ratchet(stride*.47f,.24f)*Mth.PI)*strength;
                legL.xRot+=.55f*step;legR.xRot-=.55f*step;
                trainL.xRot+=Math.abs(step)*.124f;trainR.xRot+=Math.abs(step)*.124f;
                bust.y-=Math.abs(step)*.92f+Mth.sin(age*.057f)*.21f;
                head.yRot+=Mth.clamp(yaw*Mth.DEG_TO_RAD,-.62f,.62f);
                head.xRot+=Mth.clamp(pitch*Mth.DEG_TO_RAD,-.35f,.35f);
            }
        }
        @Override public void renderToBuffer(PoseStack stack,VertexConsumer out,int light,int overlay,
                                             float r,float g,float b,float a){
            stack.pushPose();
            stack.translate(0,1.5,0);
            stack.scale(.5f,.5f,.5f);
            // The six-tick hit flash ends before the blade comes loose.
            // A vanilla corpse otherwise remains bright red for all 78 ticks.
            display.render(stack,out,light,clearHurtTint?OverlayTexture.NO_OVERLAY:overlay,r,g,b,a);
            stack.popPose();
        }
    }
    @Override public void render(Horologist boss,float yaw,float partial,PoseStack ms,MultiBufferSource buffers,int light){
        super.render(boss,yaw,partial,ms,buffers,light);
        if(!boss.isAlive()) return;
        ms.pushPose();
        var pos=boss.getPosition(partial);
        ms.translate(-pos.x,-pos.y,-pos.z);
        if(boss.grand())FoundryDial.render(boss,partial,ms,buffers);
        if(boss.frame()!=null) table(boss,partial,ms,buffers);
        else if(boss.verdict()!=null){
            warning(boss,partial,ms,buffers);
            Verdict v=boss.verdict();
            if(v.form==4)model.ancestor.glint(buffers.getBuffer(RenderType.entityTranslucent(FLAT)),ms,v,
                    v.age(boss.level().getGameTime())+partial);
        }
        if(boss.round()==1 && boss.entrance(partial)<84)coronation(boss,partial,ms,buffers);
        ms.popPose();
    }

    private static void table(Horologist boss,float partial,PoseStack ms,MultiBufferSource buffers){
        var frame=boss.frame();
        var center=boss.center();
        double edge=Horologist.STEP*4.5;
        double y=center.y+(boss.grand()?.018:.178);
        double half=boss.grand()?2.45:.63;
        if(!boss.grand())
        rect(buffers.getBuffer(RenderType.entityCutoutNoCull(BOARD)),ms,center.x,y,center.z,edge,edge,0xffffffff);
        var pen=buffers.getBuffer(RenderType.entityTranslucent(FLAT));
        if(boss.grand() && net.minecraft.client.Minecraft.getInstance().screen instanceof ClockScreen screen)
            screen.marks(boss,pen,ms);
        int move=frame.move==0?frame.last:frame.move;
        if(move!=0){
            for(int cell:new int[]{Chess.from(move),Chess.to(move)}){
                Vec3 here=boss.centerOf(cell);
                rect(pen,ms,here.x,y+.006,here.z,half,half,0x68ffbb4b);
            }
            if(frame.victim>=0 && frame.route.kind==Chess.BISHOP){
                Vec3 a=boss.centerOf(frame.from),b=boss.centerOf(frame.victim);
                float tick=frame.age(boss.level().getGameTime(),partial)-frame.route.hit;
                if(tick>-4 && tick<4){
                    double end=ease((tick+4)/4);
                    if(boss.grand()){
                        // Only the bishop projects a bolt across the board.
                        Vec3 blade=a.add(0,1.63,0), heart=b.add(0,1.26,0);
                        double start=ease(tick/4);
                        Vec3 prev=arc(blade,heart,start,1.23);
                        int wash=frame.board.turn>0?0xc440ead1:0xddff522b;
                        for(int i=1;i<=27;i++){
                            Vec3 tip=arc(blade,heart,start+(end-start)*i/27,1.23);
                            beam(pen,ms,prev,tip,.123,wash);
                            beam(pen,ms,prev,tip,.043,0xfffff8cb);
                            prev=tip;
                        }
                        if(tick>-.5){
                            double r=.12+ease((tick+.5f)/2.3f)*1.62;
                            for(int i=0;i<8;i++){
                                double t=i*Math.PI/4;
                                Vec3 ray=new Vec3(Math.sin(t),.4*Math.cos(2*t),Math.cos(t));
                                beam(pen,ms,heart.add(ray.scale(r*.35)),heart.add(ray.scale(r)),.075,0xffffe996);
                            }
                        }
                    }else for(int i=0;i<=30;i++){
                        double f=end*i/30;
                        var p=a.lerp(b,f);
                        rect(pen,ms,p.x,y+.36+.41*Math.sin(f*Math.PI),p.z,.06,.062,frame.board.turn>0?0xdb7cfff6:0xdbff5844);
                    }
                }
            }
        }
        if(frame.board.checked()){
            Vec3 check=boss.centerOf(frame.board.king(frame.board.turn));
            rect(pen,ms,check.x,y+.009,check.z,half,half,0xa1d82226);
        }
    }
    static void rect(VertexConsumer out,PoseStack ms,double x,double y,double z,double rx,double rz,int argb){
        vertex(out,ms,x-rx,y,z-rz,0,0,argb);
        vertex(out,ms,x-rx,y,z+rz,0,1,argb);
        vertex(out,ms,x+rx,y,z+rz,1,1,argb);
        vertex(out,ms,x+rx,y,z-rz,1,0,argb);
    }
    static void vertex(VertexConsumer out,PoseStack stack,double x,double y,double z,float u,float v,int argb){
        out.vertex(stack.last().pose(),(float)x,(float)y,(float)z)
                .color(argb>>16&255,argb>>8&255,argb&255,argb>>>24).uv(u,v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(stack.last().normal(),0,1,0).endVertex();
    }
    private static void trace(VertexConsumer pen,PoseStack ms,Verdict.Zone zone,double a,double b,double r,double to,int color){
        for(int i=0;i<4;i++){
            Vec3 p=zone.point(i>=2?b:a,(i==0||i==3)?r:to);
            vertex(pen,ms,p.x,p.y+.01*to,p.z,0,0,color);
        }
    }
    // A crossed pair of ribbons stays legible at grazing angles. Endpoints
    // are always derived from the server's frozen circles and lanes.
    private static void ribbon(VertexConsumer out,PoseStack ms,Vec3 a,Vec3 b,Vec3 side,int argb){
        vertex(out,ms,a.x-side.x,a.y-side.y,a.z-side.z,0,0,argb);
        vertex(out,ms,a.x+side.x,a.y+side.y,a.z+side.z,0,1,argb);
        vertex(out,ms,b.x+side.x,b.y+side.y,b.z+side.z,1,1,argb);
        vertex(out,ms,b.x-side.x,b.y-side.y,b.z-side.z,1,0,argb);
    }
    static void beam(VertexConsumer out,PoseStack ms,Vec3 a,Vec3 b,double radius,int argb){
        Vec3 d=b.subtract(a).normalize();
        if(d.lengthSqr()<.1)return;
        Vec3 x=d.cross(Math.abs(d.y)>.94?new Vec3(1,0,0):new Vec3(0,1,0)).normalize().scale(radius);
        ribbon(out,ms,a,b,x,argb);
        ribbon(out,ms,a,b,d.cross(x),argb);
    }
    private static Vec3 arc(Vec3 p,Vec3 q,double t,double lift){
        return p.lerp(q,t).add(0,4*t*(1-t)*lift,0);
    }
    private static void coronation(Horologist h,float partial,PoseStack ms,MultiBufferSource buffers){
        float t=h.entrance(partial);
        float fill=ease((t-4)/31)*(1-ease((t-61)/20));
        if(fill<=0)return;
        var out=buffers.getBuffer(RenderType.entityTranslucent(FLAT));
        var origin=h.getPosition(partial);
        for(int i=0;i<60;i++){
            double a=Math.PI*i/30+ease(t/70)*.84;
            Vec3 unit=new Vec3(Math.cos(a),0,Math.sin(a));
            Vec3 base=origin.add(unit.scale(3.12)).add(0,.085,0);
            beam(out,ms,base,base.subtract(unit.scale(fill*(i%5==0?.58:.19))),.032,i%5==0?0xffffda86:0xff68daef);
            if(i%10==0){
                double k=fill*(1-ease((t-42)/22));
                beam(out,ms,base,base.add(0,4.4*k,0),.014,0x897de3ff);
            }
        }
    }
    private static void crown(VertexConsumer out,PoseStack ms,Verdict v,int wave,float left){
        boolean echo=v.late && wave==0;
        int shade=v.late?0xeeff5438:0xef76caff,shine=v.late?0xffffca65:0xffffedb1;
        double rotate=Math.atan2(v.aim.z-v.source.z,v.aim.x-v.source.x);
        if(v.kind==Verdict.LANES){
            double f=ease(1-left/(v.late?11:21));
            for(var lane:v.wave(wave)){
                var p=lane.point(0,.5);var q=lane.point(f,.5);
                beam(out,ms,p,q,.05,shine);
                if(left<9){
                    Vec3 top=q.add(0,.45+1.5*ease(1-left/9),0);
                    beam(out,ms,q,top,.067,shade);
                    beam(out,ms,p.add(0,4.9,0),top,left>0?.025:.09,shade);
                    if(left<=0)beam(out,ms,p.add(0,.35,0),q.add(0,.35,0),.14,shine);
                }
            }
        }else if(v.kind==Verdict.FORK || v.kind==Verdict.SWEEP || v.kind==Verdict.SCYTHE){
            if(left>9)return;
            for(var area:v.wave(wave)){
                if(area.lane()){
                    var tip=area.point(ease((6-left)/6),.5);
                    beam(out,ms,area.point(0,.5),tip,.085,shine);
                    if(left<=0)for(int j=1;j<=7;j++){
                        var spot=area.point(j/8.,.5);
                        beam(out,ms,spot,spot.add(0,(1-ease(-left/5))*(1.9-j*.18),0),.063,shade);
                    }
                }else{
                    double frac=ease((9-left)/10);
                    for(int i=0;i<48;i++){
                        Vec3 u=area.point(i/48.,frac),w=area.point((i+1)/48.,frac);
                        double lift=.04+Math.sin(frac*Math.PI)*.34;
                        beam(out,ms,u.add(0,lift,0),w.add(0,lift,0),.046,shine);
                        if(left<=0 && i%4==0)beam(out,ms,u,u.add(0,.96*(1-ease(-left/5)),0),.04,shade);
                    }
                }
            }
        }else if(v.kind==Verdict.BELL){
            // A large rook / mitre silhouette and the corresponding lines of
            // travel, fixed to the square selected at cast time.
            if(left<0)return;
            Vec3 o=v.throne().add(0,.176,0);
            double size=v.wave(wave).get(0).outer();
            for(var area:v.wave(wave)){
                if(!area.tile())continue;
                Vec3 toward=area.at().subtract(v.throne());
                double a=echo?Math.PI/4:0;
                if(toward.lengthSqr()>1)a=Math.atan2(toward.z,toward.x);
                Vec3 p=area.at().add(0,.133,0);
                for(int s:new int[]{-1,1}){
                    double x=s*.48*size;
                    beam(out,ms,p.add(-.71*size*Math.cos(a)-x*Math.sin(a),0,-.71*size*Math.sin(a)+x*Math.cos(a)),
                         p.add(.24*size*Math.cos(a),0,.24*size*Math.sin(a)),.045,shine);
                }
            }
            double a=rotate+Math.PI/2;
            Vec3 x=new Vec3(Math.cos(a),0,Math.sin(a));
            Vec3 top=o.add(0,2.8+.3*ease(left/25),0);
            for(int s:new int[]{-1,1}){
                beam(out,ms,o.add(x.scale(1.13*s)),o.add(x.scale(.57*s)).add(0,.83,0),.125,shade);
                beam(out,ms,o.add(x.scale(.57*s)).add(0,.83,0),top.add(x.scale(.57*s)),.142,shine);
                if(echo){
                    beam(out,ms,top.add(x.scale(.57*s)),top.add(x.scale(.93*s)).add(0,.58,0),.11,shade);
                    beam(out,ms,top.add(x.scale(.93*s)).add(0,.58,0),top.add(0,1.81,0),.11,shade);
                }else{
                    beam(out,ms,top.add(x.scale(.57*s)),top.add(x.scale(1.12*s)).add(0,.44,0),.13,shade);
                    beam(out,ms,top.add(x.scale(1.12*s)).add(0,.44,0),top.add(x.scale(1.12*s)).add(0,1.13,0),.185,shine);
                }
            }
            beam(out,ms,top.add(0,.4,0).subtract(x.scale(.94)),top.add(0,.4,0).add(x.scale(.94)),.112,shine);
            beam(out,ms,top.add(0,echo?1.8:.44,0),top.add(0,echo?2.45:1.13,0),.16,shine);
            if(echo)beam(out,ms,top.add(0,2.16,0).subtract(x.scale(.35)),top.add(0,2.16,0).add(x.scale(.35)),.107,shine);
        }
    }
    private static void eclipse(VertexConsumer pen,PoseStack ms,Verdict v,boolean echo,float left){
        int color=echo?0xeeff6837:0xe756ffd6;
        int shine=echo?0xffffde74:0xffe6ffd2;
        float charge=ease(1-left/24),after=ease(-left/5);
        Vec3 aim=v.aim.subtract(v.source).multiply(1,0,1).normalize();
        Vec3 eye=v.source.add(0,2.52,0).add(aim.scale(1.11));
        if(v.kind==Verdict.SCYTHE && left<10){
            var arc=v.zones(echo).get(0);
            for(int s:new int[]{-1,1}){
                Vec3 prev=null;
                for(int i=0;i<15;i++){
                    double progress=1-ease((left+i*.4f)/10);
                    Vec3 tip=arc.point(.5+s*.48*(1-progress),.87-.22*i/15)
                            .add(0,.35+(1-progress)*1.59,0);
                    if(prev!=null)beam(pen,ms,prev,tip,(.063-.0031*i)*(1-after),i==0?shine:color);
                    prev=tip;
                }
            }
        }
        int i=0;
        for(var area:v.zones(echo)){
            if(area.tile()){
                Vec3 at=area.at().add(0,.19,0);
                double size=area.width()*(.18+charge*.46);
                for(int k=0;k<4;k++){
                    double a=k*Math.PI*.5+(echo?-1:1)*charge*Math.PI*.5;
                    Vec3 t=at.add(Math.cos(a)*size,0,Math.sin(a)*size);
                    Vec3 u=at.add(-Math.sin(a)*size,0,Math.cos(a)*size);
                    beam(pen,ms,t,u,.037,shine);
                    if(left<=0)beam(pen,ms,t,t.add(0,1.98*(1-after),0),.06,color);
                }
                if(left<=12)beam(pen,ms,at,at.add(0,.35+.9*charge*(1-after),0),.044,color);
                continue;
            }
            if(v.kind==Verdict.LANES && area.lane()){
                Vec3 a=area.point(0,.5).add(0,.55,0);
                Vec3 b=area.point(1,.5).add(0,.55,0);
                if(i==0)a=eye;
                Vec3 end=a.lerp(b,ease(1-(left+i*2.7f)/22));
                beam(pen,ms,a,end,left>2?.022:.116,color);
                beam(pen,ms,a,end,left>2?.009:.056,shine);
                i++;
            }else if(v.kind==Verdict.FORK){
                Vec3 a=area.at().add(0,.1,0);
                double t=ease(1-left/18);
                double angle=i++*.85+(echo?-1:1)*t*2;
                double x=Math.cos(angle),z=Math.sin(angle);
                var b=a.add(x*.55,.6+t*1.05,z*.55);
                var c=b.add(-x*.46,.47+t*.56,-z*.46);
                double radius=.027+charge*.073;
                beam(pen,ms,a,b,radius,color);
                beam(pen,ms,b,c,radius*.7,shine);
                if(left<=0)beam(pen,ms,a,c.add(0,.78*(1-after),0),.14,shine);
            }
        }
    }
    private static void trails(VertexConsumer out,PoseStack ms,Verdict v,boolean echo,float left){
        if(v.form==3){eclipse(out,ms,v,echo,left);return;}
        if(left<0 || left>22 || v.form==0) return;
        Vec3 u=v.aim.subtract(v.source).multiply(1,0,1).normalize();
        Vec3 side=new Vec3(u.z,0,-u.x);
        int i=0;
        if(v.form==2 && echo && v.traced){
            Vec3 a=v.aim.add(0,.27,0),b=v.trace.add(0,.27,0);
            beam(out,ms,a,b,.023,0xd1ffecde);
            double t=1-left/23;
            for(var p:new Vec3[]{a,b}){
                Vec3 end=p.add(0,1.8-1.6*t,0);
                beam(out,ms,end,end.add(0,.63,0),.026,0xf5ffd9ae);
                beam(out,ms,end.add(0,.36,0),end.add(0,.52,0),.065,0xfcf41e66);
            }
            return;
        }
        for(var area:v.zones(echo)){
            if(v.form==2){
                if(v.kind==Verdict.LANES || v.kind==Verdict.FORK){
                    int strand=i++%3-1;
                    Vec3 from=v.source.add(0,strand==0?2.54:3.58,0).add(side.scale(strand*1.89));
                    Vec3 to=area.lane()?v.aim:area.at();
                    double t=ease((22-left)/12);
                    Vec3 previous=from;
                    for(int j=1;j<=9;j++){
                        Vec3 next=arc(from,to.add(0,.17,0),t*j/9,(left/22)*.69);
                        beam(out,ms,previous,next,.013,0xbce99dff);
                        previous=next;
                    }
                    if(!area.lane())beam(out,ms,to.add(0,.15,0),to.add(0,.36+left*.105,0),.021,0xd6c6ffff);
                }else if(v.kind==Verdict.BELL && left<=12){
                    double drop=left*left*.012;
                    for(double k:new double[]{0,1}){
                        var end=area.point(k,.5);
                        beam(out,ms,end,end.add(0,.1+drop,0),.021,0xc0adffff);
                    }
                }
            }else if(v.kind==Verdict.FORK || v.kind==Verdict.LANES){
                boolean mortar=!area.lane();
                double flight=mortar?21:10;
                if(left>flight) continue;
                int index=i++;
                double offset=mortar?(index%2==0?1:-1)*.84:(index-(v.zones(echo).size()-1)*.5)*1.46;
                Vec3 from=v.source.add(0,mortar?3.2:2.43,0).add(u.scale(mortar?-.33:1.55)).add(side.scale(offset));
                Vec3 to=(mortar?area.at():area.at().add(u.scale(5))).add(0,.17,0);
                double lift=mortar?3.4:.24,t=1-left/flight;
                Vec3 tip=arc(from,to,t,lift);
                beam(out,ms,arc(from,to,Math.max(0,t-.17),lift),tip,.041,0xc7ff6322);
                beam(out,ms,arc(from,to,Math.max(0,t-.034),lift),tip,.093,0xffffda69);
            }
        }
    }
    private static void warning(Horologist boss,float partial,PoseStack ms,MultiBufferSource buffers){
        Verdict v=boss.verdict();
        float age=v.age(boss.level().getGameTime())+partial;
        var pen=buffers.getBuffer(RenderType.entityTranslucent(FLAT));
        for(int wave=0;wave<v.pulses();wave++){
            boolean echo=wave!=0;
            int begin=echo?v.contact(wave-1):0;
            if(age<begin)continue;
            float left=v.contact(wave)-age;
            if(left< -5) continue;
            if(v.form==4)crown(pen,ms,v,wave,left);
            else trails(pen,ms,v,echo,left);
            int edge=left<=0?0xffffefb9:echo?0xffff4877:0xffffbd43;
            int tint=left<=0?0xbbffe2a6:echo?0x99d11450:0x84f05d22;
            if(v.form==1){
                edge=left<=0?0xfffffacb:echo?0xffff7733:0xffffcd4f;
                tint=left<=0?0xbafff1a4:echo?0x9bef3823:0x90d77316;
            }else if(v.form==2){
                edge=left<=0?0xffffffff:echo?0xffffb3cc:0xff9affff;
                tint=left<=0?0xb6fbbfff:echo?0x9fef2271:0x919744dd;
            }
            if(v.form==3){
                edge=left<=0?0xfffffad3:echo?0xffff9043:0xff82ffde;
                tint=left<=0?0xc3fff4bd:echo?0xadf13714:0xa40ed9aa;
            }
            if(v.form==4){
                edge=left<=0?0xfffffad3:v.late?0xffffa363:0xff9bebff;
                tint=left<=0?0xb7fff0d6:v.late?0xb8da1344:0xab236deb;
            }
            float fill=1-Mth.clamp(left/(v.contact(wave)-begin),0,1);
            for(var a:v.wave(wave)){
                int n=a.lane()?1:72;
                if(a.tile()){
                    // Paint over the complete slab. The illuminated centre
                    // stud remains visible underneath the translucent warning.
                    double size=a.outer();
                    rect(pen,ms,a.at().x,a.at().y+.073,a.at().z,size,size,tint);
                    for(int s:new int[]{-1,1}){
                        rect(pen,ms,a.at().x+s*(size-.09),a.at().y+.084,a.at().z,.068,size-.03,edge);
                        rect(pen,ms,a.at().x,a.at().y+.084,a.at().z+s*(size-.09),size-.03,.068,edge);
                    }
                    if(left>0)rect(pen,ms,a.at().x,a.at().y+.09,a.at().z,size*fill,.066,0xfffcf4a8);
                    continue;
                }
                for(int i=0;i<n;i++){
                    double k=i/(double)n,j=(i+1)/(double)n;
                    trace(pen,ms,a,k,j,0,1,tint);
                    trace(pen,ms,a,k,j,0,.048,edge);
                    trace(pen,ms,a,k,j,.94,1,edge);
                    if(!a.lane() && i%4==0) trace(pen,ms,a,k,j,.84,.96,edge);
                    if(left>0) trace(pen,ms,a,k,j,Math.max(0,fill-.04),fill,v.form==2?0xd4e7ffff:0xb3ffee9a);
                }
                if(a.lane() || a.arc()<6.28){
                    trace(pen,ms,a,0,.014,0,1,edge);
                    trace(pen,ms,a,.986,1,0,1,edge);
                }
            }
        }
    }
}
