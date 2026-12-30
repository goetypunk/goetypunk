package dev.sinistergears;

import static dev.sinistergears.Chess.*;

/** Replays ordinary legal moves through the actual match clock and both save boundaries. */
public final class ChessMotionCheck {
    private static void test(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    private static boolean near(float a,float b){return Math.abs(a-b)<.0001f;}
    private static double distance(ChessMotion.Step p,float x,float z){return Math.hypot(p.x()-x,p.z()-z);}

    private static void play(String line,int result){
        ClockMatch game=new ClockMatch(0);
        long start=10;
        int count=0;
        for(String uci:line.split(" ")){
            Chess board=game.board;
            int m=board.find(uci),a=from(m),b=to(m),victim=board.victim(m);
            test(game.begin(m,start),uci+" start");
            var route=new ClockMatch.Frame(game.view(start)).route;
            float dx=file(b)-file(a),dz=rank(b)-rank(a);
            var end=route.at(a,route.land);
            test(distance(end,dx,dz)<.0001 && near(end.lift(),0) && near(end.yaw(),0),uci+" reaches square");
            float lift=0,walk=0;
            for(float age=0;age<route.land;age+=.25f){
                var p=route.at(a,age);
                test(Float.isFinite(p.yaw()) && Float.isFinite(p.distance()),uci+" finite motion");
                lift=Math.max(lift,p.lift());walk=Math.max(walk,p.walk());
                if(board.castles(m)){
                    var q=route.at(rookFrom(m),age);
                    test(distance(p,file(rookFrom(m))-file(a)+q.x(),q.z())>.7,uci+" separate castling paths");
                }
            }
            test(route.kind==KNIGHT?lift>1:lift==0 && walk>.9,uci+" gait");
            if(victim>=0){
                float x=file(victim)-file(a),z=rank(victim)-rank(a);
                var strike=route.at(a,route.hit);
                double gap=distance(strike,x,z);
                switch(route.kind){
                    case ROOK -> {
                        double last=distance(route.at(a,route.hit-1),x,z);
                        double prior=distance(route.at(a,route.hit-2),x,z)-last;
                        test(gap<.001 && last>prior && prior>0,uci+" accelerates through impact");
                    }
                    case BISHOP -> test(distance(route.at(a,route.clear),0,0)<.001,uci+" ranged casting");
                    default -> {
                        test(gap>.3 && gap<.7 && strike.lift()==0,uci+" melee reach");
                        if(route.kind==QUEEN)test(Math.abs(gap-.558)<.02,uci+" sweep reaches target");
                        test(distance(route.at(a,route.clear),strike.x(),strike.z())<.001,uci+" wait for shatter");
                    }
                }
                test(game.spoils(start+route.hit-1).size()==count,uci+" no pre-contact credit");
                game=ClockMatch.load(game.save(start+route.hit-1),start+route.hit-1);
                test(game.strike(start+route.hit),uci+" strike");
                test(game.spoils(start+route.hit).get(count)==-board.at(victim),uci+" right trophy");
                count++;
                game=ClockMatch.load(game.save(start+route.hit),start+route.hit);
                test(!game.strike(start+route.hit+1) && game.spoils(start+route.hit+1).size()==count,uci+" no duplicate");
            }
            test(!game.advance(start+route.land-1) && game.advance(start+route.land),uci+" commit once");
            test(game.board.fen().equals(board.play(m).fen()),uci+" final position");
            start+=route.land+1;
        }
        test(game.result==result,line+" result");
        System.out.println("OK "+line+" | "+count+" captures");
    }

    public static void main(String[] args){
        play("e2e4 a7a6 e4e5 d7d5 e5d6",PLAY);
        play("e2e4 e7e5 g1f3 b8c6 f3e5",PLAY);
        play("e2e4 e7e5 f1c4 b8c6 c4f7",PLAY);
        play("a2a4 b7b5 a4b5 a7a5 a1a5",PLAY);
        play("e2e4 d7d5 e4d5 d8d5 b1c3 d5d2 e1d2",PLAY);
        play("g1f3 g8f6 g2g3 e7e5 f1g2 b8c6 e1g1",PLAY);
        play("d2d4 d7d5 b1c3 b8c6 c1f4 c8f5 d1d2 d8d7 e1c1 e8c8",PLAY);
        play("a2a4 h7h5 a4a5 h5h4 a5a6 h4h3 a6b7 h3g2 b7a8q",PLAY);
        play("f2f3 e7e5 g2g4 d8h4",BLACK_MATE);
        play("e2e4 e7e5 f1c4 b8c6 d1h5 g8f6 h5f7",WHITE_MATE);
    }
}
