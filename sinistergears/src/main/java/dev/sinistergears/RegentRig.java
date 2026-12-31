package dev.sinistergears;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import static dev.sinistergears.CourtMotion.*;

/** One chest axle carries both death masks. The arm sockets are outside
 * the axle, so the blade and the rook remain in their respective hands. */
final class RegentRig {
    static final String ID="counterking";
    private static final String[][] STRIKES={
        {"","strike1","strike2","strike3","strike4","strike5"},
        {"","rage1","rage2","rage3","rage4","rage5"}
    };
    private final ModelPart body,keel,carriage,face,back,armillary,pinion,hidden,rook,halo;
    private final float keelRest;
    private final ModelPart[] locks=new ModelPart[2],rags=new ModelPart[2],rails=new ModelPart[2];
    private final Foot[] feet=new Foot[6];
    private final CourtMotion motion;
    private final List<ModelPart> parts;
    private final Vec3[][] traces=new Vec3[4][];

    RegentRig(){
        var root=CourtRenderer.bake(ID).bakeRoot();
        parts=root.getAllParts().toList();
        motion=new CourtMotion(root,CourtRenderer.data(ID));
        body=root.getChild("body");
        keel=body.getChild("keel");
        keelRest=keel.y;
        var vertebra=keel;
        for(int i=0;i<8;i++)vertebra=vertebra.getChild("column"+i);
        carriage=vertebra.getChild("carriage");
        var cradle=carriage.getChild("cradle");
        face=cradle.getChild("visage");
        back=cradle.getChild("ancestor");
        armillary=cradle.getChild("orrery");
        pinion=cradle.getChild("watch");
        hidden=cradle.getChild("hiddenSun");
        halo=carriage.getChild("aureole");
        rook=carriage.getChild("upperL").getChild("elbowL").getChild("wristL").getChild("oracle");
        for(int i=0;i<2;i++){
            String k=i==0?"R":"L";
            locks[i]=carriage.getChild("bearing"+k);
            rails[i]=carriage.getChild("upper"+k).getChild("pauldron"+k).getChild("pennon"+k+1);
            rags[i]=keel.getChild("flap"+k);
            for(int j=0;j<3;j++)feet[3*i+j]=new Foot(keel,k+j);
        }
    }

    /** Solve both rigid links around their rest-plane pole. Contact feet
     * sweep backwards while the opposing tripod lifts. The third bearing
     * cancels shin rotation so the measuring shoes stay parallel to the slab. */
    private static final class Foot {
        final ModelPart hip,knee,ankle;
        final Vector3f first,second,rest;
        final float upper,lower;
        final Vector3f goal=new Vector3f(),axis=new Vector3f(),elbow=new Vector3f(),bend=new Vector3f();
        final Quaternionf hipTurn=new Quaternionf(),shinTurn=new Quaternionf(),relative=new Quaternionf();
        Foot(ModelPart keel,String key){
            hip=keel.getChild("leg"+key);
            knee=hip.getChild("knee"+key);
            ankle=knee.getChild("ankle"+key);
            first=new Vector3f(knee.x,knee.y,knee.z);
            second=new Vector3f(ankle.x,ankle.y,ankle.z);
            rest=new Vector3f(first).add(second);
            upper=first.length();lower=second.length();
        }
        void set(ModelPart p,Quaternionf rot){
            rot.getEulerAnglesZYX(axis);
            p.xRot=axis.x;p.yRot=axis.y;p.zRot=axis.z;
        }
        void place(float lift,float travel){
            goal.set(rest).add(0,-lift,travel);
            float len=Mth.clamp(goal.length(),Math.abs(upper-lower)+.01f,upper+lower-.01f);
            axis.set(goal).normalize();
            float x=(len*len+upper*upper-lower*lower)/(2*len);
            bend.set(first).fma(-first.dot(axis),axis).normalize();
            elbow.set(axis).mul(x).fma(Mth.sqrt(Math.max(0,upper*upper-x*x)),bend);
            hipTurn.rotationTo(first,elbow);
            shinTurn.rotationTo(second,goal.set(axis).mul(len).sub(elbow));
            set(hip,hipTurn);
            set(knee,relative.set(hipTurn).conjugate().mul(shinTurn));
            set(ankle,relative.set(shinTurn).conjugate());
        }
    }

