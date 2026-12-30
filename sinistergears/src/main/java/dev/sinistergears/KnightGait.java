package dev.sinistergears;

/**
 * Ground locomotion for the centaur. Distances are in blocks on input and
 * 32 rig units per block in the solver. +Y is down, +Z points towards the tail.
 * Each client knight owns one drive. A render pass only samples it.
 */
final class KnightGait {
    private static final double TAU=2*Math.PI, DEG=Math.PI/180;
    private static final double UPPER=18;
    private double phase,advance,speed,lastSpeed,weight,lastWeight;
    private double forward=1,lastForward=1,across,lastAcross;
    private boolean mirrored;
    private int stopped;

    static final class Leg {
        final boolean hind,left;
        double lift,load,reach,roll,thigh,joint,shoe,shoeYaw,shoeRoll;
        double hipY,hipZ,across,side;
        Leg(boolean hind,boolean left) { this.hind=hind; this.left=left; }
    }

    final Leg[] legs={new Leg(true,true),new Leg(false,true),new Leg(true,false),new Leg(false,false)};
    double drop,pitch,tail,tailMid,tailTip,tailSide,midSide,tipSide,gear,lean,nod,brace;
    double walk,trot,canter,gallop,length;
    boolean active;

    private static double clip(double d,double min,double max) {return Math.max(min,Math.min(max,d));}
    private static double mix(double a,double b,double t) {return a+(b-a)*t;}
    private static double wrap(double t) {return t-Math.floor(t);}
    private static double smooth(double t) {
        t=clip(t,0,1);
        return t*t*(3-2*t);
    }
    private static double ramp(double t,double a,double b) {return smooth((t-a)/(b-a));}
    private static double envelope(double t,double start,double peak,double hold,double end) {
        return ramp(t,start,peak)*(1-ramp(t,hold,end));
    }
    // A tooth coasts, catches, then advances. Only trim, gears and recovery
    // use this curve. Applying it to a planted foot would make it skid.
    private static double pawl(double t) {
        double n=Math.floor(t);
        return n+ramp(t-n,.34,.96);
    }

    void tick(double dx,double dz,double yaw,double turn,boolean grounded) {
        double distance=Math.hypot(dx,dz);
        if (!grounded || distance>1.6) {
            speed=lastSpeed=weight=lastWeight=advance=0;
            stopped=8;
            return;
        }
        phase=wrap(phase+advance);
        lastSpeed=speed;
        lastWeight=weight;
        lastForward=forward;
        lastAcross=across;
        if (distance<.003) {
            advance=0;
            weight=Math.max(0,weight-.26);
            if (++stopped>4) speed=0;
            return;
        }
        double sn=Math.sin(yaw),cs=Math.cos(yaw);
        double z=(dz*cs-dx*sn)/distance;
        double x=(dx*cs+dz*sn)/distance;
        if (weight==0) {
            // Choose the inside lead at departure, not halfway through a stride.
            mirrored=turn<-.015;
            lastForward=forward=z;
            lastAcross=across=x;
            lastSpeed=speed=Math.min(distance,.98);
        } else {
            // Staggering the legs for a new lead takes time. In the two
            // transition bands limit how far a hoof's touchdown can move
            // in one tick, without slowing the distance clock.
            double change=(Math.min(distance,.98)-speed)*.32;
            double limit=speed<.25?.035:speed<.44?.042:.126;
            speed+=clip(change,-Math.min(limit,.073),limit);
            forward=mix(forward,z,.46);
            across=mix(across,x,.46);
        }
        stopped=0;
        weight=clip(weight+clip(ramp(distance,.003,.065)-weight,-.24,.32),0,1);
        advance=Math.min(.205,distance/stride((lastSpeed+speed)*.5));
    }
    private static double stride(double v) {
        // Let the slow walk breathe without lengthening the faster reaches.
        return clip(.52+7.05*v+.295*(1-ramp(v,.085,.15)),.82,6.6);
    }
    void sample(double alpha,boolean ridden,double legacyDrop) {
        double t=clip(alpha,0,1);
        double gain=mix(lastWeight,weight,t);
        active=gain>.00001;
        double at=wrap(phase+advance*t);
        if (!active) {
            gear=sprocket(at);
            return;
        }
        solve(at,mix(lastSpeed,speed,t),gain,
                mix(lastForward,forward,t),mix(lastAcross,across,t),mirrored,ridden,legacyDrop);
    }

