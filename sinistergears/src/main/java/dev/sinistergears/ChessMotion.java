package dev.sinistergears;

import static dev.sinistergears.Chess.*;

/**
 * One immutable route per ply. Contact, credit and the end of the animation
 * share the same integer clock on both sides. Horizontal units are squares
 * (+file, +rank), independently of the size and rotation of the board.
 */
public final class ChessMotion {
    public static final int WINDUP=9, BREAK=8;
    public final int kind,hit,clear,land;
    private final int from,rook,sign,approach;
    private final float dx,dz,nearX,nearZ,rookX;

    public ChessMotion(Chess board,int move){
        from=move==0?-1:from(move);
        kind=move==0?0:Math.abs(board.at(from));
        int victim=move==0?-1:board.victim(move);
        sign=board.turn;
        dx=file(to(move))-file(from(move));
        dz=rank(to(move))-rank(from(move));
        rook=move!=0 && board.castles(move)?rookFrom(move):-1;
        rookX=rook<0?0:file(rookTo(move))-file(rook);
        if(victim<0){
            nearX=dx;nearZ=dz;
            approach=land=move==0?0:rook>=0?16:kind==KNIGHT?15:walk(length(dx,dz));
            hit=clear=-1;
        }else if(kind==ROOK){
            // The ram is already at the centre of the square on the hit tick.
            nearX=dx;nearZ=dz;
            approach=hit=7+Math.round(1.6f*length(dx,dz));
            clear=land=hit+BREAK;
        }else{
            float vx=file(victim)-file(from),vz=rank(victim)-rank(from);
            float span=length(vx,vz);
            // At contact on the court the blade tips reach .444, .593 and
            // .558 squares on the pawn, knight and queen rigs respectively.
            // Stop just inside that reach, measured to the actual victim.
            // For en passant the final step turns towards a different square.
            float gap=switch(kind){
                case PAWN -> .43f;
                case KNIGHT -> .58f;
                case QUEEN -> .55f;
                case KING -> .40f;
                default -> span; // Bishop casts from the original square.
            };
            nearX=vx*(1-gap/span);nearZ=vz*(1-gap/span);
            approach=kind==BISHOP?0:kind==KNIGHT?15:walk(span-gap);
            hit=approach+WINDUP;
            clear=hit+BREAK;
            land=clear+walk(length(dx-nearX,dz-nearZ));
        }
    }

    private static int walk(float squares){return Math.min(26,5+Math.round(5*squares));}
    private static float length(float x,float z){return (float)Math.hypot(x,z);}
    private static float ease(float v){
        v=Math.max(0,Math.min(v,1));
        return v*v*(3-2*v);
    }
    private static float heading(float x,float z){return (float)Math.toDegrees(Math.atan2(-x,z));}
    public float broken(float t){return hit<0?0:ease((t-hit)/BREAK);}
    public float progress(float t){return land==0?0:ease(t/land);}
    public float swing(float t){return hit<0?-1:t-hit+WINDUP;}

    /** Displacement, yaw relative to the starting side, and local drive clocks. */
    public record Step(float x,float z,float lift,float yaw,float turn,float walk,float distance,float jump){
        static final Step STILL=new Step(0,0,0,0,0,0,0,0);
    }
    public Step at(int sq,float age){
        if(land==0 || sq!=from && sq!=rook)return Step.STILL;
        float turn=ease(age/3)*ease((land-age)/3);
        if(sq==rook){
            // Move behind the king along the outside edge during castling.
            float u=progress(age);
            float edge=Math.min(1,Math.min(u,1-u)/.17f);
            float bend=.95f*ease(edge);
            float slope=(u<.5f?-1:1)*.95f*6*edge*(1-edge)/.17f;
            float face=heading(rookX*sign,slope);
            float travel=Math.abs(rookX)*u+.625f*(u<.5f?ease(edge):2-ease(edge));
            return new Step(rookX*u,-sign*bend,0,turn*face,turn,turn,travel,0);
        }
        boolean following=hit>=0 && kind!=ROOK && age>=clear;
        float t=following?age-clear:age;
        int duration=following?land-clear:approach;
        boolean flight=kind==KNIGHT && !following;
        float jump=flight?Math.max(0,Math.min(1,(t-1)/(duration-3))):0;
        float u=flight?ease(jump):duration==0?0:ease(t/duration);
        if(hit>=0 && kind==ROOK){
            // Brace for two ticks, then keep accelerating into the impact.
            // An ordinary eased arrival makes a ram brake before contact.
            float run=Math.max(0,Math.min(1,(t-2)/(duration-2)));
            u=run*run*(1.5f-.5f*run);
        }
        float x=following?nearX+u*(dx-nearX):u*nearX;
        float z=following?nearZ+u*(dz-nearZ):u*nearZ;
        float lift=flight?4.4f*jump*(1-jump):0;
        float face=kind==BISHOP?heading(sign*dx,sign*dz):heading(sign*nearX,sign*nearZ);
        if(following){
            float diff=heading(sign*(dx-nearX),sign*(dz-nearZ))-face;
            face+=ease(t/3)*((diff+540)%360-180);
        }
        float drive=flight?0:ease(t/2)*ease((duration-t)/2);
        float distance=following?length(x-nearX,z-nearZ):length(x,z);
        return new Step(x,z,lift,turn*face,turn,drive,distance,jump);
    }
}
