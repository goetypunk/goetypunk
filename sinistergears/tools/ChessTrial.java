package dev.sinistergears;

import java.io.*;
import java.util.*;
import static dev.sinistergears.Chess.*;
import static dev.sinistergears.ClockworkPlayer.*;

/** Tab-separated band, rating, observed UCI move, FEN and independent move scores.
 * Comparison harness only. The mod never loads these positions or scores. */
public class ChessTrial {
    private static class Stats {
        int n, loss, same, close, blunder, top;
        void note(int delta, boolean equal){
            n++; loss+=Math.min(600,delta);
            if(equal) same++;
            if(delta==0) top++;
            if(delta<=30) close++;
            if(delta>=150) blunder++;
        }
        String report(){
            return String.format(Locale.ROOT,"n %d mean %.2f close %.1f%% severe %.1f%% match %.1f%% top %.1f%%",
                    n,(double)loss/n,close*100./n,blunder*100./n,same*100./n,top*100./n);
        }
    }
    public static void main(String[] args) throws Exception {
        Stats[][][] stats=new Stats[2][2][3];
        for(var group:stats) for(var split:group) Arrays.setAll(split,k->new Stats());
        Random r=new Random(311488);
        int[][] elo=new int[2][2];
        int i=0;
        try(var in=new BufferedReader(new FileReader(args[0]))){
            String line;
            while((line=in.readLine())!=null){
                String[] row=line.split("\\t");
                int group=row[0].equals("700")?0:1, sample=(i++%4==0)?1:0;
                Stats[] bucket=stats[group][sample];
                Chess p=parse(row[3]);
                if(p.ply<6 || p.legal().size()<2) throw new AssertionError(line);
                int actual=p.find(row[2]);
                elo[group][sample]+=Integer.parseInt(row[1]);
                Map<String,Integer> scores=new HashMap<>();
                for(String pair:row[4].split(" ")){
                    String[] value=pair.split("=");
                    scores.put(value[0],Integer.valueOf(value[1]));
                }
                int best=Collections.max(scores.values());
                Map<Integer,Integer> loss=new HashMap<>();
                for(int move:p.legal()) loss.put(move,best-scores.get(uci(move)));
                if(loss.size()!=scores.size()) throw new AssertionError("UCI legality mismatch");
                bucket[0].note(loss.get(actual),true);
                for(int lane=1;lane<=2;lane++){
                    boolean late=lane==2;
                    var moves=new ClockworkPlayer().rankMoves(p,late?3:2,Map.of());
                    for(int trial=0;trial<64;trial++){
                        int m=select(moves,late,r);
                        bucket[lane].note(loss.get(m),m==actual);
                    }
                }
            }
        }
        for(int band=0;band<2;band++) for(int split=0;split<2;split++){
            Stats[] rows=stats[band][split];
            System.out.printf(Locale.ROOT,"%s %s mean rating %.1f%n",band==0?"700":"1500",
                    split==1?"holdout":"fit",elo[band][split]*1./rows[0].n);
            for(int j=0;j<3;j++) System.out.println(new String[]{"observed","early","late"}[j]+" "+rows[j].report());
        }
    }
}
