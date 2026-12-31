package dev.sinistergears;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import static dev.sinistergears.Chess.*;

/**
 * Pure bounded search. Only immutable chess data crosses the server/worker boundary.
 * The two original strengths anchor the progression. Higher targets are game
 * difficulty settings, not measured online ratings.
 */
public final class ClockworkPlayer {
    static final int MATE=30000;
    static final int[] COST={0,100,316,332,508,925,0};
    private static final int LIMIT=105000;
    private static final int[][] CENTER=new int[7][64];
    private int remaining=LIMIT;
    // Per decision, never shared with another board. A collision simply replaces
    // an older entry. Bounds are specific to the fifty-move clock as well.
    private record Entry(long key,int depth,int move,int value,int alpha,int beta) {
        boolean usable(int min,int max){
            // Mate scores are relative to the root, so reuse only their move.
            if(Math.abs(value)>=MATE-32) return false;
            if(value<=alpha) return value<=min;
            if(value>=beta) return value>=max;
            return true;
        }
    }
    private Entry[] table;
    private final int[] killer=new int[20];

    private static long key(Chess p){
        long h=((p.quiet*16L+p.rights)*65+p.ep+1)*2+(p.turn>0?1:0);
        for(int i=0;i<64;i++) h=(h^(p.at(i)+7))*0x100000001b3L;
        return h^(h>>>32);
    }
    private static final class Limit extends RuntimeException {
        Limit(){super(null,null,false,false);}
    }
    static {
        for(int p=0;p<64;p++){
            int y=rank(p), x=file(p), edge=Math.min(x,7-x);
            int c=edge+Math.min(y,7-y);
            CENTER[PAWN][p]=new int[]{0,0,3,9,16,30,66,0}[y]+edge*3
                    +(edge==3 && y>1?12:0)-(edge==3 && y==1?10:0);
            CENTER[KNIGHT][p]=c*11-42-(y==0?13:0);
            CENTER[BISHOP][p]=c*5-17-(y==0?13:0);
            CENTER[ROOK][p]=edge*2+(y==6?23:0);
            CENTER[QUEEN][p]=c*2-5;
            CENTER[KING][p]=(y==0 && (x==6||x==2)?34:0)-y*12-edge*6;
        }
    }
    static int evaluate(Chess p){
        int score=0,wb=0,bb=0,material=0;
        int wp=0,bp=0;
        for(int i=0;i<64;i++){
            int unit=p.at(i);
            if(unit==0) continue;
            int k=Math.abs(unit), side=unit>0?1:-1, q=side>0?i:i^56;
            if(k==KING) continue;
            score+=side*(COST[k]+CENTER[k][q]);
            if(k==PAWN){
                int bit=1<<file(i);
                if(side>0){if((wp&bit)!=0) score-=14; wp|=bit;}
                else {if((bp&bit)!=0) score+=14; bp|=bit;}
            }else{
                material+=COST[k];
                if(k==BISHOP){if(side>0) wb++;else bb++;}
            }
        }
        score+=(wb>=2?28:0)-(bb>=2?28:0);
        score+=13*(Integer.bitCount(bp&~((bp<<1)|(bp>>1)))-Integer.bitCount(wp&~((wp<<1)|(wp>>1))));
        int a=p.king(1), b=p.king(-1)^56;
        if(material<=2100){
            score+=(CENTER[KNIGHT][a]-CENTER[KNIGHT][b])*2/3;
            if(Math.abs(score)>300) score+=Integer.signum(score)*6*(12-
                    Math.abs(file(a)-file(b))-Math.abs(rank(a)+rank(b)-7));
        }else score+=CENTER[KING][a]-CENTER[KING][b];
        return score*p.turn+7;
    }
    static int priority(Chess p,int m){
        int capture=p.victim(m);
        int score=capture<0?0:10000+COST[Math.abs(p.at(capture))]*10-COST[Math.abs(p.at(from(m)))];
        if(promotion(m)!=0) score+=8000+COST[promotion(m)];
        if(p.castles(m)) score+=150;
        return score;
    }
    private int search(Chess p,int depth,int distance,int alpha,int beta,int q){
        if(--remaining<=0 || (remaining%1024==0 && Thread.currentThread().isInterrupted())) throw new Limit();
        boolean cache=table!=null && depth>0;
        long hash=cache?key(p):0;
        int slot=cache?(int)hash&(table.length-1):0;
        Entry entry=cache?table[slot]:null;
        if(entry!=null && entry.key!=hash) entry=null;
        if(entry!=null && entry.depth>=depth && entry.usable(alpha,beta)) return entry.value;
        int initialAlpha=alpha;
        boolean check=p.checked();
        boolean quiet=depth<=0 && !check;
        int best=-MATE;
        if(table!=null && (p.insufficient() || !check && p.quiet>=100)) return 0;
        if(quiet){
            best=evaluate(p);
            if(best>=beta || q<=0) return best;
            if(best>alpha) alpha=best;
        }
        if(table==null && p.insufficient()) return 0;
        List<Integer> moves=p.legal(quiet);
        if(moves.isEmpty()){
            if(check) return -MATE+distance;
            return quiet?best:0;
        }
        if(p.quiet>=100) return 0;
        if(depth<=0 && q<=-1) return evaluate(p);
        int preferred=entry==null?0:entry.move;
        int reply=cache?killer[distance]:0;
        if(moves.size()>1) moves.sort(Comparator.comparingInt(m->
                m==preferred?-50000:-priority(p,m)-(m==reply?800:0)));
        int bestMove=0;
        for(int m:moves){
            int score=-search(p.play(m),depth-1,distance+1,-beta,-alpha,depth>0?q:q-1);
            if(score>best){
                best=score;
                bestMove=m;
                if(best>=beta){
                    if(cache && p.victim(m)<0) killer[distance]=m;
                    break;
                }
                if(best>alpha) alpha=best;
            }
        }
        if(cache && (entry==null || entry.depth<=depth))
            table[slot]=new Entry(hash,depth,bestMove,best,initialAlpha,beta);
        return best;
    }
    record Choice(int move,int score,int impulse,int motif) {}
    private static ArrayList<Choice> impulses(Chess p){
        List<Integer> options=p.legal();
        var last=new ArrayList<Choice>();
        for(int m:options){
            Chess next=p.play(m);
            int mood=next.checked()?30:0;
            if(p.castles(m)) mood+=24;
            int victim=p.victim(m);
            if(victim>=0) mood+=Math.min(60,COST[Math.abs(p.at(victim))]/5);
            int impulse=-evaluate(next)+mood;
            if(next.attacked(to(m),next.turn)){
                int cost=COST[Math.abs(next.at(to(m)))];
                impulse-=cost/(next.attacked(to(m),p.turn)?4:2);
            }
            if(next.checked() && next.legal().isEmpty()) impulse=MATE-1;
            last.add(new Choice(m,impulse,impulse,mood));
        }
        return last;
    }
    List<Choice> rankMoves(Chess p,int depth,Map<String,Integer> history){
        var last=impulses(p);
        // Never favour a move merely because the budget ran out partway through a layer.
        try{
            for(int d=depth==1?1:2;d<=depth;d++){
                var full=new ArrayList<Choice>(last.size());
                for(Choice old:last){
                    int m=old.move;
                    Chess next=p.play(m);
                    int value=-search(next,d-1,1,-MATE,MATE,d==1?1:d==2?2:3);
                    if(!history.isEmpty() && history.getOrDefault(next.key(),0)>=2 && Math.abs(value)<MATE-10) value=0;
                    full.add(new Choice(m,value,old.impulse,old.motif));
                }
                last=full;
            }
        }catch(Limit done){ /* return last complete iteration */ }
        return last;
    }

