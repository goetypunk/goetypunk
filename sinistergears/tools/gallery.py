"""Draw the court from the geometry and texture atlases used by the game. No external images."""
from court_preview import render, names
from court import ROOT
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import argparse, math, random, os
import numpy as np
from pathlib import Path
from functools import lru_cache

NAMES=['诅咒机兵','不祥黑骑','亵渎主教','灵魂战车','铁面皇后','虚伪国王']
ROLE=['近战  9     格挡  3 次','跃击  25     挥砍  20','远程  13','贯穿冲撞  28','横扫  40     远程  20','王令赐福']
REPAIR=['诅咒金属锭','诅咒金属锭','金锭','黑暗金属锭','黑暗金属锭','黑暗金属锭']
AZ=[22,49,-12,-32,-12,-15]
LABELS=['CURSED SOLDIER','OMINOUS KNIGHT','PROFANE BISHOP','SOUL CHARIOT','IRON QUEEN','FALSE KING']
INK='#0e1018'; IVORY='#fff0cc'; GOLD='#e7b472'; TARNISH='#81583d'; AQUA='#94e5e8'
root=Path(os.environ.get('WINDIR','C:/Windows'))/'Fonts'
@lru_cache(None)
def font(pt,key='title'):
    defaults={'title':'STZHONGS.TTF','cn':'msyh.ttc','roman':'georgia.ttf','serif':'BASKVILL.TTF'}
    override=os.environ.get('COURT_FONT_'+key.upper())
    return ImageFont.truetype(override or str(root/defaults[key]),pt)
def text(d,x,y,msg,size,col=IVORY,face='title',tracking=0,stroke=0):
    f=font(size,face)
    pos=x-(sum(f.getlength(c) for c in msg)+(len(msg)-1)*tracking)/2
    for ch in msg:
        d.text((pos,y),ch,font=f,anchor='lm',fill=col,stroke_width=stroke,stroke_fill=INK)
        pos+=f.getlength(ch)+tracking
def diamond(d,x,y,w,h,bg,outline=None,weight=1):
    d.polygon([(x-w,y),(x,y-h),(x+w,y),(x,y+h)],fill=bg,outline=outline,width=weight)
def ring(d,x,y,r,col,n=1):
    d.ellipse((x-r,y-r,x+r,y+r),outline=col,width=n)
def wheel(d,x,y,r,teeth,col,weight=1,solid=None,clock=False):
    a=math.pi*2/teeth
    def at(t,q):return (x+r*q*math.cos(t*a),y+r*q*math.sin(t*a))
    points=[at(n+t,q) for n in range(teeth) for t,q in [(-.46,.92),(-.28,.92),(-.2,1),(.2,1),(.28,.92)]]
    d.polygon(points,fill=solid,outline=col,width=weight)
    for radius in (.86,.73,.68,.26,.18):
        ring(d,x,y,r*radius,col,weight)
    for i in range(teeth):
        d.line((at(i,.84),at(i,.74 if i%4==0 else .8)),col,weight+int(i%4==0))
    if clock:
        for i in range(8):
            b=teeth*i/8
            d.line([at(b-.25,.26),at(b-.5,.46),at(b,.67),at(b+.5,.46),at(b+.25,.26)],col,weight)
def rays(w,h):
    y,x=np.ogrid[:h,:w]
    scene=np.empty((h,w,3),np.float32)
    scene[:]=[12,14,22]
    def cloud(a,b,s,t,rgb):
        fall=np.exp(-((x-a)/s)**2-((y-b)/t)**2).astype('f')
        for n in range(3):scene[:,:,n]+=fall*rgb[n]
    cloud(w*.51,663,w*.48,455,(16,24,32))
    cloud(w*.51,970,w*.65,204,(33,28,30))
    cloud(w*.48,150,700,140,(31,15,4))
    return Image.fromarray(scene.clip(0,255).astype(np.uint8))
