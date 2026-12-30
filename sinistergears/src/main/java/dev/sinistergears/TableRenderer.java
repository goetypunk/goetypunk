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
import static dev.sinistergears.ChessMotion.*;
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
    static float travel(Frame f,float age){return f.route.progress(age);}
    static boolean visible(Frame f,int sq,float age){return sq!=f.victim || age<f.route.clear;}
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
        var step=f.route.at(square,age);
        var origin=host.centerOf(square).subtract(man.getPosition(partial));
        double pitch=host.grand()?SunkenCourt.PITCH:Horologist.STEP;
        float ratio=host.grand()?2.98f:1;
        ms.translate(origin.x,origin.y,origin.z);
        ms.mulPose(Axis.YP.rotationDegrees(-host.south().toYRot()));
        ms.translate(step.x()*pitch,step.lift()*pitch,-step.z()*pitch);
        ms.mulPose(Axis.YP.rotationDegrees((sign>0?0:180)+step.yaw()));
        ms.scale(ratio,ratio,ratio);
        if(casting)MusterForge.sigil(ms,buffers,man.kind==PAWN?.34f:.43f,HEIGHT[man.kind],sign,square,host.round()==2,tick);
        if(tick<4){ms.popPose();return;}

        if(casting)MusterForge.rise(ms,tick,sign);
        float scale=HEIGHT[man.kind]/Gambit.COURT[man.kind-1].height;
        ms.scale(scale,-scale,scale);
        draw(ms,buffers,f,square,age,step,tick);
        ms.popPose();
    }

    /** GUI uses the same bones and local step clocks as the physical board. */
    static void draw(PoseStack ms,MultiBufferSource buffers,Frame f,int sq,float age,ChessMotion.Step step,float tick){
        int value=f.board.at(sq);
        int kind=Math.abs(value);
        if(kind==0 || !visible(f,sq,age)) return;
        if(MINI[kind]==null) MINI[kind]=new Miniature(kind);
        var model=MINI[kind];
        float swing=sq==f.from?f.route.swing(age):-1;
        float breakage=sq==f.victim?f.route.broken(age):0;
        ms.pushPose();
        if(breakage>0){
            float k=1-breakage*.45f;
            ms.scale(k,k,k);
        }
        model.pose(step,swing,breakage);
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
        final ModelPart body,torso,robe,mount;
        final ModelPart[] wheels;
        final CourtRenderer.Rig.LegRig[] legs;
        final KnightGait gait;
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
            mount=kind==KNIGHT?body.getChild("mount"):body;
            torso=mount.getChild("chest");
            robe=body.hasChild("robe")?body.getChild("robe"):null;
            legs=kind==KNIGHT?CourtRenderer.Rig.LegRig.bind(mount):null;
            gait=kind==KNIGHT?new KnightGait():null;
            wheels=kind==ROOK?new ModelPart[]{body.getChild("wheelR0"),body.getChild("wheelR1"),
                    body.getChild("wheelL0"),body.getChild("wheelL1")}:null;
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
        void pose(Step step,float swing,float broken){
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
            if(step!=Step.STILL) travel(step);
            if(swing<0 || swing>=WINDUP+BREAK){
                if(kind==QUEEN && step.turn()>0)motion.play("ready",8*step.turn());
                return;
            }
            float k=cycle(swing,WINDUP,WINDUP+1,WINDUP+BREAK);
            switch(kind){
                case PAWN -> motion.play("cut",retime(swing,6,17));
                case KNIGHT -> motion.play("cut",retime(swing,7,17));
                case BISHOP -> motion.play("cast",retime(swing,14,26));
                case QUEEN -> motion.play("sweep",retime(swing,13,28));
                case ROOK -> {
                    torso.xRot+=.12f*k;
                    torso.getChild("ram").z-=6*k;
                }
                case KING -> {
                    motion.play("decree",retime(swing,18,36));
                    torso.xRot+=.34f*k;
                    torso.getChild("armR").xRot-=.76f*k;
                }
            }
        }
        private float retime(float t,float contact,float end){
            return t<WINDUP?contact*t/WINDUP:contact+(end-contact)*(t-WINDUP)/BREAK;
        }
        private void travel(Step step){
            float drive=step.walk();
            if(kind==KNIGHT){
                if(step.lift()>0){
                    // The forelegs fold first. The rear pair follows a beat
                    // later and drops beneath the saddle before touchdown.
                    float t=step.jump(),fold=cycle(t,.32f,.49f,.95f),push=cycle(t,.20f,.30f,.82f);
                    mount.xRot-=.18f*push-.13f*cycle(t,.72f,.80f,1);
                    for(String side:List.of("L","R")){
                        var fore=mount.getChild("fore"+side);
                        var hind=mount.getChild("hind"+side);
                        fore.xRot-=.85f*fold;
                        fore.getChild("knee"+side).xRot+=1.24f*fold;
                        hind.xRot+=.48f*push;
                        hind.getChild("hock"+side).xRot-=.66f*cycle(t,.50f,.55f,.91f);
                    }
                    torso.xRot+=.16f*fold;
                    torso.getChild("cape").xRot+=.59f*fold;
                    mount.getChild("tail").xRot+=.24f*push;
                }else if(drive>0){
                    // Only the last short step onto the vacated square is grounded.
                    gait.solve(step.distance()/.58,.27,drive,1,0,false,false,0);
                    for(int i=0;i<legs.length;i++) legs[i].use(gait.legs[i]);
                    mount.y+=gait.drop;
                    mount.xRot+=gait.pitch;
                    mount.getChild("tail").xRot+=gait.tail;
                }
                return;
            }
            if(kind==ROOK){
                // Twelve identical teeth per wheel. End on a whole tooth when
                // the server replaces the moving pose with the resting one.
                float stride=step.distance()*(8*Mth.PI/6)/.44f;
                CourtMotion.roll(wheels,torso,stride,drive);
                torso.getChild("clock").zRot+=Mth.PI*step.distance();
                return;
            }
            if(drive<=0)return;
            float stride=step.distance()*10;
            float beat=CourtMotion.swing(stride,kind==PAWN?.53f:.45f,drive);
            CourtMotion.walk(body,torso,robe,kind==PAWN,beat,drive);
            if(kind==PAWN){
                torso.getChild("armR").xRot-=beat*.09f;
                torso.getChild("armL").xRot+=beat*.075f;
                torso.getChild("armL").getChild("forearmL").xRot+=beat*.055f;
            }else if(kind==BISHOP)torso.getChild("armR").xRot-=beat*.07f;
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