    // Sample the *actual* blade edge every half tick. A dropped client frame
    // must not erase a cut or connect different entities with a light streak.
    private Vec3[] edge(Verdict v){
        int index=(v.late?2:0)+(v.kind==Verdict.SWEEP?1:0);
        if(traces[index]!=null)return traces[index];
        Vec3[] trace=traces[index]=new Vec3[2*v.duration()+1];
        var chain=new java.util.ArrayList<ModelPart>();
        chain.add(body);
        var node=body;
        for(String joint:new String[]{"keel","column0","column1","column2","column3","column4",
                "column5","column6","column7","carriage","upperR","elbowR","wristR","bladeMount","rollR","blade"}){
            node=node.getChild(joint);
            chain.add(node);
        }
        for(int i=0;i<trace.length;i++){
            for(var part:parts)part.resetPose();
            if(v.late)motion.play("change",1);
            motion.play(STRIKES[v.late?1:0][v.kind],i*.5f);
            PoseStack fk=new PoseStack();
            for(var part:chain)part.translateAndRotate(fk);
            Vector3f end=fk.last().pose().transformPosition(new Vector3f(-9.5f/16,-100f/16,0));
            trace[i]=new Vec3(end.x*.5,-end.y*.5,end.z*.5);
        }
        return trace;
    }
    void glint(VertexConsumer pen,PoseStack ms,Verdict v,float time){
        if(v.kind!=Verdict.SCYTHE && v.kind!=Verdict.SWEEP)return;
        boolean cutting=false;
        for(int i=0;i<v.pulses();i++)
            if(time>=v.contact(i)-8 && time<v.contact(i)+4)cutting=true;
        if(!cutting)return;
        Vec3 forward=v.aim.subtract(v.source).multiply(1,0,1).normalize();
        if(forward.lengthSqr()<.001)return;
        Vec3 across=new Vec3(forward.z,0,-forward.x);
        Vec3[] path=edge(v);
        Vec3 prev=null;
        for(int i=0;i<13;i++){
            double age=Math.max(0,Math.min(path.length-1.0001,(time-i*.235)*2));
            Vec3 p=path[(int)age].lerp(path[(int)age+1],age-(int)age);
            Vec3 world=v.originAt(age*.5).add(across.scale(p.x)).add(0,p.y,0).subtract(forward.scale(p.z));
            if(prev!=null){
                float alpha=1-i/13f;
                int color=((int)(alpha*214)<<24)|(v.late?0xff4431:0x6fdcff);
                HorologistRenderer.beam(pen,ms,prev,world,.124*alpha,color);
                HorologistRenderer.beam(pen,ms,prev,world,.042*alpha,((int)(alpha*255)<<24)|0xfff0b1);
            }
            prev=world;
        }
    }

    // Tripod A is R0/L1/R2. Lock a shoe in world space until it lifts
    // again, translating only the chassis underneath it. During recovery
    // the trailing three catch up without dragging the planted three.
    private void closeIn(Verdict v,float t){
        float compression=keel.y-keelRest;
        double root=v.distanceAt(t);
        for(int side=0;side<2;side++){
            float lift=0;
            double shoe=0;
            for(int i=side;i<=v.pulses();i+=2){
                boolean recover=i==v.pulses();
                float begin=recover?v.lastHit()+4:v.contact(i)-11;
                if(t<=begin)break;
                float u=Mth.clamp((t-begin)/(recover?8:9),0,1);
                double goal=v.distanceAt(recover?v.lastHit():v.contact(i));
                if(i+1<v.pulses())goal+=.24*(v.distanceAt(v.contact(i+1))-goal);
                float scale=(float)Math.min(1,Math.abs(goal-shoe)/.42);
                shoe=Mth.lerp(ease(u),shoe,goal);
                lift=u>=1?0:(recover?6.2f:10.1f)*scale*Mth.sin(Mth.PI*u);
            }
            for(int i=side;i<feet.length;i+=2)
                feet[i].place(lift+compression,(float)((root-shoe)*32));
        }
    }

