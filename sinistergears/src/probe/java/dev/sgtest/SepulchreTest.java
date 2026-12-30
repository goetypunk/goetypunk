package dev.sgtest;

import dev.sinistergears.*;
import com.Polarice3.Goety.common.effects.GoetyEffects;
import net.minecraft.client.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.*;
import java.util.*;

/** Integration run on a disposable seed. Position setup uses legal move
 * histories. The actual settlements, animations, hits and rewards are live. */
final class SepulchreTest {
    private NaturalCourtProbe route;
    private SunkenCourt court;
    private Horologist king;
    private CourtServant first,second;
    private int stage,at;
    private BlockPos relic;
    private AABB room;
    private volatile String photo;
    private Vec3 origin;
    private final boolean direct=Boolean.getBoolean("sg.quickHall");

    static void check(boolean ok,String desc){
        if(!ok)throw new AssertionError(desc);
        System.out.println("SG CRYPT PASS "+desc);
    }
    void client(Minecraft mc){
        String name=photo;
        if(mc.level!=null && mc.player!=null)mc.options.hideGui=stage>=1 && stage<=5;
        if(name==null || mc.level==null || mc.player==null)return;
        photo=null;
        Screenshot.grab(mc.gameDirectory,name+".png",mc.getMainRenderTarget(),
                msg->System.out.println("SG CRYPT PHOTO "+name));
    }
    void look(ServerPlayer p,Vec3 at,Vec3 toward){
        var dir=toward.subtract(at.add(0,p.getEyeHeight(),0));
        p.teleportTo(p.serverLevel(),at.x,at.y,at.z,(float)Math.toDegrees(Math.atan2(-dir.x,dir.z)),
                -(float)Math.toDegrees(Math.atan2(dir.y,dir.horizontalDistance())));
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance=0;
    }
    void history(String line,String pending){
        var state=king.saveWithoutId(new CompoundTag());
        state.remove("Procession");
        var game=state.getCompound("Match");
        Chess pos=Chess.START;
        List<Integer> plies=new ArrayList<>();
        if(!line.isEmpty())for(String u:line.split(" ")){
            int move=pos.find(u);
            plies.add(move);
            pos=pos.play(move);
        }
        game.putIntArray("History",plies);
        game.putInt("Pending",pending.isEmpty()?0:pos.find(pending));
        game.putInt("Age",0);
        game.putBoolean("Struck",false);
        king.readAdditionalSaveData(state);
        check(king.frame().board.fen().equals(pos.fen()),"restore legal history "+line+" + "+pending);
    }
    void order(ServerPlayer p,int decision){king.decide(p,king.round(),king.frame().board.ply,decision);}
    CourtServant reward(ServerLevel w,int side){
        var list=w.getEntitiesOfClass(CourtServant.class,room,e->e.inBattle(king.getUUID()) && e.crowned() && e.livery()==side);
        check(list.size()==1,"one crowned king for side "+side);
        return list.get(0);
    }
    void strike(ServerPlayer player,int limit){
        while(king.getHealth()>limit){
            float before=king.getHealth();
            king.invulnerableTime=0;
            king.hurt(player.damageSources().playerAttack(player),999f);
            if(Math.abs(Math.max(limit,before-20)-king.getHealth())>.01)throw new AssertionError("damage "+before+" to "+king.getHealth());
        }
        check(king.getHealth()==limit,"999 damage reduced to 20 per hit until "+limit);
    }
    void effect(ServerPlayer player,MobEffect mob,int amp,int duration){
        var e=player.getEffect(mob);
        check(e!=null && e.getAmplifier()==amp && e.getDuration()==duration,"penalty "+mob.getDescriptionId()+" "+(amp+1)+" for "+duration);
    }
    void caps(ServerLevel w,ServerPlayer p){
        var roll=CourtRoll.get(w);
        for(var kind:new CourtPiece[]{CourtPiece.QUEEN,CourtPiece.KING}){
            List<CourtServant> group=new ArrayList<>();
            for(int i=0;i<3;i++){
                var ally=kind.type.get().create(w);
                ally.moveTo(court.world(3*i,0,14));
                ally.setTrueOwner(p);
                w.addFreshEntity(ally);
                group.add(ally);
            }
            check(roll.count(p.getUUID(),kind)==3 && !roll.accepts(p.getUUID(),kind,null),"three "+kind+" and reject fourth");
            for(var ally:group)ally.discard();
        }
    }

