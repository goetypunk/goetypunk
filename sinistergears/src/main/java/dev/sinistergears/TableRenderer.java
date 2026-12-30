package dev.sinistergears;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import java.util.*;

import static dev.sinistergears.Chess.*;
import static dev.sinistergears.ClockMatch.*;
import static dev.sinistergears.CourtMotion.*;

/** Table pieces have their own baked rigs. They never construct or animate a Summoned entity. */
public final class TableRenderer extends EntityRenderer<TableMan> {
    private static final float[] HEIGHT={0,.81f,1.05f,.99f,.79f,1.19f,1.24f};
    private static final Miniature[] MINI=new Miniature[7];
    TableRenderer(EntityRendererProvider.Context ctx){super(ctx);shadowRadius=0;}
    @Override public ResourceLocation getTextureLocation(TableMan unit){
        return CourtRenderer.colors(Gambit.COURT[unit.kind-1],unit.color(),"");
    }
    static float travel(Frame f,float age){
        if(f.move==0) return 0;
        return ease(f.victim<0?age/STEP:(age-SLIDE)/(LAND-SLIDE));
    }
    static float arc(Frame f,float u){
        return f.move!=0 && Math.abs(f.board.at(f.from))==KNIGHT?.36f*Mth.sin(u*Mth.PI):.09f*Mth.sin(u*Mth.PI);
    }
    static boolean visible(Frame f,int sq,float age){return sq!=f.victim || age<SLIDE;}
    @Override public void render(TableMan man,float yaw,float partial,PoseStack ms,MultiBufferSource buffers,int light){
        var host=man.master();
        if(host==null || host.frame()==null) return;
        var f=host.frame();
        float age=f.age(man.level().getGameTime(),partial);
        int square=man.square(), sign=man.color();
        if(f.board.at(square)!=man.kind*sign || !visible(f,square,age)) return;
        // A shared clock also handles late observers, skipping, and reloads.
        // A move or an overturn always takes priority over the entrance.
        float tick=f.active() && f.last==0 ? host.muster(partial)-MusterTiming.delay(square)
                :Float.POSITIVE_INFINITY;
        if(tick<0)return;
        boolean casting=tick<MusterTiming.FINISH;
        ms.pushPose();
        var a=host.centerOf(square);
        var b=host.centerOf(f.landing(square));
        float u=travel(f,age);
        float ratio=host.grand()?2.98f:1;
        var position=a.lerp(b,u).subtract(man.getPosition(partial));
        ms.translate(position.x,position.y+(a.equals(b)?0:arc(f,u)*ratio),position.z);
        float forward=(sign>0?0:180)-host.south().toYRot();
        if(square==f.from && f.victim>=0){
            var dir=host.centerOf(f.victim).subtract(a);
            float attack=(float)Math.toDegrees(Math.atan2(-dir.x,-dir.z));
            forward+=Mth.wrapDegrees(attack-forward)*cycle(age,4,SLIDE,LAND);
        }
        ms.mulPose(Axis.YP.rotationDegrees(forward));
        ms.scale(ratio,ratio,ratio);
        float base=man.kind==PAWN?.34f:.43f;
        if(casting)MusterForge.sigil(ms,buffers,base,HEIGHT[man.kind],sign,square,host.round()==2,tick);
        if(square!=f.victim || age<HIT){
            var v=buffers.getBuffer(RenderType.entityCutoutNoCull(HorologistRenderer.FLAT));
            if(casting){
                ms.pushPose();
                float d=ease((tick-1)/6);
                float r=.06f+.94f*d;
                ms.mulPose(Axis.YP.rotationDegrees(sign*45*(1-d)));
                ms.scale(r,r,r);
            }
            if(host.grand())plinth(ms,v,base,sign);
            else{
                HorologistRenderer.rect(v,ms,0,.005,0,base,base,sign>0?0xffffeabe:0xff1a1524);
                HorologistRenderer.rect(v,ms,0,.009,0,base-.035,base-.035,sign>0?0xffba8644:0xff871a2b);
            }
            if(casting)ms.popPose();
        }
        if(tick<4){ms.popPose();return;}
        if(host.grand())ms.translate(0,.067,0);
        if(casting)MusterForge.rise(ms,tick,sign);
        float scale=HEIGHT[man.kind]/Gambit.COURT[man.kind-1].height;
        ms.scale(scale,-scale,scale);
        draw(ms,buffers,f,square,age,false,tick);
        ms.popPose();
    }
    private static final double[] LIP={1,1,.92,.89,.86,.76,.72,0};
    private static final double[] LEVEL={0,.033,.033,.052,.061,.061,.068,.068};
    private static final int[] IVORY={0xff745036,0xffe6c27c,0xffad7437,0xffffedaa,0xfff3e7d0,0xffb29368,0xffa38d75};
    private static final int[] JET={0xff150f1a,0xff833331,0xff451523,0xfffa8750,0xffa32d32,0xff381720,0xff251d2c};
    private static final double[] PX=new double[8],PZ=new double[8];
    static {
        for(int i=0;i<8;i++){
            double a=(i+.5)*Math.PI/4;
            PX[i]=Math.sin(a);PZ[i]=Math.cos(a);
        }
    }
    private static void plinth(PoseStack ms,com.mojang.blaze3d.vertex.VertexConsumer v,double radius,int sign){
        // Recessed enamel on a stepped octagonal shoe. This still moves and
        // shatters with the piece, and casts no square texture over the board.
        int[] paint=sign>0?IVORY:JET;
        for(int i=0;i<8;i++){
            for(int j=0;j<7;j++){
                for(int s=0;s<4;s++){
                    int k=s==1 || s==2?j+1:j;
                    int corner=(i+s/2)&7;
                    double length=LIP[k]*radius;
                    HorologistRenderer.vertex(v,ms,length*PX[corner],LEVEL[k],length*PZ[corner],0,0,paint[j]);
                }
            }
        }
        int light=sign>0?0xff8affef:0xffff6d56;
        for(int i=-1;i<=1;i+=2){
            HorologistRenderer.rect(v,ms,.747*radius*i,.069,0,.32*.054,.31*.13,light);
            HorologistRenderer.rect(v,ms,0,.069,.747*radius*i,.31*.13,.32*.054,light);
        }
    }
    /** GUI uses the same angles but projects the faces toward the challenger. */
    static void draw(PoseStack ms,MultiBufferSource buffers,Frame f,int sq,float age,boolean gui){
        draw(ms,buffers,f,sq,age,gui,Float.POSITIVE_INFINITY);
    }
    private static void draw(PoseStack ms,MultiBufferSource buffers,Frame f,int sq,float age,boolean gui,float tick){
        int value=f.board.at(sq);
        int kind=Math.abs(value);
        if(kind==0 || !visible(f,sq,age)) return;
        if(MINI[kind]==null) MINI[kind]=new Miniature(kind);
        var model=MINI[kind];
        float swing=sq==f.from && f.victim>=0?age:-1;
        float breakage=sq==f.victim && age>=HIT?ease((age-HIT)/(SLIDE-HIT)):0;
        ms.pushPose();
        if(swing>=0 && swing<SLIDE){
            float drive=cycle(swing,9,10,SLIDE);
            if(!gui) ms.translate(0,0,-drive*(kind==ROOK?1.32:.47));
            else ms.translate(0,-drive*.1,0);
        }
        if(breakage>0){
            float k=1-breakage*.45f;
            ms.scale(k,k,k);
        }
        model.pose(swing,breakage);
        if(tick<MusterTiming.FINISH){
            model.forge.assemble(tick,value>0?1:-1);
            try{
                model.paint(ms,buffers,value>0?0:1,breakage,tick);
            }finally{
                // Entities and GUI share each miniature. Never carry a hidden
                // crown, a reduced part scale or a displaced arm to another man.
                model.forge.release();
            }
        }else model.paint(ms,buffers,value>0?0:1,breakage,Float.POSITIVE_INFINITY);
        ms.popPose();
    }

