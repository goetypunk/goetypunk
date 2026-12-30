package dev.sinistergears;

import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.Gson;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

/** The Counterking's offline diagrams are generated from the same world
 * coordinates, damage and pulse ticks that the server uses. */
public final class PlateData {
    private static void test(boolean flag,String msg){
        if(!flag)throw new AssertionError(msg);
    }
    private static final Gson JSON=new Gson();
    private static final int[][][] HITS={
            {{34},{40},{28,43},{50},{38}},
            {{18,31,50},{16,27,38},{16,28,43},{24,44},{22,38}}};
    private static final int[][][] DAMAGE={
            {{24},{18},{19,16},{24},{22}},
            {{14,14,24},{12,12,14},{14,14,20},{20,24},{20,18}}};
    private static final int[][] END={{54,58,60,68,58},{66,50,57,58,54}};
    private static boolean hit(Verdict v,int index,Vec3 p){
        return v.wave(index).stream().anyMatch(a->a.contains(p));
    }
    private static int checkGrid(){
        int n=0;
        for(var face:Direction.Plane.HORIZONTAL){
            var grid=new SunkenCourt(new Vec3(-2.5,0,3.75),face);
            for(int i=0;i<64;i++){
                Vec3 square=grid.square(i);
                var cast=new Verdict(4,true,0,Vec3.ZERO,square,0,4).board(grid);
                for(int j=0;j<64;j++){
                    int file=Math.abs(Chess.file(j)-Chess.file(i));
                    int rank=Math.abs(Chess.rank(j)-Chess.rank(i));
                    var mid=grid.square(j);
                    long bishop=cast.wave(0).stream().filter(a->a.contains(mid)).count();
                    long rook=cast.wave(1).stream().filter(a->a.contains(mid)).count();
                    test(rook==((file==0||rank==0)?1:0) && bishop==(file==rank?1:0),"bishop then rook");
                    n++;
                }
            }
        }
        return n;
    }
    public static void main(String[] args)throws Exception{
        boolean motion=args.length>1 && args[1].equals("--motion");
        var all=motion?JSON.fromJson(Files.readString(Path.of(args[0])),JsonArray.class):new JsonArray();
        var rng=new Random(1);
        int diagrams=0,probes=0,beats=0;
        for(int phase=0;phase<=1;phase++){
            var spells=motion?all.get(phase).getAsJsonArray():new JsonArray();
            for(int kind=1;kind<=5;kind++){
                boolean walking=phase==1 && (kind==Verdict.SCYTHE || kind==Verdict.SWEEP);
                if(motion && !walking)continue;
                double distance=walking?4.2:switch(kind){case 2->9.0;case 4->6.25;default->3.8;};
                Vec3 aim=new Vec3(0,0,distance);
                var v=new Verdict(kind,phase==1,120,Vec3.ZERO,aim,0,4);
                if(walking){
                    // Simulate an unobstructed floor, then save at a partial
                    // stride with a wall closing after the first cut.
                    var tag=v.save();
                    tag.putDouble("Stride",.54);
                    tag.putDouble("Stop",.54*v.pulses());
                    v=Verdict.load(tag);
                    tag.putDouble("Stop",.69);
                    var blocked=Verdict.load(tag);
                    test(v.stepping() && v.wave(0).equals(blocked.wave(0)),"completed mark retained");
                    test(Math.abs(blocked.distanceAt(v.lastHit())-.69)<1e-6,"new obstacle");
                    for(int i=0;i<v.pulses();i++){
                        test(Math.abs(v.originAt(v.contact(i)).z-.54*(i+1))<1e-6,"advance");
                        test(v.wave(i).get(0).at().z>blocked.wave(i).get(0).at().z || i==0,"clipped wave");
                    }
                }
                if(kind==4){
                    for(int i=0;i<v.pulses();i++)test(v.wave(i).size()==9,"portable field");
                    v=v.board(new SunkenCourt(new Vec3(-2.5,0,3.75),Direction.SOUTH));
                    test(v.wave(phase).size()==15 && (phase==0 || v.wave(0).size()==14),"royal decree");
                }
                test(v.pulses()==HITS[phase][kind-1].length && v.duration()==END[phase][kind-1],"rhythm");
                var restored=Verdict.load(v.save());
                test(restored.form==4 && restored.kind==kind && restored.late==(phase==1)
                        && restored.at==120 && restored.duration()==v.duration(),"frozen attack");
                for(int t=0;t<=v.duration();t++){
                    int pulse=-1;
                    for(int i=0;i<v.pulses();i++)if(t<=v.contact(i)){pulse=i;break;}
                    test(v.upcoming(t)==pulse && v.next(t)==(pulse<0?-1:v.contact(pulse)),"live pulse");
                }
                test(hit(v,0,aim),"first pulse reaches still target");
                JsonObject spell=new JsonObject();
                spell.addProperty("end",v.duration());
                spell.addProperty("target",distance);
                spell.addProperty("grand",kind==4);
                if(walking){
                    var travel=new JsonArray();
                    for(int t=0;t<=v.duration();t++){
                        double d=v.distanceAt(t);
                        test(d==restored.distanceAt(t) && d>=v.distanceAt(t-1),"continuous save");
                        travel.add(d);
                    }
                    spell.add("travel",travel);
                }
                var timeline=new JsonArray();
                for(int i=0;i<v.pulses();i++){
                    test(v.contact(i)==HITS[phase][kind-1][i] && v.damageAt(i)==DAMAGE[phase][kind-1][i],"pulse values");
                    test(i==0 || v.contact(i)-v.contact(i-1)>10,"cooldown");
                    var wave=new JsonObject();
                    var areas=new JsonArray();
                    var live=v.wave(i);
                    test(!live.isEmpty() && live.equals(restored.wave(i)),"NBT geometry");
                    for(var z:live){
                        areas.add(JSON.toJsonTree(new double[]{z.at().x,z.at().z,z.start(),z.arc(),z.inner(),z.outer(),z.width()}));
                        for(int j=0;j<200;j++){
                            double x=.0001+rng.nextDouble()*.9998,y=.0001+rng.nextDouble()*.9998;
                            test(z.contains(z.point(x,y)),"painted surface must inflict damage");
                            test(!z.contains(z.point(.5,1.14)),"past outer edge must be safe");
                            if(z.lane() || z.arc()<Math.PI*2)test(!z.contains(z.point(1.05,.75)),"beyond end must be safe");
                            probes++;
                        }
                    }
                    wave.addProperty("hit",v.contact(i));
                    wave.addProperty("damage",v.damageAt(i));
                    wave.add("zones",areas);
                    timeline.add(wave);
                    beats++;
                }
                spell.add("beats",timeline);
                if(motion)spells.set(kind-1,spell);else spells.add(spell);
                diagrams++;
            }
            if(!motion)all.add(spells);
        }
        int grid=motion?0:checkGrid();
        Files.writeString(Path.of(args[0]),JSON.toJson(all));
        System.out.println("PASS "+diagrams+" attacks, "+beats+" pulses, "+probes+
                " sampled pairs, NBT restoration and "+grid+" board pairs across four orientations");
    }
}
