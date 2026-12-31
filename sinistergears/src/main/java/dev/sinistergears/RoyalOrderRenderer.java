package dev.sinistergears;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.resources.ResourceLocation;

public final class RoyalOrderRenderer extends EntityRenderer<RoyalOrder> {
    RoyalOrderRenderer(EntityRendererProvider.Context context){super(context);}
    @Override public ResourceLocation getTextureLocation(RoyalOrder seal){return HorologistRenderer.FLAT;}
    @Override public void render(RoyalOrder seal,float yaw,float partial,PoseStack ms,MultiBufferSource buffers,int light){
        var v=seal.decree();
        float age=v.age(seal.level().getGameTime())+partial;
        if(age<0 || age>v.lastHit()+5)return;
        var pos=seal.getPosition(partial);
        ms.pushPose();
        ms.translate(-pos.x,-pos.y,-pos.z);
        HorologistRenderer.warning(v,age,ms,buffers);
        ms.popPose();
    }
}
