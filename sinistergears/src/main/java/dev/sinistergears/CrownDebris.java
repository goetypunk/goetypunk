package dev.sinistergears;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.model.data.ModelData;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.WeakHashMap;

/**
 * Copies of the floor, drawn only by the client. A wave samples its material
 * once, after contact. No falling entities, changes to blocks or extra packets.
 * The weak keys are the synced casts; snapshots retain neither a world nor a mob.
 */
final class CrownDebris {
    private static final int LIMIT=26;
    private final WeakHashMap<Verdict,Wave[]> casts=new WeakHashMap<>();

    void draw(Horologist boss,float partial,PoseStack ms,MultiBufferSource buffers){
        Verdict v=boss.verdict();
        if(v==null || v.form!=4 || (v.kind!=Verdict.SCYTHE && v.kind!=Verdict.SWEEP && v.kind!=Verdict.FORK))return;
        float age=v.age(boss.level().getGameTime())+partial;
        if(age<v.hit || age>v.lastHit()+16)return;
        Minecraft mc=Minecraft.getInstance();
        Vec3 origin=boss.getPosition(partial);
        double d=mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(origin);
        if(d>56*56)return;
        ParticleStatus setting=mc.options.particles().get();
        int stride=setting==ParticleStatus.MINIMAL?4:setting==ParticleStatus.DECREASED || d>32*32?2:1;
        Wave[] rows=casts.computeIfAbsent(v,key->new Wave[key.pulses()]);
        // At most two waves overlap. Draw newest first; cap the entire cast
        // even on clients rendering several passes of the same frame.
        int budget=32/stride;
        for(int i=rows.length-1;i>=0 && budget>0;i--){
            float t=age-v.contact(i);
            if(t<0 || t>=16)continue;
            if(rows[i]==null)rows[i]=new Wave(boss.level(),v,i);
            List<Chunk> chunks=rows[i].pieces;
            for(int j=0;j<chunks.size() && budget>0;j+=stride){
                // Stagger subsampling to keep both sides of the trench.
                int index=Math.min(chunks.size()-1,j+(j/stride)%stride);
                if(chunks.get(index).draw(mc,origin,t,ms,buffers))budget--;
            }
        }
    }

    private record Wave(List<Chunk> pieces){
        Wave(Level level,Verdict v,int beat){
            this(new ArrayList<>(LIMIT));
            Random rng=new Random(v.at*31+beat);
            double end=Math.min(16,v.duration()-v.contact(beat))-.25;
            for(Verdict.Zone area:v.wave(beat)){
                if(area.lane()){
                    // Both lips of the sword trench rise away from the edge.
                    // The tip lands about four blocks ahead of the moving stance.
                    int n=(int)Math.ceil(area.outer()*2);
                    for(int i=1;i<n;i++)for(int side=-1;side<=1;side+=2){
                        double f=(i+rng.nextDouble()*.38)/n;
                        Vec3 point=area.point(f,.5+side*(.18+rng.nextDouble()*.17));
                        add(level,area,point,area.start()+side*1.36,
                                Math.abs(f*area.outer()*2-3.85)*.41,2.52,end,rng);
                    }
                }else if(v.kind==Verdict.FORK){
                    // The three shoes each have their own centre. The second
                    // ring in phase one starts outside the first impact.
                    int count=Math.min(LIMIT,area.outer()<3?8:(int)Math.ceil(area.outer()*4));
                    double offset=rng.nextDouble();
                    for(int i=0;i<count;i++){
                        double turn=(offset+i*.61803398875)%1;
                        double radius=.21+.71*(i+.5)/count;
                        double delay=8*(1-Math.sqrt(1-radius));
                        add(level,area,area.point(turn,radius),area.start()+(turn-.5)*area.arc(),
                                delay,2.65-.67*radius,end,rng);
                    }
                }else{
                    // rage1 reverses on its return stroke. Both spinning
                    // sweeps continue in the direction of the opening cut.
                    int sign=v.kind==Verdict.SCYTHE && beat==1?1:-1;
                    int count=Math.min(LIMIT,(int)Math.ceil(area.arc()*area.outer()*.84));
                    double heading=Math.atan2(v.aim.z-v.source.z,v.aim.x-v.source.x);
                    for(int i=0;i<count;i++){
                        double f=(i+.5)/count;
                        double turn=area.arc()>=Math.PI*2?.5+heading/area.arc()+sign*f:sign==1?f:1-f;
                        double angle=area.start()+(turn-.5)*area.arc();
                        add(level,area,area.point(turn,.52+.37*rng.nextDouble()),angle+sign*1.06,
                                f*3.1,1.77,end,rng);
                    }
                }
            }
        }