    private static int opening(Chess p,double chance,Random r){
        if(p.ply>5 || r.nextDouble()>chance) return 0;
        String pool=p.turn>0?"e2e4 d2d4 g1f3 b1c3 c2c4 f1c4 c1f4":
                p.at(28)==PAWN?"e7e5 c7c5 e7e6 c7c6 g8f6 b8c6 d7d6 f8c5":
                "d7d5 g8f6 e7e6 c7c5 b8c6 c8f5";
        var legal=p.legal();
        int fallback=0;
        for(String text:pool.split(" ")){
            int m=move(index(text),index(text.substring(2)),0);
            if(!legal.contains(m) || p.victim(m)>=0 || p.attacked(to(m),-p.turn) && !p.attacked(to(m),p.turn)) continue;
            if(r.nextDouble()<.55) return m;
            if(fallback==0) fallback=m;
        }
        return fallback;
    }
    static int select(List<Choice> options,boolean late,Random r){
        return select(options,late,late?.225:.725,late?10:25,r);
    }
    private static int select(List<Choice> options,boolean late,double impulseRate,double temp,Random r){
        if(options.isEmpty()) return 0;
        int best=options.stream().mapToInt(Choice::score).max().orElse(0);
        // Fitted to the error distributions of the two Lichess samples, not to an
        // engine's UCI Elo scale. A quick decision can still find the best move.
        boolean impulsive=r.nextDouble()<impulseRate;
        if(impulsive && !late) temp*=2;
        double winner=-Double.MAX_VALUE;
        int chosen=0;
        for(Choice c:options){
            // Weak play prefers tempting checks, greedy captures and development.
            double v=impulsive?c.impulse:c.score;
            if(best>MATE-8 && (!impulsive || late)) v=c.score;
            if(!impulsive && v<-MATE+8 && best>-MATE+8) continue;
            if(impulsive && v<MATE-8) v+=c.motif*.6;
            // Gumbel-max samples a softmax without exponentiating mate scores.
            v-=temp*Math.log(-Math.log(Math.max(1e-12,r.nextDouble())));
            if(v>winner){winner=v;chosen=c.move;}
        }
        return chosen;
    }
    public static int choose(Chess p,boolean late,long seed,Map<String,Integer> history){
        Random r=new Random(seed);
        int book=opening(p,late?.89:.66,r);
        if(book!=0) return book;
        return select(new ClockworkPlayer().rankMoves(p,late?3:2,history),late,r);
    }

