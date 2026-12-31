package dev.sinistergears;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import static dev.sinistergears.HorologistRenderer.beam;
import static dev.sinistergears.HorologistRenderer.vertex;

/** Pure client geometry. All debris, soot and heat vanish before the next cast. */
final class CrownImpact {
    private static double unit(double x){return Math.max(0,Math.min(x,1));}
    private static int tint(int rgb,double amount){return ((int)(unit(amount)*255)<<24)|(rgb&0xffffff);}
    private static Vec3 radial(double a){return new Vec3(Math.cos(a),0,Math.sin(a));}
    private static void point(VertexConsumer pen,PoseStack ms,Vec3 p,int rgb){
        vertex(pen,ms,p.x,p.y,p.z,0,0,rgb);
    }
    private static void quad(VertexConsumer pen,PoseStack ms,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color){
        point(pen,ms,a,color);point(pen,ms,b,color);point(pen,ms,c,color);point(pen,ms,d,color);
    }

    // A rotating iris in the chest gives a cue without drawing a target on the floor.
    private static void charge(VertexConsumer pen,PoseStack ms,Verdict v,float left,int hot){
        if(left>18)return;
        Vec3 dir=v.aim.subtract(v.source).multiply(1,0,1).normalize();
        if(dir.lengthSqr()<.01)dir=radial(Math.toRadians(v.yaw+90));
        Vec3 side=new Vec3(dir.z,0,-dir.x);
        double power=1-left/18., radius=(v.kind==Verdict.VOLLEY?.65:1.04)*(1.27-power*.7);
        Vec3 mouth=v.source.add(0,5.19,0).add(dir.scale(1.34));
        if(v.kind==Verdict.LANES){
            // Projectors stay on either side of the crown, never mark future ground hits.
            for(int s:new int[]{-1,1}){
                Vec3 end=mouth.add(side.scale(2.42*s)).add(0,.39,0);
                beam(pen,ms,end,end.add(dir.scale(.46)),.05+.28*power,tint(hot,power));
                Vec3 last=end.add(0,radius,0);
                for(int n=1;n<=20;n++){
                    double a=n*Math.PI/10;
                    Vec3 next=end.add(side.scale(Math.sin(a)*radius)).add(0,Math.cos(a)*radius,0);
                    beam(pen,ms,last,next,.041,tint(hot,power));
                    last=next;
                }
            }
        }
        for(int i=0;i<12;i++){
            double a=i*Math.PI/6+power*2.9;
            Vec3 d=side.scale(Math.cos(a)).add(0,Math.sin(a),0);
            beam(pen,ms,mouth.add(d.scale(radius)),mouth.add(d.scale(radius*(i%3==0?1.55:1.21))),
                    .047+power*.027,tint(hot,power));
        }
        beam(pen,ms,mouth,mouth.add(dir.scale(.26+.44*power)),.08+.31*power,tint(0xfffbe0,power));
    }

    static void draw(VertexConsumer pen,PoseStack ms,Verdict v,int wave,float left){
        final int hot=v.late?0xff5322:0x50eaff;
        if(left>0){
            if(v.kind==Verdict.LANES||v.kind==Verdict.VOLLEY)charge(pen,ms,v,left,hot);
            return;
        }
        double age=-left;
        if(v.kind==Verdict.VOLLEY)return;
        for(var area:v.wave(wave)){
            if(v.kind==Verdict.LANES) laser(pen,ms,area,age,hot,wave);
            else if(area.lane()) cleave(pen,ms,area,age,hot);
            else if(age<9){
                double k=unit(age/9), front=1-(1-k)*(1-k);
                for(int i=0;i<44;i++){
                    var a=area.point(i/44.,front);var b=area.point((i+1)/44.,front);
                    double rise=(v.kind==Verdict.FORK?.51:.23)*Math.sin(k*Math.PI);
                    beam(pen,ms,a.add(0,rise,0),b.add(0,rise,0),.13*(1-k)+.024,tint(hot,1-k));
                    if(i%3==0)chip(pen,ms,a,radial(i*2.41),age,i,hot);
                }
            }
        }
    }

