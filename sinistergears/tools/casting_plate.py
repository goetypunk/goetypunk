"""Print and screen plates for comparing the three appearances."""
from casting_art import *
from PIL import ImageDraw, ImageFont, ImageColor
from functools import lru_cache
import random,math
fonts=Path('C:/Windows/Fonts')
@lru_cache(None)
def font(size,family='cn'):
    src={'cn':'NotoSerifSC-VF.ttf','cnBold':'NotoSerifSC-VF.ttf','l':'BOOKOS.TTF','b':'BOOKOSB.TTF','m':'msyh.ttc','mb':'msyhbd.ttc','digit':'georgia.ttf','italic':'BOOKOSI.TTF'}[family]
    out=ImageFont.truetype(str(fonts/src),size)
    if family in ('cn','cnBold'):
        try:out.set_variation_by_axes([540 if family=='cn' else 760])
        except (AttributeError,ValueError,OSError):pass
    return out

ink='#100f15'
brass='#a8824e'
gold='#e4bf80'
ivory='#fff0cd'
pale='#e8ded4'
dark='#59412b'
trio=['终局司钟人','铸垒公爵','牵丝圣母']
latin=['THE LAST HOROLOGIST','THE BASTION DUKE','OUR LADY OF STRINGS']
tone=[('#83d7cf','#113745'),('#ffb15e','#4c281b'),('#dbc0ff','#372345')]
late=[('#ff8c70','#482025'),('#ffca62','#603017'),('#ff8ea8','#531934')]

def label(d,xy,s,size,color=ivory,f='cn',anchor='mm',spacing=0):
    ft=font(size,f)
    if not spacing:
        d.text(xy,s,font=ft,fill=color,anchor=anchor)
        return
    x,y=xy
    widths=[d.textlength(c,font=ft) for c in s]
    total=sum(widths)+spacing*(len(s)-1)
    if anchor[0]=='m':x-=total/2
    if anchor[0]=='r':x-=total
    for ch,w in zip(s,widths):
        if ch!=' ':d.text((round(x),y),ch,font=ft,fill=color,anchor='lm')
        x+=w+spacing

def col(c):return np.array(ImageColor.getrgb(c),float)
def mix(a,b,t):return tuple(np.rint(col(a)*(1-t)+col(b)*t).astype(int))
def gem(d,x,y,r,c=gold,inside=ink):
    for a,b in [(r,c),(.65*r,inside),(.32*r,c)]:
        d.polygon([(x-a,y),(x,y-a),(x+a,y),(x,y+a)],fill=b)
def stroke(d,x1,y,x2,c=brass):
    d.line((x1,y,x2,y),fill=c,width=2)
    gem(d,x1,y,7,c)
    gem(d,x2,y,7,c)
def corners(d,x1,y1,x2,y2,c=brass):
    for s,x in [(1,x1),(-1,x2)]:
        for t,y in [(1,y1),(-1,y2)]:
            p=lambda u,v:(x+s*u,y+t*v)
            d.line([p(0,104),p(0,0),p(104,0)],fill=c,width=4)
            d.line([p(9,65),p(9,9),p(65,9)],fill=c,width=1)
            d.polygon([p(0,0),p(48,0),p(0,48)],fill=c)
            d.line([p(14,79),p(14,49),p(49,14),p(79,14)],fill=c,width=2)
            gem(d,*p(16,16),13,ink,c)
            gem(d,*p(37,37),9,c)

