package dev.sgtest;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.sinistergears.CourtPiece;
import dev.sinistergears.CourtServant;
import dev.sinistergears.KnightServant;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import org.joml.Vector3f;

import java.lang.reflect.Field;
import java.util.Locale;
import java.util.Objects;

/** Optional isolated track. The client observes the baked ModelParts after the actual render pass. */
final class GaitTest {
    private static final double[] SPEED={.105,.255,.45,.815};
    private static final int BEGIN=90, EACH=105, RIDE=BEGIN+4*EACH;
    private static final String[][] PATHS={{"hindL","hockL","rearShoeL"},{"foreL","kneeL","shoeL"},
            {"hindR","hockR","rearShoeR"},{"foreR","kneeR","shoeR"}};
    private BlockPos stage;
    private CourtServant knight;
    private Mob mark;
    private volatile int watch=-1;
    private int startCut=-1;
    private double startZ;
    private boolean struck;
    private ArmorStand camera;
    private Field hub;
    private int last=-1,frames;
    private final int[] seen=new int[5];
    private final int[] raised=new int[5];
    private final int[] planted=new int[5];
    private volatile boolean captured;
    private double height;
    private static void log(String s) { System.out.println("SG GAIT "+s); }
    private static void require(boolean passed,String what) {
        if (!passed) throw new AssertionError(what);
        log("PASS "+what);
    }
    private void prepare(ServerLevel world,ServerPlayer player) {
        stage=player.blockPosition().atY(242);
        player.setGameMode(GameType.CREATIVE);
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,1300,0,false,false,false));
        world.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,world.getServer());
        world.setDayTime(3500);
        for (int z=-43;z<=43;z++) {
            int u=Math.floorMod(z,6),d=Math.abs(3-u);
            for (int x=-8;x<=4;x++) {
                var block=x==2 || x==-2 ? u==3 ? Blocks.SHROOMLIGHT : Blocks.WAXED_CUT_COPPER :
                        Math.abs(x)<2 ? Blocks.POLISHED_BASALT : Blocks.POLISHED_BLACKSTONE_BRICKS;
                world.setBlockAndUpdate(stage.offset(x,-1,z),block.defaultBlockState());
            }
            for (int h=0;h<9;h++) {
                var block=d==3 || h==7-d ? Blocks.POLISHED_BASALT :
                        h==0 || h==8 ? Blocks.WAXED_CUT_COPPER :
                        h<7-d ? Blocks.NETHER_BRICKS : Blocks.POLISHED_BLACKSTONE_BRICKS;
                if(d==3 && (h==1 || h==4))block=Blocks.CHISELED_POLISHED_BLACKSTONE;
                if(d==0 && h==3)block=Blocks.GILDED_BLACKSTONE;
                world.setBlockAndUpdate(stage.offset(4,h,z),block.defaultBlockState());
            }
            if (d==3) {
                world.setBlockAndUpdate(stage.offset(3,2,z),Blocks.POLISHED_BLACKSTONE.defaultBlockState());
                world.setBlockAndUpdate(stage.offset(3,3,z),Blocks.SOUL_LANTERN.defaultBlockState());
                world.setBlockAndUpdate(stage.offset(-2,3,z),Blocks.LIGHT.defaultBlockState());
            }
        }
        player.teleportTo(world,stage.getX()-6.5,242,stage.getZ()+.5,-90,0);
    }
    private void spawn(ServerLevel world,ServerPlayer player,double z,boolean mount) {
        if (knight!=null) knight.discard();
        Vec3 at=Vec3.atBottomCenterOf(stage).add(0,0,z);
        knight=Objects.requireNonNull(CourtPiece.KNIGHT.type.get().create(world));
        knight.setTrueOwner(player);
        knight.setFollowing();
        knight.moveTo(at.x,at.y,at.z,0,0);
        knight.setOnGround(true);
        knight.setYBodyRot(0);
        knight.setYHeadRot(0);
        knight.setNoAi(!mount);
        knight.setPersistenceRequired();
        if (!world.addFreshEntity(knight)) throw new IllegalStateException("spawn knight");
        watch=knight.getId();
        if (mount) {
            player.teleportTo(world,at.x,at.y,at.z-.54,0,0);
            player.getAbilities().flying=false;
            player.onUpdateAbilities();
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            require(player.interactOn(knight,InteractionHand.MAIN_HAND).consumesAction()
                    && knight.getControllingPassenger()==player,"owner mounts");
            mark=Objects.requireNonNull(EntityType.HUSK.create(world));
            mark.setNoAi(true);
            mark.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            mark.getAttribute(Attributes.ARMOR).setBaseValue(0);
            mark.setHealth(200);
            mark.moveTo(at.x-1.42,at.y,at.z+14,180,0);
            if (!world.addFreshEntity(mark)) throw new IllegalStateException("spawn mark");
        }
    }
    boolean step(ServerLevel world,ServerPlayer player,int tick) {
        if (tick==20) prepare(world,player);
        if (tick>=BEGIN && tick<RIDE) {
            int n=(tick-BEGIN)/EACH, t=(tick-BEGIN)%EACH;
            double v=SPEED[n];
            if (t==0) spawn(world,player,-36*v,false);
            if (t>=12 && t<84) {
                knight.setDeltaMovement(Vec3.ZERO);
                knight.move(MoverType.SELF,new Vec3(0,-.08,v));
                knight.setOnGround(true);
            }
            if(t==100) log("lane "+n+" endpoint "+knight.position().subtract(Vec3.atBottomCenterOf(stage)));
        }
        int r=tick-RIDE;
        if (r==0) spawn(world,player,-21,true);
        if (r>=1 && r<90) {
            if (knight.action()==CourtServant.CUT && startCut<0) {
                startCut=tick;
                startZ=knight.getZ();
            }
            if (mark.getHealth()<200 && !struck) {
                struck=true;
                // The client drives the mount. The server may have received
                // its last position before Entity.xo was set in this tick.
                double travel=knight.getZ()-startZ;
                require(mark.getHealth()==180 && tick-startCut==3 && knight.isVehicle()
                        && travel>.4,"moving mounted strike, tick "+(tick-startCut)
                        +", damage "+(200-mark.getHealth())+", travel "+travel);
            }
        }
        if(r==96) {
            require(struck && player.getVehicle()==knight,"rider remains in saddle after cut");
            require(captured,"client recorded live rig");
            for (int i=0;i<5;i++)
                require(seen[i]>24 && planted[i]==15 && raised[i]==15,"lane "+i+" frames "
                        +seen[i]+" planted "+planted[i]+" raised "+raised[i]);
            require(height>-.025,"no shoe below floor, minimum clearance "+height/32);
            return true;
        }
        return false;
    }
    void input(MovementInputUpdateEvent e,int t) {
        if (t>=RIDE && e.getEntity().getVehicle() instanceof KnightServant)
            e.getInput().forwardImpulse=t>=RIDE+18 && t<RIDE+60 ? 1f:0;
    }
    void client(Minecraft mc,int t) {
        mc.options.hideGui=true;
        if (mc.options.fov().get()!=48) mc.options.fov().set(48);
        if (t>=RIDE) {
            if (mc.getCameraEntity()!=mc.player) mc.setCameraEntity(mc.player);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            mc.player.setXRot(17);
            mc.player.setYRot(0);
        }
    }
    void frame(TickEvent.RenderTickEvent e,int t) {
        Minecraft mc=Minecraft.getInstance();
        if (mc.level==null || mc.player==null || t<BEGIN || mc.screen!=null) return;
        if (!(mc.level.getEntity(watch) instanceof KnightServant k)) return;
        if (e.phase==TickEvent.Phase.START && t<RIDE) {
            if (camera==null) camera=new ArmorStand(mc.level,0,242,0);
            double off=2.14-camera.getEyeHeight();
            camera.setPos(k.getX()-4.96,k.getY()+off,k.getZ()+.872);
            camera.xOld=camera.xo=k.xo-4.96;
            camera.yOld=camera.yo=k.yo+off;
            camera.zOld=camera.zo=k.zo+.872;
            camera.setYRot(-100);
            camera.yRotO=-100;
            camera.yHeadRot=camera.yHeadRotO=-100;
            camera.setXRot(5.1f);
            camera.xRotO=5.1f;
            if (mc.getCameraEntity()!=camera)mc.setCameraEntity(camera);
        }
        int n=(t-BEGIN)/EACH,s=(t-BEGIN)%EACH;
        if (e.phase==TickEvent.Phase.END && last!=t && (s>=26 && s<69 || s==99)) {
            last=t;
            Screenshot.grab(mc.gameDirectory,mc.getMainRenderTarget(),
                    msg->System.out.println("SG gait_frame "+n+"_"+s+" "+msg));
        }
    }
    void mesh(RenderLivingEvent.Post<?,?> event,int t) {
        if (!(event.getEntity() instanceof KnightServant k) || k.getId()!=watch || t<BEGIN) return;
        int n=(t-BEGIN)/EACH,s=(t-BEGIN)%EACH;
        if (n>4) return;
        try {
            var model=event.getRenderer().getModel();
            if(hub==null) {
                hub=model.getClass().getDeclaredField("mount");
                hub.setAccessible(true);
            }
            var m=(ModelPart)hub.get(model);
            int down=0,up=0;
            double[] h=new double[4];
            for(int i=0;i<4;i++) {
                PoseStack p=new PoseStack();
                m.translateAndRotate(p);
                ModelPart j=m;
                for (String id:PATHS[i]) {
                    j=j.getChild(id);
                    j.translateAndRotate(p);
                }
                var matrix=p.last().pose();
                h[i]=100;
                float rim=i%2==0?.0428f:.0456f;
                for(float x:new float[]{-4.5f-rim,4.5f+rim}) for(float z:new float[]{-6.92f-rim,4.08f+rim})
                    h[i]=Math.min(h[i],-16*matrix.transformPosition(x/16,(5.64f+rim)/16,z/16,new Vector3f()).y());
                height=Math.min(height,h[i]);
                if(h[i]<.047) down|=1<<i;
                if(h[i]>.7) up|=1<<i;
            }
            if (s>=24 && s<75) {
                seen[n]++;
                planted[n]|=down;
                raised[n]|=up;
            }
            log(String.format(Locale.ROOT,"SAMPLE %d %d %d %.5f %.6f %.6f %b %x %.4f %.4f %.4f %.4f %.5f %.5f %.6f %.6f %d",
                    n,s,k.tickCount,event.getPartialTick(),k.getZ()-k.zo,k.getZ(),k.onGround(),down,
                    h[0],h[1],h[2],h[3],m.xRot,m.y,m.getChild("flankL").getChild("flankLt0").zRot,
                    m.getChild("chest").getChild("armR").xRot,k.action()));
            if (++frames>120) captured=true;
        } catch(ReflectiveOperationException ex) { throw new IllegalStateException(ex); }
    }
}
