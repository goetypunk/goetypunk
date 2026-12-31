package dev.sgtest;

import dev.sinistergears.CourtPiece;
import dev.sinistergears.CourtServant;
import dev.sinistergears.KnightServant;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static dev.sinistergears.CourtPiece.*;

/** Standalone client/server combat course. Only compiled in the optional probe JAR. */
final class FieldTest {
    private final List<Entity> actors=new ArrayList<>();
    private final List<String> failures=new ArrayList<>();
    private ServerLevel world;
    private ServerPlayer player;
    private BlockPos stage;
    private CourtServant leader;
    private Mob mark,extra;
    private int shot=-1,cut=-1,lastFrame=-1;
    private double lateral,evaded,backstep,advance,peak;
    private Vec3 incoming,endpoint;
    private boolean fired,landed,rode,rammed;
    private float beforeCut;
    private boolean mountedCut;
    private static void log(String s) { System.out.println("SG FIELD "+s); }
    private void check(boolean b,String s) {
        if (!b) { failures.add(s);log("FAIL "+s); }
        else log("PASS "+s);
    }
    private Vec3 pos(double x,double y,double z) {
        return Vec3.atBottomCenterOf(stage).add(x,y,z);
    }
    private void view(double x,double y,double z,float yaw,float pitch) {
        Vec3 at=pos(x,y,z);
        player.teleportTo(world,at.x,at.y,at.z,yaw,pitch);
        player.setYHeadRot(yaw);
        player.getAbilities().flying=true;
        player.onUpdateAbilities();
    }
    private void tile(int x,int z) {
        var block=Math.abs(x)==2 ? (z%2==0?Blocks.SHROOMLIGHT:Blocks.WAXED_CUT_COPPER)
                : Math.abs(x)<2?Blocks.POLISHED_BASALT:Blocks.POLISHED_BLACKSTONE_BRICKS;
        world.setBlockAndUpdate(stage.offset(x,-1,z),block.defaultBlockState());
    }
    private void prepare() {
        player.setGameMode(GameType.CREATIVE);
        // Keep captures readable even on initial chunk light propagation.
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,2400,0,false,false,false));
        stage=player.blockPosition().atY(242);
        world.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,world.getServer());
        world.setDayTime(2400);
        for (int x=-11;x<=23;x++) for (int z=-8;z<=22;z++) tile(x,z);
        // A high, isolated and fully lit test deck. Nothing below the lane
        // can support a cart that misjudges the width of the trench.
        for(int k=-10;k<=21;k++) for(int y=0;y<13;y++) {
            int d=Math.abs(Math.floorMod(k+3,6)-3);
            var block = d==3 || y==9-d ? Blocks.POLISHED_BASALT :
                    y==1||y==9 ? Blocks.WAXED_CUT_COPPER :
                    y<9-d?Blocks.NETHER_BRICKS:Blocks.POLISHED_BLACKSTONE_BRICKS;
            if(d==3 && (y==2 || y==7)) block=Blocks.CHISELED_POLISHED_BLACKSTONE;
            if(d==0 && (y==3 || y==6)) block=Blocks.GILDED_BLACKSTONE;
            for(int wall=0;wall<2;wall++) {
                BlockPos at=wall==0?stage.offset(-9,y,k):stage.offset(k,y,-6);
                world.setBlockAndUpdate(at,block.defaultBlockState());
                if (d==3 && y==3) {
                    var light=wall==0?at.east():at.south();
                    world.setBlockAndUpdate(light.below(),Blocks.POLISHED_BLACKSTONE.defaultBlockState());
                    world.setBlockAndUpdate(light,Blocks.SOUL_LANTERN.defaultBlockState());
                }
            }
        }
        for(int x=-7;x<=11;x+=4)for(int z=-4;z<=17;z+=4)for(int y=2;y<=9;y+=4)
            world.setBlockAndUpdate(stage.offset(x,y,z),Blocks.LIGHT.defaultBlockState());
        view(0,.12,5.25,180,7);
    }
    private void clean() {
        for (var e:actors) if(!e.isRemoved()) e.discard();
        actors.clear();
        leader=null;
        mark=extra=null;
    }
    private <T extends Mob> T body(T e,Vec3 at,float yaw,boolean freeze) {
        e.setPersistenceRequired();
        e.moveTo(at.x,at.y,at.z,yaw,0);
        e.setYBodyRot(yaw);
        e.setYHeadRot(yaw);
        e.setOnGround(true);
        e.setNoAi(freeze);
        if (!world.addFreshEntity(e)) throw new IllegalStateException("spawn "+e);
        actors.add(e);
        return e;
    }
    private CourtServant servant(CourtPiece role,Vec3 at,float yaw,boolean freeze) {
        var e=Objects.requireNonNull(role.type.get().create(world));
        e.setTrueOwner(player);
        e.setFollowing();
        return body(e,at,yaw,freeze);
    }
    private Mob target(Vec3 at) {
        Mob mob=Objects.requireNonNull(EntityType.HUSK.create(world));
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.setHealth(200);
        return body(mob,at,180,true);
    }
    private void direct(CourtPiece role,int distance,int height) {
        leader=servant(role,pos(0,0,0),0,false);
        mark=target(pos(0,height,distance));
        leader.setTarget(mark);
        leader.setPriorityTarget(mark);
    }
    private void immunities() {
        var sources=world.damageSources();
        // A husk is undead and cannot provide a saved poison effect.
        var victim=body(Objects.requireNonNull(EntityType.COW.create(world)),pos(0,0,4),180,true);
        if (!victim.addEffect(new MobEffectInstance(MobEffects.POISON,100,2)))
            throw new IllegalStateException("poison fixture failed");
        CompoundTag poisoned=victim.saveWithoutId(new CompoundTag());
        for (var role:CourtPiece.values()) {
            var e=servant(role,pos(0,0,0),0,true);
            boolean resists=!e.addEffect(new MobEffectInstance(MobEffects.POISON,200,4));
            e.forceAddEffect(new MobEffectInstance(MobEffects.POISON,200,1),victim);
            resists&=!e.hasEffect(MobEffects.POISON);
            CompoundTag old=e.saveWithoutId(new CompoundTag());
            old.put("ActiveEffects",Objects.requireNonNull(poisoned.get("ActiveEffects")).copy());
            var copy=Objects.requireNonNull(role.type.get().create(world));
            copy.load(old);
            resists&=!copy.hasEffect(MobEffects.POISON) && e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,30,0));
            check(resists,role+" rejects poison including saves, accepts speed");
            if (role==SOLDIER) for (int i=0;i<3;i++) e.hurt(sources.generic(),7);
            float max=e.getMaxHealth();
            e.invulnerableTime=0;
            e.hurt(sources.cactus(),10);
            float normal=max-e.getHealth();
            e.setHealth(max);
            e.invulnerableTime=0;
            e.hurt(sources.inFire(),10);
            float heat=max-e.getHealth();
            check(normal>0 && Math.abs(heat*2-normal)<.001,role+" armour then fire "+normal+" -> "+heat);
            e.getAttribute(Attributes.ARMOR).setBaseValue(0);
            for (var source:List.of(sources.onFire(),sources.inFire(),sources.lava(),sources.hotFloor(),sources.generic())) {
                e.setHealth(max);
                e.invulnerableTime=0;
                e.hurt(source,8);
                float loss=max-e.getHealth();
                if (loss!=(source.is(DamageTypeTags.IS_FIRE)?4:8)) check(false,role+" "+source+" loss "+loss);
            }
            e.discard();
        }
        clean();
    }
    private void shieldRow() {
        for (int i=0;i<4;i++) {
            var unit=servant(SOLDIER,pos(-2.31+1.54*i,0,0),-8,true);
            for (int h=0;h<i;h++) unit.hurt(world.damageSources().generic(),9);
            check(unit.getHealth()==44 && unit.shieldPoints()==3-i,"shield "+(3-i));
        }
    }
    private void queen(int t) {
        if (t==0) {
            clean();
            view(10.6,2.7,6,90,16);
            direct(QUEEN,10,0);
        }
        if (leader.action()==CourtServant.CAST) {
            if (shot<0) shot=t;
            if (t-shot<=14) advance=Math.max(advance,leader.position().subtract(pos(0,0,0)).z);
            if (mark.getHealth()==180) fired=true;
        }
        if (leader.action()==CourtServant.CUT) {
            if (cut<0) { cut=t;beforeCut=mark.getHealth(); }
            if (beforeCut-mark.getHealth()==40) landed=true;
        }
        if (t==96) {
            check(shot>=0 && fired && advance>1.3,"Queen moved "+advance+" during first cast at "+shot+", bolt 20");
            check(cut>shot && landed,"Queen closed, cut at "+cut+" for 40, target HP "+mark.getHealth());
        }
    }
    private void bishop(int t) {
        if (t==0) {
            clean();
            view(2,1.3,7.65,165,11);
            direct(BISHOP,12,0);
        }
        if (t<=20 && leader.action()==CourtServant.CAST)
            lateral=Math.max(lateral,Math.abs(leader.getX()-pos(0,0,0).x));
        if (t%2==0 && t<=40 && Boolean.getBoolean("sg.fieldTrace"))
            log("walk "+t+" delta="+leader.position().subtract(pos(0,0,0))+" facing="+leader.getYRot()
                    +" speed="+leader.getSpeed()+" nav="+leader.getNavigation().getTargetPos()
                    +" done="+leader.getNavigation().isDone()+" path="+leader.getNavigation().getPath()
                    +" shot="+leader.action()+" age="+leader.actionAge(0));
        if (t==20) {
            check(mark.getHealth()==187 && lateral>1,"Bishop lateral "+lateral+" while casting, target HP "+mark.getHealth());
            // Shoot across the original lane. A normal sidestep along X alone
            // would meet this arrow. Dodging this shot requires a move on Z.
            incoming=leader.position();
            var arrow=new Arrow(world,mark);
            arrow.setPos(incoming.add(7,1.1,0));
            arrow.setNoGravity(true);
            arrow.setDeltaMovement(-.9,0,0);
            world.addFreshEntity(arrow);
            actors.add(arrow);
        }
        if (t>20 && t<=30) evaded=Math.max(evaded,Math.abs(incoming.z-leader.getZ()));
        if (t==30) {
            check(evaded>.62 && leader.getHealth()==leader.getMaxHealth(),"Bishop evaded crossing arrow "+evaded+" HP "+leader.getHealth());
            // Reposition before the second cast (tick 33). Moving the dummy
            // after release would teleport it out of an already valid shot.
            mark.setPos(leader.position().add(0,0,3.8));
            view(7.5,2,1,90,14);
        }
        if (t>30) backstep=Math.max(backstep,leader.distanceTo(mark));
        if (t==62) check(backstep>5.3 && mark.getHealth()<=174,"Bishop opened range "+backstep+" and kept firing, HP "+mark.getHealth());
    }
    // Both diagonal routes and the straight retreat end inside a wall.
    // Leave only one flank open, then mirror the arrangement.
    private void corner(int sign,int t) {
        if (t==0) {
            clean();
            view(10,2,7,180,14);
            for (int x=-6;x<=6;x++) for (int y=0;y<4;y++) {
                world.setBlockAndUpdate(stage.offset(10+x,y,-1),Blocks.NETHER_BRICKS.defaultBlockState());
                if (Math.abs(x)==1) for (int z=0;z<=3;z++)
                    world.setBlockAndUpdate(stage.offset(10+x,y,z),
                            (x==-sign?Blocks.NETHER_BRICKS:Blocks.AIR).defaultBlockState());
            }
            leader=servant(BISHOP,pos(10,0,0),0,false);
            mark=target(pos(10,0,3.8));
            leader.setTarget(mark);
            leader.setPriorityTarget(mark);
        }
        if (t==23) {
            var delta=leader.position().subtract(pos(10,0,0));
            check(delta.x*sign>3.1 && delta.z>-.2 && leader.distanceTo(mark)>5 && mark.getHealth()==187,
                    "Bishop wall flank "+sign+" delta "+delta+" HP "+mark.getHealth());
        }
    }

    private void lane(int test,int t) {
        boolean trench=test==1 || test==3, step=test==2 || test==3;
        boolean platform=test==3;
        if(t==0) {
            clean();
            view(13.45,3.77,6.6,90,18);
            for (int x=-5;x<=5;x++) for(int z=2;z<=17;z++) {
                if (trench && z==3) world.setBlockAndUpdate(stage.offset(x,-1,z),Blocks.AIR.defaultBlockState());
                else tile(x,z);
                world.setBlockAndUpdate(stage.offset(x,0,z),((step && z==6)||(platform && z>6)
                        ? Blocks.WAXED_CUT_COPPER : Blocks.AIR).defaultBlockState());
            }
            direct(CHARIOT,9,platform?1:0);
            peak=0;
            rode=rammed=false;
            endpoint=null;
        }
        Vec3 at=leader.position().subtract(pos(0,0,0));
        if (leader.action()==CourtServant.CHARGE) {
            if (!rode) {
                extra=target(pos(0,platform?1:0,12));
                rode=true;
            }
            peak=Math.max(peak,at.y);
        }
        if (!rammed && leader.action()==CourtServant.IMPACT) {
            endpoint=at;
            rammed=true;
            check(Math.abs(at.z-13)<.12 && Math.abs(at.x)<.15 && (!step || peak>=.98),
                    "lane "+test+" 9+4 endpoint "+at+" peak "+peak);
            check(mark.getHealth()==172 && extra!=null && extra.getHealth()==172,
                    "lane "+test+" mark "+mark.getHealth()+" rear "+(extra==null?"-":extra.getHealth()));
        }
        if (t==39 && endpoint==null) check(false,"lane "+test+" incomplete at "+at);
    }

    private void mountedFlank(int sign,int t) {
        if (t==0) mark=target(pos(sign*2.4,0,2.65));
        if (t==11) {
            double aim=Math.toDegrees(((KnightServant)leader).mountedAim());
            check(aim*sign>54.9 && mark.getHealth()==180 && player.getVehicle()==leader,
                    "mounted flank "+sign+" aim "+aim+" target HP "+mark.getHealth());
            mark.discard();
            mark=null;
        }
    }

    // Let the chariot's dust settle before switching to first person.
    private static int sceneTick(int elapsed) {
        return elapsed<=449 ? elapsed : Math.max(450,elapsed-60);
    }

    private boolean struckOnLanding;
    private void profile(int t) {
        if (t==0) {
            clean();
            view(13.4,2.52,8.35,90,0);
            peak=0;
        }
        if (t==6) direct(KNIGHT,18,0);
        if (t<6) return;
        peak=Math.max(peak,leader.getY()-stage.getY());
        if (mark.getHealth()==175 && leader.action()==CourtServant.LEAP) struckOnLanding=true;
        if (t==65) check(struckOnLanding && Math.abs(peak-5)<.02 && leader.isAlive(),
                "Knight approach from 18 blocks, leap peak "+peak+" and landing strike 25");
    }

    private double walkSpeed,dodgeSpeed,retreatSpeed;
    private void oldBishop(double old, double expected, boolean savedWithNewVersion) {
        var before=BISHOP.type.get().create(world);
        before.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(old);
        var tag=before.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        if (!savedWithNewVersion) tag.remove("BishopPace");
        var restored=BISHOP.type.get().create(world);
        restored.readAdditionalSaveData(tag);
        check(Math.abs(restored.getAttributeBaseValue(Attributes.MOVEMENT_SPEED)-expected)<1e-7,
                "Bishop NBT "+old+" -> "+expected+" new="+savedWithNewVersion);
    }
    private boolean pace(int ticks) {
        if(ticks==15){
            prepare();
            oldBishop(.24,.20,false);
            oldBishop(.31,.31,false);
            oldBishop(.24,.24,true);
        }
        int t=ticks-40;
        if(t<0)return false;
        bishop(t);
        if(t==0)check(leader.getAttributeBaseValue(Attributes.MOVEMENT_SPEED)==.20,"New bishop speed 0.20");
        if(t<20)walkSpeed=Math.max(walkSpeed,leader.getSpeed());
        else if(t<=30)dodgeSpeed=Math.max(dodgeSpeed,leader.getSpeed());
        else retreatSpeed=Math.max(retreatSpeed,leader.getSpeed());
        if(t<62)return false;
        log("PACE "+walkSpeed+" "+dodgeSpeed+" "+retreatSpeed);
        check(Math.abs(walkSpeed-.192)<.0001 && Math.abs(dodgeSpeed-.268)<.0001 && Math.abs(retreatSpeed-.244)<.0001,
              "Bishop strafe, sidestep and retreat under reduced speed");
        if(!failures.isEmpty())throw new AssertionError(failures);
        return true;
    }
    boolean step(ServerLevel w,ServerPlayer observer,int elapsed) {
        world=w;
        player=observer;
        if(Boolean.getBoolean("sg.bishopPace"))return pace(elapsed);
        int ticks=sceneTick(elapsed);
        if(ticks==15) prepare();
        if(ticks==25) immunities();
        if(ticks==38) shieldRow();
        if(ticks==78) {
            clean();
            view(1.7,.74,6.7,165,4);
            servant(KNIGHT,pos(1.69,0,.2),-9,true);
            servant(KNIGHT,pos(-1.68,0,-.2),-103,true);
        }
        if(ticks>=121 && ticks<=217) queen(ticks-121);
        if(ticks>=218 && ticks<=280) bishop(ticks-218);
        if(ticks>=281 && ticks<449) lane((ticks-281)/42,(ticks-281)%42);
        if(ticks==449) clean();
        if(ticks==451) {
            clean();
            for (int x=-5;x<=5;x++) {
                tile(x,3);
                for(int z=6;z<=17;z++) world.setBlockAndUpdate(stage.offset(x,0,z),Blocks.AIR.defaultBlockState());
            }
            view(0,0,4.54,180,0);
            player.getAbilities().flying=false;
            player.onUpdateAbilities();
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            leader=servant(KNIGHT,pos(0,0,4),180,false);
            check(player.interactOn(leader,InteractionHand.MAIN_HAND).consumesAction()
                    && leader.getControllingPassenger()==player,"rider on longer saddle");
        }
        if (ticks==488) {
            mark=target(pos(0,0,1.12));
            mark.setYRot(0);
            mark.setYHeadRot(0);
            mark.setYBodyRot(0);
        }
        if (ticks>=488 && ticks<527 && mark!=null && mark.getHealth()<200) {
            mountedCut=mark.getHealth()==180 && leader.action()==CourtServant.CUT;
            if (ticks>=501) {
                mark.discard();
                mark=null;
            }
        }
        if (ticks==540)
            check(mountedCut && player.getVehicle()==leader,"first-person strike 20 and still mounted");
        if (ticks>=545 && ticks<=564) mountedFlank(-1,ticks-545);
        if (ticks>=572 && ticks<=591) mountedFlank(1,ticks-572);
        if (ticks==593) {
            player.stopRiding();
            clean();
        }
        if (ticks>=596 && ticks<=619) corner(1,ticks-596);
        if (ticks>=621 && ticks<=644) corner(-1,ticks-621);
        if (ticks>=646 && ticks<=711) profile(ticks-646);
        if (ticks==713) {
            clean();
            if (!failures.isEmpty()) throw new AssertionError(failures);
            return true;
        }
        return false;
    }

    void client(Minecraft mc,int elapsed) {
        if(Boolean.getBoolean("sg.bishopPace"))return;
        int t=sceneTick(elapsed);
        mc.options.hideGui=t<450 || t>506 && t<540 || t>=593;
        int fov=t<451||t>=646?51:t<507?70:t<521?42:t<528?90:70;
        if (mc.options.fov().get()!=fov) mc.options.fov().set(fov);
        if (t>=452 && t<593 && mc.player.isPassenger()) {
            mc.options.setCameraType(t>=528 && t<540?CameraType.THIRD_PERSON_BACK:CameraType.FIRST_PERSON);
            mc.player.setXRot(t>=472 && t<=481?33:t>=486 && t<507?16:t>=528 && t<540?17:t>=540?12:0);
            mc.player.setYRot(180);
        }
        if (t==lastFrame) return;
        lastFrame=t;
        // The client may skip individual server ticks on slower machines.
        // Capture more than one candidate for each camera setting.
        if (Math.abs(t-65)<=2 || Math.abs(t-110)<=2 || t>=124 && t<=184 || t>=220 && t<=247 || t==260 || t==342 ||
                t>=414 && t<=439 || Math.abs(t-467)<=2 || Math.abs(t-479)<=2 ||
                t>=487 && t<=505 || Math.abs(t-516)<=2 || Math.abs(t-525)<=2 || Math.abs(t-535)<=2 ||
                t>=545 && t<=562 || t>=572 && t<=589 || t>=652 && t<=711)
            Screenshot.grab(mc.gameDirectory,mc.getMainRenderTarget(),msg->System.out.println("SG field_frame "+t+" "+msg));
    }
}
