package dev.sinistergears;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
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
        for (var role : CourtPiece.values()) event.registerLayerDefinition(layer(role), () -> bake(role));
    }
    @SubscribeEvent public static void registerRenderer(EntityRenderersEvent.RegisterRenderers event) {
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
    @Override public ResourceLocation getTextureLocation(CourtServant unit) { return skins[unit.damageStage()]; }

    @Override protected float getFlipDegrees(CourtServant unit) { return 0; }

    private static float f(JsonArray a,int i) { return a.get(i).getAsFloat(); }
    private static JsonObject data(CourtPiece kind) {
        String path = "/assets/sinistergears/rigs/"+kind.id+".json";
        try (var stream = SinisterGears.class.getResourceAsStream(path);
             var reader = new InputStreamReader(Objects.requireNonNull(stream,path),StandardCharsets.UTF_8)) {
            return GsonHelper.parse(reader);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    private static LayerDefinition bake(CourtPiece kind) {
            var data = data(kind);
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
            if (!entity.isInvisible()) getParentModel().renderToBuffer(ms,buffers.getBuffer(type),LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY,.78f,.81f,.81f,1);
        }
    }

    static final class Rig extends EntityModel<CourtServant> {
        private final ModelPart body,mount,chest,head,armR,armL,clock,robe,shield;
        private final CourtMotion motion;
        private final List<ModelPart> parts;
        private final ModelPart[] wheels;

        Rig(ModelPart root,CourtPiece kind) {
            motion = new CourtMotion(root,data(kind));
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
            wheels = body.hasChild("wheelR0") ? new ModelPart[]{body.getChild("wheelR0"),body.getChild("wheelR1"),
                    body.getChild("wheelL0"),body.getChild("wheelL1")} : new ModelPart[0];
        }
        private float pulse(float age,float length) {
            return Mth.sin(Mth.PI*Mth.clamp(age/length,0,1));
        }
        private void gait(String side,float wave) {
            var front = mount.getChild("fore"+side);
            var back = mount.getChild("hind"+side);
            front.xRot += wave*.67f;
            back.xRot -= wave*.60f;
            front.getChild("knee"+side).xRot += Math.max(-wave,0)*.73f;
            back.getChild("hock"+side).xRot -= Math.max(wave,0)*.59f;
            mount.getChild("flank"+side).zRot += wave*.4f;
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
                case BRACE, CHARGE -> 26;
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
                float charge = action==CHARGE && t<25 ? 1 : 0;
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
                // A centaur's helm sits in front of the passenger's eyes.
                // In first person retain the pauldrons and sword below the sight line.
                var mc = Minecraft.getInstance();
                boolean ridden = unit.isVehicle();
                boolean ownView = ridden && mc.player!=null && mc.player.getVehicle()==unit
                        && mc.getCameraEntity()==mc.player && mc.options.getCameraType().isFirstPerson();
                head.visible = !ownView;
                chest.skipDraw = ownView;
                chest.getChild("cape").visible = !ownView;
                if (ridden && !unit.onGround()) {
                    for (String side : List.of("L","R")) {
                        var leg = mount.getChild("fore"+side);
                        leg.xRot -= .56f;
                        leg.getChild("knee"+side).xRot += .96f;
                        mount.getChild("hind"+side).xRot += .34f;
                    }
                } else {
                    gait("L",swing);
                    gait("R",-swing);
                }
                mount.y -= Math.abs(swing)*.47f;
                mount.getChild("tail").zRot += swing*.09f;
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
        @Override public void renderToBuffer(PoseStack ms,VertexConsumer out,int light,int overlay,float r,float g,float b,float a) {
            ms.pushPose();
            ms.translate(0,1.5,0);
            ms.scale(.5f,.5f,.5f);
            body.render(ms,out,light,overlay,r,g,b,a);
            ms.popPose();
        }
    }
}
