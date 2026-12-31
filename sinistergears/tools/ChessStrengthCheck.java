package dev.sinistergears;

import java.util.Map;
import static dev.sinistergears.Chess.*;
import static dev.sinistergears.ClockworkPlayer.choose;

/** Stand-alone regression checks for the crown's difficulty curve. */
public final class ChessStrengthCheck {
    private static void require(boolean value,String what){
        if(!value) throw new AssertionError(what);
    }

    // Independent exhaustive verifier for the KQ vs K tactic below.
    private static boolean whiteCanMate(Chess p,int plies){
        if(plies==0) return p.turn<0 && p.checked() && p.legal().isEmpty();
        var legal=p.legal();
        if(legal.isEmpty()) return p.turn<0 && p.checked();
        for(int m:legal){
            boolean win=whiteCanMate(p.play(m),plies-1);
            if(p.turn>0 && win) return true;
            if(p.turn<0 && !win) return false;
        }
        return p.turn<0;
    }

    public static void main(String[] args){
        Chess p=parse("k7/8/3K4/8/7Q/8/8/8 w - - 0 42");
        long seed=7211488594L;
        var seen=Map.of(p.key(),1);
        for(int rating=700;rating<=3200;rating+=100){
            int m=choose(p,rating,seed,seen);
            require(p.legal().contains(m),"Illegal move at "+rating);
            require(choose(p,rating,seed,seen)==m,"Non-reproducible at "+rating);
            if(rating==700 || rating==1500)
                require(m==choose(p,rating==1500,seed,seen),"Changed baseline at "+rating);
        }
        int best=choose(p,3200,seed,seen);
        require(choose(p,3300,seed,seen)==best,"Uncapped difficulty");
        Chess after=p.play(best);
        require(after.result(1)==PLAY,"Expected a two-move mate");
        for(int reply:after.legal()){
            Chess last=after.play(reply);
            int finish=choose(last,3200,seed,Map.of());
            require(last.play(finish).result(1)==WHITE_MATE,"Missed forced mate after "+uci(best));
        }
        require(choose(p,3200,seed,Map.of(after.key(),2))!=best,"Ignored immediate repetition");
        Chess tactic=parse("k7/8/8/3K4/7Q/8/8/8 w - - 0 42");
        int old=choose(tactic,1500,seed,Map.of()), top=choose(tactic,3200,seed,Map.of());
        require(!whiteCanMate(tactic,3) && whiteCanMate(tactic.play(top),4),"Missed mate in three");
        require(!whiteCanMate(tactic.play(old),4),"Expected a tactic beyond the baseline");
        Chess black=START;
        for(String u:"f2f3 e7e5 g2g4".split(" ")) black=black.play(black.find(u));
        int mate=choose(black,3200,seed,Map.of());
        require(black.play(mate).result(1)==BLACK_MATE,"Book move missed mate");
        require(choose(black.play(mate),3200,seed,Map.of())==0,"Move after checkmate");
        System.out.println("26 deterministic levels, baselines, ceiling, repetition and mates OK");
        System.out.println("Mate in three: 1500 "+uci(old)+" vs 3200 "+uci(top));
    }
}