    public static int choose(Chess p,int rating,long seed,Map<String,Integer> history){
        if(rating<=700 || rating==1500) return choose(p,rating==1500,seed,history);
        Random r=new Random(seed);
        if(rating<1500){
            double progress=(rating-700)/800.0;
            int book=opening(p,.66+.23*progress,r);
            if(book!=0) return book;
            boolean deep=r.nextDouble()<progress;
            var moves=new ClockworkPlayer().rankMoves(p,deep?3:2,history);
            return select(moves,deep,.725-.5*progress,25-15*progress,r);
        }
        double progress=(Math.min(3200,rating)-1500)/1700.0;
        double error=1-progress;
        int book=error==0?0:opening(p,.89*error,r);
        if(book!=0) return book;
        var moves=impulses(p);
        if(moves.isEmpty()) return 0;
        for(Choice c:moves) if(c.impulse==MATE-1) return c.move;
        if(r.nextDouble()<.225*error) return select(moves,true,1,10*error,r);
        return new ClockworkPlayer().deepen(p,moves,progress,r,history);
    }

    private record Candidate(int move,Chess next,int noise,boolean repeat) {}
    private int deepen(Chess p,List<Choice> moves,double progress,Random r,Map<String,Integer> history){
        table=new Entry[16384];
        remaining=15000+(int)((LIMIT-15000)*progress);
        int maxDepth=4+(int)(4*progress);
        var roots=new ArrayList<Candidate>(moves.size());
        moves.sort(Comparator.comparingInt(Choice::impulse).reversed());
        for(Choice c:moves){
            Chess next=p.play(c.move);
            int noise=(int)Math.round(-10*(1-progress)*Math.log(-Math.log(Math.max(1e-12,r.nextDouble()))));
            roots.add(new Candidate(c.move,next,noise,!history.isEmpty() && history.getOrDefault(next.key(),0)>=2));
        }
        // Freeze the seeded error for each move across all iterations. The
        // root window includes that offset, but cached child values never do.
        try{
            for(int d=2;d<=maxDepth;d++){
                int best=-MATE-1000, winner=0;
                for(int i=0;i<roots.size();i++){
                    Candidate c=roots.get(i);
                    int beta=Math.max(1-MATE,Math.min(MATE,c.noise-best));
                    int score=c.repeat?0:-search(c.next,d-1,1,-MATE,beta,4);
                    if(score+c.noise>best){
                        best=score+c.noise;
                        winner=i;
                    }
                }
                Collections.swap(roots,0,winner);
                if(best>MATE-32) break;
            }
        }catch(Limit done){ /* keep the last complete iteration */ }
        return roots.get(0).move;
    }
}
