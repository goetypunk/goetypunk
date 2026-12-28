"""Illustrate the court from its shipping meshes, per-part poses and damage layers."""
import argparse
from PIL import Image,ImageDraw
from court_preview import render, names, keypose, rot
from gallery import ROOT, NAMES
from gallery import INK, IVORY, GOLD, TARNISH, AQUA, arch, wheel, diamond, text, glow

out=ROOT/'gallery'
OXIDE='#e79776'
SILVER='#c2d0db'

def panel(w,h,title,small):
    board=Image.new('RGB',(w,h),INK)
    d=ImageDraw.Draw(board)
    for dx in (16,20):
        d.rectangle((dx,dx,w-dx-1,h-dx-1),outline=TARNISH if dx==16 else '#3f322d')
    for s in (-1,1):
        for v in (-1,1):
            x=16 if s==1 else w-17
            y=16 if v==1 else h-17
            diamond(d,x,y,7,7,INK,GOLD)
            diamond(d,x,y,3,3,GOLD)
            d.line([(x,y+60*v),(x+34*s,y+34*v),(x+60*s,y)],fill='#976139')
            diamond(d,x+16*s,y+16*v,5,5,GOLD)
        x=w/2+s*238
        d.line((x,51,w/2+s*(w/2-104),51),fill='#654831')
        for k in range(3):diamond(d,x+s*18*k,51,7-k,8-k,INK,TARNISH if k else GOLD)
    text(d,w/2,50,title,28,IVORY,'title',4)
    text(d,w/2,83,small,13,GOLD,'serif',3)
    return board

def backdrop(im,x,y,r,h,hot=False):
    d=ImageDraw.Draw(im)
    arch(d,x,y,r,h,'#171c29','#645247',2)
    arch(d,x,y+7,r-6,h-7,None,'#373d4c',2)
    arch(d,x,y+18,r-14,h-18,'#211d26' if hot else '#172030','#393848',2)
    wheel(d,x,y+r*1.04,r*.88,40,'#654633' if hot else '#3c4755',1,None,True)
    glow(im,x,y+round(h*.51),int(r*1.25),int(h*.61),(153,79,56) if hot else (56,104,144),.30)
    for a in [-1,1]:
        xx=x+a*r
        for n in (y+h-9,y+h-14,y+r*1.35):
            diamond(d,xx,n,5,8,INK,TARNISH)
    d.line((x-r-9,y+h,x+r+9,y+h),fill='#675044',width=2)

