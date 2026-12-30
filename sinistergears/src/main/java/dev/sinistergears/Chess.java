package dev.sinistergears;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * An immutable position, without world or rendering dependencies. a1 = 0, h8 = 63.
 * White is positive. Moves are just source, destination and optional promotion.
 * Never apply a move received from the network without consulting legal().
 */
public final class Chess {
    public static final int PAWN=1, KNIGHT=2, BISHOP=3, ROOK=4, QUEEN=5, KING=6;
    public static final int PLAY=0, WHITE_MATE=1, BLACK_MATE=2, STALEMATE=3, DEAD=4,
            REPEAT=5, FIFTY=6, FLIP=7;
    private static final String MEN=" pnbrqk";
    private static final int[][] RAYS={{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}};
    private static final int[][] LEAPS={{2,1},{1,2},{-2,1},{-1,2},{-2,-1},{-1,-2},{2,-1},{1,-2}};
    private static final int[][] KNIGHTS=new int[64][], KINGS=new int[64][];
    private static final int[][][] LINES=new int[64][8][];
    private static final int[] RIGHTS=new int[64];
    public static final Chess START;
    static {
        Arrays.fill(RIGHTS,15);
        RIGHTS[0]=13; RIGHTS[4]=12; RIGHTS[7]=14;
        RIGHTS[56]=7; RIGHTS[60]=3; RIGHTS[63]=11;
        for(int p=0;p<64;p++){
            int[] k=new int[8], n=new int[8];
            int a=0,b=0;
            for(int i=0;i<8;i++){
                int[] d=RAYS[i], l=LEAPS[i];
                int x=file(p)+l[0], y=rank(p)+l[1];
                if(on(x,y)) n[b++]=x+8*y;
                int[] line=new int[7];
                int size=0;
                for(x=file(p)+d[0],y=rank(p)+d[1];on(x,y);x+=d[0],y+=d[1])
                    line[size++]=x+8*y;
                LINES[p][i]=Arrays.copyOf(line,size);
                if(size>0) k[a++]=line[0];
            }
            KNIGHTS[p]=Arrays.copyOf(n,b);
            KINGS[p]=Arrays.copyOf(k,a);
        }
        START=parse("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1");
    }

    private final byte[] board;
    public final int turn, rights, ep, quiet, ply;
    private final int whiteKing, blackKing;

