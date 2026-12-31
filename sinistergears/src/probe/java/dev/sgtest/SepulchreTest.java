package dev.sgtest;

import dev.sinistergears.*;
import com.Polarice3.Goety.common.effects.GoetyEffects;
import net.minecraft.client.*;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;

/** Integration run on a disposable seed. Position setup uses legal move
 * histories. The actual settlements, animations, hits and rewards are live. */
final class SepulchreTest {
    private final SignetTest signet=Boolean.getBoolean("sg.signet")?new SignetTest():null;
    private final WatchTest watch=Boolean.getBoolean("sg.watch")?new WatchTest():null;
    private final ZoomTest zoom=Boolean.getBoolean("sg.zoom")?new ZoomTest():null;
    private final VigilTest vigil=Boolean.getBoolean("sg.vigil")?new VigilTest():null;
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
        if(Boolean.getBoolean("sg.salvage"))return;
        if(signet!=null){signet.client(mc);return;}
        if(watch!=null){watch.client(mc);return;}
        if(zoom!=null){zoom.client(mc);return;}
        if(vigil!=null){vigil.client(mc);return;}
        if((effects || fugue || rondo || turn) && !listening){
            listening=true;
            MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL,false,net.minecraftforge.client.event.sound.PlaySoundEvent.class,e->{
                var s=e.getSound();
                if(s==null)return;
                if(rondo){
                    String id=s.getLocation().toString();
                    if(id.equals(LASER) || id.equals(BREAK) || id.equals("sinistergears:crown_splinter")){
                        heard.add(id);
                        System.out.println("SG MUSIC "+id+" "+s.getSource()+" pitch "+s.getPitch());
                    }
                    return;
                }
                if(!s.getLocation().getNamespace().equals("sinistergears"))return;
                System.out.println("SG MUSIC "+s.getLocation()+" "+s.getSource());
                if(turn && s.getSource()==net.minecraft.sounds.SoundSource.MUSIC && s instanceof TickableSoundInstance loop)
                    pass.started(s.getLocation().getPath(),loop);
                if(fugue){
                    String name=s.getLocation().getPath();
                    if(name.equals("crown_reign") && s instanceof TickableSoundInstance loop)reign=loop;
                    if(name.equals("crown_madness") && s instanceof TickableSoundInstance loop)madness=loop;
                    heard.add(name);
                }
            });
            if(fugue || turn)MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,TickEvent.ClientTickEvent.class,e->{
                if(e.phase!=TickEvent.Phase.END)return;
                if(turn)pass.listen(mc,conductor);
                else listenForCut(mc);
            });
        }
        if(fugue || rondo || turn)return;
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
    void order(ServerPlayer p,int decision){
        if(king.voting() && decision!=Gambit.Decision.SKIP)
            king.decide(p,king.round(),king.frame().board.ply,Gambit.Decision.SKIP);
        king.decide(p,king.round(),king.frame().board.ply,decision);
    }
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
    void halfway(ServerPlayer p){
        strike(p,(int)(king.getMaxHealth()*.5f));
        check(king.playing() && king.round()==2,"second board at exactly half maximum HP");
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

    private void hitFrom(Horologist attacker,CourtServant target,int expected){
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS).setBaseValue(0);
        target.invulnerableTime=0;
        float start=target.getHealth();
        target.hurt(attacker.damageSources().mobAttack(attacker),5);
        check(Math.abs(start-target.getHealth()-expected)<.01,"hit "+(start-target.getHealth())+" expected "+expected+" livery "+target.livery());
    }
    private void closeMatch(ServerLevel w,ServerPlayer p,int rev,int early,int late){
        check(king.revivals()==rev && king.chessRating()==early,"revival "+rev+" opening "+king.chessRating());
        king.readAdditionalSaveData(king.saveWithoutId(new CompoundTag()));
        check(king.chessRating()==early && king.revivals()==rev,"king NBT retained "+rev);
        if(rev==1)history("e2e4 b8c6 f1b5 a7a6 b5c6","");
        order(p,Gambit.Decision.OVERTURN);
        if(rev==1){
            var ally=w.getEntitiesOfClass(CourtServant.class,room,e->e.inBattle(king.getUUID()) && e.livery()>0).get(0);
            hitFrom(king,ally,15);
            var other=Gambit.BOSS.get().create(w);
            check(other.chessRating()==700 && other.revivals()==0,"independent king starts at 700");
            hitFrom(other,ally,5);
            var unit=CourtPiece.KNIGHT.type.get().create(w);
            unit.moveTo(origin.add(9,0,9));
            unit.setTrueOwner(p);
            w.addFreshEntity(unit);
            hitFrom(king,unit,5);
            unit.discard();
        }
        halfway(p);
        check(king.chessRating()==late && king.revivals()==rev,"revival "+rev+" endgame "+king.chessRating());
        order(p,Gambit.Decision.OVERTURN);
        strike(p,0);
        relic=king.blockPosition();
        var memory=w.getBlockEntity(relic);
        check(memory instanceof EmptyCrown.Memory && memory.saveWithoutMetadata().getInt("CrownRevivals")==rev,"crown NBT "+rev);
        look(p,Vec3.atBottomCenterOf(relic.south(3)),Vec3.atCenterOf(relic));
    }
    private boolean lineage(ServerLevel w,ServerPlayer p,int tick){
        if(tick<20 || (stage>0 && tick-at<85))return false;
        if(stage==0){
            p.setGameMode(GameType.CREATIVE);
            w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
            p.teleportTo(w,0,231,4,180,0);
            origin=new Vec3(0,231,0);
            room=new AABB(origin,origin).inflate(34);
            for(BlockPos b:BlockPos.betweenClosed(-25,230,-25,25,230,25))
                w.setBlock(b,net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE.defaultBlockState(),2);
            king=Gambit.BOSS.get().create(w);
            king.moveTo(origin.add(0,0,-8));
            w.addFreshEntity(king);
            king.challenge(p,origin);
            closeMatch(w,p,0,700,1500);
            p.setGameMode(GameType.SURVIVAL);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SinisterGears.HEART.get(),8));
            var hit=new BlockHitResult(Vec3.atCenterOf(relic),Direction.UP,relic,false);
            w.getBlockState(relic).use(w,p,InteractionHand.MAIN_HAND,hit);
            check(p.getMainHandItem().getCount()==8 && w.getBlockEntity(relic).saveWithoutMetadata().getInt("CrownRevivals")==0,"busy attempt consumes nothing");
        }else{
            int rev=new int[]{0,1,2,17,25,26}[stage];
            var memory=w.getBlockEntity(relic);
            var saved=memory.saveWithoutMetadata();
            if(stage==1)saved.remove("CrownRevivals"); // 1.9.x
            if(stage==3 || stage==4)saved.putInt("CrownRevivals",rev-1);
            memory.load(saved);
            var hit=new BlockHitResult(Vec3.atCenterOf(relic),Direction.UP,relic,false);
            w.getBlockState(relic).use(w,p,InteractionHand.MAIN_HAND,hit);
            check(p.getMainHandItem().getCount()==8-stage && w.isEmptyBlock(relic),"one heart rekindles socket");
            king=w.getEntitiesOfClass(Horologist.class,room).get(0);
            closeMatch(w,p,rev,new int[]{700,800,900,2400,3200,3200}[stage],new int[]{1500,1600,1700,3200,3200,3200}[stage]);
            if(stage==5)return true;
        }
        at=tick;stage++;
        return false;
    }

    // Chime-only probe. The world, player, board settlement, hits, active
    // shield, projectiles and cooldowns use ordinary server ticks.
    private Verdict pattern;
    private int blocked, volleys;
    private float startHealth;
    private boolean guardRaised;
    private void checkHealth(ServerLevel w){
        check(king.getHealth()==800 && king.getMaxHealth()==800,"standalone 800/800");
        var id=ForgeRegistries.ENTITY_TYPES.getKey(king.getType());
        check(id!=null && id.equals(SinisterGears.id("last_horologist"))
                && king.getType().is(net.minecraft.tags.TagKey.create(
                        net.minecraft.core.registries.Registries.ENTITY_TYPE,
                        new net.minecraft.resources.ResourceLocation("forge","bosses"))),"pack boss tag");
        // Same order as GoetyPunkGameplay.onEntityJoin: multiply the base,
        // refill a previously full mob, THEN set the persistent marker.
        var hp=king.getAttribute(Attributes.MAX_HEALTH);
        hp.setBaseValue(hp.getBaseValue()*2);
        king.setHealth(king.getMaxHealth());
        king.getPersistentData().putBoolean("goetypunk_boss_buffed",true);
        check(hp.getBaseValue()==1600 && king.getMaxHealth()==1600 && king.getHealth()==1600,
                "simulated pack 1600/1600 before save, actual "+king.getHealth()+"/"+king.getMaxHealth());
        var copy=Gambit.BOSS.get().create(w);
        copy.load(king.saveWithoutId(new CompoundTag()));
        for(int i=0;i<2;i++){
            check(copy.getPersistentData().getBoolean("goetypunk_boss_buffed")
                    && copy.getAttributeBaseValue(Attributes.MAX_HEALTH)==1600
                    && copy.getMaxHealth()==1600 && copy.getHealth()==1600-i*140,
                    "scaled base and HP preserved on reload "+i+" at "+copy.getHealth());
            if(i==0){
                copy.setHealth(1460);
                copy.load(copy.saveWithoutId(new CompoundTag()));
            }
        }
    }
    private void checkTroops(ServerLevel w,ServerPlayer p){
        // White takes a knight. Black recaptures the bishop on c6.
        history("e2e4 b8c6 f1b5 a7a6 b5c6 d7c6","");
        order(p,Gambit.Decision.OVERTURN);
        var troops=w.getEntitiesOfClass(CourtServant.class,room,e->e.inBattle(king.getUUID()));
        check(troops.size()==2,"one captured piece per side");
        var white=troops.stream().filter(e->e.livery()>0).findFirst().orElseThrow();
        var black=troops.stream().filter(e->e.livery()<0).findFirst().orElseThrow();
        check(king.isAlliedTo(black) && !king.isAlliedTo(white),"black recruit excluded from targeting");
        hitFrom(king,white,15);
        hitFrom(Gambit.BOSS.get().create(w),white,5);
        var regular=CourtPiece.KNIGHT.type.get().create(w);
        regular.moveTo(origin.add(9,0,9));
        regular.setTrueOwner(p);
        w.addFreshEntity(regular);
        hitFrom(king,regular,5);
        regular.discard();
        white.discard();
        // Keep the black bishop in the path of a real salvo.
        black.setNoAi(true);
        black.moveTo(origin.add(0,0,2));
        first=black;
    }
    private void guardInput(ServerPlayer p){
        // An unattended client releases its use key. On the server only,
        // supply a held shield with six ticks of raise time at contact.
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL,false,
                LivingEntityUseItemEvent.Start.class,e->{
            if(e.getEntity()==p && e.getItem().is(Items.SHIELD) && pattern!=null
                    && pattern.kind==Verdict.SCYTHE)e.setDuration(e.getDuration()-6);
        });
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL,false,
                LivingEvent.LivingTickEvent.class,e->{
            if(e.getEntity()!=king || pattern==null || pattern.kind!=Verdict.SCYTHE)return;
            int age=pattern.age(king.level().getGameTime());
            if(blocked>=pattern.pulses() || age!=pattern.contact(blocked))return;
            p.setYRot(180); p.setXRot(0);
            p.startUsingItem(InteractionHand.MAIN_HAND);
            guardRaised=p.isBlocking() && !p.getCooldowns().isOnCooldown(Items.SHIELD);
            startHealth=p.getHealth();
        });
    }
    private void queue(ServerPlayer p,int kind){
        // Restore a cast at age zero via the ordinary fight save format.
        var here=origin.add(0,0,-8);
        var goal=here.add(0,0,kind==Verdict.SCYTHE?4:13);
        king.moveTo(here.x,here.y,here.z,0,0);
        king.setDeltaMovement(Vec3.ZERO);
        look(p,goal,here.add(0,p.getEyeHeight(),0));
        p.stopUsingItem();
        p.setItemInHand(InteractionHand.MAIN_HAND,kind==Verdict.SCYTHE?new ItemStack(Items.SHIELD):ItemStack.EMPTY);
        p.invulnerableTime=0;
        p.setHealth(p.getMaxHealth());
        startHealth=p.getHealth();
        guardRaised=false;
        blocked=volleys=0;
        var state=king.saveWithoutId(new CompoundTag());
        var v=new CompoundTag();
        v.putInt("Kind",kind);v.putInt("Court",4);
        v.putBoolean("Late",king.round()==2);
        v.putDouble("X",here.x);v.putDouble("Y",here.y);v.putDouble("Z",here.z);
        v.putDouble("A",goal.x);v.putDouble("B",goal.y);v.putDouble("C",goal.z);
        state.put("Verdict",v);state.putInt("Wind",0);
        king.readAdditionalSaveData(state);
        pattern=king.verdict();
        check(pattern!=null && pattern.kind==kind && pattern.form==4 && pattern.late==(king.round()==2)
                && pattern.pulses()==(pattern.late?3:1),"restored attack "+kind+" stage "+king.round());
    }
    private boolean firing(ServerLevel w, ServerPlayer p){
        int age=pattern.age(w.getGameTime());
        if(age==pattern.contact(0)+4)photo="bolts-"+king.round();
        if(volleys<pattern.pulses() && age==pattern.contact(volleys)){
            int expected=pattern.late?16+13*volleys:28;
            var fresh=w.getEntitiesOfClass(CrownBolt.class,room,b->b.getOwner()==king && b.tickCount<=1);
            check(age==expected && fresh.size()==(pattern.late?3:5)
                    && fresh.stream().allMatch(b->b.getDeltaMovement().lengthSqr()>0),
                    "live salvo at "+age+" ticks, "+fresh.size()+" projectiles");
            if(volleys==0)check(p.getHealth()==startHealth,"no instant hit at 13 blocks");
            volleys++;
        }
        if(age<pattern.lastHit()+13)return false;
        check(volleys==pattern.pulses() && p.getHealth()<startHealth,"travelling bolt hit after launch");
        if(first!=null){
            check(first.isAlive() && first.getHealth()==first.getMaxHealth(),"allied bishop unharmed in shot path");
            first.discard();first=null;
        }
        return true;
    }
    private boolean blocking(ServerLevel w,ServerPlayer p){
        if(pattern.age(w.getGameTime())!=pattern.contact(blocked))return false;
        check(guardRaised,"facing the attacker with raised shield at contact "+(blocked+1));
        boolean breaker=pattern.late && blocked==2;
        boolean cooldown=p.getCooldowns().isOnCooldown(Items.SHIELD);
        if(breaker)check(cooldown && !p.isBlocking() && p.getHealth()<startHealth,
                "third blow breaks the guard and deals damage");
        else check(!cooldown && p.getHealth()==startHealth && p.getMainHandItem().getDamageValue()>0,
                "ordinary swing blocked without cooldown");
        guardRaised=false;
        return ++blocked==pattern.pulses();
    }
    private boolean listening;
    private final boolean effects=Boolean.getBoolean("sg.effects");
    private void poseView(ServerPlayer p,int kind){
        queue(p,kind);
        p.removeAllEffects();
        look(p,origin.add(6.7,0,1.8),origin.add(0,2.52,-5.7));
    }
    private boolean effectsRun(ServerLevel w,ServerPlayer p,int tick){
        if(tick>455)throw new AssertionError("effects timeout");
        if(stage==0){
            w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,w.getServer());
            w.setDayTime(13150);
            origin=new Vec3(0,231,0);
            room=new AABB(origin,origin).inflate(34);
            p.teleportTo(w,0,231,5,180,0);
            for(BlockPos b:BlockPos.betweenClosed(-25,230,-25,25,230,25)){
                int parity=Math.floorDiv(b.getX(),5)+Math.floorDiv(b.getZ(),5);
                var tile=(parity&1)==0?net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE:net.minecraft.world.level.block.Blocks.POLISHED_ANDESITE;
                w.setBlock(b,tile.defaultBlockState(),2);
            }
            king=Gambit.BOSS.get().create(w);
            king.moveTo(origin.add(0,0,-8));
            w.addFreshEntity(king);
            king.challenge(p,origin);
            order(p,Gambit.Decision.OVERTURN);
            poseView(p,Verdict.VOLLEY);
            stage=1;
            return false;
        }
        int elapsed=pattern.age(w.getGameTime()), since=elapsed-pattern.hit;
        if(stage==1){
            if(since==4||since==8)photo="quarrels-"+since;
            if(elapsed>=42){poseView(p,Verdict.LANES);stage++;}
        }else if(stage==2){
            if(since==-4||since==3||since==9)photo="ray-"+since;
            if(since>=15){poseView(p,Verdict.SCYTHE);stage++;}
        }else if(stage==3){
            if(since==2||since==5||since==8)photo="impact-"+since;
            if(since>=17){
                halfway(p);
                order(p,Gambit.Decision.OVERTURN);
                poseView(p,Verdict.VOLLEY);
                stage++;
            }
        }else if(stage==4){
            if(since==7||since==20||since==32)photo="red-"+since;
            if(elapsed>=56){poseView(p,Verdict.LANES);stage++;}
        }else if(stage==5){
            if(since==3||since==14||since==25)photo="heat-"+since;
            if(elapsed>47){strike(p,0);stage++;at=tick;}
        }else if(tick-at>=24)return true;
        return false;
    }
    private boolean chime(ServerLevel w,ServerPlayer p,int tick){
        if(effects)return tick>=85 && effectsRun(w,p,tick);
        if(tick>650)throw new AssertionError("chime timeout at stage "+stage);
        if(tick<85)return false;
        switch(stage){
            case 0 -> {
                w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
                p.setGameMode(GameType.SURVIVAL);
                p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(300);
                p.setHealth(300);
                origin=new Vec3(0,231,0);
                room=new AABB(origin,origin).inflate(34);
                p.teleportTo(w,0,231,5,180,0);
                for(BlockPos b:BlockPos.betweenClosed(-25,230,-25,25,230,25))
                    w.setBlock(b,net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE.defaultBlockState(),2);
                king=Gambit.BOSS.get().create(w);
                king.moveTo(origin.add(0,0,-8));
                w.addFreshEntity(king);
                checkHealth(w);
                king.challenge(p,origin);
                checkTroops(w,p);
                guardInput(p);
                queue(p,Verdict.VOLLEY);
            }
            case 1 -> {
                if(pattern.kind==Verdict.VOLLEY){
                    if(!firing(w,p))return false;
                    queue(p,Verdict.LANES);
                    look(p,origin.add(1.95,0,5),origin.add(0,1.5,-4));
                    return false;
                }
                int t=pattern.age(w.getGameTime())-pattern.hit;
                if(t==-6)photo="beam-charge";
                if(t==3)photo="beam-hit";
                if(t==10)photo="beam-char";
                if(t<14)return false;
                var lane=pattern.wave(0).get(1);
                check(lane.width()==.93 && lane.contains(lane.at().add(.929,0,0))
                        && !lane.contains(lane.at().add(.931,0,0)),"beam half width and outer edge");
                check(p.getHealth()==startHealth,"safe between beams");
                queue(p,Verdict.SCYTHE);
            }
            case 2 -> {
                if(pattern.age(w.getGameTime())==pattern.hit+4)photo="heave";
                if(!blocking(w,p))return false;
                pattern=null;
                p.stopUsingItem();
                halfway(p);
                order(p,Gambit.Decision.OVERTURN);
                queue(p,Verdict.VOLLEY);
            }
            case 3 -> {if(!firing(w,p))return false;queue(p,Verdict.SCYTHE);}
            case 4 -> {
                if(!blocking(w,p))return false;
                pattern=null;
                strike(p,0);
            }
            case 5 -> {
                // The player can tick immediately before or after the attack.
                if(tick-at==98)check(p.getCooldowns().isOnCooldown(Items.SHIELD),"shield locked through tick 98");
                if(tick-at<100)return false;
                check(!p.getCooldowns().isOnCooldown(Items.SHIELD),"shield ready by tick 100");
                return true;
            }
        }
        at=tick;stage++;
        return false;
    }
    // Audio-only run. Observe actual client sounds after the score's tick,
    // comparing the same client's synced boss rather than the server's clock.
    private final boolean fugue=Boolean.getBoolean("sg.fugue");
    private final List<String> heard=new java.util.concurrent.CopyOnWriteArrayList<>();
    private volatile TickableSoundInstance reign,madness;
    private volatile int conductor=-1,quietTicks,boardTicks,duelTicks;
    private volatile String badCut;
    private void listenForCut(Minecraft mc){
        if(mc.level==null || conductor<0 || !(mc.level.getEntity(conductor) instanceof Horologist h)
                || h.round()!=2 || badCut!=null)return;
        if(h.playing() && Float.isFinite(h.entrance(0))){
            if(reign==null || !reign.isStopped())badCut="opening still playing at intermission tick "+quietTicks;
            if(madness!=null)badCut="second score during entrance at tick "+quietTicks;
            quietTicks++;
        }else if(madness!=null && !madness.isStopped() && mc.getSoundManager().isActive(madness)){
            if(h.playing() && mc.screen instanceof ClockScreen)boardTicks++;
            if(!h.playing())duelTicks++;
        }
    }
    private boolean fugue(ServerLevel w,ServerPlayer p,int tick){
        if(tick<85)return false;
        if(badCut!=null)throw new AssertionError(badCut);
        if(tick>615)throw new AssertionError("audio timeout stage "+stage+" heard "+heard
                +" quiet "+quietTicks+" board "+boardTicks+" duel "+duelTicks);
        switch(stage){
            case 0 -> {
                w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
                p.setGameMode(GameType.CREATIVE);
                origin=new Vec3(0,231,0);
                p.teleportTo(w,0,231,5,180,0);
                for(BlockPos b:BlockPos.betweenClosed(-18,230,-18,18,230,18))
                    w.setBlock(b,net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE.defaultBlockState(),2);
                king=Gambit.BOSS.get().create(w);
                king.moveTo(origin.add(0,0,-8));
                w.addFreshEntity(king);
                conductor=king.getId();
                king.challenge(p,origin);
                order(p,Gambit.Decision.OVERTURN);
            }
            case 1 -> {
                if(reign==null || tick-at<25)return false;
                check(Collections.frequency(heard,"crown_reign")==1,"first combat loop");
                for(int i=0;i<40 && king.round()==1;i++)king.setHealth(king.getHealth()-20);
                check(king.round()==2 && king.playing(),"entered half-health procession");
            }
            case 2 -> {
                if(boardTicks<5)return false;
                check(quietTicks>=20,"first loop stopped throughout procession for "+quietTicks+" client ticks");
                check(king.frame().active() && Collections.frequency(heard,"crown_madness")==1,
                        "second loop active in playable chess UI");
                order(p,king.frame().board.find("e2e4"));
            }
            case 3 -> {
                if(king.frame().move!=0)return false;
                check(king.frame().board.ply==1,"ordinary move landed");
                // Supply the opponent's legal reply before the AI can think.
                history("e2e4 d7d5","");
            }
            case 4 -> {
                if(tick-at<5)return false;
                order(p,king.frame().board.find("e4d5"));
            }
            case 5 -> {
                if(king.frame().move!=0)return false;
                check(king.frame().board.ply==3 && king.frame().prizes.length==1,"melee capture landed");
                order(p,Gambit.Decision.OVERTURN);
            }
            case 6 -> {
                if(duelTicks<10)return false;
                var cues=heard.stream().filter(s->s.startsWith("counterking.")).toList();
                check(cues.equals(List.of("counterking.move","counterking.land","counterking.move",
                        "counterking.strike","counterking.shatter","counterking.land")),"ordered chess cues "+cues);
                check(Collections.frequency(heard,"crown_madness")==1,"second loop continues into combat without restart");
                return true;
            }
        }
        at=tick;stage++;
        return false;
    }
    private final boolean rondo=Boolean.getBoolean("sg.rondo");
    private static final String LASER="sinistergears:crown_laser", BREAK="minecraft:item.shield.break";
    private boolean rondo(ServerLevel w,ServerPlayer p,int tick){
        if(tick<85)return false;
        if(tick>315)throw new AssertionError("rondo timeout stage "+stage+" heard "+heard);
        switch(stage){
            case 0 -> {
                w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
                p.setGameMode(GameType.SURVIVAL);
                p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(300);
                origin=new Vec3(0,231,0);
                p.teleportTo(w,0,231,5,180,0);
                for(BlockPos b:BlockPos.betweenClosed(-18,230,-18,18,230,18))
                    w.setBlock(b,net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE.defaultBlockState(),2);
                king=Gambit.BOSS.get().create(w);
                king.moveTo(origin.add(0,0,-8));
                w.addFreshEntity(king);
                king.challenge(p,origin);
                order(p,Gambit.Decision.OVERTURN);
                guardInput(p);
                queue(p,Verdict.LANES);
                p.removeAllEffects();
            }
            case 1 -> {
                if(pattern.age(w.getGameTime())!=pattern.contact(0))return false;
                check(p.getHealth()<startHealth,"live laser hit on centre line");
            }
            case 2 -> {
                if(tick-at<8)return false;
                check(heard.equals(List.of(LASER)),"one laser sound on contact "+heard);
                for(int i=0;i<40 && king.round()==1;i++)king.setHealth(king.getHealth()-20);
                order(p,Gambit.Decision.OVERTURN);
                queue(p,Verdict.SCYTHE);
                p.removeAllEffects();
            }
            case 3 -> {
                if(!blocking(w,p)){
                    if(heard.size()!=1)throw new AssertionError("premature shield sound "+heard);
                    return false;
                }
                pattern=null;
            }
            case 4 -> {
                if(tick-at<14)return false;
                check(heard.equals(List.of(LASER,BREAK)),"one vanilla shield break, no extra splinter "+heard);
                return true;
            }
        }
        at=tick;stage++;
        return false;
    }
    private final boolean turn=Boolean.getBoolean("sg.turn");
    private volatile TurnPass pass=new TurnPass(false);
    private CompoundTag firstReign;

    // Sample at LOWEST in the same client tick as RoyalScore. The test only
    // consults the animation clock and sound events, not RoyalScore internals.
    private static final class TurnPass {
        final boolean skip;
        final List<String> cues=new java.util.concurrent.CopyOnWriteArrayList<>();
        volatile TickableSoundInstance opening,change,second;
        volatile int quiet,turning,walking,mustering,ready;
        volatile boolean clicked;
        volatile String problem;
        TurnPass(boolean skip){this.skip=skip;}
        void started(String cue,TickableSoundInstance loop){
            cues.add(cue);
            switch(cue){
                case "crown_reign" -> opening=loop;
                case "crown_turn" -> change=loop;
                case "crown_madness" -> second=loop;
            }
        }
        void listen(Minecraft mc,int id){
            if(problem!=null || opening==null || mc.level==null || id<0 ||
                    !(mc.level.getEntity(id) instanceof Horologist h) || h.round()!=2 || !h.playing())return;
            // entrance(0) clamps the six lead-in ticks to zero. A one-tick
            // sample distinguishes lead-in from frame zero of change.
            float t=h.entrance(1);
            if(!opening.isStopped())problem="opening not cut immediately";
            else if(t==0){
                if(change!=null || second!=null)problem="music before animation";
                quiet++;
            }else if(Float.isFinite(t)){
                if(change==null || change.isStopped())problem="missing turn loop at animation tick "+(t-1);
                else if(second!=null)problem="second music before end of animation";
                else if(turning>1 && !mc.getSoundManager().isActive(change))problem="inactive turn music at "+(t-1);
                else if(h.procession(0)<0){
                    if(turning++==0)System.out.println("SG TURN first animation tick "+(t-1));
                }else if(h.muster(0)<0)walking++;
                else mustering++;
                if(skip && !clicked && turning>=9 && mc.screen instanceof ClockScreen screen && screen.royalReveal()){
                    // Send the same skip request as a real right-click in this UI.
                    clicked=mc.screen.mouseClicked(0,0,1);
                    if(!clicked)problem="board refused skip";
                }
            }else if(change==null || !change.isStopped() || second==null || second.isStopped()){
                problem="turn loop did not hand off on first playable tick";
            }else if(mc.screen instanceof ClockScreen screen && !screen.royalReveal()
                    && h.frame().active() && mc.getSoundManager().isActive(second))ready++;
        }
    }

    private boolean turn(ServerLevel w,ServerPlayer p,int tick){
        if(tick<85)return false;
        var run=pass;
        if(run.problem!=null)throw new AssertionError(run.problem+" "+run.cues);
        if(tick>615)throw new AssertionError("turn timeout "+stage+" skip="+run.skip+" "+run.cues);
        if(stage==0){
            w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
            p.setGameMode(GameType.CREATIVE);
            origin=new Vec3(0,231,0);
            p.teleportTo(w,0,231,5,180,0);
            for(BlockPos b:BlockPos.betweenClosed(-18,230,-18,18,230,18))
                w.setBlock(b,net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE.defaultBlockState(),2);
            king=Gambit.BOSS.get().create(w);
            king.moveTo(origin.add(0,0,-8));
            w.addFreshEntity(king);
            conductor=king.getId();
            king.challenge(p,origin);
            order(p,Gambit.Decision.OVERTURN);
            firstReign=king.saveWithoutId(new CompoundTag());
            stage=1;at=tick;
        }else if(stage==1){
            if(run.opening==null || tick-at<25)return false;
            check(!run.opening.isStopped(),"first loop playing before half health, skip="+run.skip);
            for(int i=0;i<40 && king.round()==1;i++)king.setHealth(king.getHealth()-20);
            check(king.round()==2 && king.playing(),"live half-health transition");
            stage=2;
        }else if(run.ready>=5){
            check(run.quiet>0,"opening cut; quiet lead-in ticks "+run.quiet);
            check(run.cues.equals(List.of("crown_reign","crown_turn","crown_madness")),
                    "single music handoff on playable tick "+run.cues);
            if(run.skip){
                check(run.clicked && run.turning>=9 && run.mustering==0,"right-click skipped animation after "+run.turning+" ticks");
                return true;
            }
            check(run.turning>0 && run.mustering>=50,"continuous turn music, flip "+run.turning+
                    " walk "+run.walking+" muster "+run.mustering+" client ticks");
            // Restore the same pre-transition combat snapshot for the skip case.
            order(p,Gambit.Decision.OVERTURN);
            pass=new TurnPass(true);
            king.readAdditionalSaveData(firstReign.copy());
            stage=1;at=tick;
        }
        return false;
    }
    boolean step(ServerLevel w,ServerPlayer p,int tick){
        if(Boolean.getBoolean("sg.salvage"))return FactoryLootTest.step(w,p,tick);
        if(signet!=null)return signet.step(w,p,tick);
        if(watch!=null)return watch.step(w,p,tick);
        if(zoom!=null)return zoom.step(w,p,tick);
        if(vigil!=null)return vigil.step(w,p,tick);
        if(turn)return turn(w,p,tick);
        if(rondo)return rondo(w,p,tick);
        if(fugue)return fugue(w,p,tick);
        if(Boolean.getBoolean("sg.chime"))return chime(w,p,tick);
        if(Boolean.getBoolean("sg.lineage"))return lineage(w,p,tick);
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
                    halfway(p);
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
                halfway(p);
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
                check(items.stream().noneMatch(i->i.getItem().is(Gambit.WATCH.get())) &&
                      items.stream().anyMatch(i->i.getItem().is(Gambit.SIGNET.get())),"signet without a watch");
                for(var role:new CourtPiece[]{CourtPiece.KING,CourtPiece.QUEEN}){
                    int copies=items.stream().map(ItemEntity::getItem).filter(s->s.is(CourtBlueprint.of(role)))
                            .mapToInt(ItemStack::getCount).sum();
                    check(copies==1,"one guaranteed blueprint for "+role);
                }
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
                halfway(p);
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
                strike(p,(int)(king.getMaxHealth()*.8f));
                look(p,court.world(1,0,-.8),king.position().add(0,3.8,0));
            }
            case 33 -> {
                if(n<52)return false;
                photo="ivory";
            }
            case 34 -> {
                if(n<10)return false;
                halfway(p);
            }
            case 35 -> {
                if(n<35)return false;
                order(p,Gambit.Decision.OVERTURN);
                strike(p,(int)(king.getMaxHealth()*.35f));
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
                check(p.distanceToSqr(before)<.01 && unit.distanceToSqr(dest)<.01 && !p.getCooldowns().isOnCooldown(Gambit.SIGNET.get()) && !swap.getResult().consumesAction(),"mark alone cannot exchange two legal squares");
                return true;
            }
        }
        at=tick;stage++;
        return false;
    }
}