def arch(d,x,y,r,h,fill=None,outline=None,weight=2):
    sides=[]
    for sign in (-1,1):
        a=[]
        for k in range(45):
            t=k/44
            a.append((x+sign*r*(2*t-t*t),y+r*1.35*(.71*t+.29*t*t)))
        a.append((x+sign*r,y+h))
        sides.append(a)
    points=sides[0][::-1]+sides[1]
    if fill:d.polygon(points,fill=fill)
    if outline:d.line(points,fill=outline,width=weight,joint='curve')
def glow(im,x,y,w,h,color,scale=1.):
    b=Image.new('RGBA',(w*2,h*2))
    t,v=np.ogrid[-1:1:complex(h*2),-1:1:complex(w*2)]
    alpha=(np.maximum(0,(1-(v**2+t**2)))**2.5*255*scale).clip(0,255).astype(np.uint8)
    b.paste(color,(0,0,b.width,b.height))
    b.putalpha(Image.fromarray(alpha))
    im.paste(b,(int(x-w),int(y-h)),b)
def banner(d,w,h,top=90):
    for x in (23,w-24):
        d.line([(x,23),(x,h-24)],TARNISH,2)
    for y in (23,h-24):d.line([(23,y),(w-24,y)],TARNISH,2)
    for x,s in [(23,1),(w-24,-1)]:
        for y,t in [(23,1),(h-24,-1)]:
            p=[(x+s*u,y+t*v) for u,v in [(0,132),(8,73),(8,8),(73,8),(132,0)]]
            d.line(p,GOLD,2)
            diamond(d,x+s*22,y+t*22,8,8,GOLD)
            for i in range(2):
                k=48+i*19
                diamond(d,x+s*k,y+t*22,5-i,5-i,None,TARNISH)
                diamond(d,x+s*22,y+t*k,5-i,5-i,None,TARNISH)
            d.line([(x+s*8,y+t*88),(x+s*31,y+t*31),(x+s*88,y+t*8)],TARNISH,1)
    for s in (-1,1):
        x=w/2+s*508
        d.line([(x,top),(w/2+s*(w/2-145),top)],TARNISH,2)
        d.line([(x+s*92,top-5),(x+s*408,top-5)],'#47332c',1)
        for i in range(3):
            diamond(d,x+s*(4+24*i),top,10-2*i,10-2*i,INK,GOLD if i==0 else TARNISH,2)
        diamond(d,w/2+s*(w/2-145),top,4,4,GOLD)