        private void add(Level level,Verdict.Zone zone,Vec3 sample,double direction,
                         double delay,double height,double end,Random rng){
            if(pieces.size()>=LIMIT)return;
            BlockPos pos=BlockPos.containing(sample.x,zone.at().y+.92,sample.z);
            if(!level.hasChunkAt(pos) || !zone.contains(Vec3.atCenterOf(pos)))return;
            // Find the exposed surface within one block of the attack.
            // Never lift a chest, a fluid, a wall or an animated contraption.
            for(int depth=0;depth<3;depth++,pos=pos.below()){
                BlockState state=level.getBlockState(pos);
                if(!state.getFluidState().isEmpty())return;
                if(state.isAir() || state.getCollisionShape(level,pos).isEmpty())continue;
                if(state.hasBlockEntity() || state.getRenderShape()!=RenderShape.MODEL
                        || !state.isCollisionShapeFullBlock(level,pos) || !level.isEmptyBlock(pos.above()))return;
                for(Chunk existing:pieces)if(existing.pos.equals(pos))return;
                double peak=height*(.73+.33*rng.nextDouble());
                if(!level.isEmptyBlock(pos.above(2)))peak=Math.min(.91,peak);
                else if(!level.isEmptyBlock(pos.above(3)))peak=Math.min(1.79,peak);
                int light=LevelRenderer.getLightColor(level,pos.above());
                double duration=Math.min(end-delay,9.5+peak+rng.nextDouble()*1.9);
                pieces.add(new Chunk(pos,state,light,delay,duration,peak,direction,
                        .29+.56*rng.nextDouble(),.53f+rng.nextFloat()*.43f,
                        1.55f+rng.nextFloat()*2.9f,rng.nextFloat()*3.8f-1.9f));
                return;
            }
        }
    }

    private record Chunk(BlockPos pos,BlockState state,int light,double delay,double duration,double height,
                         double direction,double kick,float size,float spin,float twist){
        boolean draw(Minecraft mc,Vec3 origin,float age,PoseStack ms,MultiBufferSource buffers){
            double t=(age-delay)/duration;
            if(t<=0 || t>=1)return false;
            double arc=4*t*(1-t), side=arc*kick;
            float dx=(float)Math.cos(direction),dz=(float)Math.sin(direction);
            // Start inside the source tile. A short recoil throws the block
            // outwards; its centre sinks below the unmodified floor on return.
            float scale=size*CourtMotion.ease((float)((1-t)*4.5));
            if(scale<.015f)return false;
            ms.pushPose();
            ms.translate(pos.getX()+.5-origin.x+dx*side,pos.getY()+.5-origin.y+arc*height,
                    pos.getZ()+.5-origin.z+dz*side);
            ms.mulPose(new Quaternionf().rotationAxis(spin*(float)t,dz,0,-dx).rotateY(twist*(float)t));
            ms.scale(scale,scale,scale);
            ms.translate(-.5,-.5,-.5);
            int glow=Math.max(LightTexture.block(light),(int)(11-6*t));
            mc.getBlockRenderer().renderSingleBlock(state,ms,buffers,LightTexture.pack(glow,LightTexture.sky(light)),
                    OverlayTexture.NO_OVERLAY,ModelData.EMPTY,null);
            ms.popPose();
            return true;
        }
    }
}
