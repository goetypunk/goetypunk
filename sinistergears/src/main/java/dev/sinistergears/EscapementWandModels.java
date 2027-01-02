package dev.sinistergears;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid=SinisterGears.ID, value=Dist.CLIENT, bus=Mod.EventBusSubscriber.Bus.MOD)
public final class EscapementWandModels {
    private EscapementWandModels(){}

    @SubscribeEvent public static void register(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(FocusItems.ESCAPEMENT_WAND.get(),
                SinisterGears.id("winding"),(stack,level,user,seed) -> {
                    if(user==null || !user.isUsingItem() || user.getUseItem()!=stack)return 0;
                    int tick=user.getTicksUsingItem();
                    return tick>=EscapementWand.OPEN?1f:tick>=EscapementWand.WIND?.5f:0;
                }));
    }
}