def stage(w,h):
    board=rays(w,h)
    d=ImageDraw.Draw(board)
    for i in range(-1,8):
        x=200+420*i
        y=220+[35,3,15,4,5,36][i%6]
        arch(d,x,y,205,698,fill='#141723',outline='#2b2e3b',weight=7)
        arch(d,x,y+14,196,681,outline='#433735')
        arch(d,x,y+25,186,675,outline='#3a3434')
        arch(d,x,y+40,176,656,fill='#1d2531',outline='#353744',weight=6)
        for s in [-1,1]:
            xx=x+82*s
            arch(d,xx,y+214,80,467,fill='#1c2a39',outline='#111924',weight=8)
            arch(d,xx,y+227,72,448,outline='#394145',weight=2)
            for t in (0,-1,1):
                arch(d,xx+t*41,y+277+24*abs(t),20,360,fill='#233341',outline='#131a29',weight=5)
            d.line([(x+s*178,y+380),(x+s*178,867)],'#5d4739',2)
            for ey in range(y+350,y+631,57):diamond(d,x+s*178,ey,4,9,'#5d4739')
        wheel(d,x,y+160,78,32,'#584838',2,'#19202d',True)
        diamond(d,x,y+160,9,16,'#3b5f61')
        glow(board,x,y+227,190,228,(67,148,158),.21)
        x-=210
        for width,color in ((17,'#0e111a'),(13,'#212530'),(10,'#101520'),(4,'#272633')):
            d.rectangle((x-width,y+218,x+width,904),fill=color)
        for ey in (y+295,y+305,802,812):
            d.rectangle((x-19,ey,x+19,ey+6),fill='#433932',outline='#755038')
        diamond(d,x,y+250,18,55,INK,TARNISH,2)
        diamond(d,x,y+250,9,33,'#56402d')
        diamond(d,x,y+250,6,16,'#b78249')
    d.rectangle((0,865,w,901),fill='#171823')
    for ey,shade in [(870,'#36323a'),(880,'#090d17'),(890,'#282831'),(903,'#473736')]:
        d.line((0,ey,w,ey),shade,3)
    for x in range(-w*2,w*3,320):
        d.line(((x+w/2)*.5,907,x,1124),'#262433',2)
    for y in (919,954,1010,1106):
        d.line((0,y,w,y),'#22222f',2)
    for y in (971,983):
        d.ellipse((120,y-82,w-120,y+82),outline='#634d3c',width=2)
    board=board.filter(ImageFilter.GaussianBlur(1.0))
    overlay=Image.new('RGBA',board.size)
    dd=ImageDraw.Draw(overlay)
    for x in range(300,w,420):
        dd.polygon([(x-65,310),(x,310),(x-160,994),(x-340,994)],fill=(100,178,204,16))
    overlay=overlay.filter(ImageFilter.GaussianBlur(36))
    board.paste(overlay,(0,0),overlay)
    for x in range(220,w,420):
        glow(board,x,794,380,331,(154,142,146),.30)
        glow(board,x,990,337,120,(156,132,108),.15)
    a=np.asarray(board).astype(float)
    y,x=np.ogrid[:h,:w]
    fade=(.96-.19*((x-w/2)/(w/2))**4)*np.minimum(1,.17+np.maximum(0,y-185)/242)*np.clip((1116-y)/148,0,1)
    a=((a-[12,14,22])*fade[:,:,None]+[12,14,22])
    a+=np.random.default_rng(42).normal(0,1.9,(h,w))[:,:,None]
    board=Image.fromarray(np.uint8(a.clip(0,255)))
    d=ImageDraw.Draw(board)
    rng=random.Random(93)
    for _ in range(1100):
        x,y=rng.randint(30,w-30),rng.randint(245,1030)
        radius=rng.choices([.4,.7,1.1,1.8],[36,25,11,1])[0]
        color=rng.choice(['#78654d','#907658','#63574b','#65584d','#536576','#546572','#bc9358'])
        d.ellipse((x-radius,y-radius,x+radius,y+radius),fill=color)
    return board

def crest(d,x,y):
    wheel(d,x,y,53,16,GOLD,2,INK)
    ring(d,x,y,37,TARNISH,3)
    d.line([(x-26,y-11),(x-25,y-18),(x-9,y-18),(x,y-8),(x+9,y-18),(x+25,y-18),(x+26,y-11),(x,y+21),(x-26,y-11)],GOLD,3,joint='curve')
    d.line([(x-21,y+2),(x-7,y+2),(x-2,y-5),(x+3,y+8),(x+9,y+2),(x+21,y+2)],AQUA,2)
    for s in (-1,1):
        diamond(d,x,y+s*69,4,8,GOLD)
def figure(board,idx,x,y,height,damage=0,az=None,el=6,S=9,front=False):
    im=render(names[idx],AZ[idx] if az is None else az,el,damage=damage,S=S,ao=True)
    target=round(im.width*height/im.height)
    if front and target>220:
        height=round(height*220/target)
        target=220
    im=im.resize((target,height),Image.Resampling.LANCZOS)
    shift=x-target//2
    feet=[.60,.55,.57,.45,.5,.477][idx]
    shift-=round((feet-.5)*target) if not front else 0
    glow(board,x,y-5,int(target*.75),int(height*.105),(0,0,9),.85)
    glow(board,x,y-6,int(target*.54),int(height*.048),(1,0,5),.99)
    shadow=Image.new('RGBA',(target+100,height+100),(0,0,4,0))
    shadow.paste((0,0,5,170),(50,50,target+50,height+50),im.getchannel('A'))
    shadow=shadow.filter(ImageFilter.GaussianBlur(14))
    board.paste(shadow,(shift-39,y-height-41),shadow)
    board.paste(im,(shift,y-height),im)