    private Chess(byte[] board,int turn,int rights,int ep,int quiet,int ply,int wk,int bk){
        this.board=board; this.turn=turn; this.rights=rights; this.ep=ep;
        this.quiet=quiet; this.ply=ply; this.whiteKing=wk; this.blackKing=bk;
    }
    private static boolean on(int x,int y){return (x|y)>=0 && x<8 && y<8;}
    public static int file(int p){return p&7;}
    public static int rank(int p){return p>>3;}
    public static int move(int s,int d,int promo){return s | d<<6 | promo<<12;}
    public static int from(int m){return m&63;}
    public static int to(int m){return m>>6&63;}
    public static int promotion(int m){return m>>12;}
    public int at(int p){return board[p];}
    public int king(int side){return side>0?whiteKing:blackKing;}
    public boolean checked(){return attacked(king(turn),-turn);}
    public static String square(int p){return ""+(char)('a'+file(p))+(char)('1'+rank(p));}
    public static int index(String name){
        int x=name.charAt(0)-'a', y=name.charAt(1)-'1';
        if(!on(x,y)) throw new IllegalArgumentException(name);
        return x+8*y;
    }
    public static String uci(int m){
        return square(from(m))+square(to(m))+(promotion(m)==0?"":MEN.charAt(promotion(m)));
    }
    public int find(String uci){
        for(int m:legal()) if(uci(m).equals(uci)) return m;
        throw new IllegalArgumentException(uci+" in "+fen());
    }
    public static Chess parse(String fen){
        String[] fs=fen.split(" ");
        byte[] b=new byte[64];
        int x=0,y=7,w=-1,k=-1,castle=0;
        for(char ch:fs[0].toCharArray()){
            if(ch=='/'){
                if(x!=8 || y==0) throw new IllegalArgumentException(fen);
                x=0; y--; continue;
            }
            if(ch>='1' && ch<='8'){x+=ch-'0';continue;}
            int kind=MEN.indexOf(Character.toLowerCase(ch));
            if(kind<=0 || x>=8) throw new IllegalArgumentException(fen);
            int i=y*8+x++;
            b[i]=(byte)(Character.isUpperCase(ch)?kind:-kind);
            if(b[i]==KING) w=i;
            if(b[i]==-KING) k=i;
        }
        if(x!=8 || y!=0 || w<0 || k<0) throw new IllegalArgumentException(fen);
        for(int i=0;i<4;i++) if(fs[2].indexOf("KQkq".charAt(i))>=0) castle|=1<<i;
        int color=fs[1].equals("w")?1:-1;
        return new Chess(b,color,castle,fs[3].equals("-")?-1:index(fs[3]),
                Integer.parseInt(fs[4]),2*(Integer.parseInt(fs[5])-1)+(color==1?0:1),w,k);
    }
    private String position(int epSquare){
        StringBuilder f=new StringBuilder(80);
        for(int y=7;y>=0;y--){
            int empty=0;
            for(int x=0;x<8;x++){
                int v=at(x+y*8);
                if(v==0){empty++; continue;}
                if(empty>0) f.append(empty);
                empty=0;
                f.append(v>0?Character.toUpperCase(MEN.charAt(v)):MEN.charAt(-v));
            }
            if(empty>0) f.append(empty);
            if(y!=0) f.append('/');
        }
        f.append(turn==1?" w ":" b ");
        if(rights==0) f.append('-');
        for(int i=0;i<4;i++) if((rights&(1<<i))!=0) f.append("KQkq".charAt(i));
        return f.append(' ').append(epSquare<0?"-":square(epSquare)).toString();
    }
    public String fen(){return position(ep)+" "+quiet+" "+(ply/2+1);}
    // An en passant target only changes the repetition key when that capture is legal.
    public String key(){
        if(ep>=0) for(int m:legal()) if(to(m)==ep && Math.abs(at(from(m)))==PAWN) return position(ep);
        return position(-1);
    }
    public boolean attacked(int p,int side){
        int behind=p-8*side;
        if(behind>=0 && behind<64 && (file(p)>0 && at(behind-1)==side*PAWN
                || file(p)<7 && at(behind+1)==side*PAWN)) return true;
        for(int s:KNIGHTS[p]) if(at(s)==side*KNIGHT) return true;
        for(int s:KINGS[p]) if(at(s)==side*KING) return true;
        for(int ray=0;ray<8;ray++) for(int s:LINES[p][ray]){
            int v=at(s)*side;
            if(v==0) continue;
            if(v==QUEEN || v==(ray<4?ROOK:BISHOP)) return true;
            break;
        }
        return false;
    }

    public int victim(int m){
        int p=from(m), q=to(m);
        if(at(q)!=0) return q;
        return q==ep && Math.abs(at(p))==PAWN && file(p)!=file(q)?q-8*turn:-1;
    }
    public boolean castles(int m){return Math.abs(at(from(m)))==KING && Math.abs(to(m)-from(m))==2;}
    public static int rookFrom(int m){return from(m)+(to(m)>from(m)?3:-4);}
    public static int rookTo(int m){return (from(m)+to(m))/2;}
    public Chess play(int m){
        int s=from(m), d=to(m), unit=at(s), cap=victim(m);
        byte[] next=board.clone();
        next[s]=0;
        if(cap>=0) next[cap]=0;
        next[d]=(byte)(promotion(m)==0?unit:promotion(m)*turn);
        if(castles(m)){
            next[rookFrom(m)]=0;
            next[rookTo(m)]=(byte)(turn*ROOK);
        }
        boolean pawn=Math.abs(unit)==PAWN;
        return new Chess(next,-turn,rights & RIGHTS[s] & RIGHTS[d],
                pawn && Math.abs(d-s)==16?(s+d)/2:-1,pawn||cap>=0?0:quiet+1,ply+1,
                unit==KING?d:whiteKing,unit==-KING?d:blackKing);
    }

