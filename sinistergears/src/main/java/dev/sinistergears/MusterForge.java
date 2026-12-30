package dev.sinistergears;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import java.util.ArrayList;

import static dev.sinistergears.Chess.*;
import static dev.sinistergears.CourtMotion.ease;
import static dev.sinistergears.HorologistRenderer.vertex;
import static dev.sinistergears.MusterTiming.LOCK;

/**
 * Assembly of one physical chessman in the space of its own tile.
 * The casting sigil vanishes as the feet meet the floor. All effects
 * are derived from the same clock as the board, including the sparks, so
 * skipping or overturning cannot strand particles or replay the flourish.
 */
final class MusterForge {
    private static final float STEP=Mth.PI/4;
    private static final int SOLE=0, CAGE=1, PLATE=2, TOOL=3, CROWN=4;

    private static final class Part {
        final ModelPart part;
        final int layer,side;
        boolean visible;
        Part(ModelPart part,int layer,int side){
            this.part=part;
            this.layer=layer;
            this.side=side;
        }
        void fit(float t,int sign,float lock){
            visible=part.visible;
            if(!visible)return;
            // Each assembly moves as a rigid unit. In particular neither
            // the knight's tack nor the queen's two-handed grip comes apart.
            float start=switch(layer){
                case SOLE -> 4;
                case CAGE -> 7;
                case PLATE -> 9;
                case TOOL -> 11;
                default -> 14;
            };
            if(t<start){part.visible=false;return;}
            float loose=1-ease((t-start)/(layer==CROWN?7:6));
            float scale=1-loose*(layer==SOLE?0:layer==CAGE?.70f:.84f);
            part.xScale=part.yScale=part.zScale=scale;
            switch(layer){
                case SOLE -> part.x+=side*5*loose;
                case CAGE -> {
                    part.y-=7*loose;
                    part.yRot+=sign*.31f*loose;
                    part.xRot+=lock*.064f;
                }
                case PLATE -> {
                    part.x+=side*9*loose;
                    part.z-=4*loose;
                }
                case TOOL -> {
                    if(side==0){
                        // The Queen's fists, forearms, sword and upper arms
                        // are siblings. Scale all origins about their shared
                        // chest socket to keep the weapon in both hands.
                        part.x*=scale;part.y*=scale;part.z*=scale;
                    }
                    part.x+=side*10*loose;
                    part.z-=8*loose;
                    part.y-=3*loose;
                }
                case CROWN -> {
                    part.y-=15*loose;
                    part.yRot-=sign*.56f*loose;
                    part.xRot+=.24f*loose+.085f*lock;
                }
            }
        }
        void restore(){
            part.visible=visible;
            part.xScale=part.yScale=part.zScale=1;
            part.resetPose();
        }
    }

    private final Part[] links;
    MusterForge(int kind,ModelPart body,ModelPart chest){
        var rack=new ArrayList<Part>(14);
        rack.add(new Part(chest,CAGE,0));
        rack.add(new Part(chest.getChild("head"),CROWN,0));
        bind(rack,body,"robe",PLATE,0);
        bind(rack,chest,"ram",TOOL,0);
        bind(rack,chest,"greatsword",TOOL,0);
        for(int s=-1;s<=1;s+=2){
            String key=s<0?"R":"L";
            bind(rack,body,"leg"+key,SOLE,s);
            bind(rack,body,"wheel"+key+"0",SOLE,s);
            bind(rack,body,"wheel"+key+"1",SOLE,s);
            bind(rack,body,"gate"+key,PLATE,s);
            bind(rack,chest,"cuirass"+key,PLATE,s);
            bind(rack,chest,"arm"+key,TOOL,kind==QUEEN?0:s);
            if(kind==QUEEN){
                bind(rack,chest,"forearm"+key,TOOL,0);
                bind(rack,chest,"fist"+key,TOOL,0);
            }
            if(kind==KNIGHT){
                var mount=body.getChild("mount");
                bind(rack,mount,"fore"+key,SOLE,s);
                bind(rack,mount,"hind"+key,SOLE,s);
            }
        }
        links=rack.toArray(Part[]::new);
    }
    private static void bind(ArrayList<Part> rack,ModelPart parent,String id,int layer,int side){
        if(parent.hasChild(id))rack.add(new Part(parent.getChild(id),layer,side));
    }
    void assemble(float t,int sign){
        float lock=ease((t-20)/2)*(1-ease((t-LOCK)/3));
        for(Part link:links)link.fit(t,sign,lock);
    }
    void release(){
        for(Part link:links)link.restore();
    }

    static void rise(PoseStack ms,float t,int sign){
        // The last few teeth take the weight, dip once and settle.
        float lift=.106f*ease((t-4)/8)*(1-ease((t-19)/3));
        lift+=.027f*ease((t-LOCK)/1.8f)*(1-ease((t-LOCK-1.8f)/3));
        float r=.06f+.94f*ease((t-4)/7);
        ms.translate(0,lift,0);
        ms.mulPose(Axis.YP.rotationDegrees(sign*(30*(1-ease((t-5)/14))-3*(1-ease((t-20)/2)))));
        ms.scale(r,r,r);
    }

