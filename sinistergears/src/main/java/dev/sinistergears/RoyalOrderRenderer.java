package dev.sinistergears;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import java.util.List;

import static dev.sinistergears.CourtMotion.ease;
import static dev.sinistergears.CourtMotion.ratchet;

public final class RoyalOrderRenderer extends EntityRenderer<RoyalOrder> {
    private final Apparition rook=new Apparition(CourtPiece.CHARIOT);
    private final Apparition bishop=new Apparition(CourtPiece.BISHOP);

    RoyalOrderRenderer(EntityRendererProvider.Context context){super(context);}
    @Override public ResourceLocation getTextureLocation(RoyalOrder seal){return HorologistRenderer.FLAT;}
    @Override public void render(RoyalOrder seal,float yaw,float partial,PoseStack ms,MultiBufferSource buffers,int light){
        var v=seal.decree();
        float age=v.age(seal.level().getGameTime())+partial;
        if(age<0 || age>v.lastHit()+5)return;
        var pos=seal.getPosition(partial);
        ms.pushPose();
        ms.translate(-pos.x,-pos.y,-pos.z);
        HorologistRenderer.warning(v,age,ms,buffers,false);
        ms.popPose();
        float change=v.contact(0);
        if(age<change+5)rook.draw(ms,buffers,seal.getYRot(),age,change);
        // The bishop opens its missal while the last wheel fragments disperse.
        if(age>=change+3)bishop.draw(ms,buffers,seal.getYRot(),age-change-3,v.contact(1)-change-3);
    }

    /** A separate copy of the white chessman, anchored to the cast and never to the camera. */
    private static final class Apparition {
        private final boolean bishop;
        private final ModelPart body,chest,clock;
        private final ModelPart[] wheels;
        private final List<ModelPart> parts;
        private final CourtMotion motion;
        private final MusterForge forge;
        private final RenderType skin,lights;
        private final float height,scale;

        Apparition(CourtPiece role){
            bishop=role==CourtPiece.BISHOP;
            height=bishop?1.52f:1.04f;
            scale=.5f*height/role.height;
            var root=CourtRenderer.bake(role.id).bakeRoot();
            parts=root.getAllParts().toList();
            body=root.getChild("body");
            chest=body.getChild("chest");
            clock=chest.getChild("clock");
            wheels=bishop?null:new ModelPart[]{body.getChild("wheelR0"),body.getChild("wheelR1"),
                    body.getChild("wheelL0"),body.getChild("wheelL1")};
            motion=new CourtMotion(root,CourtRenderer.data(role.id));
            forge=new MusterForge(bishop?Chess.BISHOP:Chess.ROOK,body,chest);
            skin=RenderType.entityTranslucent(CourtRenderer.colors(role,1,""));
            lights=RenderType.entityTranslucentEmissive(CourtRenderer.colors(role,1,"_glow"));
        }

        private void pose(float age,float hit,float strike){
            for(var part:parts)part.resetPose();
            motion.damage(0);
            if(bishop){
                // Open the missal, turn the leaf, then drive the staff down on the marked tick.
                float t=age<hit?14*(age-5)/(hit-5):14+2.35f*(age-hit);
                motion.play("cast",t);
                clock.zRot+=ratchet(age/4,.48f)*Mth.PI/4;
                chest.getChild("armR").y+=4*strike;
                chest.xRot-=.085f*strike;
                body.getChild("robe").xRot+=.05f*strike;
            }else{
                // Wind the gears in discrete steps, then release the ram while the wheels run free.
                float travel=age/hit;
                float wind=ratchet(7*travel*travel,.25f);
                float draw=ease((age-hit+10)/6)*(1-ease((age-hit+3)/3));
                CourtMotion.roll(wheels,chest,wind*1.65f,1);
                clock.zRot+=wind*Mth.PI/6;
                chest.getChild("ram").z+=5*draw-10*strike;
                chest.xRot+=.07f*draw-.11f*strike;
                chest.y+=3*strike;
            }
        }

        void draw(PoseStack ms,MultiBufferSource buffers,float yaw,float age,float hit){
            float fade=ease((age-hit)/5);
            float strike=ease((age-hit+3)/3)*(1-ease((age-hit)/3));
            float assembly=Math.min(MusterTiming.FINISH,age*3);
            float alpha=ease(age/4)*(1-fade);
            if(alpha<=0)return;
            ms.pushPose();
            // Even the tips of the ram stay above a standing player's forward view.
            ms.translate(0,(bishop?2.36:2.64)+.11*ease(age/7)-.14*strike+.27*fade,0);
            ms.mulPose(Axis.YP.rotationDegrees(180-yaw));
            if(assembly<MusterTiming.FINISH)
                MusterForge.sigil(ms,buffers,bishop?.40f:.57f,height,1,0,bishop,assembly);
            pose(age,hit,strike);
            ms.scale(scale,-scale,scale);
            forge.assemble(assembly*(1-fade),1);
            try{
                float r=bishop?1:.60f+.40f*strike;
                float g=bishop?.58f+.40f*strike:.92f;
                float b=bishop?.31f+.50f*strike:1;
                body.render(ms,buffers.getBuffer(skin),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,
                        r,g,b,alpha*(.60f+.22f*strike));
                body.render(ms,buffers.getBuffer(lights),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,
                        1,1,1,alpha);
            }finally{
                forge.release();
                ms.popPose();
            }
        }
    }
}