def shrine(index,phase,w=718,h=716):
    t,ground=(tone if not phase else late)[index]
    yy,xx=np.mgrid[:h,:w]
    x=w//2;y=h//2+6
    r=((xx-x)/(w*.475))**2+((yy-y)/(h*.56))**2
    p=np.maximum(0,(1.06-r))**1.4
    a=col('#121117')+(col(ground)-col('#121117'))*p[:,:,None]
    a+=np.maximum(0,np.cos(np.arctan2(yy-y,xx-x)*32))[:,:,None]*3.6*p[:,:,None]
    a+=np.random.default_rng(44+index).normal(0,1.15,r.shape)[:,:,None]
    im=Image.fromarray(np.uint8(np.clip(a,0,255)))
    d=ImageDraw.Draw(im)
    weak=mix('#2a2221',t,.16)
    mid=mix('#2b2729',t,.32)
    border=mix('#594336',t,.41)
    def ring(cx,cy,r,color,line=1):d.ellipse((cx-r,cy-r,cx+r,cy+r),outline=color,width=line)
    rad=w*.414
    for r in [rad,rad-5,rad-22,rad-27,rad*.79]:ring(x,y,r,weak,2 if r==rad else 1)
    for count,R,width in [(80,rad,1),(24,rad-29,2),(12,rad*.79,1)]:
        for i in range(count):
            angle=i*math.tau/count
            pt=lambda g:(x+math.cos(angle)*g,y+math.sin(angle)*g)
            n=16 if i%5==0 else 8
            d.line([pt(R),pt(R-n)],fill=mid,width=width)
            if count==24 and i%3==0:gem(d,*pt(R-5),8,border)
    # Nested lancets with a double fillet and ogee points.
    for u,color,thick in [(5,weak,2),(12,mid,2),(24,weak,1)]:
        for s in (-1,1):
            pts=[]
            for j in range(90):
                t0=j/89
                pts.append((x+s*(x-u-9)*(1-(1-t0)**1.98),u+16+h*.39*t0))
            pts+=[(pts[-1][0],h-28)]
            d.line(pts,fill=color,width=thick)
    rnd=random.Random(index*4+77)
    for i in range(55):
        u=rnd.randrange(40,w-40);v=rnd.randrange(102,h-72)
        if i%9==0:gem(d,u,v,rnd.randrange(3,8),mid)
        else:d.point((u,v),fill=border)
    # A perspective chess dais with a restrained rim.
    for row in reversed(range(5)):
        def point(i,r):
            k=(r/5.)**1.5
            return (int(x+(i-4)*(52+30*k)),int(h-101+79*k))
        for i in range(8):
            c=[mix(ink,ground,.36),mix(ink,t,.112)][(row+i)%2]
            d.polygon([point(i,row),point(i+1,row),point(i+1,row+1),point(i,row+1)],fill=c,outline=mix(ink,t,.127))
    stroke(d,x-326,h-20,x+326,mid)
    d.line((x-305,h-15,x+305,h-15),fill=weak,width=2)
    # Raw rig render, with a soft projected contact shadow.
    k='ABC'[index]
    model=Image.open(cache/(k+str(phase)+'.png')).convert('RGBA')
    model.thumbnail((w-55,h-117),Image.Resampling.LANCZOS)
    px=x-model.width//2;py=h-49-model.height
    shadow=Image.new("L",im.size)
    sd=ImageDraw.Draw(shadow)
    sd.ellipse((x-214,h-82,x+214,h-32),fill=201)
    im.paste('#08070d',(0,0,w,h),shadow.filter(ImageFilter.GaussianBlur(10)))
    sh=Image.new("L",im.size)
    sh.paste(model.getchannel("A"),(px+1,py+10))
    im.paste('#08080e',(0,0,w,h),sh.filter(ImageFilter.GaussianBlur(9)))
    im.paste(model,(px,py),model)
    return im

def poster():
    w,h=2400,1970
    im=Image.new("RGB",(w,h),ink)
    d=ImageDraw.Draw(im)
    d.rectangle((24,24,w-25,h-25),outline=dark,width=2)
    d.rectangle((34,34,w-35,h-35),outline='#312820',width=1)
    corners(d,24,24,w-25,h-25)
    label(d,(108,88),'诡厄动力',43,gold,'cnBold','lm',9)
    label(d,(110,137),'SINISTER GEARS',25,brass,'l','lm',4)
    label(d,(1200,92),'双响棋钟',82,ivory,'cnBold',spacing=14)
    label(d,(1200,160),'棋 庭 首 领  选 稿',28,gold,'cn')
    for s in (-1,1):
        xm=1200+280*s
        stroke(d,xm,109,xm+393*s,dark)
        gem(d,xm,109,14,gold)
    label(d,(2291,88),'上排   ·   常态',34,ivory,'cn','rm',2)
    label(d,(2291,139),'下排   ·   半血',34,gold,'cn','rm',2)
    d.line((90,202,w-91,202),fill=dark,width=2)
    for i,x in enumerate([433,1200,1967]):
        t=tone[i][0]
        if i:d.line((x-384,237,x-384,h-82),fill='#513c30',width=1)
        for phase in (0,1):
            box=shrine(i,phase)
            im.paste(box,(x-359,315+phase*772))
        # Main title and chapter letter are kept outside the figures.
        name=trio[i]
        total=int(d.textlength(name,font=font(60,'cnBold')))+6*(len(name)-1)
        offset=x-(total+109)//2
        d.polygon([(offset-7,266),(offset+35,224),(offset+77,266),(offset+35,308)],fill=mix(ink,t,.12),outline=t,width=2)
        label(d,(offset+35,268),'ABC'[i],43,t,'b')
        label(d,(offset+105,261),name,60,ivory,'cnBold','lm',6)
        label(d,(x,1051),['摆镰横扫    ·    贴身绕背','四足重甲    ·    过热反击','六臂提线    ·    横移避针'][i],38,t,'cn',spacing=2)
        label(d,(x,1826),['丧钟   /   瓷盘裂开，钟心再响','开炉   /   铜门分开，炮火封路','断面   /   瓷面掀开，旧位穿针'][i],34,pale,'cn')
        label(d,(x,1890),latin[i],24,brass,'l',spacing=5)
    im.save(here/'三席对照.png',optimize=True)
    im.thumbnail((1650,1500),Image.Resampling.LANCZOS)
    im.save(here/'选稿预览.jpg',quality=94,subsampling=0)
if __name__=="__main__":poster()
