package dev.sinistergears;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Continuous server-authoritative trip to the black chair. Network only
 * sends the endpoints and epoch, even for an observer joining mid-stride. */
record Procession(long start, Vec3 from, Vec3 seat, int steps) {
    static final int TURN=13, SETTLE=16;
    static Procession begin(long clock, Vec3 from, Vec3 seat, boolean late) {
        double length=from.distanceTo(seat);
        int steps=length<.05?0:Mth.clamp((int)Math.ceil(length/(late?.34:.24)),22,134);
        return new Procession(clock+6,from,seat,steps);
    }
    static int opening(int round){ return round==1?84:40; }
    int duration(){return steps==0?0:TURN+steps+SETTLE;}
    float progress(float walk){
        float t=Mth.clamp((walk-TURN)/Math.max(1,steps),0,1);
        // Keep almost constant travel speed between two short easing ramps.
        float k=Math.min(.22f,7f/Math.max(1,steps));
        if(t<k)return t*t/(2*k*(1-k));
        if(t>1-k)return 1-(1-t)*(1-t)/(2*k*(1-k));
        return (t-k*.5f)/(1-k);
    }
    float stride(float walk){return progress(walk)*(float)from.distanceTo(seat)/3.1f;}
    Vec3 at(float walk){return from.lerp(seat,progress(walk));}
    static float yaw(Vec3 a,Vec3 b){
        return (float)(Mth.atan2(a.x-b.x,b.z-a.z)*Mth.RAD_TO_DEG);
    }
    private static float smooth(float u){u=Mth.clamp(u,0,1);return u*u*(3-2*u);}
    float heading(float walk,Vec3 center){
        if(steps==0)return yaw(seat,center);
        float forward=yaw(from,seat);
        if(walk<TURN)return Mth.rotLerp(smooth(walk/TURN),yaw(from,center),forward);
        return Mth.rotLerp(smooth((walk-steps-TURN)/SETTLE),forward,yaw(seat,center));
    }
    CompoundTag pack(long epoch) {
        CompoundTag tag=new CompoundTag();
        tag.putLong("Start",start-epoch);
        tag.putInt("Steps",steps);
        tag.putDouble("X",from.x);tag.putDouble("Y",from.y);tag.putDouble("Z",from.z);
        tag.putDouble("ToX",seat.x);tag.putDouble("ToY",seat.y);tag.putDouble("ToZ",seat.z);
        return tag;
    }
    static Procession load(CompoundTag t,long epoch) {
        return new Procession(t.getLong("Start")+epoch,
                new Vec3(t.getDouble("X"),t.getDouble("Y"),t.getDouble("Z")),
                new Vec3(t.getDouble("ToX"),t.getDouble("ToY"),t.getDouble("ToZ")),
                Mth.clamp(t.getInt("Steps"),0,134));
    }
}
