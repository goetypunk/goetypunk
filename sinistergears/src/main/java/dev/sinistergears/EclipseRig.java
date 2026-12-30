package dev.sinistergears;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import java.util.List;

import static dev.sinistergears.CourtMotion.*;

/** Neither the pupil nor the loose chains are welded to the winding spring.
 * Both valves share a single source of action timing with Verdict. */
final class EclipseRig {
    static final String ID="eclipse_nautilus";
    private final ModelPart body,skull,gaze,ratchet,escapement,drive,balance;
    private final ModelPart[] curl=new ModelPart[2],tongue=new ModelPart[2],
            rear=new ModelPart[2],jaw=new ModelPart[2],plumb=new ModelPart[2];
    private final List<ModelPart> parts;
    private final CourtMotion motion;
    private static final String[] ACTION={"","strike1","strike2","strike3","strike4"};
    EclipseRig(){
        var root=CourtRenderer.bake(ID).bakeRoot();
        parts=root.getAllParts().toList();
        motion=new CourtMotion(root,CourtRenderer.data(ID));
        body=root.getChild("body");
        var mantle=body.getChild("mantle");
        var whorl=mantle.getChild("whorl");
        skull=mantle.getChild("skull");
        gaze=skull.getChild("gaze");ratchet=skull.getChild("ratchet");
        balance=whorl.getChild("balance");escapement=whorl.getChild("escapement");
        drive=mantle.getChild("drive");
        for(int i=0;i<2;i++){
            String k=i==0?"R":"L";
            jaw[i]=mantle.getChild("jaw"+k+"0");
            curl[i]=mantle.getChild("curl"+k+"0");
            tongue[i]=mantle.getChild("root"+k+"0");
            rear[i]=mantle.getChild("rear"+k+"0");
            plumb[i]=mantle.getChild("jawL0").getChild("jawL1").getChild("jawL2").getChild("plumb"+i);
        }
    }
    ModelPart pose(Horologist h,float stride,float strength,float age,float yaw,float pitch){
        for(var part:parts)part.resetPose();
        float partial=age-h.tickCount;
        long time=h.level().getGameTime();
        var game=h.frame();
        var v=h.verdict();
        float since=game==null?0:game.age(time,partial);
        float phase=h.round()==2?1:0;
        if(game!=null && game.board.ply==0 && game.move==0)phase*=ease(since/18);
        motion.play("change",phase);
        float tooth=ratchet(age/15,.67f)*(phase>.5f?-1:1);
        // A 14-tooth brass axle, its brake and two counter-rotating pinions.
        escapement.zRot+=tooth*Mth.TWO_PI/14;
        balance.zRot-=tooth*Mth.PI/6;
        drive.zRot+=tooth*Mth.PI/6;
        ratchet.zRot-=tooth*Mth.PI/8;
        body.y-=3.9f+1.15f*Mth.sin(age*.071f);
        if(h.deathTime>0){motion.play("fall",h.deathTime+partial);return body;}
        if(game!=null){
            skull.xRot+=.13f;
            if(game.move!=0)motion.play("court",since*(game.victim<0?3.11f:1.04f));
            int file=game.move!=0?game.to:game.last==0?-1:Chess.to(game.last);
            if(file>=0)gaze.x+=.39f*(Chess.file(file)-3.5f);
        }else if(v!=null){
            float tick=v.age(time)+partial;
            boolean second=v.again>0 && tick>v.hit+12;
            int start=second?v.hit+12:0,due=second?v.again:v.hit;
            float key=tick<=due?24*(tick-start)/(due-start):24+tick-due;
            motion.play(second && v.kind==Verdict.SCYTHE?"reverse":ACTION[v.kind],key);
        }else {
            skull.yRot+=Mth.clamp(yaw*Mth.DEG_TO_RAD,-.27f,.27f);
            skull.xRot+=Mth.clamp(pitch*Mth.DEG_TO_RAD,-.19f,.32f);
            gaze.x+=Mth.sin(age*.033f)*.7f;
        }
        for(int i=0;i<2;i++){
            float s=i==0?-1:1;
            float spring=Mth.sin(ratchet(age/20f+i*.41f,.59f)*Mth.HALF_PI);
            float walk=Mth.cos(ratchet(stride*.34f,.29f)*Mth.PI+i*Mth.PI)*strength;
            rear[i].xRot+=walk*.22f;
            rear[i].zRot+=s*.064f*spring;
            curl[i].xRot+=.066f*Mth.sin(age*.092f+i*2f)-.061f*walk;
            tongue[i].zRot+=s*.054f*spring;
            jaw[i].yRot+=s*.024f*spring;
            plumb[i].zRot+=.094f*Mth.sin(age*(.091f+i*.018f));
        }
        return body;
    }
}
