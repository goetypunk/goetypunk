package dev.sinistergears;

import com.google.gson.JsonObject;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** Resolve authored channels once when baking a renderer. No joint name or JSON lookups per channel per frame. */
final class CourtMotion {
    private record Channel(ModelPart part, int axis, float[] values) {
        void apply(int index,float weight) {
            float delta = Mth.lerp(weight,values[index],values[index+1]);
            switch (axis) {
                case 0 -> part.xRot += delta;
                case 1 -> part.yRot += delta;
                case 2 -> part.zRot += delta;
                case 3 -> part.x += delta;
                case 4 -> part.y += delta;
                case 5 -> part.z += delta;
            }
        }
    }
    private record Clip(float[] times,Channel[] tracks,boolean hold,boolean sampled) {
        void play(float age) {
            if (age < 0 || !hold && age>=times[times.length-1]) return;
            age=Math.min(age,Math.nextDown(times[times.length-1]));
            int k = 0;
            while (age >= times[k+1]) k++;
            float f = (age-times[k])/(times[k+1]-times[k]);
            if (!sampled) f=ease(f);
            for (Channel track : tracks) track.apply(k,f);
        }
    }
    private final Map<String,Clip> moves = new HashMap<>();
    private record Layer(ModelPart part,int first,int last) {}
    private final ArrayList<Layer> layers = new ArrayList<>();

    void damage(int stage) {
        for (Layer layer:layers) layer.part.visible=stage>=layer.first && stage<=layer.last;
    }

    CourtMotion(ModelPart root,JsonObject rig) {
        if (!rig.has("clips") || rig.getAsJsonObject("clips").size()==0) return;
        Map<String,ModelPart> bones = new HashMap<>();
        for (var el : rig.getAsJsonArray("parts")) {
            var node = el.getAsJsonObject();
            String name = node.get("name").getAsString();
            ModelPart parent = node.get("parent").isJsonNull() ? root : bones.get(node.get("parent").getAsString());
            ModelPart child=parent.getChild(name);
            bones.put(name,child);
            int first=node.get("damage").getAsInt();
            int last=node.has("until") ? node.get("until").getAsInt() : 2;
            if (first!=0 || last!=2) layers.add(new Layer(child,first,last));
        }
        for (var entry : rig.getAsJsonObject("clips").entrySet()) {
            var clip = entry.getValue().getAsJsonObject();
            var keys = clip.getAsJsonArray("times");
            float[] times = new float[keys.size()];
            for (int i=0;i<times.length;i++) times[i] = keys.get(i).getAsFloat();
            var tracks = new ArrayList<Channel>();
            for (var channel : clip.getAsJsonObject("joints").entrySet()) {
                String key = channel.getKey();
                ModelPart bone = bones.get(key.substring(0,key.indexOf('.')));
                int axis = switch (key.substring(key.indexOf('.')+1)) {
                    case "rx" -> 0;
                    case "ry" -> 1;
                    case "rz" -> 2;
                    case "x" -> 3;
                    case "y" -> 4;
                    case "z" -> 5;
                    default -> throw new IllegalArgumentException(key);
                };
                float[] values = new float[times.length];
                for (int i=0;i<values.length;i++) values[i] = channel.getValue().getAsJsonArray().get(i).getAsFloat()
                        * (axis<3 ? Mth.DEG_TO_RAD : 1f);
                tracks.add(new Channel(bone,axis,values));
            }
            moves.put(entry.getKey(),new Clip(times,tracks.toArray(Channel[]::new),
                    clip.has("hold")&&clip.get("hold").getAsBoolean(),
                    clip.has("sampled")&&clip.get("sampled").getAsBoolean()));
        }
    }
    void play(String move,float time) {
        Clip clip = moves.get(move);
        if (clip!=null) clip.play(time);
    }
    /** Both the living court and the clock's game use the same ratcheted strides. */
    static float swing(float stride,float pace,float strength) {
        return Mth.cos(ratchet(stride*pace*2/Mth.PI,.23f)*Mth.HALF_PI)*strength;
    }
    static void walk(ModelPart body,ModelPart chest,ModelPart robe,boolean soldier,float swing,float strength) {
        float step=soldier?.69f:.39f;
        body.getChild("legR").xRot+=swing*step;
        body.getChild("legL").xRot-=swing*step;
        chest.y-=Math.abs(swing)*.31f;
        if(robe!=null){
            robe.zRot+=swing*.026f;
            robe.xRot+=.031f*strength;
        }
    }
    static void roll(ModelPart[] wheels,ModelPart chest,float stride,float strength) {
        for(var wheel:wheels) wheel.xRot-=stride*.44f;
        chest.y+=Mth.sin(stride*3)*strength*.38f;
    }
    static float ease(float x) {
        float a = Mth.clamp(x,0,1);
        return a*a*(3-2*a);
    }
    /** The escapement releases the gear briefly, then holds the new position. */
    static float ratchet(float turns,float dwell) {
        float whole = Mth.floor(turns);
        return whole+ease((turns-whole-dwell)/(1-dwell));
    }
    static float cycle(float time,float up,float hold,float end) {
        return ease(time/up)*(1-ease((time-hold)/(end-hold)));
    }
}