def crown_sheet():
    w,h=1984,974
    im=panel(w,h,'王庭双相   /   冠与残面','THE CLOCKWORK COURT     •     I R O N   &   G O L D')
    d=ImageDraw.Draw(im)
    for n,(k,wear,az) in enumerate([(4,0,-12),(4,2,10),(5,0,12),(5,2,-10)]):
        x=281+474*n
        backdrop(im,x,134,210,615,k==5)
        S=10.5
        el=3
        mesh,base=render(names[k],az=az,el=el,damage=wear,S=S,with_origin=True,ao=True)
        face=rot((el,0,0))@rot((0,az,0))@[0,(-99.46 if k==4 else -74.9),-8.5]
        dx,dy=(base+S*face[:2]).round().astype(int)
        # Keep the broken fragments and the inner mechanism at the same camera scale.
        tile=mesh.crop((dx-202,dy-336,dx+202,dy+251))
        im.paste(tile,(x-202,161),tile)
        d.line((x-209,749,x+209,749),GOLD)
        for u in (-1,1):diamond(d,x+u*204,749,7,7,GOLD)
        text(d,x,794,NAMES[k],35,IVORY,'title',7)
        text(d,x,846,'二级破损   /   生命 ≤ 1⁄3' if wear else '完好   /   生命 > 2⁄3',21,OXIDE if wear else AQUA,'cn',1)
        for j in range(3):
            c=[AQUA,OXIDE][int(bool(wear))] if j<3-wear else '#3d3439'
            d.rectangle((x-112+76*j,887,x-42+76*j,891),fill=c)
    d.line((w//2,165,w//2,872),'#5f493e',2)
    for y in [165,518,872]:diamond(d,w//2,y,9,15,INK,GOLD,2)
    text(d,w//2,929,'SINISTER GEARS    /    1.2.0',12,GOLD,'serif',4)
    return im

def unit(im,k,az,el,x,y,S,clip,t,wear=0,motion=None):
    pose=keypose(names[k],clip,t) if clip else {}
    if motion:pose.update(motion)
    mesh,origin=render(names[k],az=az,el=el,S=S,pose=pose,damage=wear,with_origin=True)
    left=round(x-origin[0]);top=round(y-origin[1])
    im.paste(mesh,(left,top),mesh)
    return left,top,left+mesh.width,top+mesh.height

def gif(path,frames,times):
    # A shared indexed palette prevents glints on stationary armour or brass lettering.
    sample=Image.new('RGB',(1600,1380))
    for i in range(12):
        im=frames[round(i*(len(frames)-1)/11)].copy()
        im.thumbnail((532,345),Image.Resampling.LANCZOS)
        sample.paste(im,(i%3*533,i//3*345))
    lut=sample.quantize(colors=256,method=Image.Quantize.MEDIANCUT)
    indexed=[im.quantize(palette=lut,dither=Image.Dither.NONE) for im in frames]
    indexed[0].save(path,save_all=True,append_images=indexed[1:],duration=times,
                    disposal=1,optimize=False,loop=0)
    with Image.open(path) as check:
        total=0
        for i in range(check.n_frames):
            check.seek(i)
            check.load()
            total+=check.info['duration']
        assert total==sum(times),total
        print(path.name,check.n_frames,'frames',total,'ms')

def fall_stage():
    im=panel(1360,888,'终止   /   王庭机兵散架','THE FINAL ESCAPEMENT     •     20 TICKS')
    d=ImageDraw.Draw(im)
    for n in range(6):
        x=245+n%3*435;y=363+n//3*354
        backdrop(im,x,y-248,151,248,n in [2,5])
        d.ellipse((x-147,y-12,x+147,y+12),fill='#0a0c12',outline='#39303a')
        text(d,x,y+63,NAMES[n],21,IVORY,'title',4)
    return im

def collapse(base,t):
    im=base.copy()
    d=ImageDraw.Draw(im)
    for k in range(6):
        x=245+k%3*435;y=363+k//3*354
        az=[19,29,-16,26,-11,15][k]
        S=[2.6,2.1,2.26,1.97,1.93,2.34][k]
        x+=[18,27,3,0,-5,2][k]
        l,a,r,b=unit(im,k,az,7,x,y,S,'death',t,2)
        assert a>y-274 and b<y+51 and l>21 and r<1339,(k,t,l,a,r,b)
    d.line((100,829,1260,829),'#473b3c',3)
    d.line((100,829,100+58*t,829),GOLD,3)
    diamond(d,100+58*t,829,6,6,AQUA)
    for i in (0,5,10,15,20):
        text(d,100+58*i,851,f'{i/20:.2f} s',12,SILVER,'roman',2)
    return im

def rite_stage():
    im=panel(1320,716,'晚祷   /   剑与圣龛','THE PROFANE MISSAL     •     THE IRON MAIDEN')
    d=ImageDraw.Draw(im)
    for i,(name,detail) in enumerate([('翻书施法','亵渎主教   /   远射 13'),('双手横扫','铁面皇后   /   前方 150°   伤害 40'),('胸腔禁锢','铁面皇后   /   每秒 10   持续 5 秒')]):
        x=230+i*430
        backdrop(im,x,109,173,437,i==0)
        d.ellipse((x-150,529,x+150,563),fill='#0a0c12',outline='#39303a')
        text(d,x,596,name,25,IVORY,'title',4)
        text(d,x,638,detail,16,GOLD,'cn',1)
    text(d,660,679,'动作分解  ·  仅展示禁锢的开合过程',13,SILVER,'cn',2)
    return im

def rites(base,t):
    im=base.copy()
    l,a,r,b=unit(im,2,-59,22,222,548,4.0,'cast',min(t,26))
    assert 20<l<r<435 and a>90,(t,l,a,r,b)
    l,a,r,b=unit(im,4,-42,10,639,548,3.23,'sweep',min(t,24))
    assert 372<l<r<937 and a>90,(t,l,a,r,b)
    release=t>19
    l,a,r,b=unit(im,4,10,7,1094,548,3.46,'release' if release else 'imprison',min(t-19,18) if release else min(t,16))
    assert 870<l<r<1296 and a>90,(t,l,a,r,b)
    return im

if __name__=='__main__':
    args=argparse.ArgumentParser()
    args.add_argument('sheet',choices=('all','crown','collapse','rites'),nargs='?',default='all')
    args.add_argument('--proof',type=float)
    args.add_argument('--dest',type=type(out),default=out)
    p=args.parse_args()
    p.dest.mkdir(exist_ok=True,parents=True)
    if p.sheet in ('crown','all'):
        crown_sheet().save(p.dest/'王庭面具.png')
    for key,scene,draw,count,file in [('collapse',fall_stage,collapse,41,'机兵散架.gif'),
                                      ('rites',rite_stage,rites,75,'主教与皇后.gif')]:
        if p.sheet not in ('all',key):continue
        bg=scene()
        if p.proof is not None:
            draw(bg,p.proof).save(p.dest/(key+'-proof.png'))
        else:
            frames=[draw(bg,i/2) for i in range(count)]
            times=[680]+[60 if key=='collapse' else 50]*(count-2)+[1150 if key=='collapse' else 720]
            gif(p.dest/file,frames,times)
            del frames