def court(path):
    w,h=2520,1310
    board=stage(w,h)
    d=ImageDraw.Draw(board)
    banner(d,w,h,119)
    crest(d,w//2,117)
    for a,s in enumerate(['诡厄动力','铁皮王庭']):
        x=w/2+(-1 if not a else 1)*281
        text(d,x,121,s,83,'#604533','title',19)
        text(d,x,118,s,83,'#f8deb3','title',19)
    text(d,w/2,211,'SINISTER GEARS     /     THE CLOCKWORK COURT',22,GOLD,'serif',7)
    text(d,420,87,'MINECRAFT   1.20.1',19,GOLD,'roman',5)
    text(d,w-420,87,'FORGE   /   1.2.0',19,GOLD,'roman',5)
    # Anchor every silhouette at the feet. The armour and headgear retain their relative proportions.
    order=[0,1,2,4,5,3]
    xs=[225,580,992,1362,1730,2160]
    heights=[392,630,532,754,606,463]
    for j in [3,0,1,2,4,5]:
        i=order[j]
        figure(board,i,xs[j],1023+(j%2)*10,heights[j],S=10)
    d.line((105,1090,w-105,1090),'#795739',1)
    for x,idx in zip(xs,order):
        diamond(d,x,1090,17,14,INK,TARNISH,2)
        diamond(d,x,1090,8,7,AQUA if idx in [1,4,3] else GOLD)
        text(d,x,1145,NAMES[idx],39,IVORY,'title',8)
        text(d,x,1196,LABELS[idx],17,GOLD,'serif',3)
        text(d,x,1240,ROLE[idx],24,'#cbd1d7','cn',1.2)
    board.save(path)
def repair(path):
    w,h=2376,1716
    board=Image.new('RGB',(w,h),INK)
    d=ImageDraw.Draw(board)
    banner(d,w,h,114)
    text(d,w/2,107,'王庭机兵   /   装甲损伤',56,IVORY,'title',6)
    text(d,w/2,174,'生命降至三分之二时出现细裂，降至三分之一时甲片破裂。喂食一锭可回复最大生命的 25%。',26,'#d7c6b7','cn',2)
    for n,i in enumerate([0,1,2,3,4,5]):
        x=430+n%3*758
        y=248+n//3*702
        d.line((x-352,y+32,x+352,y+32),'#634e3e',1)
        d.rectangle((x-123,y,x+123,y+60),fill=INK)
        text(d,x,y+30,NAMES[i],38,IVORY,'title',7)
        text(d,x,y+87,'维修用料   '+REPAIR[i],23,GOLD,'cn',2)
        for k in range(3):
            xx=x+(k-1)*238
            base=y+555
            glow(board,xx,base-188,220,282,(89,113,139),.33)
            figure(board,i,xx,base,[338,335,372,226,425,390][i],k,[7,22,-7,15,0,-6][i],4,6,True)
            color=[AQUA,GOLD,'#ff9877'][k]
            d.line((xx-82,base+35,xx+82,base+35),'#413e46',5)
            d.line((xx-82,base+35,xx-82+round(164*(3-k)/3),base+35),color,5)
            text(d,xx,base+78,['完好','细裂   2/3','重伤   1/3'][k],23,color,'cn',1)
    board.save(path)
if __name__=='__main__':
    args=argparse.ArgumentParser()
    args.add_argument('dest',type=Path,nargs='?',default=ROOT/'gallery')
    out=args.parse_args().dest
    out.mkdir(exist_ok=True,parents=True)
    court(out/'铁皮王庭.png')
    repair(out/'装甲损伤.png')
    print('Rendered',out)