    // Gait is driven by actual metres covered, not by client walkAnimation,
    // which is damped during forced movement. Opposing tripods support the
    // carriage through the turn. Lift happens on the return stroke only.
    private void parade(Procession path,float walk){
        float stride=path.stride(walk);
        float step=Mth.TWO_PI*stride;
        float start=ease(Mth.clamp(walk/Procession.TURN,0,1));
        float finish=ease(Mth.clamp((path.duration()-walk)/Procession.SETTLE,0,1));
        float f=start*finish;
        float roll=.14f*walk;
        for(int i=0;i<feet.length;i++){
            float a=stride+(i%2)*.5f;
            a-=Mth.floor(a);
            float u=a<.5f?2*a:2*a-1;
            float haul=a<.5f?2*u-1:1-2*ease(u);
            float lift=a<.5f?0:Mth.sin(Mth.PI*u);
            float pivot=walk<Procession.TURN?Mth.sin(start*Mth.PI):Mth.sin(finish*Mth.PI);
            float arc=Mth.sin(roll*2.7f+i%2*Mth.PI);
            feet[i].place(10.3f*lift*f+pivot*7*Math.max(0,arc),24.8f*haul*f);
        }
        carriage.zRot+=.042f*Mth.sin(step)*f;
        carriage.y-=1.75f*Math.abs(Mth.sin(step))*f;
        carriage.xRot+=.085f*f;
        carriage.yRot-=.085f*f*Mth.cos(step);
        halo.xRot-=.07f*f;
        carriage.getChild("upperR").xRot-=f*(.19f+.085f*Mth.sin(step));
        carriage.getChild("upperL").xRot+=f*.09f*Mth.sin(step);
        for(int i=0;i<2;i++)rags[i].xRot+=f*(.19f+.075f*Mth.sin(step+i));
    }
    private void invoke(float t,float phase){
        // Catch the rook, lift on the front rank, then twist the wrist a
        // second time at the back rank. The last lock releases the hand.
        float a=ease(Mth.clamp((t+9)/20,0,1));
        float b=ease(Mth.clamp((t-45)/19,0,1));
        float weight=a*(1-b);
        motion.play("court",t<11?12*a:t<45?12+(t-11)*4/34:16+11*b);
        float pulse=ease(Mth.clamp((t-12)/9,0,1))-ease(Mth.clamp((t-25)/12,0,1));
        var arm=carriage.getChild("upperL");
        arm.xRot-=weight*(.57f+.14f*phase)-.25f*pulse;
        arm.zRot+=weight*.21f;
        arm.getChild("elbowL").getChild("wristL").xRot+=weight*.44f;
        rook.y-=weight*(7+3*phase)-pulse*5;
        rook.yRot+=weight*(phase>.5f?-1:1)*.08f*t;
        armillary.zRot+=weight*(phase>.5f?-1:1)*.05f*t;
        carriage.xRot-=weight*.075f;
    }

