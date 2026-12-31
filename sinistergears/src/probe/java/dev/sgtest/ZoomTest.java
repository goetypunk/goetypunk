package dev.sgtest;

import dev.sinistergears.Chess;
import dev.sinistergears.ClockScreen;
import dev.sinistergears.Horologist;
import dev.sinistergears.SunkenCourt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.io.File;
import java.util.concurrent.atomic.AtomicInteger;

import static dev.sgtest.SepulchreTest.check;

/** Separate from VigilTest. Use the actual tomb, synchronized voting state,
 * camera coordinates, projection/picking pair and server move request. */
final class ZoomTest {
    private Horologist king;
    private volatile int actor=-1;
    private volatile boolean skipped,unlocked,sent;
    private volatile Throwable failure;
    private final AtomicInteger saved=new AtomicInteger();
    private int frames;
    private double baseline;

    void client(Minecraft mc){
        if(actor<0 || failure!=null || sent || mc.level==null || mc.player==null ||
                !(mc.level.getEntity(actor) instanceof Horologist h) || !(mc.screen instanceof ClockScreen board))return;
        try{
            if(!skipped && h.voting()){
                skipped=mc.screen.mouseClicked(0,0,1);
                return;
            }
            if(!unlocked || h.voting() || board.royalReveal())return;
            if(!h.grand() || !board.floorView())throw new AssertionError("aerial view not available");
            double x=board.width*.5,y=board.height*.5;
            switch(++frames){
                case 24 -> {
                    baseline=sample(mc,board,h,"default",1);
                    check(Math.abs(baseline-32)<.5,"default height "+baseline);
                    check(mc.screen.mouseScrolled(x,y,4.0),"positive wheel accepted");
                }
                case 44 -> {
                    double low=sample(mc,board,h,"near",2);
                    check(low<baseline-1,"positive wheel approaches board "+low);
                    check(mc.screen.mouseClicked(x,y,2),"middle click accepted");
                }
                case 64 -> {
                    double reset=mc.gameRenderer.getMainCamera().getPosition().y-h.center().y;
                    check(Math.abs(reset-baseline)<.5,"middle click restored height "+reset);
                    check(mc.screen.mouseScrolled(x,y,-4.0),"negative wheel accepted");
                }
                case 84 -> {
                    double high=sample(mc,board,h,"far",4);
                    check(high>baseline+1,"negative wheel retreats from board "+high);
                }
                case 90 -> {
                    // Enter e2-e4 with actual mouse hits at the changed height.
                    for(int square:new int[]{12,28})
                        mc.screen.mouseClicked(board.x(square),board.y(square),0);
                    sent=true;
                }
            }
        }catch(Throwable problem){
            failure=problem;
        }
    }

    private double sample(Minecraft mc,ClockScreen board,Horologist h,String label,int mask){
        int visible=0;
        for(int i=0;i<64;i++){
            int x=board.x(i),y=board.y(i);
            if(x<0 || y<0 || x>=board.width || y>=board.height)continue;
            if(!board.hits(i))throw new AssertionError(label+" wrong square "+i+" at "+x+","+y);
            visible++;
        }
        check(visible>=24,label+" projection and hit agree for "+visible+" visible square centres");
        String file="zoom-"+label+".png";
        Screenshot.grab(mc.gameDirectory,file,mc.getMainRenderTarget(),message->{
            if(new File(mc.gameDirectory,"screenshots/"+file).isFile()){
                saved.getAndUpdate(n->n|mask);
                System.out.println("SG CRYPT PHOTO "+file);
            }else failure=new AssertionError(message.getString());
        });
        return mc.gameRenderer.getMainCamera().getPosition().y-h.center().y;
    }

    boolean step(ServerLevel w,ServerPlayer p,int tick){
        if(failure!=null)throw new AssertionError("zoom check "+failure,failure);
        if(tick>480)throw new AssertionError("zoom timeout skip "+skipped+" ready "+unlocked+" sent "+sent+" photos "+saved.get());
        if(tick==85){
            w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
            w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,w.getServer());
            w.setDayTime(17000);
            p.setGameMode(GameType.CREATIVE);
            p.teleportTo(w,0,209,0,180,0);
            check(SunkenCourt.build(p,false)==1,"full tomb placed");
            Vec3 centre=new Vec3(0,218,-23);
            king=w.getEntitiesOfClass(Horologist.class,new AABB(centre,centre).inflate(36),Horologist::sleeping).get(0);
            check(king.grand() && king.court().origin().equals(centre),"real grand board attached");
            actor=king.getId();
        }
        if(tick==135){
            Vec3 at=king.court().world(2,0,-3);
            p.teleportTo(w,at.x,at.y,at.z,180,0);
            p.setDeltaMovement(Vec3.ZERO);
        }
        if(skipped && !unlocked && king.playing() && !king.voting()){
            check(tick<225 && king.frame().active(),"server accepted skip before zoom");
            unlocked=true;
        }
        if(sent && saved.get()==7){
            int expected=Chess.START.find("e2e4");
            var frame=king.frame();
            if(frame.move==expected || frame.last==expected){
                check(true,"server confirmed e2-e4 at far zoom");
                return true;
            }
        }
        return false;
    }
}
