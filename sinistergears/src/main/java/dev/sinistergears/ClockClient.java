package dev.sinistergears;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.AABB;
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
        for(var type:Gambit.TOKENS) e.registerEntityRenderer(type.get(),TableRenderer::new);
    }
    public static void reopen(Horologist host){
        if(!host.playing() || host.frame()==null) return;
        shown=host.getUUID();
        train=host.round();
        Minecraft.getInstance().setScreen(new ClockScreen(host));
    }
    @Mod.EventBusSubscriber(modid=SinisterGears.ID,value=Dist.CLIENT)
    public static final class Watch {
        @SubscribeEvent public static void tick(TickEvent.ClientTickEvent e){
            if(e.phase!=TickEvent.Phase.END) return;
            var mc=Minecraft.getInstance();
            if(mc.level==null || mc.player==null){
                shown=null; train=0;
                return;
            }
            boolean press=REOPEN.consumeClick();
            if(mc.screen!=null || mc.player.isSpectator() || !mc.player.isAlive()
                    || !press && mc.player.tickCount%5!=0) return;
            for(var h:mc.level.getEntitiesOfClass(Horologist.class,mc.player.getBoundingBox().inflate(76),
                    boss->boss.isAlive() && boss.playing() && mc.player.getUUID().equals(boss.playerId()))){
                if(press || !h.getUUID().equals(shown) || train!=h.round()) reopen(h);
                else if(mc.player.tickCount%40==0)
                    mc.player.displayClientMessage(Gambit.line("reopen",REOPEN.getTranslatedKeyMessage()),true);
                return;
            }
            shown=null; train=0;
        }
    }
}