    // Both hubs face the same way in the rig. The eight identical teeth
    // index by half a tooth at each beat, so a phase wrap looks continuous.
    private static double sprocket(double at) { return pawl(at*4)*TAU/16; }

    // One common phase keeps the feet in order through a change of gait.
    // The diagonal pair meets in trot and canter and separates at gallop.
    void solve(double at,double v,double gain,double ahead,double lateral,boolean mirror,
               boolean ridden,double legacyDrop) {
        double trotting=ramp(v,.135,.235),running=ramp(v,.285,.435),fast=ramp(v,.465,.685);
        walk=1-trotting;
        trot=trotting-running;
        canter=running-fast;
        gallop=fast;
        double amp=smooth(gain);
        length=stride(v)*32;
        double direction=mirror?-1:1;
        double hindLoad=0,foreLoad=0;
        for (var leg:legs) {
            boolean hind=leg.hind;
            boolean lead=leg.left==mirror;
            double offset;
            if (hind) offset=lead ? .5*walk+.375*(trot+canter)+.265*gallop
                                   : -.125*trot+.125*canter+.11*gallop;
            else offset=lead ? .75*walk+.875*trot+.625*canter+.575*gallop
                             : .25*walk+.375*(trot+canter)+.42*gallop;
            double contact=walk*(hind?.61:.635)+trot*(hind?.405:.425)
                    +canter*(hind?.324:.34)+gallop*(hind?.212:.224);
            contact=Math.min(contact,(hind?33.6:34.2)/length);
            double local=wrap(at-offset);
            double stance=clip(local/contact,0,1);
            double swing=clip((local-contact)/(1-contact),0,1);
            // The hock extends late into propulsion. The fore knee yields on
            // impact, before the body rolls over the front shoe.
            leg.load=hind ? envelope(stance,0,.36,.63,1) : envelope(stance,0,.24,.46,1);
            if(hind) hindLoad+=leg.load; else foreLoad+=leg.load;
            double span=length*contact;
            double recoil=length*(1-contact);
            double slide=hind ? ramp(swing,.12,.765) : ramp(swing,.21,.835);
            double z=span*(stance-.5-slide);
            // Match the horizontal velocity on both sides of hoof-on/off.
            double width=Math.min(.27,12/recoil);
            z+=recoil*(edge(swing,width)-edge(1-swing,width));
            // Stagger the tracks to clear the broad iron toes. In particular,
            // a fore hoof rolling off must clear the advancing hind hoof on
            // the same side. Keep this bias out of the signed travel vector.
            double bias=(hind?.90:-1.35)*(1+.35*running);
            double returning=clip(-ahead,0,1);
            bias+=(hind?1:-1)*(.78*walk+2.9*trot+returning*(1.9*trotting+2*running));
            bias+=(lead?-1:1)*1.1*running;
            double flex=hind ? envelope(swing,0,.415,.45,1) : envelope(swing,0,.335,.415,1);
            double catchUp=envelope(swing,.39,.455,.51,.685);
            double clearance=flex*((hind?4.7:5.7)+2.1*trotting+1.55*running)
                    +catchUp*(hind?.24:.4);
            // Break over the toe, fold, extend the heel and place the shoe flat.
            // Even in a fast gallop let the iron roll for several frames.
            // A fixed last 14% of stance would snap the ankle in one frame.
            double tip=stance<1 ? ramp(stance,.82-.23*running,1)
                    : 1-ramp(swing,0,.36);
            double angle=tip*(hind?17-5*running:13-3*running)+(hind?18:32)*envelope(swing,0,.225,.33,.62)
                    -8*envelope(swing,.60,.77,.82,1);
            leg.lift=clearance*amp;
            leg.roll=angle*DEG*amp*ahead;
            leg.reach=(z*ahead+bias)*amp;
            leg.across=-clip(z*lateral,-4,4)*amp;
        }
        double doubleBeat=Math.cos(2*TAU*(at-.08));
        double haunch=walk*(-.53*Math.cos(2*TAU*(at-.30))) + trot*.71*doubleBeat
                +running*(1.16*hindLoad-.73);
        double withers=walk*(.53*Math.cos(2*TAU*(at-.30))) + trot*.79*doubleBeat
                +running*(1.03*foreLoad-.77);
        // Keep the 1.4.0 saddle, chest and attack transforms on ridden knights.
        // The leg solver takes up the difference in the sliding shoulder blocks.
        drop=ridden ? legacyDrop : amp*((haunch+withers)*.5+.19*running);
        pitch=ridden ? 0 : amp*(withers-haunch)/38.12;
        lean=ridden ? 0 : amp*(-.68*pitch+.012*running);
        nod=ridden ? 0 : amp*(walk*.021*Math.cos(TAU*(2*at-.19))+.014*(foreLoad-hindLoad));
        for (var leg:legs) place(leg,amp);

        // A three-piece train, driven at the dock and lagging towards the tip.
        double phase=TAU*at;
        brace=amp*(.48+.18*running)*Math.sin(phase-.4);
        double wave=.051+.033*running;
        tail=amp*(.105+.185*running+.052*Math.sin(2*phase-.6));
        tailMid=amp*(.071+.12*running+.069*Math.sin(2*phase-1.42));
        tailTip=amp*(.084*running+.094*Math.sin(2*phase-2.25));
        tailSide=amp*direction*wave*Math.sin(phase-.51);
        midSide=amp*direction*wave*1.17*Math.sin(phase-1.16);
        tipSide=amp*direction*wave*1.42*Math.sin(phase-1.92);
        gear=sprocket(at);
    }
    private static double edge(double u,double end) {
        double d=1-clip(u/end,0,1);
        return u*d*d;
    }

