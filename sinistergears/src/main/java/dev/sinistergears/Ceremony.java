package dev.sinistergears;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Mechanical cues at the actual latch and impact times in king_story.py. */
final class Ceremony {
    // At full scale the duelist can be 45 blocks from the opposite rank.
    // Quiet mechanical samples carry across the hall. The secondary clicks
    // remain local. Every cue originates on the floor, never in the HUD.
    private static void strike(ServerLevel world,Vec3 p,SoundEvent sound,float volume,float pitch){
        world.playSound(null,p.x,p.y,p.z,sound,SoundSource.HOSTILE,volume,pitch);
    }

    static void muster(Horologist h,ServerLevel world,int t){
        if(t<0 || t>=MusterTiming.DURATION || h.isSilent())return;
        boolean late=h.round()==2;
        float carry=h.grand()?3.8f:.74f;
        if(t==59){
            strike(world,h.center(),SoundEvents.BELL_BLOCK,h.grand()?3.15f:.72f,late?.61f:.87f);
            return;
        }
        // Each mirror quartet has one leading sound, not four identical
        // events. A die opens on one rank. Its opposite answers at lock.
        for(int i=0;i<8;i++){
            boolean pawn=i<4,reverse=((i&1)!=0)^late;
            int square=pawn?11-i:i-4;
            int age=t-MusterTiming.delay(square);
            if(age!=0 && age!=MusterTiming.LOCK && (pawn || age!=11))continue;
            int leader=reverse?63-square:square;
            float pitch=(late?.76f:.98f)+world.random.nextFloat()*.065f;
            if(age==0){
                strike(world,h.centerOf(leader),late?SoundEvents.CHAIN_HIT:SoundEvents.COPPER_HIT,
                        carry,pitch*1.11f);
            }else if(age==11){
                // A close metallic slide as weapons attach on the back rank.
                strike(world,h.centerOf(leader^7),SoundEvents.ARMOR_EQUIP_CHAIN,h.grand()?1.49f:.32f,pitch*.92f);
            }else{
                Vec3 other=h.centerOf(63-leader);
                strike(world,other,pawn?SoundEvents.NETHERITE_BLOCK_STEP:
                        i==7?SoundEvents.IRON_TRAPDOOR_CLOSE:SoundEvents.NETHERITE_BLOCK_PLACE,
                        carry,pitch*(pawn?1f:.79f));
                strike(world,h.centerOf(leader^7),SoundEvents.CHAIN_STEP,h.grand()?1.57f:.37f,pitch);
            }
        }
    }

    /** Alternate R0 + L1 + R2 with L0 + R1 + L2, following the tripod in
     * RegentRig. Toe centres are the actual link endpoints in author units. */
    static void footfall(Horologist h,ServerLevel world,int step){
        if(step<0)return;
        Vec3 forward=h.getForward().multiply(1,0,1).normalize();
        int side=(step&1)==0?-1:1;
        float pitch=(side<0?.69f:.76f)+world.random.nextFloat()*.05f;
        for(int i=0;i<3;i++){
            double across=side*(i==0?17:i==1?-47:31)/16.;
            double along=(i==0?36:i==1?10:-31)/16.+.36;
            Vec3 toe=h.position().add(forward.x*along+forward.z*across,.13,
                    forward.z*along-forward.x*across);
            if(!h.isSilent()){
                if(i==0)strike(world,toe,SoundEvents.NETHERITE_BLOCK_FALL,h.grand()?3.9f:.96f,pitch);
                if(i==1)strike(world,toe,SoundEvents.CHAIN_STEP,h.grand()?1.65f:.49f,pitch*1.39f);
            }
            world.sendParticles(ParticleTypes.WAX_OFF,toe.x,toe.y,toe.z,2,.095,.035,.095,.028);
            if(i==0)world.sendParticles(ParticleTypes.ELECTRIC_SPARK,toe.x,toe.y,toe.z,1,.04,.025,.04,.067);
        }
    }

    static void opening(Horologist h,ServerLevel world,int t){
        if(t==4)h.playSound(SoundEvents.BEACON_ACTIVATE,2.4f,.55f);
        if(t==15 || t==24 || t==40)h.playSound(SoundEvents.PISTON_EXTEND,2.1f,t==40?.74f:.52f);
        if(t>=35 && t<=53 && (t-35)%4==0)h.playSound(SoundEvents.CHAIN_PLACE,1.9f,.62f+.023f*(t-35));
        if(t==54)h.playSound(SoundEvents.ANVIL_LAND,1.85f,.66f);
        if(t==64)h.playSound(SoundEvents.BELL_RESONATE,2.7f,.72f);
        if(t>=8 && t<=52 && t%2==0){
            double a=t*.22;
            for(int i=0;i<6;i++){
                double q=a+i*Math.PI/3;
                world.sendParticles(ParticleTypes.WAX_OFF,h.getX()+Math.cos(q)*2.34,h.getY()+.1,
                    h.getZ()+Math.sin(q)*2.34,2,.085,.12,.085,.04);
            }
        }
        if(t==40 || t==54)
            world.sendParticles(ParticleTypes.ELECTRIC_SPARK,h.getX(),h.getY()+5.2,h.getZ(),28,1.1,.58,.41,.13);
    }
    static void fall(Horologist h,ServerLevel w,int t){
        if(t==5 || t==18 || t==28)h.playSound(SoundEvents.CHAIN_BREAK,1.7f,1.1f-.019f*t);
        if(t==12)h.playSound(SoundEvents.IRON_GOLEM_DEATH,1.9f,.7f);
        if(t==33 || t==55)h.playSound(SoundEvents.ANVIL_LAND,1.8f,t==33?.72f:.5f);
        if(t==59)h.playSound(SoundEvents.GLASS_BREAK,2.4f,.56f);
        if(t==67)h.playSound(SoundEvents.BEACON_DEACTIVATE,2.2f,.76f);
        Vec3 p=h.position();
        if(t<45 && t%3==0)
            w.sendParticles(ParticleTypes.ELECTRIC_SPARK,p.x,p.y+4.3,p.z,10,.64,.65,.49,.136);
        if(t==33){
            var ahead=h.getForward().multiply(1,0,1).normalize();
            var sword=p.add(ahead.scale(2.44)).add(-3.1*ahead.z,.24,3.1*ahead.x);
            w.sendParticles(ParticleTypes.WAX_OFF,sword.x,sword.y,sword.z,32,.41,.1,.38,.16);
        }
        if(t==46 || t==55 || t==59)w.sendParticles(ParticleTypes.POOF,p.x,p.y+.32,p.z,36,1.82,.16,1.82,.053);
        if(t>54 && t<77 && t%2==0)w.sendParticles(ParticleTypes.SOUL,p.x,p.y+.88,p.z,4,.95,.31,1.12,.071);
    }
}