    boolean step(ServerLevel w,ServerPlayer p,int tick){
        if(tick>2800)throw new AssertionError("timeout at stage "+stage);
        if(tick<20)return false;
        int n=tick-at;
        switch(stage){
            case 0 -> {
                check(!w.getRecipeManager().byKey(SinisterGears.id("duel_clock")).isPresent()
                        && w.getServer().getAdvancements().getAdvancement(SinisterGears.id("recipes/duel_clock"))==null,
                        "no clock recipe or unlock");
                p.setGameMode(GameType.CREATIVE);
                w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
                if(direct){
                    p.teleportTo(w,0,209,0,180,0);
                    check(SunkenCourt.build(p,false)==1,"full command hall");
                    court=new SunkenCourt(new Vec3(0,218,-23),Direction.SOUTH);
                }else{
                    route=new NaturalCourtProbe(w,p);
                    route.travel(w,p);
                }
            }
            case 1 -> {
                if(n<35 || !direct && !route.loaded(w))return false;
                if(!direct)court=route.verify(w);
                room=new AABB(court.origin(),court.origin()).inflate(54,34,41);
                king=w.getEntitiesOfClass(Horologist.class,room).get(0);
                check(king.sleeping() && !king.playing() && king.court().equals(court),"initial sleeping king");
                var clone=Gambit.BOSS.get().create(w);
                clone.readAdditionalSaveData(king.saveWithoutId(new CompoundTag()));
                check(clone.sleeping() && clone.court().equals(court),"sleep + centre survives NBT");
                if(Boolean.getBoolean("sg.barOnly")){
                    look(p,court.world(3,0,.7),king.position().add(0,3.8,0));
                    stage=30;at=tick;
                    return false;
                }
                if(!direct)caps(w,p);
                look(p,court.world(40.9,0,-21.5),court.world(48.5,1.8,-21.5));
            }
            case 2 -> {
                if(n<165)return false;
                photo="crypt";
            }
            case 3 -> {
                if(n<6)return false;
                for(int side:new int[]{-49,48})for(int z:new int[]{-22,0,22}){
                    var chest=(ChestBlockEntity)w.getBlockEntity(BlockPos.containing(court.origin()).offset(side,0,z));
                    chest.unpackLootTable(p);
                    check(!chest.isEmpty(),"generated treasure "+side+" "+z);
                }
                look(p,court.world(4,0,.5),king.position().add(0,3.8,0));
            }
            case 4 -> {
                if(n<109)return false;
                check(king.sleeping(),"still asleep outside trigger");
                photo="sleep";
            }
            case 5 -> {
                if(n<5)return false;
                look(p,court.world(2,0,-3),king.position().add(0,3,0));
            }
            case 6 -> {
                if(n<12)return false;
                check(!king.sleeping() && king.playing() && king.round()==1 && king.center().equals(court.origin()),"wakes near visitor");
                var visit=w.getServer().getAdvancements().getAdvancement(SinisterGears.id("workshop/duel_clock"));
                check(visit!=null && p.getAdvancements().getOrStartProgress(visit).isDone(),"opening advancement without clock");
                if(direct){
                    order(p,Gambit.Decision.OVERTURN);
                    strike(p,200);
                    stage=15;at=tick;
                    return false;
                }
                order(p,Gambit.Decision.SKIP);
                history("e2e4 e7e5","g1f3");
            }
            case 7 -> {
                if(n==7)photo="leap";
                if(n<16)return false;
                check(king.frame().board.at(Chess.index("f3"))==Chess.KNIGHT,"knight landed");
                history("e2e4 d7d5","e4d5");
            }
            case 8 -> {
                var f=king.frame();
                if(f.move!=0){
                    if(n==f.route.hit-1)check(f.prizes.length==0,"no premature melee levy");
                    if(n==f.route.hit+1)check(f.prizes.length==1,"melee impact");
                    return false;
                }
                history("a2a4 b7b5 a4b5 b8c6","a1a7");
            }
            case 9 -> {
                var f=king.frame();
                if(f.move!=0){
                    if(n==f.route.hit+1)check(f.prizes.length==2,"ram credited on impact");
                    return false;
                }
                check(f.board.at(Chess.index("a7"))==Chess.ROOK,"chariot took square");
                history("e2e4 e7e5 f1c4 b8c6 d1h5 g8f6","h5f7");
            }
            case 10 -> {
                if(king.playing())return false;
                first=reward(w,1);
                check(p.getUUID().equals(first.getOwnerId()) && CourtRoll.get(w).count(p.getUUID(),CourtPiece.KING)==0,"white ownership outside cap");
                check(!first.isAttackable() && !first.canBeSeenAsEnemy() && !first.isPickable() &&
                    !first.hurt(w.damageSources().generic(),500) && first.getHealth()==first.getMaxHealth(),"invulnerable untargetable king");
                king.setTarget(first);
                check(king.getTarget()==null,"mob target veto");
                var copy=CourtPiece.KING.type.get().create(w);
                copy.readAdditionalSaveData(first.saveWithoutId(new CompoundTag()));
                check(copy.crowned() && copy.isInvulnerable() && copy.inBattle(king.getUUID()),"king contract restored");
                strike(p,200);
                check(king.playing() && king.round()==2,"half health forced second board");
                order(p,Gambit.Decision.SKIP);
                history("f2f3 e7e5 g2g4","d8h4");
                look(p,king.position().add(0,0,5.25),king.position().add(0,3,0));
            }
            case 11 -> {
                if(king.playing())return false;
                second=reward(w,-1);
                check(king.getUUID().equals(second.getOwnerId()) && first.isAlive() && !second.isAttackable(),"black mate king and white king coexist");
            }
            case 12 -> {
                Verdict v=king.verdict();
                if(v==null || v.kind!=Verdict.SCYTHE || !v.late)return false;
                origin=v.source;
                if(v.age(w.getGameTime())<v.lastHit())return false;
                double travel=king.position().distanceTo(origin);
                check(travel>.2 && travel<1.64,"late combo steps "+travel);
                strike(p,0);
                check(first.isRemoved() && second.isRemoved(),"both kings vanish on death");
                relic=king.blockPosition();
                check(w.getBlockState(relic).is(SinisterGears.CROWN.get()),"crown on death square");
                var items=w.getEntitiesOfClass(ItemEntity.class,new AABB(relic).inflate(5));
                check(items.stream().anyMatch(i->i.getItem().is(Gambit.WATCH.get())) &&
                      items.stream().anyMatch(i->i.getItem().is(Gambit.SIGNET.get())) &&
                      items.stream().filter(i->i.getItem().getItem() instanceof CourtBlueprint).count()==1,"watch, signet and royal blueprint");
                look(p,Vec3.atBottomCenterOf(relic.south(3)),Vec3.atCenterOf(relic));
            }
            case 13 -> {
                if(n<87)return false;
                photo="crown";
            }
            case 14 -> {
                if(n<6)return false;
                p.setGameMode(GameType.SURVIVAL);
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SinisterGears.HEART.get(),2));
                var hit=new BlockHitResult(Vec3.atCenterOf(relic),Direction.UP,relic,false);
                var memory=w.getBlockEntity(relic);
                memory.load(memory.saveWithoutMetadata());
                w.getBlockState(relic).use(w,p,InteractionHand.MAIN_HAND,hit);
                check(p.getMainHandItem().getCount()==1 && w.isEmptyBlock(relic),"one heart rekindles socket");
                king=w.getEntitiesOfClass(Horologist.class,room).get(0);
                check(king.playing() && king.round()==1 && king.getHealth()==king.getMaxHealth() && king.court().equals(court),"fresh match on original board");
                order(p,Gambit.Decision.OVERTURN);
                effect(p,GoetyEffects.SOUL_HUNGER.get(),0,600);
                effect(p,MobEffects.MOVEMENT_SLOWDOWN,0,1200);
                check(!p.hasEffect(MobEffects.WEAKNESS),"no first-game weakness");
                strike(p,200);
            }
            case 15 -> {
                if(n<37)return false;
                photo="second";
            }
            case 16 -> {
                if(n<7)return false;
                order(p,Gambit.Decision.OVERTURN);
                effect(p,GoetyEffects.SOUL_HUNGER.get(),1,600);
                effect(p,MobEffects.MOVEMENT_SLOWDOWN,1,1200);
                effect(p,MobEffects.WEAKNESS,1,1200);
                check(w.getEntitiesOfClass(CourtServant.class,room,CourtServant::crowned).isEmpty(),"overturn grants no king");
            }
            case 17 -> {
                if(n<14)return false;
                photo="afraid";
            }
            case 18 -> {
                if(n<9)return false;
                strike(p,0);
                look(p,court.world(0,0,7),court.world(0,1.2,0));
                var unit=CourtPiece.SOLDIER.type.get().create(w);
                unit.moveTo(court.world(0,0,0));
                unit.setTrueOwner(p);
                unit.setFollowing();
                w.addFreshEntity(unit);
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Gambit.SIGNET.get()));
            }
            case 30 -> {
                if(n<171)return false;
                check(king.sleeping(),"no encounter while sleeping");
                photo="dormant";
            }
            case 31 -> {
                if(n<9)return false;
                look(p,court.world(1,0,-2.5),king.position().add(0,3.9,0));
            }
            case 32 -> {
                if(n<14)return false;
                order(p,Gambit.Decision.OVERTURN);
                strike(p,320);
                look(p,court.world(1,0,-.8),king.position().add(0,3.8,0));
            }
            case 33 -> {
                if(n<52)return false;
                photo="ivory";
            }
            case 34 -> {
                if(n<10)return false;
                strike(p,200);
            }
            case 35 -> {
                if(n<35)return false;
                order(p,Gambit.Decision.OVERTURN);
                strike(p,140);
            }
            case 36 -> {
                if(n<39)return false;
                photo="inverted";
            }
            case 37 -> {
                if(n<16)return false;
                return true;
            }
            case 19 -> {
                if(n<12)return false;
                var before=p.position();
                var unit=w.getEntitiesOfClass(CourtServant.class,room,e->!e.hired() && p.getUUID().equals(e.getOwnerId())).get(0);
                var dest=unit.position();
                System.out.println("SG CRYPT aim "+p.onGround()+" "+unit.onGround()+" "+before+" "+dest+" "+p.getLookAngle());
                var swap=Gambit.SIGNET.get().use(w,p,InteractionHand.MAIN_HAND);
                System.out.println("SG CRYPT cast "+swap.getResult()+" "+p.position()+" "+unit.position());
                check(p.distanceToSqr(dest)<.01 && unit.distanceToSqr(before)<.01 && p.getCooldowns().isOnCooldown(Gambit.SIGNET.get()),"signet exchanges two legal squares");
                return true;
            }
        }
        at=tick;stage++;
        return false;
    }
}