    ModelPart pose(Horologist h,float stride,float strength,float age,float yaw,float pitch){
        for(var part:parts)part.resetPose();
        float partial=age-h.tickCount;
        long time=h.level().getGameTime();
        var game=h.frame();
        var v=h.verdict();
        float phase=h.round()==2?Mth.clamp(h.entrance(partial)/32f,0,1):0;
        motion.play("change",phase);
        if(h.deathTime>0){
            motion.play("fall",h.deathTime+partial);
            return body;
        }
        if(h.sleeping()){
            // Folded tablets, bowed head, telescoped spine, arrested
            // escapement. Frame zero also starts the awakening sequence.
            motion.play("intro",0);
            return body;
        }
        float entrance=h.entrance(partial);
        boolean arriving=h.round()==1 && entrance<84;
        if(arriving)motion.play("intro",entrance);
        float clock=arriving?Math.max(0,entrance-35):age;
        float life=arriving?ease((entrance-15)/30):1;
        float tooth=ratchet(clock/14,.7f)*(phase>.52f?-1:1);
        armillary.zRot+=tooth*Mth.PI/6;
        pinion.zRot-=tooth*Mth.PI/4;
        hidden.zRot-=tooth*Mth.PI/6;
        rook.y-=life*.91f*Mth.sin(age*.082f);
        halo.zRot+=life*.028f*Mth.sin(age*.053f);
        carriage.y-=life*.64f*Mth.sin(age*.067f);
        for(int i=0;i<2;i++){
            locks[i].zRot+=tooth*(i==0?.785398f:-.785398f);
            rags[i].xRot+=life*Mth.sin(age*.094f+i*2)*.049f;
            rails[i].zRot+=life*Mth.sin(age*.085f+i*1.1f)*.045f;
        }
        if(arriving)return body;
        if(game!=null){
            float walk=h.procession(partial),call=h.muster(partial);
            if(walk>=0 && call<0 && h.route()!=null)parade(h.route(),walk);
            if(call>=-9 && call<MusterTiming.DURATION)invoke(call,phase);
            float since=game.age(time,partial);
            if(game.move!=0)motion.play("court",since*(game.victim<0?3f:1f));
            var eyes=phase>.52f?back:face;
            int dest=game.move!=0?game.to:game.last==0?-1:Chess.to(game.last);
            if(dest!=-1)eyes.yRot+=.049f*(Chess.file(dest)-3.5f);
            eyes.xRot+=.108f;
        }else if(v!=null){
            float t=v.age(time)+partial;
            if(v.kind==Verdict.VOLLEY){
                // Brace the casting arm, then kick the chassis back at each release.
                float recoil=0;
                for(int i=0;i<v.pulses();i++){
                    float since=t-v.contact(i);
                    if(since>=0 && since<8)recoil=Math.max(recoil,1-ease(since/8));
                }
                motion.play(STRIKES[v.late?1:0][Verdict.LANES],v.late?t*38f/42f:t*40f/28f);
                carriage.xRot-=.112f*recoil;
                rook.zRot+=.23f*recoil;
                locks[0].zRot+=.54f*recoil;
                locks[1].zRot-=.54f*recoil;
            }else motion.play(STRIKES[v.late?1:0][v.kind],t);
            if(v.stepping())closeIn(v,t);
        }else{
            ModelPart eyes=phase>.52f?back:face;
            eyes.yRot+=Mth.clamp(yaw*Mth.DEG_TO_RAD,-.27f,.27f);
            eyes.xRot+=Mth.clamp(pitch*Mth.DEG_TO_RAD,-.17f,.26f);
            if(strength>.008f){
                float f=Math.min(1,strength*1.55f);
                for(int i=0;i<feet.length;i++){
                    float a=stride*.162f+(i%2)*.5f;
                    a-=Mth.floor(a);
                    float u=a<.56f?a/.56f:(a-.56f)/.44f;
                    float travel=a<.56f?(2*u-1):1-2*ease(u);
                    float lift=a<.56f?0:Mth.sin(Mth.PI*u);
                    feet[i].place(8.7f*lift*f,13.4f*travel*f);
                }
                float sway=Mth.sin(stride*1.018f),counter=Mth.cos(stride*1.018f);
                carriage.zRot+=.043f*sway*f;
                carriage.y-=1.23f*Math.abs(sway)*f;
                carriage.xRot+=f*(phase>.5f?.084f:.046f);
                carriage.yRot-=.071f*counter*f;
                eyes.yRot+=.056f*counter*f;
                carriage.getChild("upperR").xRot-=f*(.081f+.073f*sway);
                carriage.getChild("upperL").xRot+=f*(.084f*sway-.047f);
                for(int i=0;i<2;i++)rags[i].xRot+=f*(.129f+.062f*Mth.sin(stride*1.018f+i));
            }
        }
        return body;
    }
}
