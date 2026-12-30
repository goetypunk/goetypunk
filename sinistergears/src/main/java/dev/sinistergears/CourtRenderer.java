package dev.sinistergears;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static dev.sinistergears.CourtPiece.*;
import static dev.sinistergears.CourtServant.*;
import static dev.sinistergears.CourtMotion.*;

@Mod.EventBusSubscriber(modid=SinisterGears.ID, value=Dist.CLIENT, bus=Mod.EventBusSubscriber.Bus.MOD)
public final class CourtRenderer extends MobRenderer<CourtServant,CourtRenderer.Rig> {
    private static ModelLayerLocation layer(CourtPiece role) { return new ModelLayerLocation(SinisterGears.id(role.id),"main"); }
    private final ResourceLocation[] skins;

    @SubscribeEvent public static void registerModel(EntityRenderersEvent.RegisterLayerDefinitions event) {
        for (var role : CourtPiece.values()) event.registerLayerDefinition(layer(role), () -> bake(role.id));
    }
    @SubscribeEvent public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(RuinSentry.TYPE.get(),ctx -> new CourtRenderer(ctx,SOLDIER));
        for (var role : CourtPiece.values()) event.registerEntityRenderer(role.type.get(),ctx -> new CourtRenderer(ctx,role));
    }
    private CourtRenderer(EntityRendererProvider.Context ctx,CourtPiece role) {
        super(ctx,new Rig(ctx.bakeLayer(layer(role)),role),role.width*.59f);
        skins = new ResourceLocation[] {
                SinisterGears.id("textures/entity/"+role.id+".png"),
                SinisterGears.id("textures/entity/"+role.id+"_cracked.png"),
                SinisterGears.id("textures/entity/"+role.id+"_fractured.png")};
        addLayer(new Eyes(this,role));
    }
    private static final String[] WEAR={"","_cracked","_fractured"};
    static ResourceLocation colors(CourtPiece role,int team,String suffix){
        return SinisterGears.id("textures/entity/"+(team==0?"":team>0?"ivory/":"onyx/")+role.id+suffix+".png");
    }
    @Override public ResourceLocation getTextureLocation(CourtServant unit) {
        return unit.livery()==0?skins[unit.damageStage()]:colors(unit.piece(),unit.livery(),WEAR[unit.damageStage()]);
    }

    @Override protected float getFlipDegrees(CourtServant unit) { return 0; }

    private static float f(JsonArray a,int i) { return a.get(i).getAsFloat(); }
    static JsonObject data(String id) {
        String path = "/assets/sinistergears/rigs/"+id+".json";
        try (var stream = SinisterGears.class.getResourceAsStream(path);
             var reader = new InputStreamReader(Objects.requireNonNull(stream,path),StandardCharsets.UTF_8)) {
            return GsonHelper.parse(reader);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    static LayerDefinition bake(String id) {
            var data = data(id);
            var mesh = new MeshDefinition();
            var parts = new HashMap<String,PartDefinition>();
            for (var el : data.getAsJsonArray("parts")) {
                var node = el.getAsJsonObject();
                String key = node.get("name").getAsString();
                var base = node.get("parent").isJsonNull() ? mesh.getRoot() : parts.get(node.get("parent").getAsString());
                var cubes = CubeListBuilder.create();
                for (var box : node.getAsJsonArray("boxes")) {
                    var q = box.getAsJsonArray();
                    cubes.texOffs(q.get(6).getAsInt(),q.get(7).getAsInt())
                            .addBox(f(q,0),f(q,1),f(q,2),f(q,3),f(q,4),f(q,5),new CubeDeformation(f(q,8)));
                }
                var p = node.getAsJsonArray("pivot");
                var a = node.getAsJsonArray("rotation");
                var pose = PartPose.offsetAndRotation(f(p,0),f(p,1),f(p,2),f(a,0)*Mth.DEG_TO_RAD,
                        f(a,1)*Mth.DEG_TO_RAD,f(a,2)*Mth.DEG_TO_RAD);
                parts.put(key,base.addOrReplaceChild(key,cubes,pose));
            }
            int size = data.get("size").getAsInt();
            return LayerDefinition.create(mesh,size,size);
    }

    private static final class Eyes extends RenderLayer<CourtServant,Rig> {
        private final RenderType type;
        Eyes(CourtRenderer parent,CourtPiece role) {
            super(parent);
            type = RenderType.eyes(SinisterGears.id("textures/entity/"+role.id+"_glow.png"));
        }
        @Override public void render(PoseStack ms,MultiBufferSource buffers,int light,CourtServant entity,float a,float b,
                                     float t,float age,float yaw,float pitch) {
            if (!entity.isInvisible()) getParentModel().renderToBuffer(ms,buffers.getBuffer(entity.livery()==0?type:
                    RenderType.eyes(colors(entity.piece(),entity.livery(),"_glow"))),LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY,.78f,.81f,.81f,1);
        }
    }

    static final class Rig extends EntityModel<CourtServant> {
        private final ModelPart body,mount,chest,head,armR,armL,clock,robe,shield;
        private final CourtMotion motion;
        private final List<ModelPart> parts;
        private final ModelPart[] wheels;
        private final LegRig[] legs;
        private final ModelPart[] sprocket;
        private boolean saddleView;
        private float viewPitch,viewYaw,cutTime,cutAim,hoofBeat;
        private double eyeX,eyeY,eyeZ;

        Rig(ModelPart root,CourtPiece kind) {
            motion = new CourtMotion(root,data(kind.id));
            parts = root.getAllParts().toList();
            body = root.getChild("body");
            mount = body.hasChild("mount") ? body.getChild("mount") : body;
            chest = mount.getChild("chest");
            head = chest.getChild("head");
            armR = chest.hasChild("armR") ? chest.getChild("armR") : null;
            armL = chest.hasChild("armL") ? chest.getChild("armL") : null;
            shield = kind==SOLDIER ? armL.getChild("forearmL").getChild("fistL").getChild("shield") : null;
            clock = chest.hasChild("clock") ? chest.getChild("clock") : null;
            robe = body.hasChild("robe") ? body.getChild("robe") : null;
            legs = kind==KNIGHT ? new LegRig[]{new LegRig(mount,"L",true),new LegRig(mount,"L",false),
                    new LegRig(mount,"R",true),new LegRig(mount,"R",false)} : null;
            sprocket=kind==KNIGHT ? new ModelPart[16] : null;
            if (sprocket!=null) {
                for (int i=0;i<16;i++) {
                    String flank=i<8 ? "flankL" : "flankR";
                    sprocket[i]=mount.getChild(flank).getChild(flank+"t"+i%8);
                }
            }
            wheels = body.hasChild("wheelR0") ? new ModelPart[]{body.getChild("wheelR0"),body.getChild("wheelR1"),
                    body.getChild("wheelL0"),body.getChild("wheelL1")} : new ModelPart[0];
        }
        private float pulse(float age,float length) {
            return Mth.sin(Mth.PI*Mth.clamp(age/length,0,1));
        }
        private static final class LegRig {
            private final ModelPart upper,shin,foot;
            LegRig(ModelPart mount,String side,boolean hind) {
                upper=mount.getChild((hind?"hind":"fore")+side);
                shin=upper.getChild((hind?"hock":"knee")+side);
                foot=shin.getChild((hind?"rearShoe":"shoe")+side);
            }
            void use(KnightGait.Leg step) {
                upper.y=(float)step.hipY;
                upper.z=(float)step.hipZ;
                upper.setRotation((float)step.thigh,0,(float)step.side);
                shin.xRot=(float)step.joint;
                foot.setRotation((float)step.shoe,(float)step.shoeYaw,(float)step.shoeRoll);
            }
        }
        private void ground(KnightGait g,float partial,boolean ridden,float saddleDrop) {
            g.sample(partial,ridden,saddleDrop);
            for (ModelPart tooth:sprocket) tooth.zRot+=(float)g.gear;
            if (!g.active) return;
            for (int i=0;i<legs.length;i++) legs[i].use(g.legs[i]);
            if (!ridden) {
                mount.y+=(float)g.drop;
                mount.xRot+=(float)g.pitch;
                chest.xRot+=(float)g.lean;
                head.xRot+=(float)g.nod;
            }
            var tail=mount.getChild("tail");
            var mid=tail.getChild("tailMid");
            var tip=mid.getChild("tailTip");
            tail.xRot+=(float)g.tail;
            mid.xRot+=(float)g.tailMid;
            tip.xRot+=(float)g.tailTip;
            tail.zRot+=(float)g.tailSide;
            mid.zRot+=(float)g.midSide;
            tip.zRot+=(float)g.tipSide;
        }
        private void queenPose(QueenServant queen,float t,float grip) {
            if (t<0 || t>=queen.swordDuration() || grip<QueenServant.GUARD_TICKS) {
                if (grip>0) motion.play("ready",grip);
                return;
            }
            // Only compress the wind-up left after regripping. Match both
            // the authored time and velocity well before the damage event.
            float join=queen.action()==CUT?9:10;
            float draw=queen.drawTicks();
            if (draw>0 && t<join) {
                float x=Mth.clamp((t-draw)/(join-draw),0,1);
                t=join*x+draw*x*x*(1-x);
            }
            switch (queen.action()) {
                case CUT -> motion.play("sweep",t);
                case CAST -> motion.play("cast",t);
                case IMPRISON -> motion.play("imprison",t);
                case RELEASE -> motion.play("release",t);
            }
        }
        @Override public void setupAnim(CourtServant unit,float stride,float strength,float age,float yaw,float pitch) {
            for (var p : parts) p.resetPose();
            saddleView=false;
            int damage = unit.damageStage();
            motion.damage(damage);
            CourtPiece k = unit.piece();
            if (unit.isUnmasked()) {
                head.getChild("masque").visible=false;
                head.getChild("relic").visible=false;
                head.getChild("underface").visible=true;
            }
            head.visible=true;
            chest.skipDraw=false;
            if (k==KNIGHT) chest.getChild("cape").visible=true;
            if (shield!=null) {
                shield.visible = unit.shieldPoints()>0;
                shield.getChild("guard2").visible = unit.shieldPoints()>=2;
                shield.getChild("guard3").visible = unit.shieldPoints()>=3;
                shield.getChild("split2").visible = unit.shieldPoints()<=2;
                shield.getChild("split1").visible = unit.shieldPoints()==1;
            }
            float partial = age-unit.tickCount;
            float t = unit.actionAge(partial);
            int action = unit.action();
            if (unit.deathTime>0 || unit.isDeadOrDying()) {
                motion.play("death",Math.max(0,unit.deathTime+partial));
                return;
            }
            float idleAge = (age+Math.floorMod(unit.getId()*31,148)) % 148f;
            boolean quiet = action==0 || t>=switch (action) {
                case LEAP -> 32;
                case CUT -> k==QUEEN ? QueenServant.CUT_LENGTH : 24;
                case CAST -> 26;
                case DECREE -> 36;
                case IMPRISON -> 105;
                case RELEASE -> 18;
                case BRACE -> 26;
                case CHARGE -> CourtServant.CHARGE_TICKS;
                default -> 24;
            };
            float grip=unit instanceof QueenServant queen?queen.swordGuard(partial):0;
            if (quiet && grip==0 && strength<.085f && !unit.isVehicle() && unit.onGround() && idleAge<35)
                motion.play("idle",idleAge);
            if (k == CHARIOT) {
                head.yRot += Mth.clamp(yaw*Mth.DEG_TO_RAD,-.85f,.85f)*.28f;
                head.xRot += Mth.clamp(pitch*Mth.DEG_TO_RAD,-.5f,.5f)*.33f;
                chest.y += Mth.sin(age*.135f)*.38f+Mth.sin(age*1.41f)*.1f;
                clock.zRot += age*.06f;
                for (var wheel : wheels) wheel.xRot -= stride*.44f;
                float brace = action==BRACE ? Mth.clamp(t/9,0,1) : 0;
                float charge = action==CHARGE && t<CourtServant.CHARGE_TICKS ? 1 : 0;
                float crash = action==IMPACT ? pulse(t,9) : 0;
                chest.xRot += .055f*brace-.05f*charge+.09f*crash;
                chest.y += brace*.72f+Mth.sin(stride*3)*strength*.38f;
                chest.getChild("ram").z += 3*brace-4*charge+2.55f*crash;
                return;
            }
            // A pawl advances one tooth every 22 ticks, then catches.
            float clockTime = age+Math.floorMod(unit.getId()*31,110);
            if (clock!=null) clock.zRot += ratchet(clockTime/22f,.81f)*(Mth.PI/8);
            boolean leaping = k==KNIGHT && action==LEAP && t>=0 && t<32;
            float travel = (float)Math.hypot(unit.getX()-unit.xo,unit.getZ()-unit.zo);
            boolean cutting = k==QUEEN && action==CUT && t>=0 && t<QueenServant.CUT_LENGTH;
            float locomotion = leaping || cutting ? 0 : Math.min(Math.min(strength,1),travel*8f);
            float pace = k==KNIGHT ? .41f : k==SOLDIER ? .53f : .45f;
            float swing = Mth.cos(ratchet(stride*pace*2/Mth.PI,.23f)*Mth.HALF_PI)*locomotion;
            head.yRot += Mth.clamp(yaw*Mth.DEG_TO_RAD,-.72f,.72f)*(leaping?.17f:.65f);
            head.xRot += Mth.clamp(pitch*Mth.DEG_TO_RAD,-.48f,.48f)*(leaping?.12f:.56f);
            if (k == KNIGHT) {
                var mc = Minecraft.getInstance();
                boolean ridden = unit.isVehicle();
                saddleView = ridden && mc.player!=null && mc.player.getVehicle()==unit
                        && mc.getCameraEntity()==mc.player && mc.options.getCameraType().isFirstPerson();
                if (saddleView) {
                    // This rig is shared by all knights. Only change the rider's
                    // pass, and reconstruct the camera origin in model space.
                    var camera=mc.gameRenderer.getMainCamera();
                    var eye=camera.getPosition().subtract(unit.getPosition(partial));
                    float bodyYaw=Mth.rotLerp(partial,unit.yBodyRotO,unit.yBodyRot);
                    float sn=Mth.sin(bodyYaw*Mth.DEG_TO_RAD),cs=Mth.cos(bodyYaw*Mth.DEG_TO_RAD);
                    eyeX=eye.x*cs+eye.z*sn;
                    eyeY=-eye.y;
                    eyeZ=eye.x*sn-eye.z*cs;
                    viewYaw=Mth.wrapDegrees(camera.getYRot()-bodyYaw);
                    viewPitch=camera.getXRot();
                    cutTime=action==CUT && t>=0 && t<17 ? t : 0;
                    cutAim=unit instanceof KnightServant knight ? knight.mountedAim() : 0;
                    hoofBeat=swing;
                    var fore=armR.getChild("forearmR");
                    fore.setPos(0,0,0);
                    fore.setRotation(0,0,0);
                    fore.getChild("fistR").setRotation(0,0,0);
                    return;
                }
                if (ridden && !unit.onGround()) {
                    for (String side : List.of("L","R")) {
                        var leg = mount.getChild("fore"+side);
                        leg.xRot -= .56f;
                        leg.getChild("knee"+side).xRot += .96f;
                        mount.getChild("hind"+side).xRot += .34f;
                    }
                    var tail=mount.getChild("tail");
                    var strands=tail.getChild("tailMid");
                    tail.zRot += swing*.075f;
                    tail.xRot += locomotion*.18f;
                    strands.zRot += Mth.sin(stride*pace-.62f)*locomotion*.105f;
                    strands.getChild("tailTip").zRot += Mth.sin(stride*pace-1.22f)*locomotion*.13f;
                } else if (!leaping && unit instanceof KnightServant knight && knight.gait!=null) {
                    ground(knight.gait,partial,ridden,-Math.abs(swing)*.47f);
                    if (!ridden) swing=knight.gait.active ? (float)knight.gait.brace : 0;
                }
                if (ridden) mount.y -= Math.abs(swing)*.47f;
                if (ridden) chest.getChild("cape").xRot = .04f;
                else chest.getChild("cape").xRot += locomotion*.29f;
                chest.xRot += locomotion*.06f;
            } else {
                float step = k==SOLDIER ? .69f : .39f;
                body.getChild("legR").xRot += swing*step;
                body.getChild("legL").xRot -= swing*step;
                chest.y -= Math.abs(swing)*.31f;
                if (robe!=null) {
                    robe.zRot += swing*.026f;
                    robe.xRot += .031f*locomotion;
                }
            }
            if (k==SOLDIER || k==KNIGHT) {
                if (shield!=null) motion.play("guard",unit.blockAge(partial));
                if (leaping) motion.play("leap",t);
                else if (action==CUT && t<17) {
                    float elapsed = unit.isVehicle() ? t<3 ? t*(7f/3f) : 7+(t-3)*.84f : t;
                    if (unit.isVehicle() && unit instanceof KnightServant rider)
                        chest.yRot += rider.mountedAim()*cycle(elapsed,3,9,16);
                    motion.play("cut",elapsed);
                } else {
                    armR.xRot -= swing*.09f;
                    armL.xRot += swing*.075f;
                    armL.getChild("forearmL").xRot += swing*.055f;
                }
            } else if (k==BISHOP) {
                if (action==CAST && t<26) motion.play("cast",t);
                else armR.xRot-=.07f*swing;
            } else if (unit instanceof QueenServant queen) {
                queenPose(queen,t,grip);
            } else if (k==KING) {
                if (action==DECREE) motion.play("decree",t);
            }
        }
        /** Render the real gauntlet, wrist and blade below the rider's line of
         * sight. The backswing, tick-three contact and recovery match guardRider.
         * This pass never hides the player's own item or affects other viewers. */
        private void riderArm(PoseStack ms,VertexConsumer out,int light,int overlay,float r,float g,float b,float a) {
            var mc=Minecraft.getInstance();
            if (mc.player==null || mc.player.isScoping()) return;
            float tangent=(float)Math.tan(mc.options.fov().get()*Mth.DEG_TO_RAD*.5f);
            float aspect=(float)mc.getWindow().getWidth()/Math.max(mc.getWindow().getHeight(),1);
            float lift=cycle(cutTime,1.42f,1.62f,2.68f);
            float pass=cycle(cutTime,3.15f,3.32f,9.4f);
            // Pitch the point down before sweeping across the target. On the
            // return keep it low until the wrist has cleared the reticle.
            float sweep=cycle(cutTime-1.76f,1.4f,1.56f,7.64f);
            float follow=cycle(cutTime-2.85f,2.4f,3.4f,10.6f);
            float low=follow*(1+.8f*(1-follow));
            float x=.315f+.155f*lift-.139f*sweep-.292f*follow+.09f*cutAim*sweep;
            float y=.564f-.143f*lift-.06f*pass+.024f*hoofBeat;
            float reach=.68f+.072f*pass;
            ms.translate(2*eyeX,2*eyeY,2*eyeZ);
            ms.mulPose(Axis.YP.rotationDegrees(viewYaw));
            ms.mulPose(Axis.XP.rotationDegrees(viewPitch));
            ms.translate(-2*reach*tangent*aspect*x,2*reach*tangent*y,-2*reach);
            float scale=tangent*.634f;
            ms.scale(scale,scale,scale);
            var fore=armR.getChild("forearmR");
            var fist=fore.getChild("fistR");
            // Pivot both pieces at the wrist. The elbow always remains on
            // the lower right, even as the leading edge sweeps to the left.
            ms.pushPose();
            ms.mulPose(Axis.YP.rotationDegrees(-34-28*pass-22*follow));
            ms.mulPose(Axis.XP.rotationDegrees(-127-9*lift));
            ms.translate(0,-fist.y/16,0);
            fist.visible=false;
            fore.render(ms,out,light,overlay,r,g,b,a);
            fist.visible=true;
            ms.popPose();
            ms.mulPose(Axis.YP.rotationDegrees(26+15*lift-34*sweep-57*follow+13*cutAim*sweep));
            ms.mulPose(Axis.XP.rotationDegrees(52-33*lift+31*pass+38*low+2*hoofBeat));
            ms.mulPose(Axis.YP.rotationDegrees(-24-54*pass-64*follow));
            ms.translate(0,-fist.y/16,0);
            fist.render(ms,out,light,overlay,r,g,b,a);
        }
        @Override public void renderToBuffer(PoseStack ms,VertexConsumer out,int light,int overlay,float r,float g,float b,float a) {
            ms.pushPose();
            ms.translate(0,1.5,0);
            ms.scale(.5f,.5f,.5f);
            if (saddleView) riderArm(ms,out,light,overlay,r,g,b,a);
            else body.render(ms,out,light,overlay,r,g,b,a);
            ms.popPose();
        }
    }
}