    private void place(Leg leg,double amp) {
        boolean back=leg.hind;
        double lower=back?14.68:14.22;
        double pivot=back?20.82:-17.3;
        double base=back?1.9534:.1978;
        double sn=Math.sin(pitch),cs=Math.cos(pitch);
        // The two shoe castings use slightly different ModelPart inflation.
        double rim=back?.0428:.0456;
        double sole=5.64+rim;
        double toe=leg.roll>=0 ? -6.92-rim:4.08+rim;
        double sin=Math.sin(leg.roll),cos=Math.cos(leg.roll);
        // Rotate about the last grounded edge of the iron, not the fetlock.
        double ankleY=-sole*cos+toe*sin-leg.lift-.004;
        double ankleZ=pivot+base+leg.reach-(sole*sin+toe*(cos-1));
        double mountY=-37.9+drop;
        double zShift=clip((ankleZ-pivot-base)*.268,-5.35,5.35);
        double worldZ=pivot*cs+zShift;
        double dz=ankleZ-worldZ,dx=leg.across;
        double bend=(back?-19:-6)+(back?-8:-4)*leg.load*amp+(back?-6.65:9.55)*leg.lift;
        // The short vertical slide is concealed behind the barding. It lets
        // the toe stay planted while both links retain their physical lengths.
        double reach2=UPPER*UPPER+lower*lower+2*UPPER*lower*Math.cos(bend*DEG);
        double dy=Math.sqrt(Math.max(1,reach2-dx*dx-dz*dz));
        double sy=ankleY-dy-mountY;
        double localY=dy*cs+dz*sn;
        double localZ=dz*cs-dy*sn;
        double roll=-Math.atan2(dx,localY);
        double flexion=bend*DEG;
        double thigh=Math.atan2(localZ,Math.hypot(dx,localY))
                -Math.atan2(lower*Math.sin(flexion),UPPER+lower*Math.cos(flexion));
        double shin=thigh+flexion;
        leg.hipY=sy*cs+worldZ*sn;
        leg.hipZ=worldZ*cs-sy*sn;
        leg.thigh=thigh;
        leg.joint=flexion;
        leg.side=roll;
        // Invert the small lateral tilt as well, so the shoe sits square on
        // its sole when strafing.
        double s=Math.sin(shin),c=Math.cos(shin);
        leg.shoe=leg.roll-pitch-Math.atan2(s*Math.cos(roll),c);
        leg.shoeYaw=-Math.asin(s*Math.sin(roll));
        leg.shoeRoll=Math.atan2(-c*Math.sin(roll),Math.cos(roll));
    }
}
