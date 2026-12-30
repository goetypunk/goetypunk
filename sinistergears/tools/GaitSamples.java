package dev.sinistergears;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.DataInputStream;
import java.io.IOException;

/** Offline check and handbook export. Compile directly with KnightGait.java. */
public final class GaitSamples {
    private static void write(DataOutputStream out, double... row) throws IOException {
        for (double x:row) out.writeDouble(x);
    }
    private static void emit(DataOutputStream out,KnightGait g,double t) throws IOException {
        write(out,t,g.length,g.drop,g.pitch,g.lean,g.nod,g.tail,g.tailMid,g.tailTip,
                g.tailSide,g.midSide,g.tipSide,g.gear,g.brace,g.walk,g.trot,g.canter,g.gallop);
        for (KnightGait.Leg f:g.legs) {
            write(out,f.lift,f.load,f.reach,f.roll,f.thigh,f.joint,f.shoe,
                    f.shoeYaw,f.shoeRoll,f.hipY,f.hipZ,f.side);
        }
    }
    public static void main(String[] args) throws IOException {
        int count=Integer.parseInt(args[0]);
        try (var out=new DataOutputStream(new BufferedOutputStream(System.out))) {
            var g=new KnightGait();
            if (args.length==2 && args[1].equals("track")) {
                var input=new DataInputStream(System.in);
                int ticks=input.readInt();
                for(int i=0;i<ticks;i++){
                    g.tick(input.readDouble(),input.readDouble(),input.readDouble(),input.readDouble(),
                            input.readDouble()!=0);
                    boolean rider=input.readDouble()!=0;
                    double saddle=input.readDouble();
                    for(int j=0;j<=count;j++) {
                        double alpha=(double)j/count;
                        g.sample(alpha,rider,saddle);
                        emit(out,g,g.active?i+alpha:-1);
                    }
                }
                return;
            }
            for(int j=1;j<args.length;j+=5) {
                double speed=Double.parseDouble(args[j]);
                double yaw=Math.toRadians(Double.parseDouble(args[j+1]));
                double gain=Double.parseDouble(args[j+2]);
                boolean mirror=Boolean.parseBoolean(args[j+3]);
                boolean rider=Boolean.parseBoolean(args[j+4]);
                for (int i=0;i<=count;i++) {
                    double t=(double)i/count;
                    g.solve(t,speed,gain,Math.cos(yaw),Math.sin(yaw),mirror,rider,
                            -.47*Math.abs(Math.cos(t*Math.PI*2)));
                    emit(out,g,t);
                }
            }
        }
    }
}
