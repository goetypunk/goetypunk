package dev.sinistergears;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static dev.sinistergears.HorologistRenderer.*;

/** Moving brass escapement in the throat of the north oculus. No extra
 * entities, light updates or kinetic networks. A floor-only build skips it. */
final class FoundryDial {
    private static Vec3 radial(double theta,double radius,double depth){
        return new Vec3(Math.sin(theta)*radius,Math.cos(theta)*radius,depth);
    }
    private static void sector(VertexConsumer b,PoseStack ms,double angle,double half,double r,double to,double depth,int col){
        for(int i=0;i<4;i++){
            var p=radial(angle+(i<2?-half:half),i==1 || i==2?to:r,depth);
            vertex(b,ms,p.x,p.y,p.z,0,0,col);
        }
    }
    private static void wheel(VertexConsumer b,PoseStack ms,double angle,int n,double r,int spark,boolean inner){
        final double step=Math.PI*2/n;
        double z=inner?.47:0;
        for(int k=0;k<n;k++){
            double a=angle+k*step;
            int hot=k%(inner?3:4)==0?spark:0xffae743b;
            sector(b,ms,a,.506*step,r-.66,r+.22,z,0xff221d22);
            sector(b,ms,a,.506*step,r-.58,r-.39,z+.05,0xffdea452);
            sector(b,ms,a,.507*step,r-.36,r-.12,z+.06,0xff72452e);
            sector(b,ms,a,.26*step,r-.14,r+.85,z+.08,0xff362426);
            sector(b,ms,a,.20*step,r-.14,r+.73,z+.10,hot);
            sector(b,ms,a,.19*step,r+.62,r+.74,z+.11,0xffffda8b);
            sector(b,ms,a,.085*step,r-.44,r-.15,z+.12,0xff26192a);
            if(k%(inner?3:4)==0){
                sector(b,ms,a,.095*step,r-1.42,r-.69,z,spark);
                beam(b,ms,radial(a-step*.23,r-.33,z+.15),radial(a-step*.23,r+.8,z+.15),.041,0xffe6b964);
            }
        }
    }
    static void render(Horologist host,float partial,PoseStack ms,MultiBufferSource buffers){
        var court=host.court();
        var world=host.level();
        var stud=BlockPos.containing(court.world(.5,16.5,-30.5));
        if(!world.hasChunkAt(stud) || !world.getBlockState(stud).is(net.minecraft.world.level.block.Blocks.BLACK_CONCRETE))return;
        Vec3 origin=court.world(0,16.5,-29.84);
        var pen=buffers.getBuffer(RenderType.entityCutoutNoCull(FLAT));
        ms.pushPose();
        ms.translate(origin.x,origin.y,origin.z);
        ms.mulPose(Axis.YP.rotationDegrees(-court.south().toYRot()));
        boolean red=host.round()==2;
        int color=red?0xffff7649:0xff8affdc;
        double time=host.tickCount+partial;
        var f=host.frame();
        double winding=f==null?CourtMotion.ratchet((float)time/31,.71f):
                f.board.ply+(f.move==0?0:TableRenderer.travel(f,f.age(world.getGameTime(),partial)));
        double spin=(red?-1:1)*winding;
        wheel(pen,ms,spin*Math.PI/16,32,9.23,color,false);
        wheel(pen,ms,-spin*Math.PI/9,18,5.9,color,true);
        // A stopped eye follows the file of the last piece played.
        double x=0;
        if(f!=null){
            int m=f.move!=0?f.move:f.last;
            if(m!=0)x=(Chess.file(Chess.to(m))-3.5)*.24;
        }else x=Mth.clamp(court.file(host.position())*.068,-.9,.9);
        double height=red?2.08:1.55;
        for(int s:new int[]{-1,1}){
            var v=new Vec3(x,s*height,.96);
            for(int t:new int[]{-1,1})beam(pen,ms,v,new Vec3(x+t*.44,0,.96),.11,color);
        }
        ms.popPose();
    }
}