    // The outer wall is a cylinder. Its radius and both ends use
    // the same half-width and end points as the server's horizontal hit test.
    private static void laser(VertexConsumer pen,PoseStack ms,Verdict.Zone line,double age,int hot,int wave){
        Vec3 base=line.point(0,.5),end=line.point(1,.5),dir=end.subtract(base).normalize();
        Vec3 side=new Vec3(-dir.z,0,dir.x);
        double r=line.width(), light=unit((5.5-age)/3.3), fade=unit((16-age)/8);
        if(light>0){
            Vec3 start=base.add(0,r,0), finish=end.add(0,r,0);
            Vec3 last=side.scale(r);
            for(int i=1;i<=16;i++){
                double angle=i*Math.PI/8;
                Vec3 edge=side.scale(Math.cos(angle)*r).add(0,Math.sin(angle)*r,0);
                quad(pen,ms,start.add(last),start.add(edge),finish.add(edge),finish.add(last),tint(hot,.29*light));
                if(i%4==0)beam(pen,ms,start.add(edge),finish.add(edge),.046,tint(0xfff2bf,.89*light));
                last=edge;
            }
            beam(pen,ms,start,finish,r*.68,tint(hot,.83*light));
            beam(pen,ms,start,finish,r*.34,tint(0xfffce0,light));
        }
        // Scorch with irregular chipped margins, a cooling seam and drifting cinders.
        int n=Math.min(70,Math.max(14,(int)(line.outer()*2.2)));
        Vec3 prevA=null,prevB=null;
        for(int i=0;i<=n;i++){
            double seed=i*7.71+line.start()*8;
            var at=base.lerp(end,(double)i/n).add(0,-.091+wave*.003,0);
            var a=at.add(side.scale(r*(.73+.21*Math.sin(seed))));
            var b=at.subtract(side.scale(r*(.71+.20*Math.sin(seed*1.63))));
            if(i>0){
                quad(pen,ms,prevA,prevB,b,a,tint(0x190f11,.88*fade));
                if(i%3!=0){
                    var u=prevA.lerp(prevB,.5+.18*Math.sin(seed));
                    var t=a.lerp(b,.55+.23*Math.cos(seed));
                    beam(pen,ms,u.add(0,.018,0),t.add(0,.018,0),.044,tint(age<5?0xffdb72:0xff5d14,.95*fade));
                }
                if(i%3==0){
                    double f=(age+i%5)/20;
                    Vec3 ember=at.add(side.scale(.45*Math.cos(seed)+f*.34)).add(0,.045+f*f*2.1,0);
                    beam(pen,ms,ember,ember.add(.037,.16*fade,.018),.035,tint(0xff9426,fade));
                }
            }
            prevA=a;prevB=b;
        }
    }

    private static void chip(VertexConsumer pen,PoseStack ms,Vec3 at,Vec3 dir,double time,int i,int hot){
        double flight=6.7+2.7*Math.abs(Math.sin(i*3.13+.42*i)), t=time/flight;
        if(t<0||t>=1)return;
        double radius=.06+.079*Math.abs(Math.cos(i*1.73));
        Vec3 center=at.add(dir.scale(.12+1.6*t)).add(0,4*t*(1-t)*(.56+radius*7),0);
        Vec3 axis=new Vec3(Math.cos(i+t*7),Math.sin(i+t*7),Math.sin(i+t*3)).scale(radius);
        beam(pen,ms,center.subtract(axis),center.add(axis),radius,tint(0x42383b,1-t*t));
        beam(pen,ms,center,center.add(axis),radius*.47,tint(hot,1-t));
    }

    private static void cleave(VertexConsumer pen,PoseStack ms,Verdict.Zone line,double age,int hot){
        if(age>13)return;
        Vec3 side=radial(line.start()+Math.PI/2);
        double decay=unit((13-age)/7);
        for(int i=0;i<15;i++){
            double travel=age-i*.12;
            if(travel<0)continue;
            var a=line.point(i/15.,.5+.048*Math.cos(i*8)).add(0,-.078,0);
            var b=line.point((i+1)/15.,.5+.048*Math.cos((i+1)*8)).add(0,-.078,0);
            beam(pen,ms,a,b,.117*decay,tint(0x302124,decay));
            beam(pen,ms,a.add(0,.065,0),b.add(0,.065,0),.052,tint(hot,decay));
            int sign=i%2==0?1:-1;
            var across=side.scale(sign);
            var split=a.add(across.scale(line.width()*(.37+.55*Math.abs(Math.cos(i*3.71)))));
            beam(pen,ms,a,split,.043,tint(0xffc475,decay));
            chip(pen,ms,a,across,travel,i,hot);
            double f=unit(travel/6);
            if(f<1){
                double lift=Math.sin(f*Math.PI)*(.47+.7*Math.abs(Math.sin(i)));
                Vec3 up=a.add(across.scale(f*1.35));
                beam(pen,ms,up,up.add(0,lift,.05),.13*(1-f),tint(0xffe6be,.72*(1-f)));
            }
        }
        double t=unit(age/10);
        Vec3 center=line.point(.54,.5);
        for(int i=0;i<36;i++){
            var a=radial(i*Math.PI/18);var b=radial((i+1)*Math.PI/18);
            double r=(1-(1-t)*(1-t))*3.6;
            beam(pen,ms,center.add(a.scale(r)),center.add(b.scale(r)),.135*(1-t),tint(0xffeac4,.8*(1-t)));
        }
    }

    private CrownImpact(){}
}
