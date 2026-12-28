"""Offline sword inspection. Render the production meshes with the in-game frame tracks.
A cyan arc annotates the actual orbit of the tip. It is not a game particle effect.
"""
from functools import lru_cache
from pathlib import Path
import math, json, argparse
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from court_preview import render, rot, keypose, ASSETS, names
from gallery import ROOT, text, wheel, diamond, glow, arch, ring, IVORY, GOLD, AQUA, TARNISH, INK

@lru_cache(None)
def parts(role):
    return json.loads((ASSETS / 'rigs' / (role+'.json')).read_text('utf8'))['parts']

@lru_cache(None)
def blade(role,action,t):
    """Sample the armature, in texture units with +Y down and -Z forward."""
    pose=keypose(role,action,t)
    mats={}
    for part in parts(role):
        name=part['name']
        if part.get('damage'):continue
        origin,m=mats.get(part['parent'],(np.zeros(3),np.eye(3)))
        x,y,z,*move=pose.get(name,[0,0,0])
        origin=origin+m@part['pivot']
        if move:origin=origin+m@move
        mats[name]=origin,m@rot(np.array(part['rotation'])+[x,y,z])
        if name=='blade':length=-min(box[1] for box in part['boxes'])
    hilt,m=mats['blade']
    head,head_basis=mats['head']
    tip=hilt+m@[0,-length,0]
    # Distance to a conservative, articulated box around the helm.
    segment=(np.linspace(hilt,tip,121)-head)@head_basis
    gap=(np.abs(segment-[0,-9,0])-[12,11.5,12]).max(axis=1).min()
    return tip,hilt,m[:,0],gap

def inspect():
    for unit,action,length,begin,end in [(0,'cut',17,4.25,6.75),(1,'cut',17,4.25,7.75),(1,'leap',32,16.25,19.75)]:
        role=names[unit]
        frames=[blade(role,action,t/8) for t in range(length*8+1)]
        floor=min(-frame[0][1] for frame in frames)
        helm=min(frame[3] for frame in frames)
        assert floor>0 and helm>0, (role,action,floor,helm)
        quality=[]
        def at(t):return blade(role,action,t)
        for t in np.arange(begin,end+.001,.05):
            velocity=at(t+.02)[0]-at(t-.02)[0]
            quality.append(velocity@at(t)[2]/np.linalg.norm(velocity))
        assert min(quality)>.94,(role,action,min(quality))
        if action=='leap':
            assert at(20)[0][1]-at(17)[0][1]>100
            assert np.ptp([at(t)[0][0] for t in range(17,21)])<24
        if unit==1 and action=='cut':
            assert at(8)[0][0]-at(5)[0][0]>100
        print(f'{role:16} {action:5} edge cosine >= {min(quality):.4f}, tip height >= {floor/32:.4f} blocks, helmet gap >= {helm/32:.4f} blocks')

