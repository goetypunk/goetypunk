package dev.sgtest;

import com.Polarice3.Goety.config.MobsConfig;
import com.mojang.authlib.GameProfile;
import dev.sinistergears.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static dev.sgtest.SepulchreTest.check;

/** Disposable client and integrated server. The witness exists for one server
 * tick, has a distinct ServerPlayer identity, and opens no network socket. */
final class VigilTest {
    private final Vec3 centre=new Vec3(0,231,0);
    private final Map<BlockPos,BlockState> floor=new HashMap<>();
    private final AtomicInteger saved=new AtomicInteger();
    private Horologist king;
    private int stage,at;
    private volatile int actor=-1;
    private boolean listening,requested;
    private int captured;

    void client(Minecraft mc){
        if(!listening){
            listening=true;
            MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,TickEvent.RenderTickEvent.class,e->{
                if(e.phase==TickEvent.Phase.END)capture(mc,e.renderTickTime);
            });
        }
        if(mc.level==null || mc.player==null)return;
        mc.options.hideGui=true;
        if(!requested && actor>=0 && mc.level.getEntity(actor) instanceof Horologist h &&
                h.round()==2 && h.voting() && mc.screen instanceof ClockScreen){
            requested=mc.screen.mouseClicked(0,0,1);
            if(requested)System.out.println("SG VIGIL client requested skip via right click");
        }
    }

    private void capture(Minecraft mc,float partial){
        if(mc.level==null || actor<0 || mc.screen!=null || !(mc.level.getEntity(actor) instanceof Horologist h))return;
        Verdict v=h.verdict();
        if(v==null)return;
        int bit=v.kind==Verdict.SCYTHE?1:v.kind==Verdict.FORK?2:0;
        if(bit==0 || (captured & bit)!=0)return;
        float since=v.age(mc.level.getGameTime())+partial-v.contact(0);
        if(since<(bit==1?6:8) || since>=13)return;
        captured|=bit;
        String file=bit==1?"vigil-cleave.png":"vigil-stomp.png";
        Screenshot.grab(mc.gameDirectory,file,mc.getMainRenderTarget(),message->{
            if(new java.io.File(mc.gameDirectory,"screenshots/"+file).isFile()){
                saved.getAndUpdate(flags->flags|bit);
                System.out.println("SG CRYPT PHOTO "+file+" impact +"+since);
            }else System.out.println("SG VIGIL screenshot failed "+message.getString());
        });
    }

    private void order(ServerPlayer p,int move){
        king.decide(p,king.round(),king.frame().board.ply,move);
    }

    private void ballot(ServerLevel w,ServerPlayer p){
        ServerPlayer witness=null;
        try{
            if(!Boolean.getBoolean("sg.vigilSolo")){
                witness=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.randomUUID(),"CourtWitness"));
                new ServerGamePacketListenerImpl(w.getServer(),new Connection(PacketFlow.SERVERBOUND),witness);
                witness.setPos(centre.add(6,0,3));
                p.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(witness)));
                w.addNewPlayer(witness);
                check(w.players().contains(witness) && w.getPlayerByUUID(witness.getUUID())==witness,
                        "independent second ServerPlayer present in the arena");
            }
            king.challenge(p,centre);
            int move=king.frame().board.find("e2e4");
            order(p,move);
            order(p,Gambit.Decision.OVERTURN);
            check(king.voting() && king.frame().active(),"entrance rejects moves and overturn");
            if(witness!=null){
                check(king.mayView(witness) && !witness.isSpectator(),"witness has voting rights");
                order(p,Gambit.Decision.SKIP);
                order(p,Gambit.Decision.SKIP);
                check(king.voting(),"one of two votes and duplicate cannot skip");
                order(witness,Gambit.Decision.SKIP);
                check(!king.voting() && king.playing(),"two distinct votes unlock chess");
                order(witness,move);
                order(witness,Gambit.Decision.OVERTURN);
                check(king.playing() && king.frame().active(),"witness cannot move or overturn");
                witness.setPos(centre.add(41,0,0));
                check(!king.mayView(witness),"observer outside portable arena excluded");
            }else order(p,Gambit.Decision.SKIP);
            order(p,Gambit.Decision.OVERTURN);
            check(!king.playing(),"challenger can overturn after skip");
        }finally{
            if(witness!=null){
                if(w.players().contains(witness))w.removePlayerImmediately(witness,Entity.RemovalReason.DISCARDED);
                p.connection.send(new ClientboundPlayerInfoRemovePacket(List.of(witness.getUUID())));
            }
        }
    }

    private void prepare(ServerLevel w,ServerPlayer p){
        w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
        w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,w.getServer());
        w.setDayTime(12330);
        p.setGameMode(GameType.CREATIVE);
        p.teleportTo(w,0,227,23,180,0);
        check(SunkenCourt.build(p,true)==1,"staged physical chess floor");
        for(var pos:BlockPos.betweenClosed(-12,230,-20,12,230,4))
            floor.put(pos.immutable(),w.getBlockState(pos));
        p.teleportTo(w,0,231,6,180,0);
        king=Gambit.BOSS.get().create(w);
        king.moveTo(centre.add(0,0,-8));
        w.addFreshEntity(king);
        actor=king.getId();
        ballot(w,p);
        p.removeAllEffects();
        check(MobsConfig.BossInvulnerabilityTime.get()==15,"Goety boss interval is 15 ticks");
    }

    private void cast(ServerPlayer p,int kind){
        boolean vertical=kind==Verdict.SCYTHE;
        Vec3 here=centre.add(0,0,-8),goal=here.add(0,0,5);
        king.moveTo(here.x,here.y,here.z,0,0);
        king.setDeltaMovement(Vec3.ZERO);
        Vec3 cam=centre.add(vertical?6.7:8.6,vertical?2.45:3.35,vertical?1.5:2.1);
        Vec3 dir=here.add(0,vertical?2.38:2.04,vertical?2.5:.65).subtract(cam.add(0,p.getEyeHeight(),0));
        p.getAbilities().flying=true;
        p.onUpdateAbilities();
        p.teleportTo(p.serverLevel(),cam.x,cam.y,cam.z,(float)Math.toDegrees(Math.atan2(-dir.x,dir.z)),
                -(float)Math.toDegrees(Math.atan2(dir.y,dir.horizontalDistance())));
        p.setDeltaMovement(Vec3.ZERO);
        CompoundTag state=king.saveWithoutId(new CompoundTag()),attack=new CompoundTag();
        attack.putInt("Kind",kind);attack.putInt("Court",4);
        attack.putDouble("X",here.x);attack.putDouble("Y",here.y);attack.putDouble("Z",here.z);
        attack.putDouble("A",goal.x);attack.putDouble("B",goal.y);attack.putDouble("C",goal.z);
        state.put("Verdict",attack);state.putInt("Wind",0);
        king.readAdditionalSaveData(state);
    }

    boolean step(ServerLevel w,ServerPlayer p,int tick){
        if(tick<85)return false;
        if(tick>400)throw new AssertionError("vigil timeout stage "+stage+" saved photos "+saved.get());
        int elapsed=tick-at;
        switch(stage){
            case 0 -> prepare(w,p);
            case 1 -> {
                if(elapsed<1)return false;
                int gap=elapsed-1;
                float before=king.getHealth();
                boolean hit=king.hurt(p.damageSources().playerAttack(p),gap==5?60:12);
                boolean expected=gap==0 || gap==8;
                if(expected!=hit || expected!=(king.getHealth()<before))
                    throw new AssertionError("hit +"+gap+" accepted="+hit+" hp "+before+" to "+king.getHealth());
                if(gap<8)return false;
                check(true,"hits at 0 and 8 only; ticks 1-7 blocked including stronger hit at 5");
                cast(p,Verdict.SCYTHE);
            }
            case 2 -> {
                if(elapsed<52)return false;
                cast(p,Verdict.FORK);
            }
            case 3 -> {
                if(elapsed<58)return false;
                check(floor.entrySet().stream().allMatch(e->w.getBlockState(e.getKey())==e.getValue()),
                        "all 625 sampled floor blocks unchanged");
                var room=new AABB(centre,centre).inflate(23,9,23);
                check(w.getEntitiesOfClass(FallingBlockEntity.class,room).isEmpty()
                        && w.getEntitiesOfClass(ItemEntity.class,room).isEmpty(),"no real falling blocks or items");
                for(int i=0;i<40 && king.round()==1;i++)king.setHealth(king.getHealth()-20);
                check(king.round()==2 && king.voting(),"half-health transition requires another vote");
            }
            case 4 -> {
                if(king.voting() || saved.get()!=3)return false;
                check(elapsed<75 && king.playing() && king.frame().active(),"single client network vote skipped second entrance");
                return true;
            }
        }
        at=tick;stage++;
        return false;
    }
}