    private static final class Miniature {
        final ModelPart body,torso;
        final CourtMotion motion;
        final MusterForge forge;
        final int kind;
        final List<ModelPart> parts;
        final RenderType[] skin=new RenderType[2], eyes=new RenderType[2];
        Miniature(int kind){
            this.kind=kind;
            var role=Gambit.COURT[kind-1];
            var root=CourtRenderer.bake(role.id).bakeRoot();
            motion=new CourtMotion(root,CourtRenderer.data(role.id));
            body=root.getChild("body");
            torso=(kind==KNIGHT?body.getChild("mount"):body).getChild("chest");
            forge=new MusterForge(kind,body,torso);
            parts=root.getAllParts().toList();
            for(int i=0;i<2;i++){
                skin[i]=RenderType.entityCutoutNoCull(CourtRenderer.colors(role,i==0?1:-1,""));
                eyes[i]=RenderType.eyes(CourtRenderer.colors(role,i==0?1:-1,"_glow"));
            }
            if(kind==PAWN){
                var shield=torso.getChild("armL").getChild("forearmL").getChild("fistL").getChild("shield");
                shield.getChild("split1").visible=shield.getChild("split2").visible=false;
            }
        }
        void pose(float swing,float broken){
            for(var p:parts) p.resetPose();
            motion.damage(0);
            if(broken>0){
                motion.play("death",20*broken);
                // Split rigid assemblies outwards after the joints fail, leaving
                // no live or damageable target under the flying components.
                int i=0;
                for(ModelPart p:parts){
                    i++;
                    if(p==body) continue;
                    p.x+=Mth.sin(i*3.23f)*12*broken;
                    p.y-=Mth.sin(broken*Mth.PI)*11;
                    p.z+=Mth.cos(i*5.38f)*9*broken;
                    p.zRot+=1.55f*Mth.cos(i*2.7f)*broken;
                }
                return;
            }
            if(swing<0 || swing>=SLIDE) return;
            float k=cycle(swing,9,10,18);
            switch(kind){
                case PAWN -> motion.play("cut",retime(swing,6,17));
                case KNIGHT -> motion.play("cut",retime(swing,7,17));
                case BISHOP -> motion.play("cast",retime(swing,14,26));
                case QUEEN -> {
                    if(swing<=3) motion.play("ready",swing*8/3);
                    else motion.play("sweep",retime(swing-3,13,28,6,15));
                }
                case ROOK -> {
                    torso.xRot+=.12f*k;
                    torso.getChild("ram").z-=6*k;
                }
                case KING -> {
                    motion.play("decree",swing*2);
                    torso.xRot+=.34f*k;
                    torso.getChild("armR").xRot-=.76f*k;
                }
            }
        }
        private float retime(float t,float contact,float end){return retime(t,contact,end,HIT,SLIDE);}
        private float retime(float t,float contact,float end,float hit,float finish){
            return t<hit?contact*t/hit:contact+(end-contact)*(t-hit)/(finish-hit);
        }
        void paint(PoseStack ms,MultiBufferSource buffers,int team,float broken,float tick){
            ms.pushPose();ms.scale(.5f,.5f,.5f);
            float tint=broken>0?.58f+.4f*broken:1;
            float cast=tick<17?1-ease((tick-5)/12):0;
            body.render(ms,buffers.getBuffer(skin[team]),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,
                    1-(team==0?.33f:0)*cast,tint-(team==0?.05f:.36f)*cast,tint-(team==0?0:.60f)*cast,1);
            if(tick>=17){
                float flare=tick<MusterTiming.FINISH?cycle(tick-17,4,5,10):0;
                body.render(ms,buffers.getBuffer(eyes[team]),LightTexture.FULL_BRIGHT,OverlayTexture.NO_OVERLAY,
                        .78f+.22f*flare,.81f+.19f*flare,.81f+.19f*flare,1);
            }
            ms.popPose();
        }
    }
}