W,H=1280,652
LEFT,RIGHT=333,946
FLOOR=506
SLATE='#67818e'
def backdrop(soldier=False):
    im=Image.new('RGB',(W,H),INK)
    d=ImageDraw.Draw(im)
    for center in (LEFT,RIGHT):
        arch(d,center,79,248,435,fill='#121722',outline='#332c2e')
        for side in (-1,1):
            xx=center+side*122
            arch(d,xx,190,115,318,outline='#25303d',weight=3)
            for k in (-1,0,1):
                arch(d,xx+60*k,253+abs(k)*44,29,235-abs(k)*44,fill='#16202c',outline='#202e3c')
        wheel(d,center,275,122,44,'#4c3b33',1,'#141a26',True)
        diamond(d,center,275,11,26,'#2b424b','#624934')
        glow(im,center,333,315,261,(75,145,171),.29)
        glow(im,center,486,308,90,(103,104,121),.24)
    d.rectangle((0,487,W,541),'#131721')
    for center in (LEFT,RIGHT):
        d.ellipse((center-258,485,center+258,536),outline='#463833')
        d.ellipse((center-248,488,center+248,533),outline='#272634')
    im=im.filter(ImageFilter.GaussianBlur(.7))
    d=ImageDraw.Draw(im)
    d.rectangle((0,0,W,98),fill=INK)
    d.rectangle((14,14,W-15,H-15),outline=TARNISH)
    d.line((640,47,640,604),fill='#714f3d',width=1)
    for x in (14,640,W-15):
        for y in (14,H-15):
            sx=1 if x==14 else -1
            sy=1 if y==14 else -1
            diamond(d,x,y,5,5,GOLD)
            if x!=640:
                d.line([(x,y+52*sy),(x+8*sx,y+8*sy),(x+52*sx,y)],GOLD,1)
    for y in (46,604):
        diamond(d,640,y,6,9,INK,GOLD)
    headers=[(LEFT,'I','首次接敌  ·  跳劈','25','跃高 5 格     /     最远 10 格'),(RIGHT,'II','后续攻击  ·  挥砍','20','引剑     /     斜挥     /     收势')]
    if soldier:
        headers=[(LEFT,'I','右手  ·  挥剑','9','握紧剑柄     /     顺刃下斩'),(RIGHT,'II','左手  ·  格挡','3','一枚诅咒金属锭     /     修补一格盾')]
    for x,idx,title,value,extra in headers:
        text(d,x-36,53,title,30,IVORY,'title',3)
        text(d,x+141,53,value,32,AQUA,'roman',2)
        text(d,x+182,55,'次' if soldier and x==RIGHT else '点',16,GOLD,'cn')
        diamond(d,x-196,51,17,17,INK,TARNISH)
        text(d,x-196,51,idx,14,GOLD,'serif',1)
        for side in (-1,1):
            d.line((x+side*177,87,x+side*266,87),fill='#71503b')
            diamond(d,x+side*166,87,3,3,GOLD)
        text(d,x,87,extra,16,'#e1ba86','cn',1.8)
        d.line((x-255,551,x+255,551),'#3c3130')
    if soldier:
        text(d,LEFT,613,'铁 皮 王 庭     /     诅 咒 机 兵',15,GOLD,'title',2)
        text(d,RIGHT,613,'青灯显示剩余格挡次数     /     盾碎后可修复',15,'#99bac5','cn',.9)
        return im
    # Stand-off marks, projected at precisely the scale of the jump.
    for i in range(11):
        x=round(547-i*32*1.29*math.sin(math.radians(69)))
        d.line((x,526,x,526+(7 if i%5==0 else 3)),GOLD if i%5==0 else TARNISH)
        if i%5==0:text(d,x,542,str(i),12,GOLD,'roman')
    for t in np.arange(0,20.1,.5):
        x,y=anchor('leap',t)
        d.ellipse((x-1,y-1,x+1,y+1),fill='#56858a')
    text(d,LEFT,613,'铁 皮 王 庭     /     不 祥 黑 骑',15,GOLD,'title',2)
    text(d,RIGHT,613,'0.5 × 慢放     /     青线示剑尖轨迹',15,'#99bac5','cn',1.1)
    return im

def view(action):
    return (69,4,1.29) if action=='leap' else (-19,9,3.39)

def anchor(action,t):
    if action=='cut': return np.array([RIGHT+8,FLOOR])
    az,el,scale=view(action)
    # World-space arc, with yaw foreshortening. Camera tracks the slight depth shift.
    f=max(0,min(1,t/20))
    return np.array([547-10*32*scale*math.sin(math.radians(az))*f,FLOOR-4*5*32*scale*math.cos(math.radians(el))*f*(1-f)])

@lru_cache(None)
def character(action,t):
    az,el,scale=view(action)
    factor=2
    sprite,origin=render(names[1],az,el,pose=keypose(names[1],action,t),
                         S=scale*factor,ao=True,with_origin=True)
    pixels=tuple(round(n/factor) for n in sprite.size)
    return sprite.resize(pixels,Image.Resampling.LANCZOS), origin/factor

