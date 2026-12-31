package dev.sinistergears;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static dev.sinistergears.CourtPiece.SOLDIER;

@Mod.EventBusSubscriber(modid=SinisterGears.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class RoyalGuardRenderer extends EntityRenderer<RoyalGuard> {
    private static final float HEIGHT=.49f;
    private final ModelPart pawn;
    private final ResourceLocation ivory=CourtRenderer.colors(SOLDIER,1,"");
    private final RenderType gold=RenderType.entityTranslucent(ivory);
    private final RenderType glow=RenderType.eyes(CourtRenderer.colors(SOLDIER,1,"_glow"));

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event){
        event.registerEntityRenderer(RoyalGuard.TYPE.get(),RoyalGuardRenderer::new);
    }
    private RoyalGuardRenderer(EntityRendererProvider.Context context){
        super(context);
        // A separate baked figure never inherits limb poses or damage from a live board.
        ModelPart root=CourtRenderer.bake(SOLDIER.id).bakeRoot();
        new CourtMotion(root,CourtRenderer.data(SOLDIER.id)).damage(0);
        pawn=root.getChild("body");
        ModelPart shield=pawn.getChild("chest").getChild("armL").getChild("forearmL").getChild("fistL").getChild("shield");
        shield.getChild("split1").visible=shield.getChild("split2").visible=false;
    }
    @Override public ResourceLocation getTextureLocation(RoyalGuard guard){return ivory;}
    @Override public void render(RoyalGuard guard,float yaw,float partial,PoseStack ms,MultiBufferSource buffers,int light){
        var player=guard.owner();
        if(player==null || !player.isAlive() || player.isSpectator())return;
        // Follow the interpolated player, including the local camera, rather than delayed marker packets.
        Vec3 center=player.getPosition(partial).subtract(guard.getPosition(partial));
        float scale=.5f*HEIGHT/SOLDIER.height;
        for(int slot=0;slot<guard.remaining();slot++){
            double angle=guard.angle(slot,partial);
            Vec3 pos=center.add(RoyalGuard.offset(player,angle));
            ms.pushPose();
            ms.translate(pos.x,pos.y-HEIGHT*.5,pos.z);
            ms.mulPose(Axis.YP.rotation((float)(-Math.PI*.5-angle)));
            ms.scale(scale,-scale,scale);
            pawn.render(ms,buffers.getBuffer(gold),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,1f,.72f,.22f,.62f);
            pawn.render(ms,buffers.getBuffer(glow),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,1f,.82f,.35f,.86f);
            ms.popPose();
        }
    }
}
