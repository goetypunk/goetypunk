package dev.sgtest;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import dev.sinistergears.*;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.UUID;

import static dev.sgtest.SepulchreTest.check;

/** The connected human-facing client is the observer. The challenger exists
 * locally in this disposable integrated server, without a second game login. */
final class WatchTest {
    private final Vec3 centre=new Vec3(0,218,-23);
    private final AABB room=new AABB(centre,centre).inflate(45);
    private Horologist king;
    private ServerPlayer challenger;
    private CourtServant soldier;
    private int stage,at,frame;
    private volatile int host=-1,white=-1,recruit=-1;
    private volatile boolean reopened,ownerSynced,closed;
    private volatile Throwable failure;

    private static void pressG(){
        KeyMapping.click(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_G));
    }

    void client(Minecraft mc){
        if(failure!=null || host<0 || mc.level==null || mc.player==null ||
                !(mc.level.getEntity(host) instanceof Horologist h))return;
        try{
            if(recruit>=0){
                if(mc.level.getEntity(recruit) instanceof CourtServant man && !ownerSynced){
                    check(man.getOwnerClientId()==white && man.getOwnerClientId()!=mc.player.getId(),
                            "observer client sees original player as white reinforcement owner");
                    ownerSynced=true;
                }
                if(!h.playing() && mc.screen==null)closed=true;
                return;
            }
            if(!h.playing() || !h.mayView(mc.player))return;
            if(mc.player.getUUID().equals(h.playerId()))throw new AssertionError("watcher gained white");
            if(frame<22){
                if(mc.screen instanceof ClockScreen)throw new AssertionError("forced spectator screen");
                if(++frame==22){
                    check(mc.screen==null,"eligible observer keeps own camera without pressing G");
                    pressG();
                }
                return;
            }
            if(frame==22 && !(mc.screen instanceof ClockScreen))return;
            if(frame==23 && h.voting())return;
            if(frame==55 && !(mc.screen instanceof ClockScreen))return;
            switch(++frame){
                case 23 -> {
                    check(mc.screen instanceof ClockScreen,"observer pressed G to join");
                    if(h.voting())mc.screen.mouseClicked(0,0,1);
                }
                case 33 -> {
                    var board=(ClockScreen)mc.screen;
                    check(board.floorView() && !board.royalReveal() && h.frame().active(),"observer sees active board");
                    Screenshot.grab(mc.gameDirectory,"watch-view.png",mc.getMainRenderTarget(),
                            message->System.out.println("SG CRYPT PHOTO watch-view.png"));
                    for(int square:new int[]{12,28})mc.screen.mouseClicked(board.x(square),board.y(square),0);
                    // Also exercise server-side authorization independently of UI suppression.
                    new Gambit.Decision(h.getUUID(),h.round(),0,Chess.START.find("e2e4")).send();
                    new Gambit.Decision(h.getUUID(),h.round(),0,Gambit.Decision.OVERTURN).send();
                }
                case 43 -> {
                    check(h.playing() && h.frame().active() && h.frame().board.ply==0,"watcher cannot move or overturn");
                    mc.screen.keyPressed(GLFW.GLFW_KEY_G,0,0);
                }
                case 55 -> {
                    check(mc.screen==null && mc.getCameraEntity()==mc.player,"G exits without resigning or forced reopen");
                    pressG();
                }
                case 56 -> {
                    check(mc.screen instanceof ClockScreen && h.frame().board.ply==0,"G rejoins the same game");
                    reopened=true;
                }
            }
        }catch(Throwable problem){failure=problem;}
    }

    private void begin(ServerLevel w,ServerPlayer observer){
        challenger=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.randomUUID(),"CourtDuelist"));
        new ServerGamePacketListenerImpl(w.getServer(),new Connection(PacketFlow.SERVERBOUND),challenger);
        challenger.setPos(king.court().world(2,0,-3));
        observer.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(challenger)));
        w.addNewPlayer(challenger);
        // The socketless player has no network tick, so deliver its actual
        // Player.tick once. This activates the normal approach event.
        challenger.doTick();
        check(king.playing() && challenger.getUUID().equals(king.playerId())
                && !observer.getUUID().equals(king.playerId()),"second ServerPlayer woke the king and holds white");
        king.decide(challenger,1,0,Gambit.Decision.SKIP);
        white=challenger.getId();
        host=king.getId();
    }

    private void opening(){
        // The first two legal moves give a deterministic capture opportunity.
        // Leave the actual capture, credit and recruitment to live game ticks.
        CompoundTag state=king.saveWithoutId(new CompoundTag());
        int e4=Chess.START.find("e2e4"),d5=Chess.START.play(e4).find("d7d5");
        var match=state.getCompound("Match");
        match.putIntArray("History",new int[]{e4,d5});
        match.putInt("Age",0);
        king.readAdditionalSaveData(state);
    }

    private boolean originalOwner(){
        return soldier.livery()>0 && soldier.piece()==CourtPiece.SOLDIER
                && challenger.getUUID().equals(soldier.getOwnerId()) && soldier.getOwnerClientId()==challenger.getId()
                && challenger.getUUID().equals(soldier.saveWithoutId(new CompoundTag()).getUUID("Captain"));
    }

    private static boolean earned(ServerPlayer player,String path){
        var id=SinisterGears.id("workshop/"+path);
        var advancement=player.serverLevel().getServer().getAdvancements().getAdvancement(id);
        if(advancement==null)throw new AssertionError("unknown advancement "+id);
        return player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private void defeat(ServerLevel w,ServerPlayer observer){
        final String victory="defeat_counterking";
        check(earned(challenger,"find_sunken_court"),"initial approach earned discovery");
        check(!earned(challenger,victory) && !earned(observer,victory),"no kill credit while alive");
        // Keep both players away from the crown and disable loot. Only the
        // observer deals direct damage. The initiator still owns the match.
        w.getGameRules().getRule(GameRules.RULE_DOMOBLOOT).set(false,w.getServer());
        for(int i=0;i<80 && king.round()==1;i++)king.setHealth(1);
        check(king.round()==2 && king.voting(),"second round before final blow");
        king.decide(challenger,2,0,Gambit.Decision.SKIP);
        king.decide(observer,2,0,Gambit.Decision.SKIP);
        king.decide(challenger,2,0,Gambit.Decision.OVERTURN);
        check(!king.playing() && originalOwner(),"original allegiance survives second settlement");
        for(int i=0;i<80 && king.getHealth()>1;i++)king.setHealth(1);
        check(king.getHealth()==1 && !earned(challenger,victory) && !earned(observer,victory),
                "reducing health alone did not award victory");
        check(king.hurt(observer.damageSources().playerAttack(observer),40) && king.isDeadOrDying(),
                "observer landed lethal hit as combat participant");
        check(earned(challenger,victory),"original duelist awarded victory at death without loot");
        check(earned(observer,victory),"attacking player awarded victory at death without loot");
    }

    private void release(ServerLevel w,ServerPlayer observer){
        if(challenger==null)return;
        if(w.players().contains(challenger))w.removePlayerImmediately(challenger,Entity.RemovalReason.DISCARDED);
        observer.connection.send(new ClientboundPlayerInfoRemovePacket(List.of(challenger.getUUID())));
        challenger=null;
    }

    boolean step(ServerLevel w,ServerPlayer observer,int tick){
        try{
            if(failure!=null)throw new AssertionError("watcher "+failure,failure);
            if(tick>400)throw new AssertionError("watch timeout "+stage+" client "+frame+" ownerSync "+ownerSynced);
            if(tick<85)return false;
            switch(stage){
                case 0 -> {
                    w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
                    observer.setGameMode(GameType.CREATIVE);
                    observer.teleportTo(w,0,209,0,180,0);
                    check(SunkenCourt.build(observer,false)==1,"staged spectator court");
                    king=w.getEntitiesOfClass(Horologist.class,room,Horologist::sleeping).get(0);
                }
                case 1 -> {
                    if(tick-at<45)return false;
                    begin(w,observer);
                }
                case 2 -> {
                    if(!reopened)return false;
                    check(king.playing() && !king.voting() && king.frame().board.ply==0 && king.frame().move==0
                            && challenger.getUUID().equals(king.playerId()),"server retained white and untouched board");
                    opening();
                }
                case 3 -> {
                    if(tick-at<4)return false;
                    int move=king.frame().board.find("e4d5");
                    king.decide(challenger,1,2,move);
                    check(king.frame().move==move && king.frame().victim>=0,"challenger initiated e4xd5");
                }
                case 4 -> {
                    var f=king.frame();
                    if(f.move!=0)return false;
                    check(f.board.ply==3 && f.prizes.length==1 && f.prizes[0]==Chess.PAWN,
                            "one white prize after live capture");
                    king.decide(challenger,1,3,Gambit.Decision.OVERTURN);
                    var allies=w.getEntitiesOfClass(CourtServant.class,room,c->c.inBattle(king.getUUID()));
                    check(!king.playing() && allies.size()==1,"one reinforcement deployed at settlement");
                    soldier=allies.get(0);
                    check(originalOwner(),"captured pawn belongs only to initial challenger");
                    soldier.setTrueOwner(observer);
                    soldier.setOwnerId(observer.getUUID());
                    check(originalOwner(),"rejected both observer ownership transfers");
                    recruit=soldier.getId();
                }
                case 5 -> {
                    if(!ownerSynced || !closed || tick-at<10)return false;
                    check(originalOwner(),"ownership retained on subsequent ticks; observer UI closed at settlement");
                    defeat(w,observer);
                    release(w,observer);
                    return true;
                }
            }
            at=tick;stage++;
            return false;
        }catch(RuntimeException | Error problem){
            release(w,observer);
            throw problem;
        }
    }
}
