package dev.sgtest;

import dev.sinistergears.*;
import com.Polarice3.Goety.common.effects.GoetyEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import org.lwjgl.glfw.GLFW;
import java.util.*;
import static dev.sinistergears.Chess.*;

/** Isolated Forge acceptance scenario. Saved positions use ordinary move histories.
 * Client clicks go through the same screen and packet as normal play. */
final class WagerTest {
    private static final int GUISE=Integer.getInteger("sg.guise",0);
    private Horologist h;
    private BlockPos stage;
    private Vec3 home;
    private UUID boss;
    private int limit;
    private int clock,action;
    private volatile int request,ack;
    private volatile boolean gui,photo;
    private int captured=-1;
    private int pictures;
    private boolean sawCast,damaged;
    private float before;
    private static void log(String s){System.out.println("SG WAGER "+s);}
    private static void expect(boolean v,String s){
        if(!v) throw new AssertionError(s);
        log("PASS "+s);
    }
    private void look(ServerPlayer p,Vec3 v,Vec3 target){
        var dir=target.subtract(v.add(0,p.getEyeHeight(),0));
        float yaw=(float)Math.toDegrees(Math.atan2(-dir.x,dir.z));
        float pitch=-(float)Math.toDegrees(Math.atan2(dir.y,dir.horizontalDistance()));
        p.teleportTo(p.serverLevel(),v.x,v.y,v.z,yaw,pitch);
        p.setYHeadRot(yaw);
        p.setDeltaMovement(Vec3.ZERO);
    }
    private void prepare(ServerLevel world,ServerPlayer p){
        stage=p.blockPosition().atY(242);
        home=Vec3.atBottomCenterOf(stage);
        p.setGameMode(GameType.CREATIVE);
        world.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,world.getServer());
        world.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,world.getServer());
        world.setDayTime(2400);
        for(int x=-17;x<=17;x++) for(int z=-17;z<=17;z++){
            int a=Math.abs(x),b=Math.abs(z);
            var floor=Math.max(a,b)%8==0?Blocks.WAXED_CUT_COPPER:
                    (x+z)%2==0?Blocks.POLISHED_BLACKSTONE_BRICKS:Blocks.POLISHED_DEEPSLATE;
            world.setBlockAndUpdate(stage.offset(x,-1,z),floor.defaultBlockState());
            if(Math.max(a,b)==17) for(int y=0;y<14;y++){
                boolean rib=(a==17?b:a)%6==0;
                var type=rib?Blocks.POLISHED_BASALT:
                        y==0||y==9||y==13?Blocks.WAXED_CUT_COPPER:
                        (y==3||y==7) && (a==17?b:a)%3==0?Blocks.SHROOMLIGHT:
                        y>2 && y<8 && (a==17?b:a)%3==0?Blocks.CYAN_STAINED_GLASS:
                        Blocks.POLISHED_BLACKSTONE_BRICKS;
                world.setBlockAndUpdate(stage.offset(x,y,z),type.defaultBlockState());
            }
        }
        for(int x:new int[]{-11,11})for(int z:new int[]{-11,11}){
            for(int y=0;y<12;y++)world.setBlockAndUpdate(stage.offset(x,y,z),
                    (y==4||y==10?Blocks.SHROOMLIGHT:y%3==0?Blocks.WAXED_COPPER_BLOCK:Blocks.POLISHED_BASALT).defaultBlockState());
        }
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(850);
        p.setHealth(850);
        p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,4000,0,false,false,false));
        look(p,home.add(0,0,3.8),home);
        var roll=CourtRoll.get(world);
        for(int i=0;i<CourtPiece.QUEEN.limit;i++){
            CourtServant c=CourtPiece.QUEEN.type.get().create(world);
            c.setTrueOwner(p); c.setNoAi(true); c.setPersistenceRequired();
            c.setPos(home.add(14-i*2,0,14)); world.addFreshEntity(c);
        }
        limit=roll.count(p.getUUID(),CourtPiece.QUEEN);
        expect(limit==3,"permanent queens already at cap");
    }
    private void summon(ServerLevel w,ServerPlayer p){
        p.setGameMode(GameType.SURVIVAL);
        var hand=InteractionHand.MAIN_HAND;
        p.setItemInHand(hand,new ItemStack(Gambit.CLOCK.get()));
        var use=new UseOnContext(p,hand,new BlockHitResult(home,Direction.UP,stage.below(),false));
        var clock=Gambit.CLOCK.get();
        p.setShiftKeyDown(true);
        for(int i=1;i<=GUISE+5;i++){
            p.getCooldowns().removeCooldown(clock);
            if(i%2==1) clock.use(w,p,hand); else clock.useOn(use);
            var held=p.getItemInHand(hand);
            expect(held.getCount()==1 && (held.hasTag()?held.getTag().getInt("ClockCourt"):0)==i%5,
                    "trial clock cycles on "+(i%2==1?"air":"block")+" to "+(i%5));
        }
        p.setShiftKeyDown(false);
        p.getCooldowns().removeCooldown(clock);
        expect(Gambit.CLOCK.get().useOn(use).consumesAction() && p.getItemInHand(hand).isEmpty(),"survival ritual consumes one clock");
        h=w.getEntitiesOfClass(Horologist.class,new AABB(stage).inflate(20)).get(0);
        boss=h.getUUID();
        expect(h.guise()==GUISE && h.saveWithoutId(new CompoundTag()).getInt("ClockCourt")==GUISE,
                "selected style "+GUISE+" persists on boss "+h.getBbWidth()+"x"+h.getBbHeight());
        expect(QueenServant.immune(h) && h.getType().is(net.minecraft.tags.TagKey.create(
                net.minecraft.core.registries.Registries.ENTITY_TYPE,new net.minecraft.resources.ResourceLocation("forge","bosses"))),
                "Forge boss tag and chest immunity");
        expect(h.getHealth()==400 && h.getMaxHealth()==400 && h.round()==1 && h.playing(),"400/400 initial challenge");
        expect(count(w)==32,"32 independent actors created");
        expect(!h.hurt(w.damageSources().playerAttack(p),9000) && h.getHealth()==400,"board protected against a fatal attack");
        float hp=p.getHealth();
        p.hurt(w.damageSources().magic(),11);
        expect(p.getHealth()==hp,"challenger safe during game");
        h.decide(p,1,1,move(12,28,0));
        h.decide(p,2,0,move(12,28,0));
        h.decide(p,1,0,move(0,56,0));
        expect(h.frame().move==0 && h.frame().board.ply==0,"reject wrong round, stale ply and illegal move");
        expect(w.getRecipeManager().byKey(SinisterGears.id("duel_clock")).isPresent(),"survival recipe loaded");
    }
    private int count(ServerLevel w){return w.getEntitiesOfClass(TableMan.class,new AABB(stage).inflate(24)).size();}
    private List<CourtServant> army(ServerLevel w){
        return w.getEntitiesOfClass(CourtServant.class,new AABB(stage).inflate(80),c->c.inBattle(boss) && c.isAlive());
    }
    private void position(String moves,String pending,int age){
        var pos=Chess.START;
        List<Integer> list=new ArrayList<>();
        if(!moves.isEmpty()) for(String u:moves.split(" ")){
            int m=pos.find(u);list.add(m);pos=pos.play(m);
        }
        var state=h.saveWithoutId(new CompoundTag());
        var game=state.getCompound("Match");
        game.putIntArray("History",list);
        int move=pending.isEmpty()?0:pos.find(pending);
        var route=new ChessMotion(pos,move);
        game.putInt("Pending",move);
        game.putInt("Age",age);
        game.putBoolean("Struck",route.hit>=0 && age>=route.hit);
        h.readAdditionalSaveData(state);
        expect(h.frame().board.fen().equals(pos.fen()),"restore "+pos.ply+" plies, pending "+pending);
    }
    private void forceNextPhase(ServerLevel w,ServerPlayer p){
        int round=h.round();
        do{
            float hp=h.getHealth();
            h.invulnerableTime=0;
            h.hurt(w.damageSources().playerAttack(p),9000);
            if(h.getHealth()>=hp)throw new AssertionError("no progress during scripted hit");
            if(h.guise()==4 && hp-h.getHealth()>20.001f)throw new AssertionError("uncapped scripted hit");
        }while(h.guise()==4 && h.isAlive() && h.round()==round && !h.playing());
    }
    private void forceInterlude(){
        float target=h.getMaxHealth()*.5f;
        while(h.getHealth()>target){
            float hp=h.getHealth();
            h.setHealth(h.guise()==4?Math.max(target,hp-20):target);
            if(h.getHealth()>=hp)throw new AssertionError("no progress entering interlude");
        }
    }
    private void checkTroops(ServerLevel w,ServerPlayer p,int... values){
        var men=army(w);
        var actual=new ArrayList<Integer>();
        for(var c:men){
            expect(c.getOwnerId().equals(c.livery()==1?p.getUUID():boss),"owner on "+c.piece()+" team "+c.livery());
            actual.add(c.livery()*(c.piece().ordinal()+1));
        }
        actual.sort(null);Arrays.sort(values);
        expect(actual.equals(Arrays.stream(values).boxed().toList()),"exact conversion "+actual+" expected "+Arrays.toString(values));
        expect(CourtRoll.get(w).count(p.getUUID(),CourtPiece.QUEEN)==limit &&
                CourtRoll.get(w).count(p.getUUID(),CourtPiece.CHARIOT)==0,"temporary units occupy zero seats");
        expect(count(w)==0,"world board cleared");
    }
    private void click(ClockScreen screen,String tile){
        int p=Chess.index(tile);
        screen.mouseClicked(screen.x(p),screen.y(p),0);
    }
    private void snap(Minecraft mc,String key,int t){
        if(captured==t)return;
        captured=t;
        pictures++;
        Screenshot.grab(mc.gameDirectory,mc.getMainRenderTarget(),msg->log("PHOTO "+key+" "+t+" "+msg));
    }
    // Only the opt-in photography probe installs a local camera. Never assign
    // this stand an entity ID in the world or tick it as part of the encounter.
    private static final boolean FILM=Boolean.getBoolean("sg.showcase");
    private net.minecraft.world.entity.decoration.ArmorStand rig;
    // Keep LocalPlayer in control during every simulation/network tick. Using
    // an external camera there would suppress the usual movement packets.
    void camera(Minecraft mc,boolean render){
        if(!FILM || rig==null || mc.level==null || mc.player==null || rig.level()!=mc.level)return;
        if(render && mc.getCameraEntity()==mc.player)mc.setCameraEntity(rig);
        else if(!render && mc.getCameraEntity()==rig)mc.setCameraEntity(mc.player);
    }
    private void photograph(Minecraft mc,Horologist host,int t){
        mc.options.hideGui=true;
        if(mc.screen instanceof ClockScreen board) board.onClose();
        if(t<64 || host==null || host.isRemoved())return;
        if(mc.options.fov().get()!=45) mc.options.fov().set(45);
        if(rig==null){
            rig=new net.minecraft.world.entity.decoration.ArmorStand(mc.level,host.getX(),host.getY()+3,host.getZ()+9);
            rig.setNoGravity(true);
            rig.setInvisible(true);
        }
        double chest=(GUISE==3?2.53:GUISE==2?2.45:2.06);
        var v=host.verdict();
        var pos=host.position();
        String marker;
        Vec3 eye,focus;
        if(v==null || host.deathTime>0){
            double angle=host.playing()?Math.cos((t-64)*.043)*.54:-.41;
            double radius=GUISE==3?9.7:GUISE==2?8.6:8;
            eye=pos.add(Math.sin(angle)*radius,host.playing()?4.3:3.26,Math.cos(angle)*radius);
            focus=pos.add(0,chest,0);
            marker=(host.deathTime>0?"death":host.playing()?"table":"hero")+host.round();
        }else{
            int age=v.age(mc.level.getGameTime());
            var u=v.aim.subtract(v.source).multiply(1,0,1).normalize();
            var across=new Vec3(u.z,0,-u.x);
            if(v.kind==Verdict.SCYTHE){
                double k=Math.min(1,Math.max(0,age/50.0));
                eye=v.source.add(across.scale(-5.1-1.6*k)).add(u.scale(7.7-1.6*k)).add(0,4.05,0);
                focus=v.source.add(u.scale(1.42)).add(0,chest-.36,0);
            }else{
                double side=v.kind==Verdict.FORK?10:v.kind==Verdict.BELL?-12:-7;
                double away=v.kind==Verdict.BELL?9:13;
                double up=v.kind==Verdict.FORK?10:8.7;
                eye=v.source.add(across.scale(side)).add(u.scale(away)).add(0,up,0);
                focus=v.source.lerp(v.aim,.52).add(0,1,0);
            }
            marker="wave"+host.round()+"x"+v.kind+"_"+age;
        }
        Vec3 d=focus.subtract(eye);
        float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
        float pitch=-(float)Math.toDegrees(Math.atan2(d.y,d.horizontalDistance()));
        rig.moveTo(eye.x,eye.y-rig.getEyeHeight(),eye.z,yaw,pitch);
        rig.setYHeadRot(yaw);
        rig.yHeadRotO=yaw;
        rig.setOldPosAndRot();
        if(t>=75 && (v!=null || host.playing() || host.deathTime>0 || t%3==0))snap(mc,marker,t);
    }
    void client(Minecraft mc,int t){
        var hosts=mc.level.getEntitiesOfClass(Horologist.class,mc.player.getBoundingBox().inflate(64));
        var host=hosts.isEmpty()?null:hosts.get(0);
        if(FILM){photograph(mc,host,t);return;}
        if(mc.options.fov().get()!=62) mc.options.fov().set(62);
        mc.options.hideGui=photo;
        var screen=mc.screen instanceof ClockScreen board?board:null;
        if(screen!=null) gui=true;
        if(request!=ack){
            if(request==4 && host!=null){ClockClient.reopen(host);ack=request;return;}
            if(screen==null || host==null || host.frame()==null) return;
            // Programmatic position loads can arrive several network ticks after
            // the command, particularly while writing screenshots or under load.
            var f=host.frame();
            if(request==11 && (!f.active() || f.board.at(index("d2"))!=-QUEEN)
                    || request==10 && (!f.active() || f.board.at(index("h5"))!=QUEEN)
                    || (request==6 || request==7) && (!f.active() || f.board.at(index("b7"))!=PAWN)
                    || request==9 && (host.round()!=2 || !f.active() || f.board.ply!=0)
                    || request==1 && (!f.active() || f.board.ply!=0)) return;
            switch(request){
                case 1->click(screen,"e2");
                case 2->click(screen,"e4");
                case 3->screen.onClose();
                case 5->screen.keyPressed(GLFW.GLFW_KEY_TAB,0,0);
                case 6->{screen.keyPressed(GLFW.GLFW_KEY_TAB,0,0);click(screen,"b7");click(screen,"a8");}
                case 7->screen.keyPressed(GLFW.GLFW_KEY_Q,0,0);
                case 8,14->screen.mouseClicked(screen.flipX(),screen.flipY(),0);
                case 9->{click(screen,"d2");click(screen,"d4");}
                case 10->{click(screen,"h5");click(screen,"f7");}
                case 11->{click(screen,"d1");click(screen,"d2");}
                case 12->screen.onClose();
                case 13->{click(screen,"e4");click(screen,"d5");}
            }
            ack=request;
        }
        if(host!=null && host.frame()!=null){
            var f=host.frame();
            if(f.move!=0 && f.victim>=0) snap(mc,"strike"+host.round()+"_"+f.move+"_"+(int)f.age(mc.level.getGameTime(),0),t);
            else if(f.result!=0 && t%10==0) snap(mc,"outcome",t);
        }
        if(photo && t%3==1 || t%12==3 && screen!=null) snap(mc,"phase"+action+"_"+ack,t);
        if(host!=null && host.verdict()!=null && t%3==0)
            snap(mc,"cast"+host.verdict().kind+"_"+host.verdict().age(mc.level.getGameTime()),t);
    }
    private void next(){action++; clock=0;}
    private final Set<Integer> spells=new HashSet<>();
    private final Set<Integer> echoed=new HashSet<>();
    private float damage;
    private List<CourtServant> original;
    private void resetClock(ServerLevel w,ServerPlayer p){
        if(!h.playing()) throw new AssertionError("not a match");
        var save=h.saveWithoutId(new CompoundTag());
        h.readAdditionalSaveData(save);
    }
    private static final String[] STUDIES={
            "e2e4 a7a6 e4e5 d7d5 e5d6",
            "e2e4 e7e5 g1f3 b8c6 f3e5",
            "e2e4 e7e5 f1c4 b8c6 c4f7",
            "a2a4 b7b5 a4b5 a7a5 a1a5",
            "e2e4 d7d5 e4d5 d8d5",
            "e2e4 d7d5 e4d5 d8d5 b1c3 d5d2 e1d2",
            "g1f3 g8f6 g2g3 e7e5 f1g2 b8c6 e1g1",
            "e2e4 d7d5 e4d5 d8d5 b1c3 d5d2 d1d2 g8f6 g1f3 f6g8 f3g1 g8f6 g1f3 f6g8 f3g1"
    };
    private static final String SAVED="e2e4 d7d5 e4d5 d8d5 b1c3 d5d8";
    private int prior;
    private ChessMotion study;
    private void members(ServerLevel world,ServerPlayer p){
        expect(count(world)==30,"30 independent actors on restored table");
        expect(h.playing() && h.round()==2 && h.frame().board.ply==6 && h.frame().prizes.length==2,
                "second game, recorded ply, and both spoils restored");
        expect(h.getHealth()==400 && h.getMaxHealth()==800,"scaled halfway point 400 / 800");
        expect(army(world).size()==4,"four first-game units kept through interlude");
        expect(CourtRoll.get(world).count(p.getUUID(),CourtPiece.QUEEN)==limit,"persistent roster unchanged");
    }
    private boolean etude(ServerLevel w,ServerPlayer p,int tick){
        if(tick>1170)throw new AssertionError("study timed out at "+tick);
        if(Boolean.getBoolean("sg.restoreTest")){
            if(tick==60){
                h=w.getEntitiesOfClass(Horologist.class,p.getBoundingBox().inflate(40)).get(0);
                stage=BlockPos.containing(h.center());
                home=h.center();boss=h.getUUID();limit=CourtPiece.QUEEN.limit;
                members(w,p);
                expect(p.getUUID().equals(h.playerId()),"owner can resume saved game");
                expect(army(w).stream().allMatch(c->c.getTarget()==null && c.getOwnerId()!=null),"persisted troops stay neutral during match");
            }
            if(tick==80){
                expect(gui,"client automatically reopens saved game");
                h.decide(p,1,6,-1);
                expect(h.playing(),"stale first-round flip ignored after reconnect");
                position("f2f3 e7e5 g2g4","d8h4",0);
            }
            if(tick==110)expect(h.frame().result==BLACK_MATE,"black checkmate after restored game");
            if(tick==156){
                checkTroops(w,p,1,-1,-1,5,-KING);
                expect(!p.hasEffect(GoetyEffects.SOUL_HUNGER.get()) && !p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"no flip penalty for a checkmate");
                var keep=army(w).get(0);
                CompoundTag late=keep.saveWithoutId(new CompoundTag());
                keep.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                h.discard();
                expect(army(w).isEmpty(),"loaded allies removed on abandon");
                var orphan=keep.piece().type.get().create(w);
                orphan.load(late);
                expect(w.addFreshEntity(orphan),"former soldier chunk load");
            }
            if(tick==160)expect(army(w).isEmpty(),"late-loaded former soldier dies");
            if(tick==161){
                look(p,home.add(0,0,3.8),home);
                summon(w,p);
                position("e2e4 d7d5","e4d5",7);
                h.decide(p,1,2,-1);
                checkTroops(w,p);
                expect(p.hasEffect(GoetyEffects.SOUL_HUNGER.get()),"overturn before hit awards no unbroken piece");
                h.discard();
                p.removeEffect(GoetyEffects.SOUL_HUNGER.get());p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            }
            if(tick==170){
                summon(w,p);
                position("e2e4 d7d5","e4d5",20);
                h.decide(p,1,2,-1);
                checkTroops(w,p,1);
                expect(p.hasEffect(GoetyEffects.SOUL_HUNGER.get()),"overturn after contact keeps exactly one piece");
                h.discard();
                p.removeEffect(GoetyEffects.SOUL_HUNGER.get());p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            }
            if(tick==182){
                summon(w,p);
                position(SAVED,"",0);
            }
            if(tick==185) h.decide(p,1,6,move(6,21,0));
            if(tick==204){
                expect(h.frame().board.turn<0 && h.frame().move==0,"black AI has the move");
                h.decide(p,1,6,-1);
                checkTroops(w,p,1,-1);
                expect(p.hasEffect(GoetyEffects.SOUL_HUNGER.get()),"turn-independent overturn during AI thought");
                for(var s:army(w)) s.setNoAi(true);
                look(p,home.add(0,0,42),home);
            }
            if(tick==205){
                w.setBlockAndUpdate(stage.offset(0,-1,42),Blocks.IRON_BLOCK.defaultBlockState());
                look(p,home.add(0,0,42),home);
            }
            if(tick==463){
                expect(h.isRemoved() && army(w).isEmpty(),"leaving arena clears duel and armies");
                return true;
            }
            return false;
        }
        if(tick==33)prepare(w,p);
        if(tick==60){
            summon(w,p);
            h.getAttribute(Attributes.MAX_HEALTH).setBaseValue(800);
            h.setHealth(h.getMaxHealth());
            h.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(24);
        }
        if(tick>=106 && tick<106+STUDIES.length*48){
            int index=(tick-106)/48,t=(tick-106)%48;
            action=30+index;
            if(t==0){
                String u=STUDIES[index];
                int cut=u.lastIndexOf(' ');
                position(u.substring(0,cut),u.substring(cut+1),0);
                study=h.frame().route;
                prior=h.frame().prizes.length;
                if(index<6){
                    expect(Math.abs(h.frame().board.at(h.frame().from))==index+1,"strike model "+(index+1));
                    if(index==0) expect(h.frame().victim==Chess.index("d5") && h.frame().to==Chess.index("d6"),"en passant strikes the occupied square");
                }
            }
            if(index<6){
                if(t==5) expect(h.frame().prizes.length==prior && h.frame().board.at(h.frame().victim)!=0,"no premature break");
                if(t==study.hit+2) expect(h.frame().prizes.length==prior+1 && h.frame().move!=0,"one credited shatter before relocation");
                if(t==study.land+1) expect(h.frame().move==0 && h.frame().prizes.length==prior+1,"single landing");
            }else if(index==6 && t==study.land+1){
                expect(h.frame().board.at(index("g1"))==KING && h.frame().board.at(index("f1"))==ROOK,"king and rook land together");
            }else if(index==7 && t==study.land+1){
                expect(h.frame().result==REPEAT && h.frame().prizes.length==4,"draw by threefold repetition");
            }
        }
        if(tick==495){
            expect(gui,"chess GUI available");
            expect(h.frame().result==REPEAT,"draw announced before deployment");
        }
        if(tick==515){
            checkTroops(w,p,1,-1,-1,5);
            expect(!p.hasEffect(GoetyEffects.SOUL_HUNGER.get()) && !p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"no penalty after draw");
            forceNextPhase(w,p);
            expect(h.round()==2 && h.playing() && h.getHealth()==400,"scaled boss cannot skip halfway game");
            position(SAVED,"",0);
        }
        if(tick==535){
            members(w,p);
            log("HALT with active second game");
            return true;
        }
        return false;
    }
    // A legal exchange-heavy game with casualties of all ten recruitable colours/types.
    private static final String BATTLE_LINE="b2b3 d7d5 e2e4 d5e4 d1h5 d8d2 c1d2 c7c5 h5f7 e8f7 f1d3 e4d3 c2d3 f7e6 "
            +"d2c1 c5c4 d3c4 e6f5 g1h3 f5e5 c1e3 c8h3 e3a7 a8a7 g2h3 a7a2 a1a2 e5f5 b1c3 g8f6 a2a7 e7e6 a7b7 "
            +"b8a6 b7g7 f8g7 c3d5 e6d5 c4d5 f6d5 e1d1 f5f4 d1e2 a6c7 b3b4 d5b4 h1c1 h8a8 c1c7 f4f5";
    private static final int[] BATTLE_REWARDS={-1,-1,5,1,-5,-3,1,1,-2,1,-3,3,-1,4,1,1,-4,-2,1,-1,-1,2};
    private List<CourtServant> firstWave;
    private boolean clash(ServerLevel w,ServerPlayer p,int tick){
        if(tick==33)prepare(w,p);
        if(tick==60)summon(w,p);
        if(tick==68)position(BATTLE_LINE,"",0);
        if(tick==88){
            expect(count(w)==10,"50 legal plies leave ten actors");
            h.decide(p,1,50,-1);
            checkTroops(w,p,BATTLE_REWARDS.clone());
            original=army(w);
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying=true; p.onUpdateAbilities();
            look(p,home.add(12,9,10),home.add(0,1.3,0));
            photo=true;
        }
        if(tick==100){
            var troops=army(w);
            long engaged=troops.stream().filter(u->u.getTarget()!=null && u.getTarget().isAlive()).count();
            expect(engaged>=10,"mixed army active, "+engaged+" of "+troops.size()+" target an enemy");
            for(var c:troops) if(c.getTarget() instanceof CourtServant other && other.inBattle(boss))
                if(c.livery()==other.livery())throw new AssertionError("allied target "+c.piece());
        }
        if(tick==135)look(p,home.add(-9,2,6),home.add(0,1.7,-2));
        if(tick==185){
            for(int team:new int[]{1,-1})expect(original.stream().anyMatch(c->c.livery()==team &&
                    (!c.isAlive() || c.getHealth()<c.getMaxHealth())),"combat damage taken by side "+team);
            photo=false;
            if(h.round()==1) forceInterlude();
            expect(h.isAlive() && h.playing() && h.round()==2,"interlude in a live battle");
        }
        if(tick==195){
            firstWave=army(w);
            expect(!firstWave.isEmpty() && firstWave.stream().allMatch(c->c.getTarget()==null),
                    "intermission holds "+firstWave.size()+" surviving combatants");
            position(BATTLE_LINE,"",0);
        }
        if(tick==212){
            var due=new ArrayList<Integer>();
            for(int v:BATTLE_REWARDS)due.add(v);
            for(var c:firstWave)due.add(c.livery()*(c.piece().ordinal()+1));
            h.decide(p,2,50,-1);
            checkTroops(w,p,due.stream().mapToInt(Integer::intValue).toArray());
            p.getAbilities().flying=true; p.onUpdateAbilities();
            look(p,home.add(-1,6.1,14),home.add(0,1.45,-1));
            photo=true;
        }
        if(tick==257)look(p,home.add(11.5,2.4,-5.5),home.add(0,1.5,0));
        if(tick==300)look(p,home.add(-7,1.4,8),home.add(0,1.8,-1));
        if(tick==340){
            expect(CourtRoll.get(w).count(p.getUUID(),CourtPiece.QUEEN)==limit,"permanent roster after two waves");
            if(h.isAlive())forceNextPhase(w,p);
            expect(!h.isAlive() && army(w).isEmpty() && count(w)==0,"cleanup after two mixed waves");
        }
        if(tick==376){
            expect(w.getEntitiesOfClass(CourtServant.class,new AABB(stage).inflate(80),c->c.inBattle(boss)).isEmpty(),
                    "no remains after death animations");
            return true;
        }
        return false;
    }
    private boolean bounds(ServerLevel w,ServerPlayer p,int tick){
        if(tick>400)throw new AssertionError("compact controls timeout at "+ack);
        if(tick==33)prepare(w,p);
        if(tick==60)summon(w,p);
        if(tick==67){
            // Deliberately detached identities: this checks authority on the server
            // without opening another network socket or requiring another account.
            for(UUID id:List.of(UUID.randomUUID(),p.getUUID())){
                var visitor=new ServerPlayer(w.getServer(),w,new com.mojang.authlib.GameProfile(id,"Observer"));
                visitor.setPos(p.position().add(1,0,0));
                h.decide(visitor,1,0,move(12,28,0));
                h.decide(visitor,1,0,-1);
                expect(!visitor.hasEffect(GoetyEffects.SOUL_HUNGER.get()) && !visitor.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)
                        && h.playing() && h.frame().board.ply==0 && h.frame().move==0,
                        "observer identity cannot play or overturn, matching UUID "+id.equals(p.getUUID()));
            }
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Gambit.CLOCK.get()));
            var use=new UseOnContext(p,InteractionHand.MAIN_HAND,new BlockHitResult(home,Direction.UP,stage.below(),false));
            Gambit.CLOCK.get().useOn(use);
            expect(p.getMainHandItem().getCount()==1 && w.getEntitiesOfClass(Horologist.class,new AABB(stage).inflate(90)).size()==1,
                    "overlapping challenge refused without consuming the item");
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        }
        if(tick==79)request=1;
        if(tick==95){
            expect(gui && ack==1,"compact board can select a square");
            position("e2e4 d7d5 e4d5 d8d5 b1c3 d5d2","",0);
        }
        if(tick==104)request=11;
        if(tick==141){
            expect(ack==11 && h.frame().board.ply==7 && h.frame().prizes.length==4,"compact board captures with a check evasion");
            request=14;
        }
        if(tick==152){
            expect(ack==14 && !h.playing(),"overturn button on compact board");
            checkTroops(w,p,1,-1,-1,5);
            expect(p.hasEffect(GoetyEffects.SOUL_HUNGER.get()) && p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),"challenger alone pays");
            h.discard();
            p.removeEffect(GoetyEffects.SOUL_HUNGER.get());p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        }
        var watch=Gambit.WATCH.get();
        if(tick==165){
            look(p,home.add(0,0,2),home);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(watch));
            expect(army(w).isEmpty(),"compact scenario cleanup");
        }
        if(tick==176){
            expect(watch.use(w,p,InteractionHand.MAIN_HAND).getResult().consumesAction(),"recall anchor for obstacle check");
            look(p,home.add(4,0,2),home);
            w.setBlockAndUpdate(stage.offset(0,0,2),Blocks.IRON_BLOCK.defaultBlockState());
        }
        if(tick==187){
            expect(!watch.use(w,p,InteractionHand.MAIN_HAND).getResult().consumesAction()
                    && p.distanceToSqr(home.add(4,0,2))<.04,"watch refuses obstruction");
            w.setBlockAndUpdate(stage.offset(0,0,2),Blocks.WATER.defaultBlockState());
            expect(!watch.use(w,p,InteractionHand.MAIN_HAND).getResult().consumesAction()
                    && p.distanceToSqr(home.add(4,0,2))<.04,"watch refuses submerged destination");
            w.setBlockAndUpdate(stage.offset(0,0,2),Blocks.AIR.defaultBlockState());
            look(p,home.add(0,0,3.8),home);
        }
        if(tick==208){
            summon(w,p);
            position(SAVED,"",0);
            h.decide(p,1,6,-1);
            checkTroops(w,p,1,-1);
        }
        if(tick==211){
            p.hurt(w.damageSources().genericKill(),2000);
            expect(!p.isAlive() && h.isRemoved() && army(w).isEmpty() && count(w)==0,"challenger death clears all armies");
            return true;
        }
        return false;
    }
    private void takeMark(ServerPlayer p, double distance){
        look(p,h.position().add(0,0,distance),h.position().add(0,2,0));
    }
    private int windows;
    private double baseline;
    private float oldHP;
    private Vec3 anchor;
    private boolean showcase(ServerLevel w,ServerPlayer p,int tick){
        if(tick==32)w.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,w.getServer());
        if(tick>1860) throw new AssertionError("timed out at shot "+action);
        if(tick==33)prepare(w,p);
        if(tick<62)return false;
        if(tick==62){
            summon(w,p);
            h.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        }
        clock++;
        if(action==0 || action==2){
            if(clock==28) resetClock(w,p);
            if(clock==60){
                expect(count(w)==32,"board survived a midgame reload in form "+GUISE);
                int round=action==0?1:2;
                if(h.voting())h.decide(p,round,0,Gambit.Decision.SKIP);
                h.decide(p,round,0,Gambit.Decision.OVERTURN);
                expect(!h.playing() && h.round()==round,"a new game may be flipped before move one");
                p.removeEffect(GoetyEffects.SOUL_HUNGER.get());
                p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                takeMark(p,3.8);
                spells.clear();echoed.clear();next();
            }
            return false;
        }
        if(action==1 || action==3){
            var v=h.verdict();
            if(v==null) return false;
            int age=v.age(w.getGameTime());
            if(age==1){
                log("CAST "+GUISE+" kind "+v.kind+" round "+h.round()+" at "+tick+" hit "+v.hit+" again "+v.again);
                expect(v.form==GUISE && v.late==(action==3),"persistent form and phase");
                anchor=v.aim;
                oldHP=p.getHealth();
            }
            if(age==v.hit-1) oldHP=p.getHealth();
            if(age==v.hit && action==3 && GUISE==1 && v.kind==Verdict.BELL){
                expect(Math.abs(oldHP-p.getHealth()-20)<.03,"castling single hit 20 on occupied tile");
            }
            if(age==v.hit && action==1){
                if(GUISE==1 && v.kind==Verdict.BELL){
                    expect(h.position().distanceToSqr(anchor)<.02,"clear castling destination reached");
                }else if(GUISE!=0){
                    double amount=GUISE==3?new double[]{0,20,16,18,22}[v.kind]:GUISE==1?new double[]{0,22,16,18,20}[v.kind]:new double[]{0,16,12,14,15}[v.kind];
                    expect(Math.abs(oldHP-p.getHealth()-amount)<.03,
                            "single unarmored hit "+v.kind+" amount "+(oldHP-p.getHealth()));
                }
            }
            if(GUISE==2 && action==1 && v.kind==Verdict.LANES && age==v.hit+6){
                double moved=anchor.distanceTo(v.source)-p.position().subtract(h.position()).horizontalDistance();
                expect(moved>.35,"strings pull toward caster by "+moved+" blocks after six ticks");
            }
            if(GUISE==1 && v.kind==Verdict.SCYTHE){
                if(age==4 || age==v.lastHit()+15){
                    float before=h.getHealth();
                    h.invulnerableTime=0;
                    h.hurt(w.damageSources().magic(),8);
                    double loss=before-h.getHealth();
                    if(age<v.hit)baseline=loss;
                    else expect(baseline>0 && Math.abs(loss-baseline*1.5)<.05,"damage test in heat "+baseline+" => "+loss);
                }
            }
            if(GUISE==1 && h.venting()) windows++;
            if(GUISE==2 && v.late && age==v.hit+1){
                expect(v.traced && v.zones(true).stream().anyMatch(a->a.contains(v.trace)),"recall anchored at second position");
                look(p,v.trace.add(0,0,3.9),v.source.add(0,2.1,0));
                anchor=v.trace;
                oldHP=p.getHealth();
            }
            if(age==v.hit-8 && v.kind==Verdict.BELL && GUISE==1 && !v.late)
                look(p,v.aim.add(4.5,0,0),v.aim);
            if(age==v.hit-10 && GUISE==2 && v.late)
                look(p,v.aim.add(4.5,0,0),v.source.add(0,2,0));
            if(v.late && GUISE!=0 && age==v.hit+7 && v.kind==Verdict.SCYTHE){
                var data=h.saveWithoutId(new CompoundTag());
                h.readAdditionalSaveData(data);
                var restored=h.verdict();
                expect(restored!=null && restored.age(w.getGameTime())==age &&
                        restored.zones(true).equals(v.zones(true)) && h.guise()==GUISE,"echo geometry survives restoration");
            }
            if(age==v.again){
                if(GUISE==2){
                    expect(w.noCollision(p,p.getBoundingBox()) && v.zones(true).stream().noneMatch(a->a.contains(p.position())),
                            "side step reached clear ground outside marked zones");
                    expect(anchor.equals(v.trace) && p.getHealth()==oldHP,
                            "backstitch stays fixed after dodge, health "+oldHP+" => "+p.getHealth());
                }
                echoed.add(v.kind);
            }
            if(age==v.duration()-1){
                spells.add(v.kind);
                if(GUISE==1) {
                    expect(windows==40,"exactly 40 ticks of heat per action");
                    windows=0;
                }
                if(spells.size()<4){
                    takeMark(p,6.45);
                }else if(action==1){
                    // Force the director's angle to face into the open arena.
                    // Otherwise the second seating can put the tripod through
                    // the south wall and a scripted dodge inside its bricks.
                    look(p,home.add(0,0,4.2),home);
                    forceInterlude();
                    expect(h.getHealth()==200 && h.playing() && h.round()==2,"round two reached from combat");
                    next();
                }else{
                    expect(echoed.size()==(GUISE==0?3:4),"second set played to completion");
                    if(GUISE==1)expect(h.position().distanceToSqr(v.source)<.05,"occupied castle destination refused");
                    next();
                }
            }
            return false;
        }
        if(clock==4){
            forceNextPhase(w,p);
            expect(!h.isAlive() && count(w)==0,"host defeat and board cleanup");
        }
        if(clock>=37){
            log("PHOTOS "+pictures);
            return true;
        }
        return false;
    }
    boolean step(ServerLevel w,ServerPlayer p,int tick){
        if(FILM)return showcase(w,p,tick);
        if(Boolean.getBoolean("sg.bounds")) return bounds(w,p,tick);
        if(Boolean.getBoolean("sg.clash")) return clash(w,p,tick);
        if(Boolean.getBoolean("sg.etude")) return etude(w,p,tick);
        if(tick>2950 || clock>880) throw new AssertionError("timeout at "+action+" ack "+ack+" frame "+
                (h!=null && h.frame()!=null?h.frame().board.fen():"closed"));
        if(tick<33)return false;
        if(tick==33)prepare(w,p);
        if(tick<62)return false;
        if(tick==62)summon(w,p);
        if(!p.isAlive()) throw new AssertionError("player lost too soon");
        clock++;
        switch(action){
            case 0->{
                if(gui && clock>=30){
                    expect(count(w)==32,"client board opened, no duplicate actors");
                    request=1; next();
                }
            }
            case 1->{
                if(ack==1 && clock>13){request=2;next();}
            }
            case 2->{
                if(h.frame().board.ply==2 && h.frame().move==0){
                    expect(h.frame().board.at(28)==PAWN,"client e4 and legal automatic reply "+uci(h.frame().last));
                    request=3;next();
                }
            }
            case 3->{
                if(ack!=3) break;
                if(!photo){
                    photo=true;
                    p.setGameMode(GameType.CREATIVE);
                    p.getAbilities().flying=true; p.onUpdateAbilities();
                    look(p,home.add(4.5,6.45,10.5),home.add(0,1.3,-1));
                }
                if(clock==20){
                    position("e2e4 d7d5","e4d5",0);
                    study=h.frame().route;
                }
                if(clock>=20 && clock==22+study.hit){
                    expect(h.frame().prizes.length==1 && count(w)==32,"credit on hit while models split");
                    resetClock(w,p);
                    expect(h.frame().prizes.length==1,"save during shatter does not duplicate trophy");
                }
                if(clock>=20 && clock==21+study.land)expect(count(w)==31,"move ends with one fewer actor");
                if(clock==61){
                    look(p,home.add(.4,.6,-1.2),h.position().add(0,2.1,0));
                }
                if(clock==85){
                    position("a2a4 h7h5 a4a5 h5h4 a5a6 h4h3 a6b7 h3g2","",0);
                    photo=false;
                    request=4;next();
                }
            }
            case 4->{
                if(ack==4 && clock>12){request=5;next();}
            }
            case 5->{
                if(ack==5 && clock>12){request=6;next();}
            }
            case 6->{
                if(ack==6 && clock>18){request=7;next();}
            }
            case 7->{
                var f=h.frame();
                if(f!=null && f.board.ply==9 && f.move==0){
                    expect(f.board.at(56)==QUEEN && f.prizes.length==3 && count(w)==29,"promotion selector and rook capture");
                    look(p,home.add(0,0,9),home.add(0,1,0));
                    p.setGameMode(GameType.SURVIVAL);
                    request=8;next();
                }
            }
            case 8->{
                if(!h.playing()){
                    checkTroops(w,p,1,-1,4);
                    var hunger=p.getEffect(GoetyEffects.SOUL_HUNGER.get());
                    var slow=p.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
                    expect(hunger!=null && hunger.getAmplifier()==0 && hunger.getDuration()>=598 && hunger.getDuration()<=600,
                            "Soul Hunger I for 600 ticks");
                    expect(slow!=null && slow.getDuration()>=1198 && slow.getDuration()<=1200 && slow.getAmplifier()==0,
                            "Slowness I for 1200 ticks");
                    original=army(w);
                    h.decide(p,1,9,Gambit.Decision.OVERTURN);
                    expect(army(w).size()==3,"duplicate flip ignored");
                    before=h.getHealth();
                    photo=true;next();
                }
            }
            case 9->{
                if(clock==3){
                    for(var unit:original) log("TARGET "+unit.piece()+" team "+unit.livery()+" => "+
                            (unit.getTarget()==null?"none":unit.getTarget().getType().getDescriptionId()));
                    expect(original.stream().anyMatch(s->s.livery()>0 && s.getTarget()!=null),"player reinforcements engage");
                    expect(original.stream().anyMatch(s->s.livery()<0 && s.getTarget()!=null),"enemy reinforcements engage");
                }
                if(clock==7){
                    forceNextPhase(w,p);
                    expect(h.isAlive() && h.round()==2 && h.playing() && h.getHealth()==200 && count(w)==32,
                            "overkill clamped exactly at half health, renewed board");
                    expect(h.frame().prizes.length==0 && h.frame().board.ply==0,"fresh score book");
                    photo=false;next();
                }
            }
            case 10->{
                if(clock==11)expect(original.stream().allMatch(c->!c.isAlive() || c.getTarget()==null),"old army truce during second game");
                if(clock>27){request=9;next();}
            }
            case 11->{
                if(h.frame().board.ply==2 && h.frame().move==0){
                    expect(h.frame().board.at(27)==PAWN,"second automatic reply "+uci(h.frame().last));
                    position("e2e4 d7d5 e4d5 d8d5 b1c3 d5d2","",0);
                    next();
                }
            }
            case 12->{
                if(clock==6) request=11;
                if(h.frame().board.ply==7){
                    expect(h.frame().prizes.length==4 && h.frame().prizes[3]==QUEEN,"white queen captures black queen");
                    next();
                }
            }
            case 13->{
                if(clock==3){
                    position("e2e4 e7e5 f1c4 b8c6 d1h5 g8f6","",0);
                }
                if(clock==13) request=10;
                if(ack==10 && h.frame()!=null && h.frame().result==WHITE_MATE){
                    expect(h.frame().prizes.length==1 && h.frame().board.checked(),"white checkmate and one real capture");
                    next();
                }
            }
            case 14->{
                if(h.playing())break;
                checkTroops(w,p,1,-1,4,1,KING);
                expect(original.stream().allMatch(c->c.isAlive() && !c.isRemoved()),"survivors carried over");
                for(var c:army(w)){c.setNoAi(true); c.setPos(home.add(10+army(w).indexOf(c)*1.5,0,10));}
                damage=p.getHealth();
                photo=true;
                p.removeEffect(GoetyEffects.SOUL_HUNGER.get());p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                look(p,home.add(0,0,1),h.position().add(0,2,0));
                next();
            }
            case 15->{
                if(clock==92)expect(h.verdict()==null,"winning grants a six-second opening");
                if(clock==106)look(p,h.position().add(0,0,GUISE==0?3.8:4.7),h.position().add(0,GUISE==2?2.45:2,0));
                var cast=h.verdict();
                if(cast!=null){
                    int t=cast.age(w.getGameTime());
                    if(t==3){
                        log("CAST "+cast.kind+" round "+h.round());
                        expect(cast.form==GUISE && (!cast.late || cast.form!=2 || cast.zones(true).isEmpty()),"cast locked to form before first hit");
                    }
                    if(t==cast.hit+1 && GUISE==2){
                        expect(cast.traced && !cast.zones(true).isEmpty() && cast.zones(true).get(0).contains(cast.trace),
                            "backstitch locks second point before impulse");
                    }
                    if(t==cast.lastHit()+5 && GUISE==1)expect(h.venting(),"Duke exposes heart");
                    if(t==cast.lastHit()+46 && GUISE==1)expect(!h.venting(),"Duke closes window");
                    if(t==cast.hit){
                        spells.add(cast.kind);
                        log("HIT "+cast.kind+" health "+p.getHealth());
                    }
                    if(t==cast.again)echoed.add(cast.kind);
                    if(GUISE==2 && cast.kind==Verdict.LANES && t==cast.hit+8){
                        double moved=cast.aim.distanceTo(cast.source)-p.position().subtract(h.position()).horizontalDistance();
                        expect(moved>.35,"first-person pull observed after 8 ticks, blocks "+moved);
                    }
                    if(t==cast.duration()-2){
                        Vec3 v=h.position().add(0,0,cast.kind==4?3.8:8);
                        look(p,v,h.position().add(0,1.4,0));
                    }
                }
                if(spells.size()==4 && echoed.size()==(GUISE==0?3:4)){
                    expect(p.getHealth()<damage,"all four telegraphs and "+echoed.size()+" echo patterns, player took damage");
                    photo=false;next();
                }
            }
            case 16->{
                if(clock==3){
                    forceNextPhase(w,p);
                    expect(!h.isAlive() && army(w).isEmpty() && count(w)==0,"boss defeat kills surviving temporary soldiers immediately");
                    expect(CourtRoll.get(w).count(p.getUUID(),CourtPiece.QUEEN)==limit,"permanent roster survives defeat");
                }
                if(clock==30){
                    var drops=w.getEntitiesOfClass(ItemEntity.class,new AABB(stage).inflate(20),
                            item->item.getItem().is(Gambit.SIGNET.get()));
                    expect(drops.size()==1,"unique signet dropped");
                    look(p,home.add(0,0,8),home);
                }
                if(clock==36){
                    p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Gambit.WATCH.get()));
                    expect(Gambit.WATCH.get().use(w,p,InteractionHand.MAIN_HAND).getResult().consumesAction(),"watch anchors");
                }
                if(clock==44)look(p,home.add(5,0,8),home);
                if(clock==48){
                    Gambit.WATCH.get().use(w,p,InteractionHand.MAIN_HAND);
                    expect(p.distanceToSqr(home.add(0,0,8))<.03 && p.getCooldowns().isOnCooldown(Gambit.WATCH.get()),"safe recall with cooldown");
                    look(p,home.add(0,0,3.8),home);
                }
                if(clock==57){summon(w,p);next();}
            }
            case 17->{
                if(clock==10)position("e2e4 d7d5 e4d5 d8d5 b1c3 d5d2 d1d2","",0);
                if(clock==12){
                    h.decide(p,1,7,-1);
                    checkTroops(w,p,1,-1,-1,5);
                    expect(army(w).stream().anyMatch(c->c.piece()==CourtPiece.QUEEN && c.getTrueOwner()==p),"queen recruited above permanent cap");
                    for(var c:army(w)){
                        var save=c.saveWithoutId(new CompoundTag());
                        expect(save.hasUUID("Battle") && save.hasUUID("Captain"),"battle contract saved");
                    }
                    h.discard();
                    expect(army(w).isEmpty(),"discard cleans an unfinished encounter");
                    log("PHOTOS "+pictures);
                    return true;
                }
            }
        }
        return false;
    }
}
