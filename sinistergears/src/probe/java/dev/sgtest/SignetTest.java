package dev.sgtest;

import com.Polarice3.Goety.utils.SEHelper;
import com.mojang.authlib.GameProfile;
import dev.sinistergears.FocusItems;
import dev.sinistergears.Gambit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static dev.sgtest.SepulchreTest.check;

/** An empty stone floor with no court, summons or boss. Expected hits come from
 * the public item contract, independently of Verdict and its targeting code. */
final class SignetTest {
    private static final InteractionHand HAND=InteractionHand.MAIN_HAND;
    private static final Vec3 ORIGIN=new Vec3(.5,231,.5);
    private record Hit(long age,float amount){}
    private record Witness(String name,LivingEntity mob,int pattern,List<Hit> hits){}
    private final List<Witness> witnesses=new ArrayList<>();
    private final List<ServerPlayer> guests=new ArrayList<>();
    private boolean originalPvp;
    private volatile boolean tooltips;
    private volatile Throwable failure;
    private volatile long cast=-1;
    private final AtomicInteger saved=new AtomicInteger();
    private int captured;

    void client(Minecraft mc){
        if(tooltips || failure!=null || mc.level==null || mc.player==null || mc.player.tickCount<15)return;
        try{
            for(var item:List.of(Gambit.SIGNET.get(),FocusItems.CORVID_FOCUS.get(),FocusItems.FLYWHEEL_FOCUS.get(),
                    FocusItems.POLARITY_FOCUS.get())){
                var lines=new ItemStack(item).getTooltipLines(mc.player,TooltipFlag.NORMAL);
                var text=lines.stream().map(line->line.getString()).toList();
                System.out.println("SG SIGNET TOOLTIP "+item.getDescriptionId()+" "+text);
                check(!text.isEmpty() && text.stream().noneMatch(s->s.contains(".sinistergears.")),
                        "localized tooltip "+item.getDescriptionId()+" lines="+text.size());
            }
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,TickEvent.RenderTickEvent.class,e->{
                if(e.phase==TickEvent.Phase.END)capture(mc);
            });
            tooltips=true;
        }catch(Throwable problem){failure=problem;}
    }

    private void capture(Minecraft mc){
        if(cast<0 || mc.level==null || mc.player==null || mc.screen!=null)return;
        mc.options.hideGui=true;
        long age=mc.level.getGameTime()-cast;
        int bit=age>=26 && age<=33?1:age>=46 && age<=53?2:0;
        if(bit==0 || (captured&bit)!=0)return;
        captured|=bit;
        String file=bit==1?"signet-diagonal.png":"signet-cross.png";
        Screenshot.grab(mc.gameDirectory,file,mc.getMainRenderTarget(),message->{
            if(new java.io.File(mc.gameDirectory,"screenshots/"+file).isFile()){
                saved.getAndUpdate(flags->flags|bit);
                System.out.println("SG CRYPT PHOTO "+file+" age "+age);
            }else System.out.println("SG SIGNET screenshot failed "+message.getString());
        });
    }

    private Mob place(ServerLevel w,EntityType<? extends Mob> type,String name,double x,double z,int pattern){
        var mob=type.create(w);
        mob.moveTo(ORIGIN.add(x,0,z));
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.setHealth(100);
        if(!w.addFreshEntity(mob))throw new AssertionError("spawn "+name);
        witnesses.add(new Witness(name,mob,pattern,new ArrayList<>()));
        return mob;
    }

    private static boolean use(ServerPlayer p){
        return p.gameMode.useItem(p,p.serverLevel(),p.getItemInHand(HAND),HAND).consumesAction();
    }

    private void join(ServerLevel w,ServerPlayer host,String name,double x){
        var guest=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.randomUUID(),name));
        new ServerGamePacketListenerImpl(w.getServer(),new Connection(PacketFlow.SERVERBOUND),guest);
        guest.setPos(ORIGIN.add(x,0,0));
        host.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(guest)));
        w.addNewPlayer(guest);
        guests.add(guest);
        guest.setGameMode(GameType.SURVIVAL);
        guest.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        guest.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        guest.setHealth(100);
    }

    private void leave(ServerLevel w,ServerPlayer host){
        if(guests.isEmpty())return;
        if(guests.size()>1 && SEHelper.isAlly(host,guests.get(1)))SEHelper.removeAllyEntity(host,guests.get(1));
        for(var guest:guests)
            if(w.players().contains(guest))w.removePlayerImmediately(guest,Entity.RemovalReason.DISCARDED);
        host.connection.send(new ClientboundPlayerInfoRemovePacket(guests.stream().map(Entity::getUUID).toList()));
        w.getServer().setPvpAllowed(originalPvp);
        guests.clear();
    }

    private void begin(ServerLevel w,ServerPlayer p){
        // No victim in the cast ray and no external target supplied.
        p.setYRot(0);p.setXRot(-68);
        check(p.pick(32,1,false).getType()==HitResult.Type.MISS && p.position().distanceToSqr(ORIGIN)<.001
                && use(p),"empty-sky cast at the player's feet without a court or servants");
        cast=w.getGameTime();
        var item=Gambit.SIGNET.get();
        var clock=p.getCooldowns();
        check(clock.isOnCooldown(item) && clock.getCooldownPercent(item,499)>0
                && clock.getCooldownPercent(item,500)==0 && !use(p),"25-second cooldown prevents recast");
        p.move(MoverType.SELF,new Vec3(1,0,0));
        check(p.getX()>ORIGIN.x+.9,"caster can walk away before the first beat");
        // Keep the survival player far from the origin with a view of both patterns.
        p.getAbilities().mayfly=true;
        p.getAbilities().flying=true;
        p.onUpdateAbilities();
        p.teleportTo(w,ORIGIN.x,ORIGIN.y+13,ORIGIN.z+11,180,51);
        place(w,EntityType.CREEPER,"center",0,0,3);
        place(w,EntityType.CREEPER,"diagonal NE",6,-6,1);
        place(w,EntityType.CREEPER,"diagonal NW",-3,-3,1);
        place(w,EntityType.CREEPER,"diagonal SW",-6,6,1);
        place(w,EntityType.CREEPER,"diagonal SE",3,3,1);
        place(w,EntityType.CREEPER,"row outer edge",7.35,0,2);
        place(w,EntityType.CREEPER,"column",0,-6,2);
        place(w,EntityType.CREEPER,"between lines",6,-3,0);
        place(w,EntityType.CREEPER,"outside 15-block footprint",-7.7,0,0);
        place(w,EntityType.COW,"cow in file",0,3,2);
        place(w,EntityType.PIG,"pig on diagonal",3,-3,1);
        var pet=(net.minecraft.world.entity.animal.Cat)place(w,EntityType.CAT,"owned cat in file",0,6,0);
        pet.tame(p);
        pet.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        pet.setHealth(100);
        var cow=place(w,EntityType.COW,"teammate cow in rank",-6,0,0);
        var ally=place(w,EntityType.CREEPER,"allied hostile",-3,3,0);
        var board=w.getScoreboard();
        var team=board.addPlayerTeam("royal_witness");
        board.addPlayerToTeam(p.getScoreboardName(),team);
        board.addPlayerToTeam(ally.getScoreboardName(),team);
        board.addPlayerToTeam(cow.getScoreboardName(),team);
        check(p.isAlliedTo(ally),"scoreboard ally placed in a diagonal tile");
        var teammate=guests.get(0);
        var friend=guests.get(1);
        var stranger=guests.get(2);
        team.setAllowFriendlyFire(true);
        board.addPlayerToTeam(teammate.getScoreboardName(),team);
        check(p.isAlliedTo(teammate) && team.isAllowFriendlyFire() && w.getServer().isPvpAllowed(),
                "team permits friendly fire, PvP enabled");
        // ServerPlayer.tick has already counted down the 60-tick spawn shield.
        // Prove all three (including the teammate) can take ordinary PvP damage
        // before adding the Goety exemption and installing the attack recorder.
        for(var guest:guests){
            check(guest.invulnerableTime<=0 && guest.hurt(p.damageSources().playerAttack(p),1)
                    && guest.getHealth()==99,"ordinary PvP hit after spawn protection: "+guest.getScoreboardName());
            guest.setHealth(100);
            guest.invulnerableTime=0;
            guest.setDeltaMovement(Vec3.ZERO);
        }
        check(!p.isAlliedTo(friend) && SEHelper.addAllyEntity(p,friend) && SEHelper.isAlly(p,friend)
                && !SEHelper.isAlly(friend,p),"caster alone registered the friend in Goety");
        check(!p.isAlliedTo(stranger) && !SEHelper.isAlly(p,stranger),"stranger has no team or Goety entry");
        witnesses.add(new Witness("same-team player",teammate,0,new ArrayList<>()));
        witnesses.add(new Witness("Goety friend",friend,0,new ArrayList<>()));
        witnesses.add(new Witness("stranger in rank",stranger,2,new ArrayList<>()));
        // Record attempts as well as health. Vanilla invulnerability frames
        // alone could otherwise disguise a duplicate center-square attack.
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST,true,LivingAttackEvent.class,event->{
            if(event.getEntity().level()!=w)return;
            for(var witness:witnesses)if(event.getEntity()==witness.mob)
                witness.hits.add(new Hit(w.getGameTime()-cast,event.getAmount()));
        });
    }

    private void verify(long age){
        for(var witness:witnesses){
            var expected=new ArrayList<Hit>();
            if(age>=24 && (witness.pattern&1)!=0)expected.add(new Hit(24,20));
            if(age>=44 && (witness.pattern&2)!=0)expected.add(new Hit(44,24));
            float hp=100;
            for(var hit:expected)hp-=hit.amount;
            if(!expected.equals(witness.hits) || Math.abs(witness.mob.getHealth()-hp)>.01)
                throw new AssertionError(witness.name+" age "+age+" expected "+expected+" hp "+hp
                        +" got "+witness.hits+" hp "+witness.mob.getHealth());
        }
        System.out.println("SG CRYPT PASS fixed 5x5 signet footprint age "+age+
                " center "+witnesses.get(0).hits+" with pig, cow, owned cat, team and boundary controls");
        if(age==45)System.out.println("SG CRYPT PASS player HP after cross, teammate "+guests.get(0).getHealth()
                +" Goety friend "+guests.get(1).getHealth()+" stranger "+guests.get(2).getHealth());
    }

    boolean step(ServerLevel w,ServerPlayer p,int tick){
        try{
            boolean done=advance(w,p,tick);
            if(done)leave(w,p);
            return done;
        }catch(RuntimeException | Error problem){
            leave(w,p);
            throw problem;
        }
    }

    private boolean advance(ServerLevel w,ServerPlayer p,int tick){
        if(failure!=null)throw new AssertionError("client tooltip "+failure,failure);
        if(tick>290)throw new AssertionError("signet timeout, tooltips="+tooltips);
        if(tick==85){
            w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
            w.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,w.getServer());
            w.setDayTime(6000);
            p.setGameMode(GameType.SURVIVAL);
            for(var pos:BlockPos.betweenClosed(-21,230,-20,21,230,25))
                w.setBlock(pos,Blocks.POLISHED_BLACKSTONE.defaultBlockState(),2);
            p.teleportTo(w,ORIGIN.x,ORIGIN.y,ORIGIN.z,0,0);
            p.setDeltaMovement(Vec3.ZERO);
            p.fallDistance=0;
            p.setItemInHand(HAND,new ItemStack(Gambit.SIGNET.get()));
            originalPvp=w.getServer().isPvpAllowed();
            w.getServer().setPvpAllowed(true);
            join(w,p,"SealTeammate",-3);
            join(w,p,"SealFriend",3);
            join(w,p,"SealStranger",5.5);
        }
        if(cast<0){
            if(tick>=155 && tooltips && p.onGround())begin(w,p);
            return false;
        }
        long age=w.getGameTime()-cast;
        if(age==23 || age==25 || age==43 || age==45 || age==59){
            check(p.position().horizontalDistanceSqr()>85,"caster has left the original square");
            verify(age);
        }
        if(age<60 || saved.get()!=3 && age<78)return false;
        if(saved.get()!=3)System.out.println("SG SIGNET optional screenshots saved mask "+saved.get());
        return true;
    }
}
