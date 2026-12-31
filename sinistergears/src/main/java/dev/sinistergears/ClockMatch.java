package dev.sinistergears;

import net.minecraft.nbt.CompoundTag;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.List;

/** Only the server advances a game. The displayed board stays pre-move until landing.
 * A trophy is credited at contact, including when a player overturns during the break.
 * The saved move list is the sole source of truth for repetition and spent material. */
public final class ClockMatch {
    public static final int VERDICT=48;
    Chess board=Chess.START;
    final Map<String,Integer> repeats=new HashMap<>();
    private final List<Integer> moves=new ArrayList<>(), prizes=new ArrayList<>();
    int move,result;
    private ChessMotion route;
    long start;
    private boolean struck;
    public ClockMatch(long now){
        start=now;
        repeats.put(board.key(),1);
    }
    boolean ready(){return result==Chess.PLAY && move==0;}
    int target(){return move==0?-1:board.victim(move);}
    int age(long now){return (int)Math.max(0,now-start);}
    int duration(){return route==null?0:route.land;}
    boolean windingUp(long now){
        return !struck && route!=null && route.hit>=0 && age(now)==route.hit-4;
    }
    boolean begin(int input,long now){
        if(!ready() || !board.legal().contains(input)) return false;
        start=now; move=input; struck=false;
        route=new ChessMotion(board,move);
        return true;
    }
    boolean strike(long now){
        if(struck || target()<0 || age(now)<route.hit) return false;
        struck=true;
        prizes.add(-board.at(target())); // sign of the captor, kind of the victim
        return true;
    }
    boolean advance(long now){
        if(move==0 || age(now)<duration()) return false;
        strike(now);
        board=board.play(move);
        moves.add(move);
        start=now; move=0; route=null; struck=false;
        if(board.quiet==0) repeats.clear();
        result=board.result(repeats.merge(board.key(),1,Integer::sum));
        return true;
    }
    List<Integer> spoils(long now){
        strike(now);
        return List.copyOf(prizes);
    }
    CompoundTag view(long now){
        CompoundTag tag=new CompoundTag();
        tag.putString("Fen",board.fen());
        tag.putLong("Start",start);
        tag.putInt("Move",move);
        tag.putInt("Last",moves.isEmpty()?0:moves.get(moves.size()-1));
        tag.putInt("Result",result);
        tag.putIntArray("Prizes",prizes);
        int start=Math.max(0,2*((moves.size()+1)/2-3));
        tag.putIntArray("Recent",moves.subList(start,moves.size()));
        return tag;
    }
    CompoundTag save(long now){
        CompoundTag tag=new CompoundTag();
        tag.putIntArray("History",moves);
        tag.putInt("Pending",move);
        tag.putInt("Age",age(now));
        tag.putBoolean("Struck",struck);
        return tag;
    }
    static ClockMatch load(CompoundTag tag,long now){
        ClockMatch game=new ClockMatch(now);
        for(int m:tag.getIntArray("History")){
            if(!game.begin(m,now)) throw new IllegalArgumentException("Invalid match history");
            game.advance(now+game.duration());
        }
        int pending=tag.getInt("Pending");
        long when=now-Math.max(0,tag.getInt("Age"));
        if(pending!=0){
            if(!game.begin(pending,when)) throw new IllegalArgumentException("Invalid pending move");
            if(tag.getBoolean("Struck") && game.target()>=0){
                // A legacy save may have awarded the piece after only nine ticks.
                // Resume at the impact at the earliest, without replaying the prize.
                game.start=Math.min(game.start,now-game.route.hit);
                game.strike(now);
            }
        }else game.start=when;
        return game;
    }

    /** Active motion used in both the world and the tabletop view. */
    public static final class Frame {
        public final Chess board;
        public final ChessMotion route;
        public final int move,from,to,victim,last,result;
        public final long start;
        public final int[] prizes,recent;
        public Frame(CompoundTag t){
            board=Chess.parse(t.getString("Fen"));
            start=t.getLong("Start"); move=t.getInt("Move"); last=t.getInt("Last");
            from=move==0?-1:Chess.from(move); to=move==0?-1:Chess.to(move);
            victim=move==0?-1:board.victim(move);
            route=new ChessMotion(board,move);
            result=t.getInt("Result"); prizes=t.getIntArray("Prizes"); recent=t.getIntArray("Recent");
        }
        public float age(long now,float partial){return Math.max(0,now-start+partial);}
        public boolean active(){return move==0 && result==0 && board.turn==1;}
        int landing(int square){
            if(move!=0 && square==from) return to;
            if(move!=0 && board.castles(move) && square==Chess.rookFrom(move)) return Chess.rookTo(move);
            return square;
        }
    }
}
