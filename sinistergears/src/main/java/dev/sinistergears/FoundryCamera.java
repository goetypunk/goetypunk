package dev.sinistergears;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** The tabletop is the world itself. Temporarily supply a local eye while
 * rendering. It never joins the level and is absent on all simulation ticks.
 * Project the real render matrices instead of guessing at FOV / GUI scale.
 */
@Mod.EventBusSubscriber(modid=SinisterGears.ID,value=Dist.CLIENT)
public final class FoundryCamera {
    private static ArmorStand mount;
    private static Entity previous;
    private static ClockScreen current;
    private final Matrix4f projection=new Matrix4f();
    private Vec3 eye;
    private SunkenCourt court;
    private int width,height;
    private boolean captured,reveal;
    void invalidate(){captured=false;}
    private static final float PITCH=74f;
    // Each viewer has an independent camera. The furthest setting stays
    // below the vaulted roof, the closest above the tallest piece.
    private static final double LOW=16, HIGH=36, NORMAL=32;
    private static final double SLOPE=1/Math.tan(Math.toRadians(PITCH));
    private double heightNow=NORMAL, fileNow, rankNow=12;
    private double targetHeight=NORMAL, targetFile, targetRank=12;
    private long sampled;
    void recenter(){targetHeight=NORMAL;targetFile=0;targetRank=12;}
    void zoom(double x,double y,double steps){
        if(!ready() || reveal || !Double.isFinite(steps) || steps==0)return;
        double h=Math.max(LOW,Math.min(HIGH,targetHeight-2*steps));
        if(h==targetHeight)return;
        // Approach the square under the pointer. Backing out gradually
        // recentres so both back ranks always fit again at normal height.
        double mid=12+(h-NORMAL)*SLOPE;
        double span=Math.max(0,NORMAL-h)*.86;
        Vec3 aim=ground(x,y);
        if(h<targetHeight && aim!=null){
            double ratio=(h-.05)/(heightNow-.05);
            targetFile=court.file(aim)+(fileNow-court.file(aim))*ratio;
            targetRank=court.rank(aim)+(rankNow-court.rank(aim))*ratio;
        }else{
            double factor=span/Math.max(.001,(NORMAL-targetHeight)*.86);
            targetFile*=factor;
            targetRank=mid+(targetRank-12-(targetHeight-NORMAL)*SLOPE)*factor;
        }
        targetHeight=h;
        targetFile=Math.max(-span,Math.min(span,targetFile));
        targetRank=Math.max(mid-span,Math.min(mid+span,targetRank));
    }
    private void glide(){
        long now=System.nanoTime();
        double alpha=sampled==0?1:1-Math.exp(-Math.min(.1,(now-sampled)*1e-9)*15);
        sampled=now;
        heightNow+=(targetHeight-heightNow)*alpha;
        fileNow+=(targetFile-fileNow)*alpha;
        rankNow+=(targetRank-rankNow)*alpha;
    }

