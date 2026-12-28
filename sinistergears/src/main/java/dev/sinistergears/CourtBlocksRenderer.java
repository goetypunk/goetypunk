package dev.sinistergears;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.deployer.*;
import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=SinisterGears.ID, value=Dist.CLIENT, bus=Mod.EventBusSubscriber.Bus.MOD)
public final class CourtBlocksRenderer {
    private static final ResourceLocation PUMP = SinisterGears.id("block/heart_pump");
    @SubscribeEvent public static void registerModel(ModelEvent.RegisterAdditional event) { event.register(PUMP); }
    @SubscribeEvent public static void bind(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(SinisterGears.HEART_BE.get(),ctx -> new HeartRenderer());
        e.registerBlockEntityRenderer(SinisterGears.HAND_BE.get(),ctx -> new HandRenderer(ctx));
        e.registerEntityRenderer(SinisterGears.BOLT.get(),BoltRenderer::new);
    }

    /** Create's normal visual only attaches to the stock BE type. Always draw our moving parts once. */
    private static final class HandRenderer extends DeployerRenderer {
        HandRenderer(BlockEntityRendererProvider.Context ctx) { super(ctx); }
        @Override protected void renderSafe(DeployerBlockEntity be,float t,PoseStack ms,MultiBufferSource buffers,int light,int overlay) {
            super.renderSafe(be,t,ms,buffers,light,overlay);
            if (VisualizationManager.supportsVisualization(be.getLevel())) {
                KineticBlockEntityRenderer.renderRotatingKineticBlock(be,getRenderedBlockState(be),ms,buffers.getBuffer(RenderType.solid()),light);
                renderComponents(be,t,ms,buffers,light,overlay);
            }
        }
    }

    private static final class HeartRenderer implements BlockEntityRenderer<TinHeartBlock.Heart> {
        private float contraction(float phase,float beat,float duration) {
            float u = Math.abs(phase - beat) / duration;
            return u >= 1 ? 0 : .5f + .5f * Mth.cos(Mth.PI*u);
        }
        @Override public void render(TinHeartBlock.Heart be,float t,PoseStack ms,MultiBufferSource buffers,int light,int overlay) {
            var world = be.getLevel();
            if (world == null) return;
            var mc = Minecraft.getInstance();
            var dispatch = mc.getBlockRenderer();
            var state = be.getBlockState();
            var pos = be.getBlockPos();
            float phase = (world.getGameTime()%16) + t;
            float beat = contraction(phase,3,2.4f)+.67f*contraction(phase,7,2.0f);
            float expand = 1+.115f*beat;
            ms.pushPose();
            ms.translate(.5,.52+.018*beat,.5);
            ms.scale(expand,1-.085f*beat,expand);
            ms.translate(-.5,-.52,-.5);
            dispatch.getModelRenderer().renderModel(ms.last(),buffers.getBuffer(RenderType.solid()),state,
                    mc.getModelManager().getModel(PUMP),1,.86f+.14f*beat,.86f+.14f*beat,LightTexture.FULL_BRIGHT,overlay);
            ms.popPose();
            CourtPiece plan = TinHeartBlock.guide(state);
            if (plan == null || mc.player == null || !pos.closerToCenterThan(mc.player.position(),24)) return;
            for (var cell : CourtFormation.of(plan).cells) {
                var dest = cell.at(pos,state.getValue(TinHeartBlock.FACE));
                if (!world.hasChunkAt(dest)) continue;
                var have = world.getBlockState(dest);
                if (cell.matches(have)) continue;
                BlockPos delta = dest.subtract(pos);
                ms.pushPose();
                ms.translate(delta.getX(),delta.getY(),delta.getZ());
                boolean clear = have.isAir() || have.canBeReplaced();
                if (clear) {
                    float scale = .42f + .025f*Mth.sin((phase + delta.getY())*Mth.PI/8);
                    ms.pushPose();
                    ms.translate(.5,.5,.5);
                    ms.scale(scale,scale,scale);
                    ms.translate(-.5,-.5,-.5);
                    var ghost=cell.material().defaultBlockState();
                    if (com.simibubi.create.AllBlocks.COGWHEEL.has(ghost)) ghost=ghost.setValue(
                            net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS,state.getValue(TinHeartBlock.FACE).getAxis());
                    dispatch.renderSingleBlock(ghost,ms,buffers,LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
                    ms.popPose();
                }
                AABB box = clear ? new AABB(.045,.045,.045,.955,.955,.955) : new AABB(-.008,-.008,-.008,1.008,1.008,1.008);
                LevelRenderer.renderLineBox(ms,buffers.getBuffer(RenderType.lines()),box,
                        clear?.19f:1,clear?.95f:.12f,clear?.92f:.12f,clear?.52f:.97f);
                ms.popPose();
            }
        }
    }

    static final class BoltRenderer extends EntityRenderer<CourtBolt> {
        private static final ResourceLocation TEXTURE = SinisterGears.id("textures/block/captive_eye.png");
        private final ModelPart bolt;
        BoltRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            var mesh = new MeshDefinition();
            mesh.getRoot().addOrReplaceChild("spike",CubeListBuilder.create().texOffs(3,3).addBox(-1,-5,-1,2,10,2)
                    .texOffs(0,0).addBox(-2,-2,-2,4,4,4).texOffs(4,4).addBox(-.5f,-7,-.5f,1,14,1),PartPose.ZERO);
            bolt = LayerDefinition.create(mesh,16,16).bakeRoot();
        }
        @Override public ResourceLocation getTextureLocation(CourtBolt entity) { return TEXTURE; }
        @Override public void render(CourtBolt shot,float yaw,float t,PoseStack ms,MultiBufferSource buffers,int light) {
            var v = shot.getDeltaMovement();
            ms.pushPose();
            ms.mulPose(Axis.YP.rotation((float)Mth.atan2(v.x,v.z)));
            ms.mulPose(Axis.XP.rotation((float)Mth.atan2(v.horizontalDistance(),v.y)));
            ms.mulPose(Axis.YP.rotation((shot.tickCount+t)*.55f));
            bolt.render(ms,buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY);
            ms.popPose();
            super.render(shot,yaw,t,ms,buffers,light);
        }
    }
}