def paint(im,action,t):
    leap=action=='leap'
    az,el,scale=view(action)
    t=max(0,min(32 if leap else 17,t))
    pos=anchor(action,t)
    x,y=pos
    size=118 if leap else 222
    dim=1-(FLOOR-y)/260
    glow(im,x,FLOOR,size,16,(1,0,9),dim*.86)
    glow(im,x,FLOOR,size//2,11,(0,0,4),dim)
    sprite,origin=character(action,t)
    sx,sy=map(round,pos-origin)
    assert (sx>=20 if leap else sx>648) and (sx+sprite.width<631 if leap else sx+sprite.width<W-20),(action,t,sx,sprite.width)
    assert sy>99 and sy+sprite.height<540,(action,t,sy,sprite.height)
    start,stop=(15,21) if leap else (4,8)
    if start<t<stop+2.25:
        viewrot=rot((el,0,0))@rot((0,az,0))
        annotation=Image.new('RGBA',im.size)
        pen=ImageDraw.Draw(annotation)
        path=[]
        for u in np.linspace(max(start,t-2.25),min(stop,t),40):
            tip,hilt,*_=blade(names[1],action,u)
            point=anchor(action,u)+(viewrot@tip)[:2]*scale
            inside=anchor(action,u)+(viewrot@(.78*tip+.22*hilt))[:2]*scale
            alpha=int(246*max(0,1-(t-u)/2.25))
            if path:
                p,q=path[-1]
                pen.polygon([tuple(p),tuple(q),tuple(inside),tuple(point)],fill=(65,211,240,alpha//4))
                pen.line([tuple(p),tuple(point)],fill=(145,248,255,alpha),width=2 if leap else 3)
            path.append((point,inside))
        im.paste(annotation,(0,0),annotation)
    im.paste(sprite,(sx,sy),sprite)
    active=0<t<(32 if leap else 17)
    if 20<=t<=24 and leap:
        flare=1-(t-20)/4
        glow(im,x,FLOOR,97,9,(88,226,240),flare*.48)
        pen=ImageDraw.Draw(im)
        for k in range(14):
            s=(1 if k%2 else -1)
            px=x+s*(27+((k*47)%66)*(1-flare))
            py=FLOOR-((k*67)%37)*math.sin(flare*math.pi)
            pen.line((px,py,px-s*(2+k%4),py+2),AQUA if k%3 else GOLD,1)
    center=LEFT if leap else RIGHT
    phases=([0,5,14,20,24,32],['起跳','举剑','下劈','落地','收剑']) if leap else ([0,4,7,10,17],['引剑','挥砍','命中','复位'])
    ticks,labels=phases
    d=ImageDraw.Draw(im)
    dx=508/len(labels)
    for i,word in enumerate(labels):
        mid=center+(i-(len(labels)-1)/2)*dx
        hot=active and ticks[i]<=t<ticks[i+1]
        text(d,mid,577,word,18 if hot else 16,AQUA if hot else '#9d9fa7','cn',3)
        pc=min(1,max(0,(t-ticks[i])/(ticks[i+1]-ticks[i])))
        if pc>0:d.line((mid-dx*.5+3,551,mid-dx*.5+3+(dx-6)*pc,551),AQUA if hot else TARNISH,2)

def frame(base,t):
    im=base.copy()
    paint(im,'leap',round(t-2,3))
    paint(im,'cut',round(t-23,3))
    return im

@lru_cache(None)
def soldier_pose(defense,t,points):
    pose=keypose(names[0],'guard' if defense else 'cut',t)
    if points<3:pose['hidden']=[part for part,need in [('guard3',3),('guard2',2),('shield',1)] if points<need]
    az,el,scale=(-12,7,5.63) if defense else (59,5,4.24)
    sprite,origin=render(names[0],az,el,pose=pose,S=scale*2,ao=True,with_origin=True)
    size=tuple(round(n/2) for n in sprite.size)
    return sprite.resize(size,Image.Resampling.LANCZOS),origin/2

def soldier_frame(base,t):
    im=base.copy()
    d=ImageDraw.Draw(im)
    swings=max(0,min(17,t%26-3))
    changes=[(0,3,'完好'),(5,2,'第一次格挡'),(15,1,'第二次格挡'),(25,0,'盾牌碎裂'),(36,1,'修补一锭'),(43,2,'修补两锭'),(50,3,'完全修复')]
    start,points,message=next(event for event in reversed(changes) if event[0]<=t)
    elapsed=t-start
    age=min(9,elapsed) if 5<=t<34 else 0
    for x,defense,tick,chips in [(LEFT+54,False,swings,3),(RIGHT,True,age,points)]:
        sprite,origin=soldier_pose(defense,tick,chips)
        sx,sy=map(round,np.array([x,FLOOR])-origin)
        assert sy>98 and sy+sprite.height<540
        glow(im,x,FLOOR,171,20,(1,0,9),.80)
        glow(im,x,FLOOR,120,14,(0,0,4))
        im.paste(sprite,(sx,sy),sprite)
    if 4<=swings<=9:
        rotview=rot((5,0,0))@rot((0,59,0))
        tail=Image.new('RGBA',im.size)
        pen=ImageDraw.Draw(tail)
        prev=None
        for u in np.linspace(max(4,swings-2),min(7,swings),42):
            tip,hilt,*_=blade(names[0],'cut',u)
            p=tuple((rotview@tip)[:2]*4.24+[LEFT+54,FLOOR])
            if prev:
                alpha=int(max(0,1-(swings-u)/2)*216)
                pen.line([prev,p],(131,246,255,alpha),3)
            prev=p
        im.paste(tail,(0,0),tail)
    if start>0 and elapsed<4:
        size=1-elapsed/4
        x,y=RIGHT+84,FLOOR-150
        repair=t>=36
        col=(98,237,240) if repair else (245,147,61)
        glow(im,x,y,93,136,col,size*.58)
        for i in range(13):
            angle=i*2.39
            r=12+(70+(i*7)%29)*(1-size)
            u,v=math.sin(angle),math.cos(angle)
            dx,dy=x+u*r,y+v*r+(-28 if repair else 22)*(1-size)
            d.line([dx,dy,dx+u*size*11,dy+v*size*11],col,2)
    for j,(a,b,what) in enumerate([(0,3,'抬手'),(3,4,'引剑'),(4,7,'下斩'),(7,9,'命中'),(9,17,'复位')]):
        hot=0<swings<17 and a<=swings<b
        text(d,LEFT+(j-2)*98,577,what,18 if hot else 16,AQUA if hot else '#9d9fa7','cn',2)
        if hot:d.line((LEFT+(j-2)*98-36,551,LEFT+(j-2)*98+36,551),AQUA,2)
    color=AQUA if points else '#f99265'
    for i in range(3):
        diamond(d,RIGHT-163+i*32,577,9,10,AQUA if i<points else INK,AQUA if i<points else TARNISH)
    text(d,RIGHT-32,577,str(points)+' / 3',19,color,'roman',2)
    text(d,RIGHT+103,577,message,18,color,'cn',2)
    return im

def movie(dst,soldier=False):
    base=backdrop(soldier)
    draw=soldier_frame if soldier else frame
    # Reserve one palette for all frames, avoiding shimmer on shelves and brass type.
    stamps=(0,5,7,8,9,10,15,25,36,51) if soldier else (0,10,18.5,20,24,26,28,30,31,34)
    refs=[draw(base,t) for t in stamps]
    atlas=Image.new('RGB',(640*2,326*5))
    for k,still in enumerate(refs):
        atlas.paste(still.resize((640,326),Image.Resampling.LANCZOS),(k%2*640,k//2*326))
    lut=atlas.quantize(colors=256,method=Image.Quantize.MEDIANCUT)
    frames=[draw(base,k*.4).quantize(palette=lut,dither=Image.Dither.NONE) for k in range(136 if soldier else 111)]
    frames[0].save(dst,save_all=True,append_images=frames[1:],duration=40,loop=0,disposal=1,optimize=False)
    with Image.open(dst) as proof:
        total=0
        for n in range(proof.n_frames):
            proof.seek(n)
            proof.load()
            total+=proof.info['duration']
        assert total==len(frames)*40 and proof.size==base.size
        print('Motion sheet',proof.n_frames,'frames',total,'ms',dst)
if __name__=='__main__':
    args=argparse.ArgumentParser()
    args.add_argument('--check',action='store_true')
    args.add_argument('--soldier',action='store_true')
    args.add_argument('--still',type=float)
    args.add_argument('--dest',type=Path)
    opts=args.parse_args()
    inspect()
    if opts.still is not None:
        assert opts.dest is not None
        (soldier_frame if opts.soldier else frame)(backdrop(opts.soldier),opts.still).save(opts.dest)
    elif not opts.check:
        dest=opts.dest or ROOT/'gallery'/('诅咒机兵剑盾.gif' if opts.soldier else '不祥黑骑剑术.gif')
        movie(dest,opts.soldier)