    private static double ease(double u){
        u=Math.min(1,Math.max(0,u));return u*u*(3-2*u);
    }
    private static void restore(Minecraft mc){
        if(previous!=null && mc.cameraEntity==mount)
            mc.cameraEntity=previous.level()==mc.level?previous:mc.player;
        previous=null;
        current=null;
        if(mount!=null && (!(mc.screen instanceof ClockScreen) || mount.level()!=mc.level))mount=null;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void start(TickEvent.RenderTickEvent e){
        Minecraft mc=Minecraft.getInstance();
        if(e.phase!=TickEvent.Phase.START)return;
        restore(mc);
        if(!(mc.screen instanceof ClockScreen screen) || !screen.floorView() ||
                mc.player==null || mc.level==null || mc.getCameraEntity()!=mc.player)return;
        var host=screen.host();
        var board=host.court();
        if((board==null && !screen.royalReveal()) || !host.playing())return;
        if(mount==null)mount=new ArmorStand(mc.level,0,0,0);
        var type=mc.options.getCameraType();
        boolean reverse=type.isMirrored();
        // Vanilla third person pulls the camera 4 m back along the view.
        // Leave the user's perspective and their actual rotation untouched.
        double d=type.isFirstPerson()?0:4;
        boolean reveal=screen.royalReveal();
        screen.view().reveal=reveal;
        float desired=PITCH;
        float yaw;
        Vec3 point;
        if(reveal){
            float partial=e.renderTickTime;
            double age=host.entrance(partial),step=host.procession(partial),call=host.muster(partial);
            Vec3 actor=host.ceremonialPosition(partial);
            Vec3 eye,aim;
            var route=host.route();
            Vec3 forward=host.center().subtract(route.seat()).multiply(1,0,1).normalize();
            if(forward.lengthSqr()<.1)forward=new Vec3(0,0,1);
            Vec3 flank=new Vec3(forward.z,0,-forward.x);
            if(step<0){
                double u=ease((age-9)/(host.round()==1?53:25));
                boolean rising=host.round()==1;
                double az=Math.toRadians(host.ceremonialYaw(partial)+90)+.24*(1-u);
                double distance=rising?7.76+1.6*u:10.75-.55*u;
                eye=actor.add(Math.cos(az)*distance,rising?1.11+.75*u:1.75+.6*u,Math.sin(az)*distance);
                aim=actor.add(0,rising?2.58+1.03*u:3.64+.16*u,0);
            }else if(call<4){
                // Track along the open side of the processional aisle. Keep
                // the feet and crown in frame during the final turn.
                double turn=ease((call+22)/26);
                double side=route.from().subtract(host.center()).dot(flank)>.1?-1:1;
                double theta=side*((host.round()==1?1.27:1.88)*(1-turn)+.32*turn);
                eye=actor.add(flank.scale(Math.sin(theta)*11.8)).add(forward.scale(Math.cos(theta)*11.8))
                        .add(0,2.45+1.35*turn,0);
                aim=actor.add(0,3.54,0);
            }else if(board==null){
                double arc=ease((call-4)/55);
                eye=host.center().add(flank.scale(5-4*arc)).add(forward.scale(9-4*arc)).add(0,4+8*arc,0);
                aim=host.center().add(0,1.35,0);
            }else if(call<25){
                double u=(call-4)/21;
                eye=board.world(-8+8*u,3.55+1.8*u,3.5-u);
                aim=board.world(-1.6+3*u,1.35,13.4);
            }else if(call<49){
                double u=(call-25)/24;
                eye=board.world(8-7*u,4.1+1.35*u,-7.3);
                aim=board.world(2-2*u,2.4,-18.7);
            }else{
                double u=ease((call-49)/15);
                eye=board.world(0,24+8*u,16-4*u);
                aim=board.world(0,0,-5+7.82*u);
            }
            Vec3 sight=aim.subtract(eye).normalize();
            desired=(float)-Math.toDegrees(Math.asin(sight.y));
            yaw=(float)Math.toDegrees(Math.atan2(-sight.x,sight.z));
            point=eye.add(sight.scale(d)).add(0,-mount.getEyeHeight(),0);
        }else{
            double rad=Math.toRadians(desired);
            FoundryCamera camera=screen.view();
            camera.glide();
            point=board.world(camera.fileNow,camera.heightNow-mount.getEyeHeight()-d*Math.sin(rad),
                    camera.rankNow-d*Math.cos(rad));
            yaw=board.south().getOpposite().toYRot();
        }
        if(reverse)yaw+=180;
        float pitch=reverse?-desired:desired;
        mount.moveTo(point.x,point.y,point.z,yaw,pitch);
        mount.setOldPosAndRot();
        mount.setYHeadRot(yaw);
        mount.yHeadRotO=yaw;
        previous=mc.cameraEntity;
        mc.cameraEntity=mount;
        current=screen;
        screen.view().captured=false;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void end(TickEvent.RenderTickEvent e){
        if(e.phase==TickEvent.Phase.END)restore(Minecraft.getInstance());
    }
    @SubscribeEvent public static void beforeTick(TickEvent.ClientTickEvent e){
        if(e.phase==TickEvent.Phase.START)restore(Minecraft.getInstance());
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void fov(ViewportEvent.ComputeFov event){
        if(current==null || !event.usedConfiguredFov())return;
        var window=Minecraft.getInstance().getWindow();
        double aspect=window.getWidth()/(double)Math.max(1,window.getHeight());
        event.setFOV(current.royalReveal() && (!current.host().grand() || current.host().muster(0)<49)?Math.toDegrees(2*Math.atan(Math.max(.536,.61/aspect))):
                Math.toDegrees(2*Math.atan(Math.max(.704,1.18/aspect))));
    }
    @SubscribeEvent public static void hand(RenderHandEvent e){if(current!=null)e.setCanceled(true);}
    @SubscribeEvent public static void hud(RenderGuiEvent.Pre e){if(current!=null)e.setCanceled(true);}
    @SubscribeEvent public static void actors(RenderLivingEvent.Pre<?,?> event){
        if(current==null || event.getEntity()==current.host())return;
        // Already mustered units wait on the board through round two. They
        // remain visible to spectators but never obscure the challenger's move.
        if(current.royalReveal() || current.host().grand() && current.host().court().inside(event.getEntity().position()))event.setCanceled(true);
    }
    @SubscribeEvent public static void projection(RenderLevelStageEvent e){
        if(current==null || e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        var view=current.view();
        view.court=current.host().court();
        view.projection.set(e.getProjectionMatrix()).mul(e.getPoseStack().last().pose());
        view.eye=e.getCamera().getPosition();
        view.width=current.width;view.height=current.height;
        view.captured=true;
    }
    public boolean ready(){return captured && (reveal || court!=null);}
    public int[] project(double x,double z,double lift){
        var delta=court.world(x,lift,z).subtract(eye);
        var p=projection.transform(new Vector4f((float)delta.x,(float)delta.y,(float)delta.z,1));
        return new int[]{Math.round(width*(1+p.x/p.w)*.5f),Math.round(height*(1-p.y/p.w)*.5f)};
    }
    public int[] point(int cell){return project((Chess.file(cell)-3.5)*5,(3.5-Chess.rank(cell))*5,.05);}
    private Vec3 ground(double x,double y){
        if(!ready() || reveal || width<=0 || height<=0)return null;
        var inv=new Matrix4f(projection).invert();
        var ray=inv.transform(new Vector4f((float)(2*x/width-1),(float)(1-2*y/height),0,1));
        if(Math.abs(ray.y)<1e-5)return null;
        double scale=(court.origin().y+.05-eye.y)/ray.y;
        return eye.add(ray.x*scale,ray.y*scale,ray.z*scale);
    }
    public int pick(double x,double y){
        Vec3 hit=ground(x,y);
        if(hit==null)return -1;
        int f=(int)Math.floor(4+court.file(hit)/5),r=(int)Math.floor(4-court.rank(hit)/5);
        return f<0 || r<0 || f>7 || r>7?-1:f+r*8;
    }
}
