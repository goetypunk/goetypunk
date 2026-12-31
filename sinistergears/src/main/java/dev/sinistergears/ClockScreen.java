package dev.sinistergears;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Vector3f;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import java.util.List;
import static dev.sinistergears.Chess.*;
import static dev.sinistergears.ClockMatch.*;
import static dev.sinistergears.Gambit.line;

/** Playable, non-pausing board. All input paths lead to exactly the same server request.
 * ESC only dismisses this view. The running game also exists in the world. */
public final class ClockScreen extends Screen {
    private static ResourceLocation gui(String name){return SinisterGears.id("textures/gui/gambit/"+name+".png");}
    private static final ResourceLocation LEDGER=gui("folio"),SYMBOLS=gui("men");
    private static final ResourceLocation[] SEALS={gui("seal"),gui("bastion"),gui("strings"),gui("nautilus"),gui("regent")};
    private static final int CREAM=0xffffedc4,GOLD=0xffffc471,MUTE=0xffd0b38b,JADE=0xff72f1cf,
            RED=0xffff8066,BLACK=0xff100f19;
    private static final int[] OFFERS={QUEEN,ROOK,BISHOP,KNIGHT};
    private final Horologist host;
    private final int round;
    private Frame seen;
    private List<Integer> legal=List.of();
    private int cell,size,left,top,panel,pw,py,ph,pad;
    private int pick=-1,upgrade=-1,hover=-1,keyboard=12;
    private boolean keys;
    private static boolean flat;
    private static boolean preferMap;
    private boolean aerial;
    private int missingFrames;
    private boolean voted;
    private boolean white(){
        return minecraft!=null && minecraft.player!=null && minecraft.player.getUUID().equals(host.playerId());
    }
    public boolean royalReveal(){return host.voting();}
    private boolean mayVote(){return minecraft.player!=null && !minecraft.player.isSpectator();}
    private void skipReveal(){
        if(!voted && mayVote() && royalReveal()){
            send(Gambit.Decision.SKIP);
            voted=true;
        }
    }
    private int voteWidth(){return Math.min(width-20,174);}
    private boolean voteButton(double x,double y){
        return inside(x,y,(width-voteWidth())/2,8,voteWidth(),20);
    }
    private void revealHud(GuiGraphics g,int mx,int my){
        if(!mayVote())return;
        int w=voteWidth();
        plaque(g,(width-w)/2,8,w,20,voteButton(mx,my)?0xf0574127:0xd313121c,0xffbb8346);
        text(g,line(voted?"voted":"vote",host.voteCount(),Math.max(1,host.voters())),width/2,18,w-8,voted?JADE:CREAM,.93f);
    }
    private final FoundryCamera view=new FoundryCamera();
    public boolean floorView(){return aerial || royalReveal();}
    FoundryCamera view(){return view;}
    Horologist host(){return host;}
    private int rim(){return Math.max(54,Math.min(153,(int)(width*.176)));}
    private int sideX(){return width-rim()/2-6;}
    private int footY(){return height-20;}
    private boolean mapsAvailable(){return host.grand() && width>=310 && width>=height*1.17;}
    private void switchView(){
        if(!mapsAvailable())return;
        aerial=!aerial; preferMap=!aerial;
        missingFrames=0;
    }
    public ClockScreen(Horologist host){
        super(line("title"));
        this.host=host;
        this.round=host.round();
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override protected void init(){
        aerial=mapsAvailable() && !preferMap;
        cell=Math.max(14,Math.min((height-10)/9,(width-118)/9));
        size=8*cell;pad=cell/2;
        pw=Math.min(172,Math.min(width-size-2*pad-16,Math.max(108,(int)(cell*4.65))));
        ph=size+pad*2;
        py=(height-ph)/2;
        left=(width-ph-pw-6)/2+pad;
        top=py+pad;
        panel=left+size+pad+6;
        update();
    }
    private void update(){
        Frame next=host.frame();
        if(next==seen) return;
        seen=next;
        pick=upgrade=-1;
        legal=white() && next!=null && next.active()?next.board.legal():List.of();
    }
    @Override public void tick(){
        if(host.isRemoved() || !host.isAlive() || !host.playing() || host.round()!=round ||
                !host.mayView(minecraft.player)){
            onClose();return;
        }
        update();
    }
    public boolean hits(int sq){return cellAt(x(sq),y(sq))==sq;}
    public int x(int sq){return aerial && view.ready()?view.point(sq)[0]:left+file(sq)*cell+cell/2;}
    public int y(int sq){return aerial && view.ready()?view.point(sq)[1]:top+(7-rank(sq))*cell+cell/2;}
    public int flipX(){return aerial?sideX():panel+pw/2;}
    public int flipY(){return aerial?footY():py+ph-15;}
    private int cellAt(double x,double y){
        if(aerial)return view.pick(x,y);
        if(!inside(x,y,left,top,size,size)) return -1;
        return (int)(x-left)/cell+(7-(int)(y-top)/cell)*8;
    }
    private static boolean inside(double x,double y,int l,int t,int w,int h){
        return x>=l && x<l+w && y>=t && y<t+h;
    }
    private int actionHeight(){return Math.min(20,Math.max(15,ph/12));}
    private boolean flip(double x,double y){
        if(!white() || royalReveal())return false;
        if(aerial)return inside(x,y,sideX()-rim()/2,footY()-10,rim(),20);
        return inside(x,y,panel+8,flipY()-actionHeight()/2,pw-16,actionHeight());
    }
    private boolean toggle(double x,double y){
        if(aerial)return inside(x,y,6,footY()-10,rim(),20);
        return inside(x,y,panel+8,py+ph-60,pw-16,14);}
    private void send(int m){
        if(seen==null || seen.result!=0 || m!=Gambit.Decision.SKIP && (!white() || royalReveal()))return;
        new Gambit.Decision(host.getUUID(),round,seen.board.ply,m).send();
        pick=upgrade=-1;
    }
    private void choose(int sq){
        if(!white() || royalReveal() || seen==null || !seen.active()) return;
        if(pick==sq || sq<0){pick=upgrade=-1;return;}
        if(seen.board.at(sq)>0){
            pick=sq;
            upgrade=-1;
            return;
        }
        if(pick>=0) for(int m:legal) if(from(m)==pick && to(m)==sq){
            if(promotion(m)!=0) upgrade=sq;
            else send(m);
            return;
        }
    }
    private int offerAt(double x,double y){
        int base=aerial?(width-size)/2:left;
        if(!inside(x,y,base+2*cell,top+size/2-cell/2,cell*4,cell)) return -1;
        return OFFERS[(int)(x-base-2*cell)/cell];
    }
    @Override public boolean mouseScrolled(double x,double y,double delta){
        if(!aerial || royalReveal())return super.mouseScrolled(x,y,delta);
        view.zoom(x,y,delta);
        keys=false;
        return true;
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        update();keys=false;
        if(royalReveal()){
            if(button==1 || button==0 && voteButton(x,y))skipReveal();
            return true;
        }
        if(button==2 && aerial){view.recenter();keys=false;return true;}
        if(button==1){pick=upgrade=-1;return true;}
        if(button!=0 || seen==null) return false;
        if(flip(x,y)){send(Gambit.Decision.OVERTURN);return true;}
        if(host.grand() && mapsAvailable() &&
            (aerial?inside(x,y,6,footY()-34,rim(),20):inside(x,y,0,0,46,16))){
            switchView();return true;
        }
        if(toggle(x,y)){flat=!flat;return true;}
        if(upgrade>=0){
            int role=offerAt(x,y);
            if(role>0) send(move(pick,upgrade,role)); else upgrade=-1;
            return true;
        }
        int cell=cellAt(x,y);
        if(cell>=0){keyboard=cell;choose(cell);}
        return true;
    }
    @Override public void mouseMoved(double x,double y){keys=false;}
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==GLFW.GLFW_KEY_ESCAPE && upgrade<0 || ClockClient.boardKey(key,scan)){
            onClose();return true;
        }
        if(royalReveal()){
            if(key==GLFW.GLFW_KEY_SPACE || key==GLFW.GLFW_KEY_ENTER)skipReveal();
            return true;
        }
        if(upgrade>=0){
            int role=switch(key){
                case GLFW.GLFW_KEY_Q,GLFW.GLFW_KEY_1->QUEEN;
                case GLFW.GLFW_KEY_R,GLFW.GLFW_KEY_2->ROOK;
                case GLFW.GLFW_KEY_B,GLFW.GLFW_KEY_3->BISHOP;
                case GLFW.GLFW_KEY_N,GLFW.GLFW_KEY_4->KNIGHT;
                default->0;
            };
            if(role>0) send(move(pick,upgrade,role));
            if(key==GLFW.GLFW_KEY_ESCAPE) upgrade=-1;
            return true;
        }
        switch(key){
            case GLFW.GLFW_KEY_LEFT->keyboard=Math.max(keyboard-file(keyboard),keyboard-1);
            case GLFW.GLFW_KEY_RIGHT->keyboard=Math.min(keyboard+7-file(keyboard),keyboard+1);
            case GLFW.GLFW_KEY_UP->keyboard=Math.min(56+file(keyboard),keyboard+8);
            case GLFW.GLFW_KEY_DOWN->keyboard=Math.max(file(keyboard),keyboard-8);
            case GLFW.GLFW_KEY_ENTER,GLFW.GLFW_KEY_SPACE->choose(keyboard);
            case GLFW.GLFW_KEY_TAB->flat=!flat;
            case GLFW.GLFW_KEY_V->switchView();
            default->{return super.keyPressed(key,scan,mods);}
        }
        keys=true;
        return true;
    }

    private void text(GuiGraphics g,Component s,int cx,int cy,int w,int color,float cap){
        float scale=Math.min(cap,w/(float)Math.max(1,font.width(s)));
        g.pose().pushPose();
        g.pose().translate(cx,cy,0);
        g.pose().scale(scale,scale,1);
        g.drawString(font,s,-font.width(s)/2,-4,color,false);
        g.pose().popPose();
    }
    private void center(GuiGraphics g,Component s,int y,int color){
        text(g,s,panel+pw/2,y,pw-16,color,ph>=310?1.13f:1f);
    }
    private static void image(GuiGraphics g,ResourceLocation id,int x,int y,int width,int height,int w,int h){
        g.blit(id,x,y,width,height,0,0,w,h,w,h);
    }
    private void symbol(GuiGraphics g,int v,int x,int y,int dim){
        g.blit(SYMBOLS,x-dim/2,y-dim/2,dim,dim,(Math.abs(v)-1)*32,v>0?0:32,32,32,192,64);
    }
    private Component roleName(int v){return line(Gambit.NAMES[Math.abs(v)-1]);}
    private void squareMark(GuiGraphics g,int sq,int color){
        g.fill(left+file(sq)*cell+1,top+(7-rank(sq))*cell+1,left+(file(sq)+1)*cell-1,top+(8-rank(sq))*cell-1,color);
    }
    private void outline(GuiGraphics g,int sq,int color,boolean full){
        int l=left+file(sq)*cell,t=top+(7-rank(sq))*cell,k=full?cell:cell/4,d=Math.max(1,cell/14);
        for(int i=0;i<2;i++) for(int j=0;j<2;j++){
            int px=l+i*(cell-k),py=t+j*(cell-d);
            g.fill(px,py,px+k,py+d,color);
            px=l+i*(cell-d);py=t+j*(cell-k);
            g.fill(px,py,px+d,py+k,color);
        }
    }
    private void board(GuiGraphics g,float age){
        image(g,HorologistRenderer.BOARD,left-pad,py,ph,ph,576,576);
        for(int n=0;n<8;n++){
            text(g,Component.literal(String.valueOf((char)('a'+n))),x(n),top+size+pad/2,pad-1,GOLD,.9f);
            text(g,Component.literal(Integer.toString(n+1)),left-pad/2,y(n*8),pad-1,GOLD,.9f);
        }
        int last=seen.move==0?seen.last:seen.move;
        if(last!=0){
            squareMark(g,from(last),0x6fffba36); squareMark(g,to(last),0x89ffba36);
        }
        if(seen.board.checked()){
            int k=seen.board.king(seen.board.turn);
            squareMark(g,k,0xb0de2032);outline(g,k,RED,true);
        }
        if(pick>=0){squareMark(g,pick,0x9664d3bf);outline(g,pick,JADE,true);}
        if(hover>=0 && upgrade<0 && seen.active()) outline(g,hover,CREAM,false);
        for(int m:legal) if(from(m)==pick){
            int target=to(m);
            if(seen.board.victim(m)>=0){
                squareMark(g,target,0x8cbe2039);
                outline(g,target,0xffff8c5a,true);
            }else{
                int x=x(target),y=y(target),r=Math.max(2,cell/8);
                g.fill(x-r-1,y-r-1,x+r+1,y+r+1,0xbf173a35);
                g.fill(x-r,y-r,x+r,y+r,JADE);
            }
        }
        pieces(g,age);
        if(seen.victim>=0 && age>=seen.route.hit-5 && age<seen.route.clear) capture(g,age);
    }
    private void pieces(GuiGraphics g,float age){
        g.flush();
        lightPieces();
        for(int order=0;order<2;order++) for(int sq=0;sq<64;sq++){
            int v=seen.board.at(sq);
            if(v==0 || !TableRenderer.visible(seen,sq,age)) continue;
            boolean involved=seen.move!=0 && (sq==seen.from || sq==seen.victim || sq!=seen.landing(sq));
            if(involved!=(order==1)) continue;
            var step=seen.route.at(sq,age);
            float cx=x(sq)+cell*step.x();
            float cy=y(sq)-cell*(step.z()+.60f*step.lift());
            if(flat && !involved){
                symbol(g,v,Math.round(cx),Math.round(cy),cell*4/5);continue;
            }
            int role=Math.abs(v);
            float fill=switch(role){case PAWN->.722f;case KNIGHT->.82f;case ROOK->.63f;case KING->.91f;default->.87f;};
            float scale=cell*fill/Gambit.COURT[role-1].height;
            var stack=g.pose();
            stack.pushPose();
            stack.translate(cx,cy+cell*fill*.48f,involved?180:90);
            stack.scale(scale,scale,scale);
            stack.mulPose(Axis.XP.rotationDegrees(9));
            float yaw=180+(v>0?1:-1)*(role==KNIGHT?46:role==ROOK?32:20);
            if(step.turn()>0){
                float toward=x(seen.landing(sq))>=x(sq)?1:-1;
                yaw+=(180+toward*52-yaw)*step.turn();
            }
            stack.mulPose(Axis.YP.rotationDegrees(yaw));
            TableRenderer.draw(stack,g.bufferSource(),seen,sq,age,step,Float.POSITIVE_INFINITY);
            stack.popPose();
        }
        g.flush();
        Lighting.setupFor3DItems();
    }
    private void capture(GuiGraphics g,float age){
        int a=seen.from,b=seen.victim;
        float delta=age-seen.route.hit;
        float reach=CourtMotion.ease((delta+5)/5);
        int ink=seen.board.turn>0?0xffffeebb:0xffff7052;
        g.pose().pushPose();g.pose().translate(0,0,320);
        if(seen.route.kind==BISHOP && delta<3){
            float len=(float)Math.hypot(x(b)-x(a),y(b)-y(a));
            for(int i=0;i<len*.55f*reach;i++){
                float step=reach-i/(.55f*len);
                if(step<reach-.39) break;
                int x=(int)Mth.lerp(step,x(a),x(b)),y=(int)(Mth.lerp(step,y(a),y(b))-cell*.37f*Mth.sin(step*Mth.PI));
                g.fill(x-1,y-1,x+1,y+1,ink);
            }
        }
        if(delta>=0){
            float t=delta/ChessMotion.BREAK;
            for(int j=0;j<20;j++){
                float r=(.27f+.25f*(j%3))*t*cell;
                int x=x(b)+(int)(r*Mth.cos(j*2.39f)),y=y(b)+(int)(r*Mth.sin(j*2.39f)-t*(1-t)*cell);
                int w=t<.5f?2:1;
                g.fill(x-w,y-w,x+w,y+w,j%3==0?ink:j%3==1?BLACK:GOLD);
            }
        }
        g.pose().popPose();
    }
    private void tally(GuiGraphics g,int sign,int y){
        int[] counts=new int[6];int total=0;
        for(int v:seen.prizes) if(v*sign>0 && Math.abs(v)<6){counts[Math.abs(v)]++;total++;}
        g.fill(panel+9,y-7,panel+pw-9,y+6,0xb714101b);
        center(g,line(sign>0?"player":"boss",total),y,sign>0?CREAM:RED);
        int dx=(pw-18)/5,icon=Math.min(19,dx-1);
        for(int role=1;role<=5;role++){
            int cx=panel+9+dx*(role-1)+dx/2;
            symbol(g,sign*role,cx,y+8+icon/2,icon);
            int n=counts[role];
            text(g,Component.literal(String.valueOf(n)),cx,y+13+icon,dx-1,n==0?0xff91837e:CREAM,.94f);
        }
    }
    private static void lightPieces(){
        RenderSystem.setShaderLights(new Vector3f(-.41f,-.58f,.78f).normalize(),
                new Vector3f(.64f,-.27f,.58f).normalize());
    }
    private void closeup(GuiGraphics g,int cy,int height,float age){
        int l=panel+12,r=panel+pw-12;
        g.fill(l,cy-height/2,r,cy+height/2,0xe012111c);
        g.fill(l,cy-height/2,r,cy-height/2+1,0xffa47445);
        g.fill(l,cy+height/2-1,r,cy+height/2,0xffa47445);
        int floor=cy+height/2-12;
        int dim=Math.min((r-l)/3,height-20);
        var route=seen.route;
        float delta=age-route.hit;
        int team=seen.board.turn;
        int attacker=team>0?l+dim/2+10:r-dim/2-10;
        int victim=team<0?l+dim/2+10:r-dim/2-10;
        var step=route.at(seen.from,age);
        float progress;
        if(route.kind==ROOK)progress=(float)Math.hypot(step.x(),step.z())/
                (float)Math.hypot(file(seen.victim)-file(seen.from),rank(seen.victim)-rank(seen.from));
        else{
            float ready=route.kind==BISHOP?0:.46f*CourtMotion.ease(age/(route.hit-ChessMotion.WINDUP));
            progress=Mth.lerp(CourtMotion.ease((age-route.clear)/(route.land-route.clear)),ready,1);
        }
        int x=attacker+(int)((victim-attacker)*progress);
        g.fill(l+6,floor,r-6,floor+1,0xff745038);
        text(g,Component.literal(square(seen.from)),attacker,floor+6,dim,team>0?CREAM:RED,.83f);
        text(g,Component.literal(square(seen.victim)),victim,floor+6,dim,team<0?CREAM:RED,.83f);
        g.flush();
        lightPieces();
        for(int sq:new int[]{seen.victim,seen.from}){
            int man=seen.board.at(sq),role=Math.abs(man);
            if(!TableRenderer.visible(seen,sq,age)) continue;
            float scale=dim/Gambit.COURT[role-1].height;
            if(role==ROOK)scale*=.69f;
            if(role==KNIGHT)scale*=.83f;
            var stack=g.pose();
            stack.pushPose();
            var pose=sq==seen.from?step:route.at(sq,age);
            stack.translate(sq==seen.from?x:victim,floor-pose.lift()*dim*.23f,sq==seen.from?195:110);
            stack.scale(scale,scale,scale);
            stack.mulPose(Axis.YP.rotationDegrees(man>0?-115:115));
            TableRenderer.draw(stack,g.bufferSource(),seen,sq,age,pose,Float.POSITIVE_INFINITY);
            stack.popPose();
        }
        g.flush();
        Lighting.setupFor3DItems();
        if(delta>-5 && age<route.clear){
            g.pose().pushPose();g.pose().translate(0,0,320);
            float run=CourtMotion.ease((delta+5)/5);
            if(route.kind==BISHOP && delta<2) for(int i=0;i<18;i++){
                float s=run-i/45f;
                if(s<0)continue;
                int a=(int)Mth.lerp(s,x,victim),b=floor-dim/2-(int)(Mth.sin(s*Mth.PI)*dim*.11f);
                g.fill(a-1,b-1,a+1,b+1,team==1?JADE:RED);
            }
            if(delta>=0){
                float k=delta/ChessMotion.BREAK;
                for(int i=0;i<28;i++){
                    int a=victim+(int)(Mth.cos(i*2.39f)*dim*k*(.3f+i%4*.11f));
                    int b=cy+(int)(Mth.sin(i*2.39f)*dim*k*.57f);
                    if(a>l+2 && a<r-2)g.fill(a-1,b-1,a+2,b+1,i%3==0?GOLD:i%3==1?RED:CREAM);
                }
            }
            g.pose().popPose();
        }
    }
    private void history(GuiGraphics g,int cy){
        int l=panel+13,r=panel+pw-13;
        g.fill(l,cy-24,r,cy+23,0xa41d1924);
        g.fill(l,cy-25,r,cy-24,0xff865737);
        g.fill(l,cy+23,r,cy+24,0xff865737);
        if(seen.recent.length==0){
            image(g,SEALS[host.guise()],panel+pw/2-11,cy-20,22,22,128,128);
            center(g,line("opening"),cy+12,MUTE);
            return;
        }
        int end=seen.board.ply;
        int offset=end-seen.recent.length;
        int row=0;
        for(int p=offset;p<end;p+=2){
            int baseline=cy+((row++)-1)*13;
            text(g,Component.literal(Integer.toString(p/2+1)),panel+24,baseline,16,MUTE,.9f);
            for(int side=0;side<2;side++) if(p+side<end){
                int m=seen.recent[p+side-offset];
                String text=uci(m);
                text(g,Component.literal(text.substring(0,2)+"–"+text.substring(2)),
                        panel+30+(pw-42)*(side*2+1)/4,baseline,(pw-48)/2,side==0?CREAM:RED,.98f);
            }
        }
    }
    private void status(GuiGraphics g,int mx,int my,float age){
        image(g,LEDGER,panel,py,pw,ph,256,512);
        int crest=Math.min((ph-169)/2,52);
        int shift=crest>21?crest:0;
        if(shift>0) image(g,SEALS[host.guise()],panel+(pw-crest)/2,py+6,crest,crest,128,128);
        int y=py+shift+13;
        center(g,line((round==1?"early":"late")+(host.guise()==0?"":host.guise()),host.chessRating()),y,GOLD);
        int move=seen.move==0?seen.last:seen.move;
        String u=move==0?"—":uci(move);
        if(move!=0) u=u.substring(0,2)+"–"+u.substring(2);
        String key=seen.move!=0?seen.victim>=0?"taking":"moving":seen.board.turn<0?"thinking":seen.board.checked()?"check":white()?"turn":"white_turn";
        center(g,seen.result==0?line(key):line("result"+seen.result),y+13,seen.board.checked()?RED:JADE);
        center(g,Component.literal((seen.board.ply/2+1)+"  ·  "+u),y+25,MUTE);
        int space=py+ph-64-(y+32);
        int upper=y+40;
        int lower=space>=174?py+ph-121:upper+space/2;
        tally(g,-1,upper);
        if(space>=174){
            int middle=(upper+lower)/2+15;
            if(seen.victim>=0) closeup(g,middle,Math.min(96,lower-upper-54),age);
            else history(g,middle);
        }
        tally(g,1,lower);
        int focus=hover>=0 && seen.board.at(hover)!=0?hover:pick;
        if(space>115){
            var name=focus>=0?line("on",square(focus),roleName(seen.board.at(focus))):line(white()?"select":"watching");
            center(g,name,py+ph-70,CREAM);
        }
        boolean highlight=toggle(mx,my);
        g.fill(panel+8,py+ph-60,panel+pw-8,py+ph-46,highlight?0xff674738:0xff2e2832);
        center(g,line(flat?"sculpt":"flat"),py+ph-53,highlight?CREAM:MUTE);
        if(!white()){
            center(g,line("watching"),py+ph-33,JADE);
            center(g,line("leave_view"),flipY(),CREAM);
            return;
        }
        center(g,line(round==2?"late_cost1":"cost1"),py+ph-39,0xfffba386);
        center(g,line(round==2?"late_cost2":"cost2"),py+ph-29,0xfffba386);
        boolean over=flip(mx,my);
        int l=panel+8,t=flipY()-actionHeight()/2;
        g.fill(l,t,panel+pw-8,t+actionHeight(),over?GOLD:0xffb56c47);
        g.fill(l+1,t+1,panel+pw-9,t+actionHeight()-1,over?0xffb3382c:0xff722632);
        center(g,line(seen.result==0?"flip":"ending"),flipY(),CREAM);
    }
    // Real board marks are painted on the floor, behind each miniature.
    void marks(Horologist boss,com.mojang.blaze3d.vertex.VertexConsumer pen,com.mojang.blaze3d.vertex.PoseStack ms){
        if(!aerial || royalReveal() || host!=boss || seen==null || !seen.active() || upgrade>=0)return;
        for(int sq=0;sq<64;sq++){
            var mid=host.centerOf(sq);
            boolean valid=false, take=false;
            for(int m:legal)if(from(m)==pick && to(m)==sq){valid=true;take=seen.board.victim(m)>=0;break;}
            if(pick!=sq && hover!=sq && !valid)continue;
            int edge=sq==pick?JADE:take?RED:hover==sq?CREAM:0xff59ffe6;
            if(valid && !take){
                HorologistRenderer.rect(pen,ms,mid.x,mid.y+.028,mid.z,.59,.59,0xdf103832);
                HorologistRenderer.rect(pen,ms,mid.x,mid.y+.036,mid.z,.37,.37,JADE);
            }
            if(take || sq==pick)HorologistRenderer.rect(pen,ms,mid.x,mid.y+.016,mid.z,2.4,2.4,take?0x99ec2a32:0x9a19bc9c);
            if(take || sq==pick || sq==hover){
                for(int sign:new int[]{-1,1}){
                    HorologistRenderer.rect(pen,ms,mid.x+2.32*sign,mid.y+.04,mid.z,.12,2.44,edge);
                    HorologistRenderer.rect(pen,ms,mid.x,mid.y+.04,mid.z+2.32*sign,2.44,.12,edge);
                }
            }
        }
    }
    private void plaque(GuiGraphics g,int x,int y,int w,int h,int background,int border){
        g.fill(x,y,x+w,y+h,background);
        g.fill(x+1,y,x+w-1,y+1,border);
        g.fill(x+1,y+h-1,x+w-1,y+h,border);
        g.fill(x,y+1,x+1,y+h-1,border);
        g.fill(x+w-1,y+1,x+w,y+h-1,border);
        for(int i:new int[]{x+2,x+w-4})for(int j:new int[]{y+2,y+h-4})g.fill(i,j,i+2,j+2,border);
    }
    private void floorHud(GuiGraphics g,int mx,int my,float t){
        int w=rim(),x=6+w/2,right=sideX(),fy=footY(),wide=w-9;
        // Outside the projection of all sixty-four cells, even at 4:3.
        g.fillGradient(0,0,width,26,0xcc090c13,0x00090c13);
        g.fillGradient(0,height-31,width,height,0x00090c13,0xab090c13);
        int h=Math.min(105,height/3+9);
        plaque(g,6,8,w,h,0xe0121119,0xffac7948);
        int logo=Math.min(45,h-51);
        if(logo>=12)image(g,SEALS[host.guise()],x-logo/2,13,logo,logo,128,128);
        text(g,host.getDisplayName(),x,h-30,wide,CREAM,1.15f);
        text(g,line((round==1?"early":"late")+(host.guise()==0?"":host.guise()),host.chessRating()),x,h-15,wide,GOLD,.92f);
        text(g,line("zoom_hint"),x,h-3,wide,MUTE,.81f);
        String state=seen.move!=0?seen.victim>=0?"taking":"moving":seen.board.turn<0?"thinking":seen.board.checked()?"check":white()?"turn":"white_turn";
        plaque(g,width-w-6,8,w,77,0xe0121119,0xffac7948);
        text(g,line(state),right,23,wide,seen.board.checked()?RED:JADE,1.07f);
        int last=seen.move!=0?seen.move:seen.last;
        text(g,Component.literal((seen.board.ply/2+1)+"  /  "+(last==0?"—":uci(last))),right,38,wide,GOLD,.94f);
        int white=0,black=0;
        for(int value:seen.prizes){if(value>0)white++;else black++;}
        text(g,line("player",white),right,56,wide,CREAM,.94f);
        text(g,line("boss",black),right,71,wide,RED,.94f);
        if(height>256 && seen.recent.length>0){
            int r=0;
            for(int i=seen.recent.length-1;i>=0 && r<4;i--,r++){
                int m=seen.recent[i];
                plaque(g,width-w-6,90+14*r,w,14,0xcf111019,0x99483326);
                text(g,Component.literal(uci(m)),right,97+14*r,wide,((seen.board.ply-i+seen.recent.length)&1)==0?RED:CREAM,.88f);
            }
        }
        for(int i=0;i<8;i++){
            int[] p=view.project((i-3.5)*5,21.03,.19);
            int[] q=view.project(-21.09,(3.5-i)*5,.19);
            for(int ii=0;ii<2;ii++){
                int[] anchor=ii==0?p:q;
                int u=anchor[0],v=anchor[1];
                g.fill(u-5,v-5,u+5,v+5,0xc0100c14);
                text(g,Component.literal(ii==0?String.valueOf((char)('a'+i)):""+(i+1)),u,v,9,GOLD,.87f);
            }
        }
        if(flat){
            for(int i=0;i<64;i++){
                int v=seen.board.at(i);
                if(v==0 || !TableRenderer.visible(seen,i,t))continue;
                var step=seen.route.at(i,t);
                int[] p=view.project((file(i)+step.x()-3.5)*5,(3.5-rank(i)-step.z())*5,2.3+step.lift()*5);
                int dim=Math.max(11,Math.min(28,height/21)),b=dim/2+1;
                g.fill(p[0]-b,p[1]-b,p[0]+b,p[1]+b,0xcd100e18);
                symbol(g,v,p[0],p[1],dim);
            }
        }
        int focus=hover>=0 && seen.board.at(hover)!=0?hover:pick;
        if(height>210){
            var info=focus>=0?line("on",square(focus),roleName(seen.board.at(focus))):line(white()?"select":"watching");
            plaque(g,6,fy-68,w,21,0xc3111719,0xff644837);
            text(g,info,x,fy-57,wide,JADE,.94f);
        }
        boolean under=inside(mx,my,6,fy-34,w,20);
        plaque(g,6,fy-34,w,20,under?0xf0574127:0xe114121a,0xffa9743f);
        text(g,line("paperView"),x,fy-24,wide,CREAM,.94f);
        plaque(g,6,fy-10,w,20,toggle(mx,my)?0xf0574127:0xe114121a,0xffa9743f);
        text(g,line(flat?"sculpt":"flat"),x,fy,wide,CREAM,.94f);
        if(white()){
            plaque(g,width-w-6,fy-44,w,31,0xcd160f17,0xff6a3827);
            text(g,line(round==2?"late_cost1":"cost1"),right,fy-34,wide,0xffffb38c,.9f);
            text(g,line(round==2?"late_cost2":"cost2"),right,fy-23,wide,0xffffb38c,.9f);
            plaque(g,width-w-6,fy-10,w,20,flip(mx,my)?0xf2bc3c2c:0xed732532,0xffda9755);
            text(g,line(seen.result==0?"flip":"ending"),right,fy,wide,CREAM,1f);
        }else{
            plaque(g,width-w-6,fy-24,w,34,0xcd160f17,0xff6a3827);
            text(g,line("watching"),right,fy-15,wide,JADE,.94f);
            text(g,line("leave_view"),right,fy,wide,CREAM,.91f);
        }
        if(upgrade>=0){
            int old=left;
            left=(width-size)/2;
            promote(g,mx,my);
            left=old;
        }else if(seen.result!=0){
            plaque(g,width/2-92,height/2-16,184,32,0xfa160d1b,0xffd5a659);
            text(g,line("result"+seen.result),width/2,height/2,174,GOLD,1.2f);
        }
    }
    private void promote(GuiGraphics g,int mx,int my){
        int mid=top+size/2;
        g.fill(left,top,left+size,top+size,0xc10c0b14);
        text(g,line("promote"),left+size/2,mid-cell/2-13,size-12,GOLD,1.15f);
        int hover=offerAt(mx,my);
        for(int i=0;i<4;i++){
            int x=left+(i+2)*cell;
            g.fill(x,mid-cell/2,x+cell-1,mid+cell/2,hover==OFFERS[i]?0xff90815f:0xff55414a);
            symbol(g,OFFERS[i],x+cell/2,mid,cell-4);
            text(g,Component.literal("QRBN".substring(i,i+1)),x+cell/2,mid+cell/2+7,cell,CREAM,.84f);
        }
        if(hover>0) text(g,roleName(hover),left+size/2,mid+cell/2+23,size,JADE,1);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float t){
        update();
        if(seen==null) return;
        if(royalReveal()){
            revealHud(g,mx,my);
            return;
        }
        hover=keys?keyboard:cellAt(mx,my);
        if(aerial){
            if(view.ready()){floorHud(g,mx,my,seen.age(host.level().getGameTime(),t));return;}
            if(++missingFrames>8) aerial=false;
            else {text(g,line("raising"),width/2,height/2,width-20,CREAM,1);return;}
        }
        g.fillGradient(0,0,width,height,0xda080a14,0xef120b16);
        g.fill(0,0,width,2,0xff956038);
        g.fill(0,height-2,width,height,0xff956038);
        board(g,seen.age(host.level().getGameTime(),t));
        status(g,mx,my,seen.age(host.level().getGameTime(),t));
        if(mapsAvailable()){
            g.fill(0,0,46,16,0xef201720);
            text(g,line("worldView"),23,8,43,GOLD,.9f);
        }
        g.pose().pushPose();
        g.pose().translate(0,0,390);
        if(upgrade>=0) promote(g,mx,my);
        else if(seen.result!=0){
            int mid=top+size/2;
            g.fill(left,mid-15,left+size,mid+15,0xe90d101a);
            text(g,line("result"+seen.result),left+size/2,mid,size-8,GOLD,1.35f);
        }else if(hover>=0 && seen.board.at(hover)!=0 && !keys && !flat && pick<0){
            int role=Math.abs(seen.board.at(hover));
            g.renderTooltip(font,line("on",square(hover),roleName(role)),mx,my);
        }
        g.pose().popPose();
    }
}
