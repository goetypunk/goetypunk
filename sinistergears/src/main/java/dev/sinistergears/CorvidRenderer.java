package dev.sinistergears;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "sinistergears", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CorvidRenderer extends MobRenderer<CorvidEntity, CorvidRenderer.BirdModel> {
    private static final ModelLayerLocation LAYER = new ModelLayerLocation(
            new ResourceLocation("sinistergears", "brass_corvid"), "main");
    private static final ResourceLocation SKIN = new ResourceLocation("sinistergears", "textures/entity/brass_corvid.png");

    @SubscribeEvent
    public static void registerModel(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LAYER, CorvidParts::create);
    }

    @SubscribeEvent
    public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(SinisterGears.CORVID.get(), CorvidRenderer::new);
    }

    private CorvidRenderer(EntityRendererProvider.Context context) {
        super(context, new BirdModel(context.bakeLayer(LAYER)), 0.32f);
        addLayer(new CargoLayer(this, context.getItemRenderer()));
    }

    @Override public ResourceLocation getTextureLocation(CorvidEntity entity) { return SKIN; }

    static final class BirdModel extends EntityModel<CorvidEntity> {
        private final ModelPart body, head, eyes, jewel, key, tail;
        private final ModelPart leftWing, rightWing, leftFan, rightFan, leftLeg, rightLeg;

        BirdModel(ModelPart root) {
            body = root.getChild("body");
            head = body.getChild("head");
            eyes = head.getChild("eyes");
            jewel = body.getChild("ruby");
            key = body.getChild("key");
            tail = body.getChild("tail");
            leftWing = body.getChild("leftWing");
            rightWing = body.getChild("rightWing");
            leftFan = leftWing.getChild("leftFan");
            rightFan = rightWing.getChild("rightFan");
            leftLeg = body.getChild("leftLeg");
            rightLeg = body.getChild("rightLeg");
        }

        @Override
        public void setupAnim(CorvidEntity bird, float stride, float travel, float age, float yaw, float pitch) {
            float beat = (age + bird.getId() * 13) * 0.63f;
            float peck = Mth.sin(attackTime * Mth.PI);
            float speed = Mth.clamp(travel, 0, 1);
            boolean loaded = !bird.cargo().isEmpty();
            // The outer pinions lag the shoulder crank and fold on the upstroke.
            float lift = 0.59f + speed * 0.19f + (loaded ? 0.11f : 0);
            body.y = 17 + Mth.sin(beat - 1.1f) * 0.42f + Mth.sin(age * 0.13f) * 0.32f;
            body.xRot = -0.15f + speed * 0.23f + peck * 0.27f;
            head.yRot = Mth.clamp(yaw, -62, 62) * Mth.DEG_TO_RAD;
            head.xRot = Mth.clamp(pitch, -30, 40) * Mth.DEG_TO_RAD - body.xRot + peck * 0.38f;
            head.zRot = Mth.sin(age * 0.16f) * 0.045f;
            key.yRot = age * (loaded ? 0.24f : 0.075f);
            tail.xRot = -0.22f + Mth.cos(beat - 0.9f) * 0.11f - speed * 0.16f;
            tail.yRot = -head.yRot * 0.24f;
            leftWing.zRot = -0.28f + lift * Mth.sin(beat);
            leftFan.zRot = 0.30f + 0.40f * Mth.sin(beat - 1.05f);
            leftFan.yRot = -0.16f - 0.16f * Mth.cos(beat - 1.05f);
            rightWing.zRot = -leftWing.zRot;
            rightFan.zRot = -leftFan.zRot;
            rightFan.yRot = -leftFan.yRot;
            leftLeg.xRot = rightLeg.xRot = loaded ? 0.02f : 0.30f + speed * 0.5f;
            leftLeg.zRot = loaded ? 0.11f : -0.04f;
            rightLeg.zRot = -leftLeg.zRot;
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer out, int light, int overlay,
                                   float red, float green, float blue, float alpha) {
            eyes.skipDraw = jewel.skipDraw = true;
            body.render(pose, out, light, overlay, red, green, blue, alpha);
            eyes.skipDraw = jewel.skipDraw = false;
            pose.pushPose();
            body.translateAndRotate(pose);
            jewel.render(pose, out, LightTexture.FULL_BRIGHT, overlay, red, green, blue, alpha);
            head.translateAndRotate(pose);
            eyes.render(pose, out, LightTexture.FULL_BRIGHT, overlay, red, green, blue, alpha);
            pose.popPose();
        }
    }

    private static final class CargoLayer extends RenderLayer<CorvidEntity, BirdModel> {
        private final ItemRenderer renderer;

        CargoLayer(CorvidRenderer parent, ItemRenderer renderer) {
            super(parent);
            this.renderer = renderer;
        }

        @Override
        public void render(PoseStack pose, MultiBufferSource buffers, int light, CorvidEntity bird,
                           float stride, float travel, float partial, float age, float yaw, float pitch) {
            if (bird.cargo().isEmpty() || bird.isInvisible()) return;
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            pose.translate(0, 0.50, -0.025);
            pose.mulPose(Axis.XP.rotationDegrees(180));
            pose.mulPose(Axis.YP.rotation(Mth.sin(age * 0.12f) * 0.22f));
            pose.scale(0.48f, 0.48f, 0.48f);
            renderer.renderStatic(bird.cargo(), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY,
                    pose, buffers, bird.level(), bird.getId());
            pose.popPose();
        }
    }
}