    private static int color(int rgb,float alpha){
        return (Mth.clamp((int)(255*alpha),0,255)<<24)|rgb;
    }
    private static void point(VertexConsumer v,PoseStack ms,float angle,float radius,float y,int tint){
        vertex(v,ms,radius*Mth.sin(angle),y,radius*Mth.cos(angle),0,0,tint);
    }
    /** A face of the octagonal track. Use the same plain full-bright
     * material as the table to avoid introducing another shader or texture. */
    private static void sector(VertexConsumer v,PoseStack ms,float a,float b,float y,
                               float inside,float outside,int tint){
        point(v,ms,a,inside,y,tint);
        point(v,ms,b,inside,y,tint);
        point(v,ms,b,outside,y,tint);
        point(v,ms,a,outside,y,tint);
    }
    private static void ring(VertexConsumer v,PoseStack ms,float angle,float y,
                             float r,float width,int tint){
        for(int i=0;i<8;i++){
            float a=angle+(i+.5f)*STEP;
            sector(v,ms,a,a+STEP,y,r-width,r,tint);
        }
    }
    /** A double-faced hot shaving. Its tilted plane reads from both the
     * entering player's low eye and the high overhead board camera. */
    private static void spark(VertexConsumer v,PoseStack ms,float a,float r,float y,float size,int tint){
        float s=Mth.sin(a),c=Mth.cos(a),x=r*s,z=r*c;
        vertex(v,ms,x-c*size,y,z+s*size,0,0,tint);
        vertex(v,ms,x+s*size*1.35f,y+2*size,z+c*size*1.35f,0,0,tint);
        vertex(v,ms,x+c*size,y,z-s*size,0,0,tint);
        vertex(v,ms,x-s*size*1.35f,y-2*size,z-c*size*1.35f,0,0,tint);
    }
    static void sigil(PoseStack ms,MultiBufferSource buffers,float spread,float height,int sign,
                      int square,boolean late,float t){
        boolean pale=sign>0;
        int metal=pale?0xffdc84:0xcd5c34;
        int ember=pale?0x73edff:late?0xff3288:0xff5634;
        int tip=pale?0xfffaf0:0xffce73;
        float phase=(late?-sign:sign)*ease(t/LOCK);
        float arc=phase*STEP;
        float out=ease((t-LOCK)/6);
        float fade=ease(t/2)*(1-out);
        float radius=(spread+.094f)*(.18f+.82f*ease(t/6));
        var v=buffers.getBuffer(RenderType.entityTranslucent(HorologistRenderer.FLAT));

        // Four jaws round a lit die. Outside diameter stays within a single
        // 1.3-wide portable square as well as a 5-block court square.
        ring(v,ms,arc,.019f,radius,.026f,color(metal,fade));
        for(int i=0;i<4;i++){
            float a=arc+2*i*STEP;
            sector(v,ms,a-.098f,a+.098f,.023f,radius-.054f,radius+.052f,color(ember,fade));
            sector(v,ms,a+STEP-.08f,a+STEP+.08f,.023f,radius-.038f,radius+.026f,color(tip,fade));
        }
        if(t<10){
            float shine=fade*(1-ease((t-4)/6));
            ring(v,ms,-arc,.079f,radius*.76f,.038f,color(ember,shine));
            for(int i=0;i<4;i++){
                float a=i*STEP*2-arc;
                sector(v,ms,a-.31f,a+.31f,.083f,.006f,radius*.63f,color(tip,shine));
            }
        }

        // Two moving halves of the die climb past the body as it is cast.
        // Leave the middles of the ranks open so the silhouettes remain clear.
        if(t>5 && t<LOCK){
            float up=ease((t-5)/16);
            float light=ease((t-5)/3)*(1-ease((t-18)/4));
            float r=radius*(.87f-.39f*up);
            float y=.105f+up*height;
            for(int i=0;i<8;i++){
                float a=i*STEP-arc*2;
                sector(v,ms,a+.03f,a+STEP-.03f,y,r-.025f,r,color((i&1)==0?ember:tip,.79f*light));
            }
        }
        if(t>=LOCK){
            ring(v,ms,0,.03f,spread+.025f+.123f*out,.04f-.02f*out,color(tip,fade));
        }

        // Procedural flecks have no world lifetime, extra entities or
        // per-frame random state. Respect the player's particle preference.
        ParticleStatus setting=Minecraft.getInstance().options.particles().get();
        if(setting==ParticleStatus.MINIMAL)return;
        int count=setting==ParticleStatus.DECREASED?3:late?7:5;
        for(int i=0;i<count;i++){
            float u=(t-3-((square*13+i*5)&7))/12;
            if(u>0 && u<1){
                float heat=Mth.sin(Mth.PI*u);
                float a=square*.56f+i*2.39f+phase*2.1f;
                float r=radius*(1-.38f*u);
                spark(v,ms,a,r,.074f+height*u*.82f,.022f*heat,color(i%2==0?ember:tip,heat));
            }
            if(t>=LOCK){
                float a=2*Mth.PI*i/count+square;
                float u2=(t-LOCK)/6;
                float h=.095f+u2*(1-u2)*(late?1.26f:.87f);
                spark(v,ms,a,spread*.7f+.24f*ease(u2),h,.026f*(1-out),color(i%2==0?tip:ember,fade));
            }
        }
    }
}