    private void candidate(List<Integer> out,int s,int d,boolean promote){
        int m=move(s,d,promote?QUEEN:0);
        Chess result=play(m);
        if(result.attacked(result.king(turn),-turn)) return;
        out.add(m);
        if(promote) for(int piece=KNIGHT;piece<QUEEN;piece++) out.add(move(s,d,piece));
    }
    public List<Integer> legal(){return legal(false);}
    List<Integer> legal(boolean forcing){
        var out=new ArrayList<Integer>(forcing?8:40);
        for(int s=0;s<64;s++){
            int unit=at(s)*turn;
            if(unit<=0) continue;
            if(unit==PAWN){
                int f=s+8*turn;
                if(f<0 || f>=64) continue;
                boolean last=rank(f)==0 || rank(f)==7;
                if(at(f)==0 && (!forcing || last)){
                    candidate(out,s,f,last);
                    if(rank(s)==(turn==1?1:6) && at(f+8*turn)==0) candidate(out,s,f+8*turn,false);
                }
                for(int dx=-1;dx<=1;dx+=2){
                    int q=f+dx;
                    if(file(s)+dx<0 || file(s)+dx>=8) continue;
                    if(at(q)*turn<0 && at(q)!=-turn*KING
                            || q==ep && at(q)==0 && at(q-8*turn)==-turn*PAWN)
                        candidate(out,s,q,last);
                }
            }else if(unit==KNIGHT || unit==KING){
                for(int q:unit==KING?KINGS[s]:KNIGHTS[s]){
                    int hit=at(q)*turn;
                    if(hit<=0 && hit!=-KING && (!forcing || hit<0)) candidate(out,s,q,false);
                }
                if(unit==KING && !forcing && s==(turn>0?4:60) && rights!=0 && !checked()){
                    int mask=turn>0?rights:rights>>2;
                    if((mask&1)!=0 && at(s+3)==turn*ROOK && at(s+1)==0 && at(s+2)==0
                            && !attacked(s+1,-turn)) candidate(out,s,s+2,false);
                    if((mask&2)!=0 && at(s-4)==turn*ROOK && at(s-1)==0 && at(s-2)==0 && at(s-3)==0
                            && !attacked(s-1,-turn)) candidate(out,s,s-2,false);
                }
            }else{
                for(int ray=unit==BISHOP?4:0;ray<(unit==ROOK?4:8);ray++)
                    for(int q:LINES[s][ray]){
                        int hit=at(q)*turn;
                        if(hit<=0 && hit!=-KING && (!forcing || hit<0)) candidate(out,s,q,false);
                        if(hit!=0) break;
                    }
            }
        }
        return out;
    }
    public boolean insufficient(){
        int minors=0,knights=0,colors=0;
        for(int p=0;p<64;p++){
            switch(Math.abs(at(p))){
                case ROOK,PAWN,QUEEN -> {return false;}
                case KNIGHT -> {minors++; knights++;}
                case BISHOP -> {minors++; colors|=1<<((rank(p)+file(p))&1);}
            }
        }
        return minors<2 || knights==0 && colors!=3;
    }
    public int result(int repetitions){
        if(legal().isEmpty()) return !checked()?STALEMATE:turn>0?BLACK_MATE:WHITE_MATE;
        if(insufficient()) return DEAD;
        if(repetitions>=3) return REPEAT;
        if(quiet>=100) return FIFTY;
        return PLAY;
    }
}
