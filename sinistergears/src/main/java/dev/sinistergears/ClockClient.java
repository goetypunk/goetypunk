package dev.sinistergears;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import java.util.UUID;

/** Client presentation only. Closing the screen does not resign or advance the game. */
@Mod.EventBusSubscriber(modid=SinisterGears.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class ClockClient {
    private static final KeyMapping REOPEN=new KeyMapping("key.sinistergears.board",
            InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_G,"key.categories.sinistergears");
    private static UUID shown;
    private static int train;
    @SubscribeEvent public static void register(RegisterKeyMappingsEvent e){e.register(REOPEN);}
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e){
        e.registerEntityRenderer(Gambit.BOSS.get(),HorologistRenderer::new);
        e.registerEntityRenderer(CrownBolt.TYPE.get(),CrownBoltRenderer::new);
        e.registerEntityRenderer(RoyalOrder.TYPE.get(),RoyalOrderRenderer::new);
        for(var type:Gambit.TOKENS) e.registerEntityRenderer(type.get(),TableRenderer::new);
    }
    public static void reopen(Horologist host){
        var mc=Minecraft.getInstance();
        if(!host.mayView(mc.player) || host.frame()==null)return;
        if(mc.player.getUUID().equals(host.playerId())){
            shown=host.getUUID();
            train=host.round();
        }
        mc.setScreen(new ClockScreen(host));
    }
    static boolean boardKey(int key,int scan){return REOPEN.matches(key,scan);}
    @Mod.EventBusSubscriber(modid=SinisterGears.ID,value=Dist.CLIENT)
    public static final class Watch {
        private static Horologist available;
        private static Horologist find(Minecraft mc){
            var player=mc.player;
            Horologist match=null;
            double best=Double.MAX_VALUE;
            for(var h:mc.level.getEntitiesOfClass(Horologist.class,player.getBoundingBox().inflate(104),
                    boss->boss.mayView(player))){
                if(player.getUUID().equals(h.playerId()))return h;
                double d=player.distanceToSqr(h.center());
                if(d<best){best=d;match=h;}
            }
            return match;
        }
        @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
            if(e.phase!=TickEvent.Phase.END)return;
            var mc=Minecraft.getInstance();
            boolean press=REOPEN.consumeClick();
            if(mc.level==null || mc.player==null || !mc.player.isAlive()){
                available=null;shown=null;train=0;return;
            }
            if(mc.screen!=null)return;
            if(press || mc.player.tickCount%5==0)available=find(mc);
            Horologist h=available;
            if(h==null || !h.mayView(mc.player)){
                shown=null;train=0;available=null;return;
            }
            boolean white=mc.player.getUUID().equals(h.playerId());
            if(press && Screen.hasShiftDown() && h.voting() && !mc.player.isSpectator()){
                new Gambit.Decision(h.getUUID(),h.round(),h.frame().board.ply,Gambit.Decision.SKIP).send();
            }else if(press || white && (!h.getUUID().equals(shown) || train!=h.round())){
                reopen(h);
            }
        }
        // Viewers can vote without surrendering the camera. No action-bar spam.
        @SubscribeEvent public static void prompt(RenderGuiEvent.Post event){
            var mc=Minecraft.getInstance();
            var h=available;
            if(mc.screen!=null || mc.options.hideGui || h==null || !h.mayView(mc.player))return;
            boolean white=mc.player.getUUID().equals(h.playerId());
            var key=REOPEN.getTranslatedKeyMessage();
            var msg=Gambit.line(white?"resume_hint":"watch_hint",key);
            if(h.voting() && !mc.player.isSpectator())
                msg.append(Gambit.line("vote_hint",key,h.voteCount(),Math.max(1,h.voters())));
            var g=event.getGuiGraphics();
            int x=g.guiWidth()-mc.font.width(msg)-9;
            int y=x<(g.guiWidth()+218)/2?42:7;
            g.fill(x-4,y-3,g.guiWidth()-5,y+11,0xcc120f19);
            g.drawString(mc.font,msg,x,y,0xfff4d296,true);
        }
    }
}
