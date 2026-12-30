package dev.sinistergears;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.stream.Collectors;
import static dev.sinistergears.Chess.*;

/** Stand-alone sanity suite, plus an optional batch oracle interface. */
public final class ChessCheck {
    private static long perft(Chess p,int n){
        if(n==1) return p.legal().size();
        long total=0;
        for(int m:p.legal()) total+=perft(p.play(m),n-1);
        return total;
    }
    private static void test(Chess p, int depth,long answer){
        long n=perft(p,depth);
        if(n!=answer || !parse(p.fen()).fen().equals(p.fen())) throw new AssertionError(p.fen()+" "+n);
        System.out.println("Perft OK "+depth+" "+n);
    }
    private static void check(boolean yes){if(!yes)throw new AssertionError();}
    public static void main(String[] args) throws Exception {
        if(args.length!=0 && args[0].equals("batch")){
            var input=new BufferedReader(new InputStreamReader(System.in));
            String line;
            while((line=input.readLine())!=null){
                Chess p=parse(line);
                System.out.println(p.legal().stream().map(Chess::uci).sorted().collect(Collectors.joining(","))+"|"+p.key()+"|"+p.result(1));
            }
            return;
        }
        test(START,5,4865609);
        test(parse("r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"),4,4085603);
        test(parse("8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1"),5,674624);
        test(parse("r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1"),4,422333);
        test(parse("rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8"),4,2103487);
        Chess p=START;
        for(String u:"f2f3 e7e5 g2g4 d8h4".split(" ")) p=p.play(p.find(u));
        check(p.result(1)==BLACK_MATE);
        check(parse("k7/2Q5/2K5/8/8/8/8/8 b - - 0 1").result(1)==STALEMATE);
        check(parse("k7/8/1K6/8/8/8/8/7B w - - 0 1").result(1)==DEAD);
        check(parse("k7/8/1K6/8/8/8/8/7R w - - 100 52").result(1)==FIFTY);
        check(START.result(3)==REPEAT);
        p=parse("k7/8/8/r4pPK/8/8/8/8 w - f6 0 3");
        check(p.key().endsWith(" -") && p.legal().stream().noneMatch(m->uci(m).equals("g5f6")));
        System.out.println("Mate / stalemate / draws / en passant pin OK");
    }
}
