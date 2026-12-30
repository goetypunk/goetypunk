package dev.sinistergears;

import java.util.*;
import static dev.sinistergears.Chess.*;

/** Opposite colors for every pair. A comparison between profiles, not an Elo estimator. */
public class ChessDuel {
    public static void main(String[] args) {
        int n=args.length==0?24:Integer.parseInt(args[0]);
        Random rand=new Random(4816610);
        int[] outcomes=new int[9];
        int strong=0,weak=0,draw=0,total=0;
        long max=0,time=0;
        for(int i=0;i<2*n;i++){
            boolean whiteStrong=(i&1)==1;
            Chess position=START;
            Map<String,Integer> seen=new HashMap<>();
            seen.put(position.key(),1);
            int game=PLAY;
            do{
                boolean late=(position.turn>0)==whiteStrong;
                long begin=System.nanoTime();
                int m=ClockworkPlayer.choose(position,late,rand.nextLong(),seen);
                long elapsed=System.nanoTime()-begin;
                max=Math.max(max,elapsed); time+=elapsed;
                if(!position.legal().contains(m)) throw new AssertionError(position.fen()+" "+m);
                position=position.play(m);
                if(position.quiet==0)seen.clear();
                game=position.result(seen.merge(position.key(),1,Integer::sum));
                total++;
                if(position.ply>600) throw new AssertionError("Long game "+position.fen());
            }while(game==PLAY);
            outcomes[game]++;
            if(game==WHITE_MATE || game==BLACK_MATE){
                if((game==WHITE_MATE)==whiteStrong) strong++; else weak++;
            }else draw++;
            System.out.printf(Locale.ROOT,"Game %d ply %d result %d late %d early %d draws %d%n",i+1,position.ply,game,strong,weak,draw);
        }
        System.out.printf(Locale.ROOT,"Legal replies %d, mean %.3f ms max %.1f ms. Results %s%n",
                total,time*1e-6/total,max*1e-6,Arrays.toString(outcomes));
        if(strong<=weak) throw new AssertionError("Difficulty inversion");
    }
}
