package dev.sgtest;

import dev.sinistergears.*;
import net.minecraft.client.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import org.lwjgl.glfw.GLFW;
import java.util.*;

final class FoundryTest {
    private static final boolean FEATURE=Boolean.getBoolean("sg.feature");
    private static final boolean FLOOR=Boolean.getBoolean("sg.rotated");
    private static final boolean SUN=Boolean.getBoolean("sg.heroSun");
    private static final int TYPE=Integer.getInteger("sg.opponent",SUN?3:1);
    private final RuinProbe ruins=Boolean.getBoolean("sg.ruins")?new RuinProbe():null;
    private final Burial burial=ruins==null&&Boolean.getBoolean("sg.buried")?new Burial():null;
    private volatile SunkenCourt court;
    private volatile UUID id;
    private Horologist h;
    private volatile int request,ack;
    private int age,timeout;
    private static void log(String s){System.out.println("SG HALL "+s);}
    private static void expect(boolean v,String s){
        if(!v)throw new AssertionError(s);
        log("PASS "+s);
    }
    private void ready(ServerLevel world,ServerPlayer p){
        p.setGameMode(GameType.CREATIVE);
        for(var opt:List.of(GameRules.RULE_DAYLIGHT,GameRules.RULE_DOMOBSPAWNING,GameRules.RULE_NATURAL_REGENERATION))
            world.getGameRules().getRule(opt).set(false,world.getServer());
        world.setDayTime(16300);
        p.teleportTo(world,p.getBlockX()+.5,222,p.getBlockZ()+.5,180,15);
        p.getAbilities().flying=true; p.onUpdateAbilities();
        p.setDeltaMovement(Vec3.ZERO);
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(820);
        p.setHealth(820);
        var base=p.blockPosition().offset(0,9,-23);
        if(TYPE==4){
            expect(SunkenCourt.build(p,false)==1,"staged hall for Counterking");
            court=new SunkenCourt(Vec3.atLowerCornerOf(base),Direction.SOUTH);
            p.setGameMode(GameType.SURVIVAL);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Gambit.CLOCK.get(),2));
            return;
        }
        var conflict=base.offset(3,14,2);
        world.setBlockAndUpdate(conflict,Blocks.DIAMOND_BLOCK.defaultBlockState());
        expect(SunkenCourt.build(p,false)==0 && world.getBlockState(conflict).is(Blocks.DIAMOND_BLOCK) &&
                world.isEmptyBlock(base.below()),"protected block, no partial paste");
        world.setBlockAndUpdate(conflict,Blocks.AIR.defaultBlockState());
        long start=System.nanoTime();
        if(!FLOOR){
            var dispatcher=world.getServer().getCommands();
            expect(dispatcher.performPrefixedCommand(p.createCommandSourceStack().withPermission(2),"sgcourt build")==1,
                    "actual command + template "+(System.nanoTime()-start)/1000000+" ms");
            court=new SunkenCourt(Vec3.atLowerCornerOf(base),Direction.SOUTH);
        }else{
            var plan=world.getStructureManager().get(SinisterGears.id("foundry_board")).orElseThrow();
            var origin=base.offset(24,-1,-25);
            var settings=new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings()
                    .setRotation(net.minecraft.world.level.block.Rotation.CLOCKWISE_90);
            expect(plan.placeInWorld(world,origin,origin,settings,world.random,2),"clockwise board placement");
            court=new SunkenCourt(Vec3.atLowerCornerOf(base),Direction.WEST);
            var v=court.world(0,0,24);
            p.teleportTo(world,v.x,v.y,v.z,270,24);
        }
        expect(court.ready(world),"64 marked and clear");
        int a=0;
        for(int i=0;i<64;i++){
            var mid=BlockPos.containing(court.square(i)).below();
            var other=SunkenCourt.find(world,mid);
            if(court.equals(other))a++;
        }
        expect(a==64,"each stud locates same board "+a);
        expect(court.equals(SunkenCourt.find(world,court.floor(.5,22.5))) &&
                court.equals(SunkenCourt.find(world,court.floor(-.5,22.5))),"both heart switches work");
        var bad=court.floor(12.5,-17.5).above();
        world.setBlockAndUpdate(bad,Blocks.IRON_BLOCK.defaultBlockState());
        expect(!court.ready(world),"blocked chess file rejected");
        world.setBlockAndUpdate(bad,Blocks.AIR.defaultBlockState());
        p.setGameMode(GameType.SURVIVAL);
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Gambit.CLOCK.get(),2));
    }
    private void ring(ServerLevel world,ServerPlayer p){
        var pos=court.floor(.5,22.5);
        var hand=InteractionHand.MAIN_HAND;
        var held=p.getItemInHand(hand);
        var clock=Gambit.CLOCK.get();
        if(TYPE==4){
            // Deliberately use a freshly crafted clock. No ClockCourt tag,
            // creative item variants or sneak-selection from the preview.
            expect(!held.hasTag() && !p.isShiftKeyDown(),"plain clock with no selection");
        }else{
            p.setShiftKeyDown(true);
            for(int i=0;i<TYPE+5;i++){p.getCooldowns().removeCooldown(clock);clock.use(world,p,hand);}
            p.getCooldowns().removeCooldown(clock);p.setShiftKeyDown(false);
        }
        var ctx=new UseOnContext(p,hand,new BlockHitResult(Vec3.atCenterOf(pos).add(0,.5,0),Direction.UP,pos,false));
        var answer=clock.useOn(ctx);
        expect(answer.consumesAction() && held.getCount()==1,"survival clock spent at south altar "+answer);
        var volume=new AABB(pos).inflate(65);
        h=world.getEntitiesOfClass(Horologist.class,volume).get(0);
        id=h.getUUID();
        expect(h.grand() && h.guise()==TYPE && h.court().equals(court),"style "+TYPE+" and attached field");
        if(burial!=null)return;
        expect(h.position().distanceToSqr(court.world(0,0,-22.65))<.2,"boss on black landing");
        if(TYPE==4)return;
        var restore=h.saveWithoutId(new CompoundTag());
        h.readAdditionalSaveData(restore);
        expect(h.grand() && h.court().equals(court),"hall and opponent survive load");
        verifyMen(world);
        expect(!h.hurt(world.damageSources().playerAttack(p),9000),"truce active");
    }
    private void verifyMen(ServerLevel world){
        var actors=world.getEntitiesOfClass(TableMan.class,new AABB(h.position(),h.position()).inflate(66),e->e.master()==h);
        Set<Integer> cells=new HashSet<>();
        for(var a:actors){
            if(!cells.add(a.square()) || a.position().distanceToSqr(h.centerOf(a.square()))>.001 ||
                    h.frame().board.at(a.square())!=a.kind*a.color())throw new AssertionError("off grid "+a.square());
        }
        expect(cells.size()==32,"32 independent pieces on exact block centres");
    }
    private void lights(Level world,String label){
        StringBuilder text=new StringBuilder("LIGHT "+label+" ");
        for(int i=0;i<64;i++){
            int light=world.getBrightness(LightLayer.BLOCK,BlockPos.containing(court.square(i)));
            text.append(Integer.toHexString(light));
        }
        log(text.toString());
    }
    private void move(int i){request=i;age=0;}
    private void loadCapture(){
        var state=h.saveWithoutId(new CompoundTag());
        var match=state.getCompound("Match");
        Chess pos=Chess.START;
        List<Integer> list=new ArrayList<>();
        for(String u:new String[]{"e2e4","d7d5"}){
            int m=pos.find(u);list.add(m);pos=pos.play(m);
        }
        match.putIntArray("History",list);match.putInt("Pending",0);match.putInt("Age",0);
        match.putBoolean("Struck",false);h.readAdditionalSaveData(state);
    }
    private int skill;
    private float before;
    private void standAt(ServerLevel w,ServerPlayer p,double reach){
        var at=court.world(-2.5,0,-6.5+reach);
        p.teleportTo(w,at.x,at.y,at.z,180,-5);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance=0;
        p.hurtMarked=true;
    }
    // A repeatable combat camera. All contacts, warnings and hitboxes are
    // driven by the live encounter. A stationary caster and an unarmoured,
    // high-health challenger let us also measure the exact damage of each wave.
    private void rehearse(ServerLevel w,ServerPlayer p){
        var at=court.world(-2.5,0,-6.5);
        h.teleportTo(at.x,at.y,at.z);
        h.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        h.setDeltaMovement(Vec3.ZERO);
        p.removeAllEffects();
        p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        standAt(w,p,3.8);
        skill=0;
        int n=0;
        for(var unit:w.getEntitiesOfClass(CourtServant.class,p.getBoundingBox().inflate(76),k->k.inBattle(id))){
            unit.setNoAi(true);
            var side=court.world(22.5,0,8+3*n++);
            unit.teleportTo(side.x,side.y,side.z);
        }
    }
    private void combat(ServerLevel world,ServerPlayer p){
        Verdict v=h.verdict();
        if(v==null)return;
        int t=v.age(world.getGameTime());
        if(v.kind!=skill){
            expect(v.kind==skill+1 && v.form==TYPE && v.late==(request==6),"phase "+h.round()+" skill "+v.kind);
            skill=v.kind;
            if(skill==Verdict.BELL){
                expect(v.zones(false).size()==32 && v.zones(true).size()==(v.late?32:0),"eclipse 32 first / "+v.zones(true).size()+" second");
                for(int i=0;i<64;i++){
                    var mid=court.square(i);
                    long primary=v.zones(false).stream().filter(a->a.contains(mid)).count();
                    long secondary=v.zones(true).stream().filter(a->a.contains(mid)).count();
                    if(primary+secondary!=(v.late?1:primary) || primary>1)throw new AssertionError("checker "+i);
                }
            }
        }
        if(t==v.hit-1 || t==v.again-1)before=p.getHealth();
        if(t==v.hit || t==v.again){
            boolean echo=t==v.again;
            float amount=before-p.getHealth();
            float normal=switch(v.kind){case 1->20;case 2->16;case 3->18;default->22;};
            float expected=normal*(echo?.8f:1);
            // mobAttack scales with world difficulty on player victims.
            var difficulty=world.getDifficulty();
            if(difficulty==net.minecraft.world.Difficulty.EASY)expected=Math.min(expected,expected*.5f+1);
            if(difficulty==net.minecraft.world.Difficulty.HARD)expected*=1.5f;
            boolean contained=v.zones(echo).stream().anyMatch(a->a.contains(p.position()));
            log("CONTACT "+v.kind+" "+t+" "+difficulty+" "+amount+" expected "+expected+" in="+contained);
            expect(contained && Math.abs(amount-expected)<.025,"health change "+amount+" for "+v.kind+"/"+(echo?"echo":"first"));
        }
        if(v.late && t==v.hit+10){
            // Deliberately stand on the return hazard in every case.
            Vec3 spot=switch(v.kind){
                case Verdict.SCYTHE->v.source.add(0,0,-3.8);
                case Verdict.LANES->v.aim.add(2.8,0,0);
                case Verdict.FORK->v.zones(true).get(0).at();
                default->v.aim.add(5,0,0);
            };
            p.teleportTo(world,spot.x,spot.y,spot.z,180,-5);p.setDeltaMovement(Vec3.ZERO);p.hurtMarked=true;
        }
        if(t==v.duration()-1){
            if(skill==Verdict.BELL){ack=request;return;}
            standAt(world,p,skill==1?10:skill==2?11:9);
        }
    }
    boolean step(ServerLevel world,ServerPlayer p,int tick){
        if(ruins!=null)return ruins.step(world,p,tick);
        if(burial!=null)return burial.step(world,p,tick);
        if(TYPE==4)return regent(world,p,tick);
        if(tick>1860)throw new AssertionError("timeout "+request+" "+ack+" "+age);
        if(tick==32)ready(world,p);
        if(tick==78 || tick==160 || tick==250 || tick==360)lights(world,"server"+tick);
        if(tick==129){ring(world,p);move(1);}
        age++;
        if(FEATURE && (request==4 || request==6))combat(world,p);
        if(request==0 || ack<request)return false;
        switch(request){
            case 1 -> {if(h.frame().board.ply>=2 && h.frame().move==0){
                expect(h.frame().board.at(Chess.index("e4"))==1,"client picked e2 to e4, black replied");
                loadCapture();move(2);
            }}
            case 2 -> {if(h.frame().board.ply>=3){
                expect(h.frame().prizes.length>=1 && h.frame().prizes[0]==1,"first pawn capture settled");
                move(3);
            }}
            case 3 -> {if(!h.playing()){
                expect(world.getEntitiesOfClass(TableMan.class,new AABB(p.blockPosition()).inflate(70)).isEmpty(),"table cleared for combat");
                expect(world.getEntitiesOfClass(CourtServant.class,new AABB(p.blockPosition()).inflate(70),a->a.inBattle(id)).size()>=1,"capture deployed");
                if(FEATURE)rehearse(world,p);
                move(4);
            }}
            case 4 -> {
                h.setHealth(1);
                expect(h.round()==2 && h.getHealth()==200 && h.playing(),"half-health lock");
                expect(h.court().equals(court),"second game on same field");
                verifyMen(world);move(5);
            }
            case 5 -> {if(!h.playing()){
                if(FEATURE)rehearse(world,p);
                move(6);
            }}
            case 6 -> {
                h.hurt(world.damageSources().playerAttack(p),9000);
                move(7);
            }
            case 7 -> {if(age>40){
                expect(h.isRemoved() && world.getEntitiesOfClass(CourtServant.class,new AABB(p.blockPosition()).inflate(80),
                        a->a.inBattle(id) && a.isAlive()).isEmpty(),"encounter cleanup");
                expect(court.ready(world),"64 studs intact, arena reusable");
                return true;
            }}
        }
        return false;
    }
    // Only the selection is scripted. Timers, hit detection, damage,
    // rendering, chess, half-health transition and removal stay in the mod.
    private Verdict staged;
    private int contacts;
    private int removedAt=-1;
    private static double distance(int k,int beat,boolean late){
        return switch(k){
            case Verdict.LANES -> 10.1;
            case Verdict.FORK -> !late && beat==1?7.8:3.8;
            case Verdict.BELL -> 9;
            case Verdict.SWEEP -> beat==1?7.6:4.7;
            default -> 4.1;
        };
    }
    private void forceCast(ServerLevel w,ServerPlayer p,int k){
        skill=k;
        boolean late=h.round()==2;
        standAt(w,p,distance(k,0,late));
        try{
            var init=Verdict.class.getDeclaredConstructor(int.class,boolean.class,long.class,Vec3.class,Vec3.class,float.class,int.class);
            init.setAccessible(true);
            staged=init.newInstance(k,late,w.getGameTime(),h.position(),p.position(),0f,4);
            if(k==Verdict.BELL){
                var board=Verdict.class.getDeclaredMethod("board",SunkenCourt.class);
                board.setAccessible(true);
                staged=(Verdict)board.invoke(staged,court);
            }
            var cast=Horologist.class.getDeclaredMethod("cast",Verdict.class);
            cast.setAccessible(true);cast.invoke(h,staged);
        }catch(ReflectiveOperationException e){
            throw new IllegalStateException("Cannot schedule attack",e);
        }
        expect(h.verdict()==staged && h.round()==(request==4?1:2),"stage "+h.round()+" attack "+skill+" pulses "+staged.pulses());
    }
    private boolean measure(ServerLevel w,ServerPlayer p){
        if(staged==null){
            // Allow the synced pose and the new combat camera to settle.
            if(age>=11)forceCast(w,p,1);
            return false;
        }
        var v=staged;
        int t=v.age(w.getGameTime());
        if(t>=v.duration()){
            expect(h.verdict()==null,"recovery complete "+h.round()+"/"+v.kind);
            staged=null;
            if(skill==Verdict.SWEEP)return true;
            forceCast(w,p,skill+1);
            return false;
        }
        if(h.verdict()!=v)throw new AssertionError("interrupted pulse "+h.round()+"/"+skill+" t="+t);
        for(int i=0;i<v.pulses();i++){
            int left=v.contact(i)-t;
            // Put the unarmoured actor inside each newly marked wave without
            // bypassing invulnerability, armour calculations or damage events.
            if(left==5 || left==1){
                standAt(w,p,distance(skill,i,v.late));
                if(left==1)before=p.getHealth();
            }else if(left==0){
                float actual=before-p.getHealth();
                float expected=v.damageAt(i);
                var difficulty=w.getDifficulty();
                if(difficulty==net.minecraft.world.Difficulty.EASY)expected=Math.min(expected,expected*.5f+1);
                if(difficulty==net.minecraft.world.Difficulty.HARD)expected*=1.5f;
                boolean inside=v.wave(i).stream().anyMatch(a->a.contains(p.position()));
                log("CONTACT "+v.kind+" "+t+" "+difficulty+" "+actual+" expected "+expected+" in="+inside+" phase="+h.round()+" beat="+(i+1));
                expect(inside && Math.abs(actual-expected)<.025,"health change "+actual+" for "+h.round()+"/"+v.kind+"/"+(i+1));
                contacts++;
            }
        }
        return false;
    }
    private boolean regent(ServerLevel w,ServerPlayer p,int tick){
        if(tick>1860)throw new AssertionError("regent timeout "+request+" "+age+" "+ack+" "+skill+" "+contacts);
        if(tick==32)ready(w,p);
        if(tick==125){
            p.setShiftKeyDown(false);
            ring(w,p);
            if(Boolean.getBoolean("sg.lastLight")){
                if(h.voting())h.decide(p,1,0,Gambit.Decision.SKIP);
                h.decide(p,1,0,Gambit.Decision.OVERTURN);
                h.setHealth(1);
                if(h.voting())h.decide(p,2,0,Gambit.Decision.SKIP);
                h.decide(p,2,0,Gambit.Decision.OVERTURN);
                h.setNoAi(true);
                rehearse(w,p);
                move(8);
            }else move(1);
        }
        age++;
        if(request==0)return false;
        if(request==8){
            if(age==56){
                if(!h.hurt(w.damageSources().playerAttack(p),9000))throw new AssertionError("death staging");
                standAt(w,p,15);
                move(7);
            }
            return false;
        }
        if(request==1 || request==5){
            if(ack==request && !h.playing()){
                expect(p.getArmorValue()==0 && p.isAlive(),"unarmoured after overturn "+h.round());
                rehearse(w,p);
                move(request==1?4:6);
            }
        }else if(request==4 || request==6){
            if(measure(w,p)){
                if(request==4){
                    expect(contacts==6,"six first-reign impacts");
                    h.setHealth(1);
                    expect(h.getHealth()==200 && h.round()==2 && h.playing() && h.guise()==4,"inversion at half health");
                    move(5);
                }else{
                    expect(contacts==19,"all nineteen impacts");
                    standAt(w,p,3.8);
                    expect(h.hurt(w.damageSources().playerAttack(p),9000) && h.isDeadOrDying(),"lethal player blow");
                    // Clear the front of the camera after the player delivers the strike.
                    standAt(w,p,15.0);
                    move(7);
                }
            }
        }else if(request==7){
            if(h.isRemoved() && removedAt<0)removedAt=age;
            if(age>=97 && ack==7){
                expect(removedAt==78,"royal death removal after "+removedAt+" ticks");
                return true;
            }
        }
        return false;
    }
    // Render once per actual animation tick rather than writing duplicate
    // captures on high-FPS displays. Filenames are resolved by Screenshot.
    private String pendingClip;
    private int pendingTick,shots;
    private final Map<String,Integer> captured=new LinkedHashMap<>();
    private void cue(String label,int tick){
        if(!FEATURE || tick<0 || tick<=captured.getOrDefault(label,-1))return;
        pendingClip=label;pendingTick=tick;
    }
    private void expose(Minecraft mc){
        if(pendingClip==null || mc.level==null || mc.player==null)return;
        if(shots<(burial==null?990:550)){
            shots++;
            snap(mc,pendingClip,pendingTick);
            captured.put(pendingClip,pendingTick);
        }
        pendingClip=null;
    }
    private int reveals,tableFrames;
    private boolean sawDeath;
    private void boardLens(Minecraft mc,Horologist boss,ClockScreen screen,int stage){
        filming=false;
        mc.options.hideGui=false;
        if(screen==null || boss.round()!=stage || !boss.playing())return;
        if(screen.royalReveal()){
            if(reveals!=stage){
                if(stage==1)expect(Float.isFinite(boss.entrance(0)),"entrance timeline on fresh clock");
                expect(screen.floorView(),"royal camera "+stage+" entered");
                reveals=stage;
                tableFrames=0;
            }
            cue(stage==1?"intro":"turn",stage==1?(int)boss.entrance(0):frame);
            return;
        }
        if(reveals!=stage)return;
        tableFrames++;
        if(tableFrames==6){
            expect(screen.floorView(),"camera released to board "+stage);
            cue(stage==1?"regentTable":"invertedTable",frame);
        }
        if(tableFrames==11){
            screen.mouseClicked(screen.flipX(),screen.flipY(),0);
            ack=stage==1?1:5;
        }
    }
    private void royalCombatLens(Minecraft mc,Horologist boss){
        Verdict v=boss.verdict();
        boolean late=boss.round()==2;
        double x=-2.5,z=-6.5;
        if(v==null){
            eye(mc,court.world(x-8.8,3.8,z+9.2),court.world(x,3.5,z+1.3),56);
            return;
        }
        int tick=v.age(mc.level.getGameTime());
        double u=Math.max(0,Math.min(1,tick/(double)v.duration()));
        switch(v.kind){
            case Verdict.SCYTHE -> {
                // Three-quarter view from the sword arm. Leave headroom for
                // the high guard and keep the tip's striking point in frame.
                double turn=(late?-.57:-.85)+u*(late?-.37:.26);
                eye(mc,court.world(x+13.8*Math.sin(turn),late?4.6:2.85+.9*u,z+13.8*Math.cos(turn)),
                        court.world(x-.18,3.67,z+1.34),53);
            }
            case Verdict.LANES -> eye(mc,court.world(x+11.5-2*u,8.65+1.95*u,z+13.8),
                    court.world(x,2.4,z+5.25),62);
            case Verdict.FORK -> eye(mc,court.world(x+(late?6.6:-7.9)+1.4*u,(late?9.8:13.6)+2.4*u,z+(late?11.2:13.9)-u),
                    court.world(x,1.3,z+.86),late?63:69);
            case Verdict.BELL -> eye(mc,court.world(0,31+taper(u),18.6-1.6*u),
                    court.world(0,0,3.35),77);
            case Verdict.SWEEP -> {
                double turn=(late?-.75:.72)+(late?.44:-.36)*u;
                eye(mc,court.world(x+14.25*Math.sin(turn),(late?6.25:3.72)+2.2*u,z+14.25*Math.cos(turn)),
                        court.world(x,3.1,z+.41),late?65:55);
            }
        }
        if(tick>=0 && tick<v.duration())cue("hit"+boss.round()+"_"+v.kind,tick);
    }
    private static double taper(double t){return t*t*(3-2*t);}
    private void regentLens(Minecraft mc,Horologist boss,ClockScreen screen){
        switch(request){
            case 1->boardLens(mc,boss,screen,1);
            case 4,6->{if(screen==null && boss!=null && !boss.playing())royalCombatLens(mc,boss);}
            case 5->boardLens(mc,boss,screen,2);
            case 7->{
                int t=boss==null?78:boss.deathTime;
                if(t>0 && boss!=null)sawDeath=true;
                double u=taper(Math.min(1,t/78d)),drop=taper(Math.min(1,Math.max(0,(t-14)/52d)));
                eye(mc,court.world(-2.5-4.9+3.2*u,2.76+1.27*u,-6.5+10.55-1.3*u),
                        court.world(-2.5,3.56-2.27*drop,-6.5),57);
                if(t>0 && t<78)cue("death",t);
                if(boss==null && frame>=40){
                    expect(sawDeath,"client observed disassembly");
                    log("FRAMES "+shots+" last "+captured);
                    filming=false;mc.options.hideGui=false;ack=7;
                }
            }
        }
    }
    private ArmorStand rig;
    private boolean filming;
    void camera(Minecraft mc,boolean render){
        if(!render&&ruins!=null)ruins.rendered(mc);
        if(!render && TYPE==4)expose(mc);
        if(mc.level==null || mc.player==null || rig==null)return;
        if(render && filming && mc.screen==null && mc.cameraEntity==mc.player)mc.cameraEntity=rig;
        if(!render && mc.cameraEntity==rig)mc.cameraEntity=mc.player;
    }
    private void eye(Minecraft mc,Vec3 v,Vec3 target,int fov){
        mc.options.hideGui=true;
        filming=true;
        if(mc.options.fov().get()!=fov)mc.options.fov().set(fov);
        if(rig==null){rig=new ArmorStand(mc.level,v.x,v.y,v.z);rig.setNoGravity(true);rig.setInvisible(true);}
        var u=target.subtract(v);
        float yaw=(float)Math.toDegrees(Math.atan2(-u.x,u.z));
        float pitch=-(float)Math.toDegrees(Math.atan2(u.y,u.horizontalDistance()));
        rig.moveTo(v.x,v.y-rig.getEyeHeight(),v.z,yaw,pitch);
        rig.setYHeadRot(yaw);rig.yHeadRotO=yaw;
        rig.setOldPosAndRot();
    }
    private void snap(Minecraft mc,String key,int t){
        Screenshot.grab(mc.gameDirectory,mc.getMainRenderTarget(),msg->log("PHOTO "+key+" "+t+" "+msg));
    }
    private int frame,last,old=-1;
    private void battleLens(Minecraft mc,Horologist boss){
        Verdict v=boss.verdict();
        double t=v==null?0:v.age(mc.level.getGameTime());
        boolean late=boss.round()==2;
        double x=-2.5,z=-6.5;
        int k=v==null?0:v.kind;
        switch(k){
            case 1->eye(mc,court.world(x+(late?-1:1)*(9.82-.022*t),late?4.1:2.6,z+8.1),
                    court.world(x,3.65,z+1.05),53);
            case 2->eye(mc,court.world(x+(late?-13:12),11.9+.023*t,z+12.6),
                    court.world(x,1.08,z+6.6),64);
            case 3->eye(mc,court.world(x+(late?-5:6),18,z+18.9-t*.04),
                    court.world(x,0,z+8.86),59);
            case 4->eye(mc,court.world(0,31+t*.028,19-t*.033),
                    court.world(0,0,5),75);
            default->eye(mc,court.world(x+3.45-.05*frame,1.62,z+9.4),
                    court.world(x,3.6,z),56);
        }
        if(k!=0 && t>=1 && t<=v.duration()-2)snap(mc,"hit"+boss.round()+"_"+k,(int)t);
        else if(k==0 && frame>3 && frame<27)snap(mc,"approach"+boss.round(),frame);
    }
    private void pick(ClockScreen screen,String tile){
        int n=Chess.index(tile);
        screen.mouseClicked(screen.x(n),screen.y(n),0);
    }
    void client(Minecraft mc,int tick){
        if(ruins!=null){
            if(old==tick)return;
            old=tick;
            var shot=ruins.lens(mc,captured);
            if(shot==null){filming=false;return;}
            eye(mc,shot.eye(),shot.focus(),shot.fov());
            if(ruins.ready())cue(shot.label(),0);
            return;
        }
        if(court==null || old==tick)return;old=tick;
        if(burial!=null){burial.lens(mc,request);return;}
        if(id==null)return;
        if(last!=request){last=request;frame=0;}
        if(ack==request)return;
        var boss=mc.level.getEntitiesOfClass(Horologist.class,mc.player.getBoundingBox().inflate(76),k->k.getUUID().equals(id))
                .stream().findFirst().orElse(null);
        if(boss==null && request!=7)return;
        var screen=mc.screen instanceof ClockScreen board?board:null;
        if(request==1 && frame<10 && screen==null)return;
        frame++;
        if(TYPE==4){regentLens(mc,boss,screen);return;}
        if(request==1 && (frame==15 || frame==52 || frame==92 || frame==134))lights(mc.level,"client"+tick);
        switch(request){
            case 1 -> {
                if(frame==38){
                    expect(screen!=null && screen.floorView(),"initial world camera");
                    for(int i=0;i<64;i++){
                        if(!screen.hits(i))throw new AssertionError("projection "+i+" "+screen.x(i)+","+screen.y(i));
                    }
                    log("PASS all 64 mouse projections A1 "+screen.x(0)+","+screen.y(0)+" H8 "+screen.x(63)+","+screen.y(63));
                    snap(mc,"aerial",tick);
                }
                if(frame==44)pick(screen,"e2");
                if(frame==49)snap(mc,"legal",tick);
                if(frame==52)screen.keyPressed(GLFW.GLFW_KEY_TAB,0,0);
                if(frame==56)snap(mc,"symbols",tick);
                if(frame==59){screen.keyPressed(GLFW.GLFW_KEY_TAB,0,0);screen.keyPressed(GLFW.GLFW_KEY_V,0,0);}
                if(frame==65){
                    snap(mc,"map",tick);
                    expect(!screen.floorView(),"notation mode");
                    screen.keyPressed(GLFW.GLFW_KEY_V,0,0);
                }
                if(frame==71){
                    screen.onClose();
                    expect(mc.getCameraEntity()==mc.player,"simulation camera returned");
                }
                if(frame>=72 && frame<161){
                    int q=(frame-72)/15;
                    double[][] setup={{0,10.5,33,0,6,-5,74},{19,19,24,-3,6,0,77},{-21,6,20,1,6,-6,72},{1,4,29,0,3,-8,69},
                            {0,5.25,-13.6,0,2.9,-22.65,46},{19,10,-16,-6,10,17,79}};
                    double[] a=setup[q];
                    eye(mc,court.world(a[0],a[1],a[2]),court.world(a[3],a[4],a[5]),(int)a[6]);
                    if((frame-72)%15==12)snap(mc,"scene"+q,tick);
                    if(FEATURE){
                        if(frame<115){
                            double f=(frame-72)/43d;
                            eye(mc,court.world(-1.26+2.52*f,10.6+f,33.2-1.6*f),court.world(0,6,-5),74);
                            if(frame>73)snap(mc,"entrance",frame);
                        }else{
                            double f=(frame-115)/46d;
                            eye(mc,court.world(.4-.8*f,5.35-f*.5,-13.6-f*1.1),court.world(0,2.85,-22.65),46);
                            if(frame>116)snap(mc,"shell",frame);
                        }
                    }
                }
                if(frame==162){filming=false;mc.options.hideGui=false;ClockClient.reopen(boss);}
                if(frame==167)pick(screen,"e2");
                if(frame>=168 && frame<=172)snap(mc,"guide",tick);
                if(frame==173){pick(screen,"e4");ack=1;}
            }
            case 2 -> {
                if(frame==7)pick(screen,"e4");
                if(frame==10)snap(mc,"take",tick);
                if(frame==13){
                    pick(screen,"d5");
                    if(FEATURE)screen.onClose();
                }
                if(frame>=13 && frame<43 && FEATURE){
                    double f=(frame-13)/30d;
                    eye(mc,court.world(-5.3-f,3.8-.6*f,5.9+f),court.world(0,1.35,0),51);
                }
                if(frame>=14 && frame<43)snap(mc,"capture",tick);
                if(frame==43 && FEATURE){filming=false;mc.options.hideGui=false;ClockClient.reopen(boss);}
                if(frame==43)ack=2;
            }
            case 3 -> {if(frame==8){screen.mouseClicked(screen.flipX(),screen.flipY(),0);ack=3;}}
            case 4 -> {
                if(FEATURE){battleLens(mc,boss);break;}
                if(frame<=5)return;
                eye(mc,court.world(18,12,17),court.world(-2,3,-4),75);
                if(frame==22)snap(mc,"combat",tick);
                if(frame==28){filming=false;mc.options.hideGui=false;ack=4;}
            }
            case 5 -> {
                if(FEATURE && frame==1){filming=false;mc.options.hideGui=false;}
                if(frame==36){expect(screen!=null && screen.floorView(),"automatic second round");snap(mc,"late",tick);}
                if(frame==41)screen.onClose();
                if(frame>=42 && frame<68){
                    double f=(frame-42)/26d;
                    eye(mc,court.world(.32-.64*f,5.52-.6*f,-13.42-.5*f),court.world(0,2.86,-22.65),48);
                    if(FEATURE && frame>43)snap(mc,"openShell",frame);
                }
                if(frame==55)snap(mc,"opened",tick);
                if(frame==69){filming=false;mc.options.hideGui=false;ClockClient.reopen(boss);}
                if(frame==78){screen.mouseClicked(screen.flipX(),screen.flipY(),0);ack=5;}
            }
            case 6 -> {if(FEATURE)battleLens(mc,boss);else if(frame==30)ack=6;}
            case 7 -> {
                if(FEATURE){
                    eye(mc,court.world(1.7,3.2,1.82),court.world(-2.5,2.36,-6.5),52);
                    if(frame>=2 && frame<27)snap(mc,"ash",frame);
                }
                if(frame==34)ack=7;
            }
        }
    }
    // Each request is acknowledged by the client on a different tick than
    // the one that sends the last screenshot. Cutscenes use the actual
    // ClockScreen and FoundryCamera. Only the empty hall uses the probe rig.
    private final class Burial {
        private NaturalCourtProbe location;
        private DivinationProbe altar;
        private String divinationIssue;
        private boolean travelled;
        private static final int EMPTY=11, FIRST=12, RESET=13, SECOND=14, RETIRE=15,
                SKIP=16, POST_SKIP=17, FLIP=18, CLOSE=19;
        private final boolean retake=Boolean.getBoolean("sg.processionRetake");
        private final boolean shortcutsOnly=!retake&&Boolean.getBoolean("sg.buriedQuick");
        private static final long RETAKE_SEED=396182003L;
        private final int[] yawFrames=new int[3];
        private final float[] yawError=new float[3];
        private volatile int checked;
        private volatile boolean skipped;
        private int steps,atSeat,oldFov=-1,stageFlags,completion=-1;
        private Vec3 start,previous;
        private double distance,longest;

        Burial(){
            // Probe opens the fresh world after constructing this test.
            if(retake&&System.getProperty("sg.testSeed","").isBlank())
                System.setProperty("sg.testSeed",Long.toString(RETAKE_SEED));
        }

        boolean step(ServerLevel world,ServerPlayer p,int tick){
            if(tick<32)return false;
            if(tick>3150||age>850)throw new AssertionError("buried timeout request="+request+
                    " ack="+ack+" time="+age+" state="+checked+" frames="+frame+" flags="+stageFlags);
            age++;
            if(tick==32){
                expect(TYPE==4,"natural court test uses the chosen king");
                p.setGameMode(GameType.CREATIVE);
                for(var rule:List.of(GameRules.RULE_DAYLIGHT,GameRules.RULE_DOMOBSPAWNING,GameRules.RULE_NATURAL_REGENERATION))
                    world.getGameRules().getRule(rule).set(false,world.getServer());
                p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(820);
                p.setHealth(820);
                if(retake){
                    if(world.getSeed()!=RETAKE_SEED||!world.dimension().equals(Level.OVERWORLD))
                        throw new AssertionError("retake needs the recorded Overworld seed "+RETAKE_SEED);
                    court=new SunkenCourt(new Vec3(1992,-31,827),Direction.SOUTH);
                    position(world,p);
                    p.setGameMode(GameType.SURVIVAL);
                    position(world,p);
                    log("RETAKE direct to "+court.origin());
                    move(EMPTY);
                    return false;
                }
                location=new NaturalCourtProbe(world,p);
                if(!shortcutsOnly&&!Boolean.getBoolean("sg.skipDivination")){
                    try{altar=new DivinationProbe(world,p,location.target());}
                    catch(RuntimeException|AssertionError problem){divinationProblem(problem);}
                }
                return false;
            }
            switch(request){
                case 0 -> {
                    if(altar!=null){
                        try{if(!altar.step(world,p))return false;}
                        catch(RuntimeException|AssertionError problem){divinationProblem(problem);}
                        altar=null;
                    }
                    if(Boolean.getBoolean("sg.onlyDivination")){
                        if(divinationIssue!=null)throw new AssertionError(divinationIssue);
                        return true;
                    }
                    if(!travelled){
                        location.travel(world,p);
                        travelled=true;
                        age=0;
                    }
                    if(age<48 || !location.loaded(world))return false;
                    court=location.verify(world);
                    if(!shortcutsOnly&&FEATURE)openView(world);
                    position(world,p);
                    p.setGameMode(GameType.SURVIVAL);
                    position(world,p);
                    move(EMPTY);
                }
                case EMPTY -> {
                    if(ack==EMPTY&&age>=64){
                        if(retake){
                            if(age<150)return false;
                            for(int x:new int[]{-21,0,21})for(int z:new int[]{-23,-13,0,22}){
                                var pos=court.floor(x,z);
                                if(!world.isPositionEntityTicking(pos)||!world.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(pos)))return false;
                            }
                        }
                        if(!retake)lights(world,"natural");
                        ringAt(world,p);
                        begin(shortcutsOnly?SKIP:FIRST);
                    }
                }
                case FIRST,SECOND -> {
                    if(h.playing()){
                        if(retake){
                            if(h.muster(0)>=64)checked=request;
                        }else if(checked!=request)observe(world);
                    }else if(ack==request){
                        expect(checked==request,"ceremony "+h.round()+" reached the chessboard before overturn");
                        if(!retake)checkFlip(world,p);
                        if(request==FIRST){
                            // Allow the tracked combat position to reach the remote scene
                            // before the health clamp starts the second procession.
                            var mark=court.world(2.5,0,7.5);
                            h.setNoAi(true);
                            h.teleportTo(mark.x,mark.y,mark.z);
                            h.setDeltaMovement(Vec3.ZERO);
                            h.setYRot(0);h.setYHeadRot(0);h.yBodyRot=0;
                            h.hurtMarked=true;
                            move(RESET);
                        }else{
                            retire(world,p);
                            move(retake?CLOSE:RETIRE);
                        }
                    }
                }
                case RESET -> {
                    if(age>=10){
                        expect(h.position().distanceToSqr(court.world(2.5,0,7.5))<.25,"second act staged on the near half");
                        h.setNoAi(false);
                        h.setHealth(1);
                        expect(h.round()==2&&h.playing()&&h.court().equals(court),"second ceremony on natural field");
                        begin(SECOND);
                    }
                }
                case RETIRE -> {
                    if(age>=90&&h.isRemoved()){
                        position(world,p);
                        ringAt(world,p);
                        begin(SKIP);
                    }
                }
                case SKIP -> {
                    if(ack==SKIP){
                        if(!h.playing())throw new AssertionError("skip wrongly ended the game");
                        if(h.muster(0)>=64){
                            expect(skipped&&age<185,"skip packet completed the procession immediately at "+age);
                            seated(world);
                            move(POST_SKIP);
                        }
                    }
                }
                case POST_SKIP -> {
                    if(ack==POST_SKIP&&!h.playing()){
                        checkFlip(world,p);
                        h.setHealth(1);
                        expect(h.playing()&&h.round()==2,"second ceremony available for immediate overturn");
                        move(FLIP);
                    }
                }
                case FLIP -> {
                    if(ack==FLIP&&!h.playing()){
                        expect(age<40,"overturn during inversion at "+age);
                        checkFlip(world,p);
                        retire(world,p);
                        move(CLOSE);
                    }
                }
                case CLOSE -> {
                    if(age>=86&&h.isRemoved()){
                        log("FRAMES "+shots+" last "+captured);
                        if(retake)for(int r=1;r<=2;r++)
                            expect(yawFrames[r]>0&&yawError[r]<2,
                                    "ceremony "+r+" faces south throughout muster, render frames="+yawFrames[r]+
                                    " max yaw error="+yawError[r]);
                        if(divinationIssue!=null)throw new AssertionError(divinationIssue);
                        return true;
                    }
                }
            }
            return false;
        }

        private void divinationProblem(Throwable issue){
            divinationIssue="altar "+issue;
            log("ALTAR FAILED "+issue);
            issue.printStackTrace();
        }
        // Dig an inspection recess ONLY outside the outer door in this
        // disposable world. No part of the generated structure is replaced.
        private void openView(ServerLevel world){
            var origin=BlockPos.containing(court.origin());
            for(int x=-8;x<=7;x++)for(int y=1;y<=17;y++)for(int z=52;z<=65;z++){
                var pos=origin.offset(x,y,z);
                boolean rim=x==-8||x==7||y==1||y==17||z==65;
                if(rim){
                    if(!world.getFluidState(pos).isEmpty()||!world.getBlockState(pos).isCollisionShapeFullBlock(world,pos))
                        world.setBlock(pos,Blocks.DEEPSLATE.defaultBlockState(),2);
                }else world.setBlock(pos,Blocks.AIR.defaultBlockState(),2);
            }
            for(int x:new int[]{-7,6})for(int y:new int[]{4,12})
                world.setBlock(origin.offset(x,y,55),Blocks.LIGHT.defaultBlockState(),2);
        }
        private void position(ServerLevel world,ServerPlayer p){
            var v=court.world(0,0,24);
            p.teleportTo(world,v.x,v.y,v.z,180,22);
            p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;p.hurtMarked=true;
        }
        private void ringAt(ServerLevel world,ServerPlayer p){
            p.removeAllEffects();
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Gambit.CLOCK.get(),2));
            p.setShiftKeyDown(false);
            ring(world,p);
            expect(h.playing()&&h.round()==1,"natural clock started opening ceremony");
        }
        private void begin(int phase){
            start=previous=h.position();
            steps=0;distance=longest=0;completion=-1;
            log("ROUTE START "+phase+" "+start);
            move(phase);
        }
        private void observe(ServerLevel world){
            var here=h.position();
            double d=here.distanceTo(previous);
            if(d>.001){steps++;distance+=d;longest=Math.max(longest,d);}
            previous=here;
            if(h.muster(0)<64)return;
            if(completion<0)completion=age;
            // Keep the final camera on the actual board as the last movement
            // packet reaches the client. A visible seat is only useful if all
            // independent pieces are present on the server as well.
            if(age-completion<2)return;
            log("ROUTE END "+h.round()+" "+here+" elapsed="+age+" moved="+steps+
                    " path="+distance+" longestTick="+longest+" displacement="+here.distanceTo(start));
            expect(steps>10&&distance>4&&longest<1.6,"procession "+h.round()+" used physical incremental movement");
            seated(world);
            checked=request;
        }
        private void seated(ServerLevel world){
            expect(h.frame()!=null&&h.frame().board.ply==0,"no hidden opening move");
            expect(h.position().distanceToSqr(court.world(0,0,-22.65))<.25,"king at the north seat");
            verifyMen(world);
        }
        private void checkFlip(ServerLevel world,ServerPlayer p){
            var units=world.getEntitiesOfClass(TableMan.class,p.getBoundingBox().inflate(76));
            expect(units.isEmpty()&&p.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN),
                    "overturn withdrew every piece, cost applied "+request);
            p.removeAllEffects();
        }
        private void retire(ServerLevel world,ServerPlayer p){
            expect(h.hurt(world.damageSources().playerAttack(p),9000)&&h.isDeadOrDying(),"finished staged challenge "+request);
        }

        void lens(Minecraft mc,int stage){
            if(stage==0||stage==RESET||stage==RETIRE||stage==CLOSE||ack==stage)return;
            if(stage!=last){last=stage;frame=0;atSeat=stageFlags=0;}
            if(stage==EMPTY){emptyHall(mc);return;}
            if(id==null||!(mc.screen instanceof ClockScreen screen))return;
            var boss=mc.level.getEntitiesOfClass(Horologist.class,mc.player.getBoundingBox().inflate(76),
                    k->k.getUUID().equals(id)).stream().findFirst().orElse(null);
            if(boss==null||!boss.playing())return;
            int round=(stage==SECOND||stage==FLIP)?2:1;
            if(boss.round()!=round)return;
            frame++;
            float walking=boss.procession(0),summoning=boss.muster(0);
            if(stage==SKIP){
                if(screen.royalReveal()&&walking>=5&&summoning<0){
                    screen.mouseClicked(screen.width*.48,screen.height*.50,0);
                    skipped=true;
                    ack=SKIP;
                }
                return;
            }
            if(stage==POST_SKIP){
                if(frame>=3&&!screen.royalReveal()&&summoning>=64){
                    expect(screen.floorView(),"skip released to live board");
                    screen.mouseClicked(screen.flipX(),screen.flipY(),0);
                    ack=POST_SKIP;
                }
                return;
            }
            if(stage==FLIP){
                if(screen.royalReveal()){
                    expect(boss.entrance(0)<40,"flip available while second face turns");
                    screen.mouseClicked(screen.flipX(),screen.flipY(),0);
                    ack=FLIP;
                }
                return;
            }
            if(screen.royalReveal()){
                if(summoning>=0){
                    if(summoning<64){
                        if(retake){
                            // Sample the renderer's angle, not vanilla's lagging body yaw.
                            float yaw=net.minecraft.util.Mth.wrapDegrees(boss.ceremonialYaw(mc.getFrameTime()));
                            yawError[round]=Math.max(yawError[round],Math.abs(yaw));
                            if(yawFrames[round]++==0)
                                log("RETAKE muster"+round+" start="+summoning+" yaw="+yaw+" vanilla="+boss.yBodyRot);
                        }
                        stageFlags|=4;cue("muster"+round,(int)summoning);
                    }
                }else if(walking>=0){
                    if(walking<126){stageFlags|=2;cue("walk"+round,(int)walking);}
                }else{
                    int time=(int)boss.entrance(0);
                    if(time>=0&&time<(round==1?84:40)){
                        stageFlags|=1;cue(round==1?"intro":"turn",time);
                    }
                }
                return;
            }
            if(checked!=stage||summoning<64)return;
            if(++atSeat==3){
                expect(stageFlags==7&&screen.floorView(),"client saw closeup, walk, summon and board "+round);
                if(!retake){
                    var men=mc.level.getEntitiesOfClass(TableMan.class,mc.player.getBoundingBox().inflate(76),k->k.master()==boss);
                    expect(men.size()==32,"client tracks all 32 figures "+round);
                }
            }
            if(atSeat>=3&&atSeat<12)cue("table"+round,atSeat-3);
            if(atSeat==15){
                screen.mouseClicked(screen.flipX(),screen.flipY(),0);
                ack=stage;
            }
        }

        private void emptyHall(Minecraft mc){
            if(mc.screen!=null||mc.player.position().distanceToSqr(court.world(0,0,24))>4)return;
            for(int i:new int[]{0,7,56,63})if(!mc.level.hasChunkAt(BlockPos.containing(court.square(i))))return;
            if(retake||shortcutsOnly||!FEATURE){ack=EMPTY;return;}
            frame++;
            if(frame<32)return;
            if(oldFov<0)oldFov=mc.options.fov().get();
            int shot=(frame-32)/13;
            if(shot>=6){
                filming=false;mc.options.hideGui=false;
                mc.options.fov().set(oldFov);
                ack=EMPTY;return;
            }
            double[][] poses={{0,10.5,33,0,6,-5,74},{19,19,24,-3,6,0,77},{-21,6,20,1,6,-6,72},{1,4,29,0,3,-8,69},
                    {0,8.5,63.9,0,8.5,51.1,70},{0,6.65,48.7,0,6,-5,74}};
            var a=poses[shot];
            eye(mc,court.world(a[0],a[1],a[2]),court.world(a[3],a[4],a[5]),(int)a[6]);
            if((frame-32)%13==10)cue(shot==4?"gate":shot==5?"corridor":"hall"+shot,0);
        }
    }
}
