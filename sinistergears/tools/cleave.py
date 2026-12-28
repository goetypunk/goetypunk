"""Half-speed review of the production greatsword motion. The trace marks the sword tip."""
from PIL import Image,ImageDraw
import numpy as np
from ceremony import panel,backdrop,gif,unit,out
from gallery import AQUA,GOLD,IVORY,TARNISH,INK,text,diamond
from posecheck import frame,rot

W,H=1040,868
X,Y,S=493,674,4.35
AZ,EL=-29,11
VIEW=rot((EL,0,0))@rot((0,AZ,0))

def setting():
    board=panel(W,H,'铁面皇后   /   双手重斩','IRON QUEEN     •     THE DESCENDING CUT')
    backdrop(board,X,116,237,556)
    d=ImageDraw.Draw(board)
    for scale,line in [(1,'#403838'),(.96,'#282936'),(.78,'#393541')]:
        u,v=round(358*scale),round(49*scale)
        d.ellipse((X-u,Y-v,X+u,Y+v),outline=line)
    d.ellipse((X-73,Y-14,X+73,Y+14),fill='#090c14')
    text(d,174,151,'刃尖轨迹',17,AQUA,'cn',4)
    d.line((122,173,226,173),fill='#305665',width=2)
    text(d,W-164,151,'150°  /  40',23,GOLD,'roman',2)
    text(d,W-164,180,'扇面范围  /  伤害',14,IVORY,'cn',2)
    d.line((75,730,W-75,730),fill='#584734')
    d.line((115,795,W-115,795),fill='#544139',width=2)
    for t,label in [(-8,'待机'),(0,'正握'),(8,'蓄力'),(13,'命中'),(18,'送剑'),(28,'备战'),(36,'垂剑')]:
        x=115+(W-230)*(t+8)/44
        text(d,x,821,label,16,AQUA if t==13 else IVORY,'cn',2)
        diamond(d,x,795,4,4,TARNISH)
    return board

def animation():
    bg=setting()
    tips=[]
    for i in range(225):
        p,r,_=frame(4,'sweep',i/8)['greatsword']
        u,v,_=VIEW@(p+r@[0,60.46,0])
        tips.append((X+u*S,Y+v*S))
    result=[]
    for i in range(-16,73):
        t=i/2
        board=bg.copy()
        d=ImageDraw.Draw(board)
        if 0<=t<=28:d.line(tips[80:129],fill='#2d505f',width=2)
        x=115+(W-230)*(t+8)/44
        d.line((115,795,x,795),fill=GOLD,width=2)
        diamond(d,x,795,7,7,AQUA)
        title=('静立垂剑' if t==-8 else '左手托剑' if t<-5.5 else '右手翻腕' if t<-2.5
               else '正手握紧' if t<=0 else '转胯提剑' if t<7 else '踏步蓄力' if t<11
               else '斜向挥砍' if t<13 else '正面命中' if t<13.75 else '顺势送剑' if t<18
               else '收剑备战' if t<28 else '正握戒备' if t==28 else '脱战垂剑')
        text(d,202,762,'0.5×   /   动作演示',16,IVORY,'cn',1)
        text(d,W/2,762,title,24,AQUA if t==13 else GOLD,'title',4)
        phase='READY' if t<0 else 'REST' if t>28 else f'{t/20:.2f}  /  1.40 s'
        text(d,W-202,762,phase,17,IVORY,'roman',2)
        clip,at=('ready',t+8) if t<0 else ('ready',36-t) if t>28 else ('sweep',t)
        l,a,r,b=unit(board,4,AZ,EL,X,Y,S,clip,at)
        assert a>105 and l>25 and r<W-24 and b<730,(t,l,a,r,b)
        if 9<=t<=18:
            for j in range(max(1,4*i-17),i*4+1):
                q=max(0,(j-4*i+17)/17)
                d.line(tips[j-1:j+1],fill=tuple(int(k*q+42) for k in (89,170,191)),width=2)
            u,v=tips[4*i]
            diamond(d,u,v,3,3,AQUA)
        result.append(board)
    times=[50]*len(result)
    times[0],times[16],times[72],times[-1]=420,350,460,180
    gif(out/'皇后重斩.gif',result,times)

if __name__=='__main__':animation()
