package dev.sinistergears;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Brass collars, a forged bodkin, four vanes and a luminous flight groove. */
public final class CrownBoltRenderer extends EntityRenderer<CrownBolt> {
    private static final ResourceLocation WHITE = SinisterGears.id("textures/gui/gambit/plain.png");
    private static final int[] BRASS = {0xffffe39b,0xffcf9036,0xff704219,0xffac642b};
    private static final int[] STEEL = {0xffedf9ff,0xff94a0b7,0xff404562,0xff64788c};
    private static final int[] IRON = {0xff545667,0xff292536,0xff15151d,0xff33313d};
    private static final int[] EMBER = {0xffffeb97,0xffff9335,0xffdc2a10,0xffff5924};
    private static final int[] SOUL = {0xffedffff,0xff74fcf5,0xff159ba9,0xff34c8da};

    public CrownBoltRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override public ResourceLocation getTextureLocation(CrownBolt bolt) { return WHITE; }

    @Override public void render(CrownBolt bolt, float yaw, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        Vec3 v = bolt.getDeltaMovement();
        if (v.lengthSqr() < 1E-6) return;
        pose.pushPose();
        // +Z is the direction of travel. Keep the point exactly on the collision ray.
        pose.mulPose(Axis.YP.rotation((float)Math.atan2(v.x, v.z)));
        pose.mulPose(Axis.XP.rotation((float)-Math.atan2(v.y, v.horizontalDistance())));
        pose.mulPose(Axis.ZP.rotationDegrees((bolt.tickCount + partial) * 13f));
        VertexConsumer pen = buffers.getBuffer(RenderType.entityTranslucent(WHITE));
        int[] glow = bolt.late() ? EMBER : SOUL;
        sleeve(pen,pose, 0,-.26, 0,.145, STEEL);
        sleeve(pen,pose,-.26,-.33, .145,.058, BRASS);
        sleeve(pen,pose,-.33,-.90, .058,.058, IRON);
        sleeve(pen,pose,-.36,-.43, .087,.087, BRASS);
        sleeve(pen,pose,-.47,-.66, .067,.067, glow);
        sleeve(pen,pose,-.70,-.77, .082,.082, BRASS);
        sleeve(pen,pose,-.90,-.98, .085,.085, BRASS);
        sleeve(pen,pose,-.98,-1.03, .085,0, glow);
        double length = Math.min(2.8, (bolt.tickCount + partial) * v.length());
        for (int i=0; i<4; i++) {
            // Swept copper vanes and short incandescent lines along their outer edges.
            vert(pen,pose,0,.03,-.69,BRASS[0]);
            vert(pen,pose,0,.16,-.87,BRASS[1]);
            vert(pen,pose,0,.16,-1.03,BRASS[2]);
            vert(pen,pose,0,.03,-.91,BRASS[2]);
            if (length > 1.03) {
                scratch(pen,pose,.115,.014,-.89,-length * .7 - .31,glow[1]);
                scratch(pen,pose,0,.046,-1.01,-length,glow[2]);
            }
            pose.mulPose(Axis.ZP.rotationDegrees(90));
        }
        pose.popPose();
        super.render(bolt,yaw,partial,pose,buffers,light);
    }

    private static void sleeve(VertexConsumer pen, PoseStack pose, double front, double back,
                               double nose, double tail, int[] metal) {
        for (int i=0; i<4; i++) {
            vert(pen,pose,0,nose,front,metal[i]);
            vert(pen,pose,nose,0,front,metal[i]);
            vert(pen,pose,tail,0,back,metal[i]);
            vert(pen,pose,0,tail,back,metal[i]);
            pose.mulPose(Axis.ZP.rotationDegrees(90));
        }
    }

    private static void scratch(VertexConsumer pen, PoseStack pose, double y, double radius,
                                double front, double back, int color) {
        int faded = color & 0x00ffffff;
        vert(pen,pose,-radius,y,front,color);
        vert(pen,pose,radius,y,front,color);
        vert(pen,pose,.002,y,back,faded);
        vert(pen,pose,-.002,y,back,faded);
    }

    private static void vert(VertexConsumer pen, PoseStack pose, double x, double y, double z, int color) {
        HorologistRenderer.vertex(pen,pose,x,y,z,0,0,color);
    }
}
