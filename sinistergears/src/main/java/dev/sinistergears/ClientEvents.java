package dev.sinistergears;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import vazkii.patchouli.api.PatchouliAPI;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = SinisterGears.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientEvents {
    private static final ResourceLocation CRYSTAL = SinisterGears.id("block/lathe_crystal");
    private static final ResourceLocation OFF = SinisterGears.id("block/lathe_crystal_off");

    @SubscribeEvent public static void models(ModelEvent.RegisterAdditional e) {
        e.register(CRYSTAL);
        e.register(OFF);
    }
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(SinisterGears.LATHE_BE.get(), ctx -> new Rotor());
    }

    private static final class Rotor implements BlockEntityRenderer<LatheEntity> {
        @Override public void render(LatheEntity be, float partial, PoseStack stack, MultiBufferSource buffers, int light, int overlay) {
            float angle = KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), Direction.Axis.Y);
            boolean lit = be.getBlockState().getValue(BlockStateProperties.LIT);
            var mc = Minecraft.getInstance();
            var renderer = mc.getBlockRenderer();
            var crystal = mc.getModelManager().getModel(lit ? CRYSTAL : OFF);
            stack.pushPose();
            stack.translate(.5, 0, .5);
            stack.mulPose(Axis.YP.rotation(angle));
            stack.translate(-.5, 0, -.5);
            renderer.getModelRenderer().renderModel(stack.last(), buffers.getBuffer(RenderType.solid()), be.getBlockState(),
                    crystal, 1, 1, 1, lit ? LightTexture.FULL_BRIGHT : light, overlay);
            stack.scale(1, .275f, 1);
            renderer.renderSingleBlock(KineticBlockEntityRenderer.shaft(Direction.Axis.Y), stack, buffers, light, overlay);
            stack.popPose();
        }
    }

    public static void openLedger() {
        PatchouliAPI.get().openBookGUI(SinisterGears.id("shift_ledger"));
    }
    @Mod.EventBusSubscriber(modid = SinisterGears.ID, value = Dist.CLIENT)
    public static final class Tooltips {
        @SubscribeEvent public static void hideInside(RenderLivingEvent.Pre<?,?> event) {
            var target=event.getEntity();
            if (QueenServant.sealed(target) && target.getVehicle() instanceof QueenServant queen
                    && queen.actionAge(event.getPartialTick())>=10) event.setCanceled(true);
        }
        @SubscribeEvent public static void pin(MovementInputUpdateEvent event) {
            if (!QueenServant.sealed(event.getEntity())) return;
            var keys=event.getInput();
            keys.jumping=keys.shiftKeyDown=keys.up=keys.down=keys.left=keys.right=false;
            keys.leftImpulse=keys.forwardImpulse=0;
        }
        @SubscribeEvent public static void stopUse(InputEvent.InteractionKeyMappingTriggered event) {
            var player=Minecraft.getInstance().player;
            if (player!=null && QueenServant.sealed(player)) {
                event.setSwingHand(false);
                event.setCanceled(true);
            }
        }
        @SubscribeEvent public static void hover(ItemTooltipEvent event) {
            var stack = event.getItemStack();
            String key = stack.getDescriptionId();
            if (!key.startsWith("item.sinistergears.") && !key.startsWith("block.sinistergears.")) return;
            for (int i = 1; i <= 2; i++)
                if (I18n.exists(key + ".tip" + i))
                    event.getToolTip().add(Component.translatable(key + ".tip" + i).withStyle(i == 1 ? ChatFormatting.AQUA : ChatFormatting.GRAY));
            if (stack.is(SinisterGears.RELIQUARY.get().asItem()) && stack.getTagElement("BlockEntityTag") != null)
                event.getToolTip().add(Component.translatable("hint.sinistergears.reserve",
                        stack.getTagElement("BlockEntityTag").getInt("Souls"), ReliquaryEntity.CAPACITY).withStyle(ChatFormatting.DARK_AQUA));
        }
    }
}
