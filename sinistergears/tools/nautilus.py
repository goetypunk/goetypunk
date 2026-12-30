"""The Sun-Eater. A fossil spiral, toothed eclipse shutter and nine articulated
arms. Units in the rig are twice the dimensions used on the workbench.
"""
from pathlib import Path
import math, json, io
import numpy as np
from PIL import Image,ImageDraw
from math import sin,cos,pi,hypot,atan2,radians,degrees
import court, audition
from court import Rig,ASSETS,MODELS,SKINS,gear
from audition import span, SIDES, clip, change, ramp, combine
from horologist import hoop, plate
from court_preview import render,keypose
D='eclipse_nautilus'
OUT=Path(__file__).resolve().parents[1]/'gallery/沉日铸庭'
OUT.mkdir(exist_ok=True,parents=True)
tones={
'basalt':'050a10 0b151c 102128 192f33 304347 536467 859091',
'jade':'071015 0a1f22 133936 1f5147 387969 69a78b a0deaf',
'ash':'150f1a 2b2226 493d39 685e51 928272 b8a693 dfd3ba',
'helix':'251a21 473133 68503c 987949 c1a974 e1d092 fdf3c4',
'ore':'140d11 2b1915 512d1c 83462b ad6840 d79057 f7c783',
'viscera':'0e070f 210e1d 371524 581d30 8b3041 bc4e52 f58469',
'reef':'050b14 0c1031 181837 292744 43435d 686880 9795ae',
'chalk':'312323 533836 765446 996e50 c0966f e6c28a ffeabc',
}
court.ramps.update({k:ramp(v) for k,v in tones.items()})
paint0=court.paint
def paint(m,w,h,orn,face):
    im,g=paint0(m,w,h,orn,face)
    def dot(i,j,m,t,light=False):
        if not (0<=i<w and 0<=j<h):return
        c=court.ramps[m][min(6,max(0,int(t)))]
        im.putpixel((i,j),c)
        g.putpixel((i,j),c if light else (0,0,0,0))
    if m in ('chalk','ash','helix') and min(w,h)>5:
        for i in range(w):
            for j in range(h):
                a=(i*35+j*197+w*31+h*79)%109
                if a<3:dot(i,j,m,1 if a==0 else 5)
                if i>0 and i==round(3+.29*j+sin(j*.8)) and i<w//2 and j<h//2:dot(i,j,m,2)
    if orn=='strata' and face in ('front','back'):
        for j in range(h):
            for i in range(w):
                k=int(4*i/w+.21*sin(j*.46+i*.2)+j*.16)%4
                a=(i*1057+j*739)%47
                c=(4 if k in (0,2) else 3)+int(i<2)-int(i>=w-2)-int(j>h-3)-int(a<4)+int(a>42)
                if (i==0 or i==w-1) and j>1:c-=1
                dot(i,j,m,c)
    if orn=='rune' and face in ('front','back') and min(w,h)>4:
        mid=w//2
        for y in range(1,h-1):
            dot(mid,y,'basalt',0)
            if y>=h//2:dot(mid-1,y,'soul',3,True)
            if y<h//3+1:dot(mid-1+y%3,y,'helix',5)
        for t in (0,1,2):
            dot(mid-t,h//2-t,'soul',4,True)
            dot(mid+t,h//2-t,'soul',4,True)
    if orn in ('eye','lid_eye') and face=='front':
        # The pupil is carved through an amber vitreous iris. The outer
        # striations remain visible even after the second-phase palette change.
        for j in range(h):
            for i in range(w):
                x=(i+.5-w/2)/(w/2);y=(j+.5-h/2)/(h/2)
                r=(abs(x)**1.38+abs(y)**1.6)**.66
                a=atan2(y,x)
                if r>.98:dot(i,j,'viscera',1 if r>1.13 else 4);continue
                if r>.92:dot(i,j,'ember',2,True);continue
                pix=5+int(r<.52)-int(r>.7)-int(sin(a*17+r*1.5)>.54)-int(y<-.4)
                dot(i,j,'ember',pix,True)
                if abs(x)+.23*abs(y)<.235 and abs(y)<.81:dot(i,j,'pitch',0)
                if abs(x)<.04 and abs(y)<.26:dot(i,j,'soul',3,True)
                if (x+.28)**2+(y+.34)**2<.012 or (x-.32)**2+(y-.32)**2<.004:dot(i,j,'frost',6,True)
    if orn=='scale' and face in ('left','right','front','back') and min(w,h)>4:
        for i in range(1,w-1):
            y=int(h*.36+min(i,w-i-1)*.52)
            dot(i,y,m,1);dot(i,y+1,m,4)
        for i in (1,w-2):dot(i,1,'helix',4)
    if orn=='vents2' and face in ('left','right','front','back') and min(w,h)>3:
        for j in range(1,h-1,3):
            for i in range(1,w-1):
                dot(i,j,'basalt',0);dot(i,j+1,'ore',3)
    return im,g

def recolor(src,name,late,emit=False):
    colors=({
        'ember':'4e1311 912712 d94c12 f17a13 ffb720 ffe360 fff8c2',
        'soul':'051c23 053837 09594b 0b9a75 21d1a3 81ffce ebffdf',
        'frost':'232034 54446a ad7c61 e28d48 ffd16d fff1b6 fffdf9'
    } if not late else {
        'ember':'431322 761322 c0151d f22b1b ff611c ffa034 fff1ac',
        'soul':'44111e 831223 b01f3a d7392b ff772d ffd46c fff19e',
        'jade':'120d16 211521 331a25 54242a 843638 b85246 e17a5c',
        'basalt':'090812 17131c 201520 311c23 523039 735360 9e7375',
        'chalk':'2b191d 481b1f 763525 9b5235 ce8753 eeb478 ffe3bd',
        'viscera':'100611 27040f 520b14 941520 c12e29 e24328 ffa747',
        'frost':'361527 771828 c93b33 f24537 ffd16d fff1b6 fffdf9'
    })
    mapping={}
    for m,c in colors.items():mapping.update(zip(court.ramps[m],ramp(c)))
    result=src.copy()
    result.putdata([mapping.get(k,k) for k in (src.get_flattened_data() if hasattr(src,'get_flattened_data') else src.getdata())])
    return result

def half(v):return max(.5,round(v*2)/2)
def along(r,par,k,a,b,w,m,d=None,orn=''):
    span(r,par,k,a,b,half(w),m,half(d or w),orn)
    return k

def ammonite(r):
    # A spiral aperture with graduated fossil chambers rather than concentric
    # discs. Each cap is connected to its own hinge on the vertebral groove.
    j,b=r.joint,r.box
    x,y,z=5,53,-7
    base=j('whorl','mantle',(x,y,z),(0,0,-6))
    b(base,'basalt',x,y,z-4.1,17,17,6,'bolts')
    hoop(r,base,'bearing',x,y,z-3,10,16,5,4,'basalt')
    b(base,'reef',x,y,z-8.3,17,17,4,'vents2')
    gear(r,base,'balance',x,y,z-11,6,mat='ore')
    # thirty articulated chambers on an Archimedean spiral
    for i in range(31):
        a=-2.43-i*.306
        q=27.3-.756*i
        px,py=x+q*cos(a),y+q*sin(a)
        key='scale'+str(i)
        hinge=j(key,base,(px,py,z),(0,0,degrees(pi*.5-a)+5))
        w=half(q*.329+.35)
        thick=half(12.5-.226*i)
        depth=half(16-i*.31)
        b(hinge,'basalt',px,py,z,w+1,thick+.5,depth,'scale')
        b(hinge,'jade' if i%6 else 'ore',px,py+.15,z,w,thick-.5,depth+1,'strata')
        b(hinge,'ore',px-w*.31,py,z+.3,1 if i<20 else .5,thick,depth+1.5)
        b(hinge,'helix',px-w*.36,py+.35,z+.47,.5,thick-.5,depth+1.5)
        if i<23:
            b(hinge,'chalk',px,py+.7,z,half(w*.70),half(thick*.67),depth+2,'strata')
            b(hinge,'ash',px+w*.22,py+.5,z+.4,half(w*.46),half(thick*.7),depth+1.5,'strata')
            b(hinge,'helix',px,py+thick*.5,z,w-.5,1.5,depth+.5)
        b(hinge,'basalt',px,py-thick*.37,z+depth*.5+.85,w+.5,2,2)
        b(hinge,'soul',px,py-thick*.37,z+depth*.5+1.97,w,.5,.5)
        b(hinge,'ore',px,py-thick*.37,z-depth*.5-1,w,1.5,1)
        if i<20:
            # Outer rack teeth include four deliberately fractured towering spines.
            h= (6,3,2,4,2,2,8,2,3,2,5,2,3,2,6,2,3,2,4,2)[i]
            b(hinge,'basalt',px,py+thick*.5+1,z,half(w*.65),2,half(depth*.74))
            b(hinge,'jade',px,py+thick*.5+2,z,half(w*.56),2.5,half(depth*.69),'strata')
            b(hinge,'helix',px,py+thick*.5+3,z,half(w*.38),1,half(depth*.58))
            if h>3:
                b(hinge,'ash',px,py+thick*.5+2+h*.42,z,half(w*.36),h,5,'rune')
                b(hinge,'chalk',px+.3,py+thick*.5+3+h,z,1.5,2,3)
        if i%3==0 and i<23:
            b(hinge,'ore',px+.55,py+1,z+depth*.5+1.6,2.5,3.5,1)
            b(hinge,'soul',px+.55,py+1,z+depth*.5+2.2,1.5,1.5,.5)
    # A second lap is tilted towards the face, so it remains visible from
    # low viewpoints while covering the structural bulkhead.
    for i in range(13,31):
        a=-2.43-i*.306
        q=27.3-.756*i
        px,py=x+q*cos(a),y+q*sin(a)
        hinge='scale'+str(i)
        w=half(.343*q)
        lap=1.+(i-13)*.11
        b(hinge,'basalt',px,py-.2,z+6+lap,w+.5,6.5,4)
        b(hinge,'jade',px,py+.5,z+8+lap,w,4.5,1.5,'strata')
        b(hinge,'helix',px,py-2,z+9+lap,w+.5,1,.5)
        b(hinge,'chalk',px+w*.38,py+.5,z+9+lap,1,4,1,'strata')
        b(hinge,'soul',px,py-2.95,z+8.5+lap,w+.5,.5,1)
    z+=6
    cog=j('escapement',base,(x,y,z+6))
    for k in range(14):
        n=j('tooth'+str(k),cog,(x,y,z+6),(0,0,k*360/14))
        b(n,'ore',x,y+5.25,z+6,3,1,2.5)
        b(n,'helix',x,y+6.6,z+6,1.5,2.5,1.5)
        if not k%2:b(n,'basalt',x,y+3,z+6,1,4,2)
    b(base,'basalt',x,y,z+5.1,7,8,4)
    b(base,'basalt',x,y,z+7.5,6,7,1.5)
    b(base,'ember',x,y,z+8.45,4.5,5.5,1,'eye')
    z-=6
    # Windward half carries two ragged outsized vertebral crescents.
    for a0,series in enumerate([
        [(-11,44,-4),(-23,52,-4),(-29,65,-3),(-26,76,-2),(-21,82,-1)],
        [(-14,37,-7),(-28,44,-6),(-34,55,-6),(-33,64,-6)],
    ]):
        k=j('horn'+str(a0),base,series[0])
        for a,(p,q) in enumerate(zip(series,series[1:])):
            w=6-1.42*a
            along(r,k,'carved%d_%d'%(a0,a),p,q,w,'ash' if a<2 else 'chalk',w*1.17,'rune' if a==1 else 'strata')
            if a<3:
                b(k,'ore',*p,half(w+1),3,half(w+1))
                b(k,'helix',p[0],p[1]+1,p[2],half(w+1.5),1,half(w+1.5))
    # Reverse side has a cast annular plate with four bolted keeps.
    hoop(r,base,'backrail',x,y,z-9,15,20,2,2,'ore')
    for i in range(8):
        k=j('flange'+str(i),base,(x,y,z),(0,0,i*45))
        b(k,'basalt',x,y+11,z-8,3,12,2,'vents2')
        b(k,'helix',x,y+15,z-9.5,1.5,1.5,2)
        b(k,'soul',x,y+9.7,z-9.2,1,4,1)

def visage(r):
    # The lens hangs below, offset to the aperture of the shell. Its jaws
    # are divided into a fossil upper beak, two opercula and eight metal teeth.
    b,j=r.box,r.joint
    x,y,z=-4,38,12
    a=j('skull','mantle',(x,y,6),(0,0,-6))
    b(a,'basalt',x,y,6,24,20,16,'strata')
    b(a,'jade',x,y+3,10,19,21,10,'strata')
    b(a,'viscera',x,y-2,14,16,19,6,'strata')
    # A stained iris and narrow vertical slit, within an apertured iris gear.
    orb=j('gaze',a,(x,y,16))
    b(orb,'ember',x,y,17.4,11,14,3,'eye')
    b(orb,'ember',x,y,17.9,10,13,2.5,'eye')
    hoop(r,a,'bezel',x,y,17,9,16,2,4,'ore')
    halo=j('ratchet',a,(x,y,17))
    for k in range(16):
        n=j('jawtooth'+str(k),halo,(x,y,17),(0,0,k*22.5))
        b(n,'basalt',x,y+7.86,17.9,3.5,2,2.5)
        b(n,'helix',x,y+8.8,18.9,1.5,2.5,1.5)
        if k%2==0:b(n,'soul',x,y+8.2,19.8,1,1,.5)
    b(a,'basalt',x,y+10.5,15,12,4,9,'rune')
    # Crest, sacrificial pins and a broken set of carved tusks.
    for s,k in SIDES:
        lid=j('lid'+k,a,(x+s*8.5,y,16))
        plate(r,lid,'cheek'+k,x+s*8.4,y-2,19,4.5,12,4,-s*12,'chalk','strata')
        plate(r,lid,'brow'+k,x+s*5.9,y+6.6,20,9,4,4,s*19,'ash','rune')
        plate(r,lid,'browband'+k,x+s*5.9,y+8.35,20.2,10,1,4,s*19,'helix')
        plate(r,lid,'eyelid'+k,x+s*4.8,y+5.25,21,8.5,2,2.5,s*24,'basalt','strata')
        plate(r,lid,'eyeplate'+k,x+s*5.8,y-6,19.8,7.5,3.5,3,-s*28,'jade','strata')
        b(lid,'helix',x+s*8.5,y,21.1,3.5,3.5,1,'bolts')
        b(lid,'basalt',x+s*8.5,y,21.9,2,2,.5)
        b(lid,'soul',x+s*8.5,y,22.26,1,1,.5)
        tusk=j('fang'+k,a,(x+s*9,y-4,17))
        along(r,tusk,'fangupper'+k,(x+s*9,y-4,18),(x+s*8,y-13,19),3.7,'ash',4.4,'strata')
        along(r,tusk,'fanglower'+k,(x+s*8,y-12,19),(x+s*4.6,y-19,21),2.6,'chalk',3.3,'strata')
        along(r,tusk,'fangpoint'+k,(x+s*4.6,y-18,21),(x+s*2.7,y-20,21.8),1.25,'helix',1.8)
        b(tusk,'ore',x+s*8.8,y-9,19.1,4.5,2,5)
        b(tusk,'helix',x+s*8.8,y-10,19.1,4,1,5.5)
        antenna=j('ear'+k,a,(x+s*8,y+7,7),(0,0,49 if s>0 else 0))
        along(r,antenna,'pin'+k,(x+s*8,y+7,9),(x+s*14,y+16,6),3.6,'jade',4,'rune')
        along(r,antenna,'pinTip'+k,(x+s*14,y+16,6),(x+s*17,y+18+(s<0)*5,7),2,'helix',2.4)
        b(antenna,'ore',x+s*14,y+16,6,4,2,4)
        b(antenna,'soul',x+s*14,y+15,8.15,2,1.5,.5)
        # Inner row stays hidden under the fossil lids until the eye opens.
        for i in range(3):
            along(r,a,'incisor'+k+str(i),(x+s*(5.3+i*.3),y-6+i*4,17.8),
                  (x+s*(3.25+i*.27),y-7+i*4,19.6),1,'chalk',1)
        for i in (0,1):
            b(a,'ember',x+s*(9+1.5*i),y+1+4*i,15,3.5,3.5,3,'lid_eye')
        for q in range(3):
            fin=j('fin'+k+str(q),a,(x+s*10,39-q*3,9),(0,s*-17,s*(-27+21*q)))
            b(fin,'jade',x+s*13.4,40-q*3,9,7,3.5,6,'strata')
            b(fin,'helix',x+s*16.8,40-q*3,9,1.5,3.5,6)
            b(fin,'basalt',x+s*18.6,40-q*3,9,2.5,2,4)
            b(fin,'soul',x+s*19.9,40-q*3,9,1.5,1.5,2)
    crown=j('seal',a,(x,y+12,14))
    plate(r,crown,'sealeye',x,y+10.7,20.3,4,4,3,45,'helix')
    plate(r,crown,'sealpit',x,y+10.7,22,3,3,1,45,'basalt')
    plate(r,crown,'sealjewel',x,y+10.7,22.9,1.5,1.5,1,45,'soul')
    b(crown,'ash',x,y+14,16,5.5,5,5,'rune')
    b(crown,'helix',x,y+17.6,16,2.5,4,3)
    b(crown,'jade',x,y+20.4,16,1,2.5,2)
    beak=j('beak',a,(x,y-9,15))
    b(beak,'basalt',x,y-10.5,16,10,6,6,'vents2')
    b(beak,'ore',x,y-12,18,8,2,5)
    for i in range(4):
        b(beak,'chalk' if i%2 else 'ash',x,y-12-i*1.7,18.5+i*.86,7-1.5*i,2,4-i*.5,'strata')

def cable(r,par,key,path,sizes,mode):
    # Each hinge is neutral in world space. A rotated child spans its two
    # bushings. All downstream pivots follow the actual physical joint.
    b,j=r.box,r.joint
    for i,(p,q) in enumerate(zip(path,path[1:])):
        n=key+str(i)
        par=j(n,par,p)
        w=half(sizes[i])
        mid=np.add(p,q)*.5
        length=half(np.linalg.norm(np.subtract(q,p)))
        m='basalt' if mode=='jaw' else 'viscera' if mode=='tongue' else 'reef'
        bone=along(r,par,'tube'+n,p,q,w,m,w,'strata')
        if mode=='jaw' or w>=4:
            b(bone,'jade' if mode!='tongue' else 'ash',*mid,w+.5,half(length*.61),w+1,'scale')
            b(bone,'ore',mid[0],mid[1]+length*.31,mid[2],w+1,1.5,w+1)
            b(bone,'helix',mid[0],mid[1]+length*.42,mid[2],w+1,.5,w+1)
            b(bone,'basalt',mid[0],mid[1],mid[2]+w*.5+.51,half(w*.45),half(length*.52),1,'rune')
            b(bone,'soul' if mode!='tongue' else 'ember',mid[0],mid[1],mid[2]+w*.5+1.12,1,half(length*.4),.5)
        else:
            b(bone,'ore' if i%2 else 'helix',*mid,w+.5,half(length*.36),w+.5)
        b(par,'basalt' if mode=='jaw' else 'viscera',*p,w+.5,w+.5,w+.5,'strata')
        if mode=='jaw':
            b(par,'ore',*p,w+1.5,w-1,w+1,'vents2')
            if i in (1,3):
                gear(r,par,'joint'+n,p[0],p[1],p[2]+w*.5+1,3.5 if i==1 else 3,mat='helix')
            else:
                b(par,'helix',p[0],p[1],p[2]+w*.5+.5,half(w*.5),half(w*.5),1)
                b(par,'basalt',p[0],p[1],p[2]+w*.5+1.2,1.5,1.5,1)
    return par

def arms(r):
    j,b=r.joint,r.box
    for s,k in SIDES:
        # The two main fossil pincers hang from opposed worm drives.
        path=[(s*10,33,1),(s*20,28,2),(s*28,22,6),(s*36,25,10),
              (s*42,34,11),(s*(43+(s<0)*3),40+(s>0)*9,13)]
        an=cable(r,'mantle','jaw'+k,path,[8,7,6,5,4.5],'jaw')
        px,py,pz=path[-1]
        f=j('hook'+k,an,path[-1])
        mid=(px-s*4,py+8,pz+1)
        tip=(px-s*9,py+12,pz+3)
        along(r,f,'hookA'+k,path[-1],mid,4,'ash',5,'strata')
        along(r,f,'hookB'+k,mid,tip,2.5,'chalk',3.5,'strata')
        along(r,f,'hookC'+k,tip,(px-s*12,py+13,pz+4),1.2,'helix',2)
        b(f,'ore',px,py,pz,6,3,6)
        b(f,'helix',px,py+1,pz,5.5,1.5,6.5)
        along(r,f,'spur'+k,(px,py,pz),(px-s*7,py+4,pz),2.3,'chalk',2)
        b(f,'soul',px,py,pz+3,2,1.5,1)
        # An asymmetric worm housing and hanging weighted chains.
        if s>0:
            b('jawL2','basalt',s*28,22,6,9,10,9,'vents2')
            b('jawL2','ore',s*28,22,10.5,7,8,2,'strata')
            gear(r,'jawL2','spindle',s*28,22,12.1,4,mat='helix')
            for i in (0,1):
                key='plumb'+str(i)
                coord=27+i*5
                pivot=j(key,'jawL2',(coord,20,8))
                for m in range(4+i):
                    b(pivot,'ore' if m%2 else 'helix',coord,18-m*2,8,1 if m%2 else 1.5,2.5,1.5 if m%2 else .5)
                for t,v in enumerate(['basalt','ore','ember','helix']):
                    b(pivot,v,coord,10-i*2-t,8,3-.5*t,1,3-.5*t)
        # Rear balancing arms spread into a C silhouette, articulate under the valve.
        path=[(s*10,32,-4),(s*18,24,-6),(s*22,14,-4),(s*29,9,-2),
              (s*35,12,0),(s*36,17,2),(s*32,19,4)]
        end=cable(r,'mantle','rear'+k,path,[6,5.5,5,4,3,2],'cable')
        along(r,end,'rearTooth'+k,path[-1],(s*30,16,4.5),1.4,'chalk',1.6)
        # Two bent feeding tentacles with exposed muscle between brass cuffs.
        path=[(s*8-2,28,7),(s*13-2,21,11),(s*18-1,15,13),(s*19,9,14),
              (s*14,5,16),(s*10,7,17),(s*11,12,18)]
        end=cable(r,'mantle','curl'+k,path,[5,4.5,4,3.5,2.5,2],'tongue')
        b(end,'ember',*path[-1],2,2.5,2,'lid_eye')
        path=[(s*5-3,26,10),(s*5-4,19,12),(s*4-4,11,12),(s*6-3,5,11),(s*9,3,10)]
        end=cable(r,'mantle','root'+k,path,[4.5,3.5,3,2.5],'cable')
        b(end,'chalk',*path[-1],3,1.5,2)
        for index in range(3):
            x=s*(10.3+index*2)
            along(r,'mantle','rib'+k+str(index),(x,24+index*2,1),(x+s*4,33+index*2,2),1.6,'helix',2.6)
    path=[(-3,24,14),(-3,18,16),(0,13,19),(3,9,21),(3,5,21),(0,3.1,21),(-3.2,4.6,21)]
    end=cable(r,'mantle','taste',path,[4,3.5,3,2.5,2,1.5],'tongue')
    along(r,end,'needle',path[-1],(-4,7.5,21),1,'helix')

def build():
    r=Rig(D)
    j,b=r.joint,r.box
    j('mantle','body',(0,35,0))
    b('mantle','basalt',0,33,0,24,19,20,'vents2')
    b('mantle','viscera',0,28,1,19,12,18,'strata')
    b('mantle','jade',0,36,-9,21,16,9,'strata')
    gear(r,'mantle','drive',0,30,-15,6,mat='helix')
    for s,k in SIDES:
        x=10*s
        b('mantle','ore',x,33,-7,4.5,12,8,'rune')
        b('mantle','helix',x,27,-7,5.5,2,9)
        b('mantle','basalt',x,24,-7,4,4,7,'vents2')
        b('mantle','soul',x,23,-7,4,1,8)
    ammonite(r);visage(r);arms(r)
    return r

def cracked():
    p={'whorl':[-6,-7,11,3,-2,2],'skull':[-5,4,10,1,1,-2],
       'beak':[36,0,9,0,5,-1],'seal':[-18,4,23,1,-4,-1],
       'horn0':[8,7,-17],'horn1':[-6,11,-21]}
    for s,k in SIDES:
        p['lid'+k]=[4,-s*44,s*23,s*5,-3,-1]
        p['ear'+k]=[4,s*6,s*17]
        p['fang'+k]=[-10,s*13,-s*24,s*3,0,-1]
        for i in range(3):p['fin'+k+str(i)]=[-8,-s*18,s*(i-1)*21,s*4,0,0]
    for i in range(16):
        a=-2.43-i*.306
        q=(1.1+sin(i*.79)**2*2.7)*(1-.32*i/15)
        p['scale'+str(i)]=[(-1)**i*(6+i*.8),-5*(i%3-1),(-1)**i*5,2*q*cos(a),-2*q*sin(a),(-1)**i*2]
    return p

def save():
    prev=audition.recolor,audition.skin
    audition.recolor=recolor
    audition.skin=paint
    try:audition.export(build(),moves(),cracked())
    finally:audition.recolor,audition.skin=prev

def preview(s=3):
    for late in (0,1):
        for label,az,el in [('f',0,2),('q',-19,7),('b',148,10)]:
            pose=cracked() if late else {}
            render(D,az,el,pose=pose,damage=late,S=s,ao=True).save(OUT/f'D{late}{label}.png')

def pose(torso=(0,0,0),eye=(0,0,0),jaw=(0,0,0,0),asym=0,gape=0,spin=0,coil=0):
    # Hinges reach forward in sequence. Both pincer tips remain attached to
    # a chain of five pivots. The copper vanes take up the return stroke.
    p={'mantle':list(torso),'skull':list(eye),'whorl':[-.34*torso[0],-.48*torso[1],spin],
       'beak':[.62*gape,0,0,0,gape*.095,0],'ratchet':[0,0,-spin*2.7],
       'balance':[0,0,spin*2],'drive':[0,0,-spin*1.6],'escapement':[0,0,spin*3.2]}
    yaw,pitch,lift,claw=jaw
    for s,k in SIDES:
        f=1+s*asym
        for index,(a,b,c) in enumerate([(0,.64,.69),(.18,.24,.18),(.35,.14,.12),(.37,0,-.08),(.10,-.1,-.13)]):
            p['jaw'+k+str(index)]=[pitch*a*f,s*yaw*b*f,-s*lift*c*f]
        p['jaw'+k+'0'][0]+=pitch*.55
        p['hook'+k]=[claw*.8,-s*claw*.68,-s*claw*.38]
        p['jointjaw'+k+'1']=[0,0,-s*lift*1.3*f]
        p['jointjaw'+k+'3']=[0,0,s*claw*1.4]
        p['lid'+k]=[-.2*gape,-.38*gape*s,s*gape*.15,s*gape*.06,-gape*.05,0]
        p['fang'+k]=[-.42*gape,s*.26*gape,-.71*s*gape]
        for m in range(3):p['fin'+k+str(m)]=[-.26*gape,-s*.43*gape,s*(m-1)*gape*.52]
        p['rear'+k+'0']=[-torso[0]*.53,s*coil*.48,-s*coil*.62]
        p['rear'+k+'2']=[-torso[0]*.16,s*coil*.29,s*coil*.15]
        p['curl'+k+'0']=[-torso[0]*.37-coil*.34,s*coil*.22,s*coil*.42]
        p['curl'+k+'3']=[-coil*.31,s*coil*.42,-s*coil*.7]
        p['root'+k+'0']=[-torso[0]*.45,0,s*coil*.24]
    p['taste0']=[-coil*.6,coil*.1,coil*.33]
    p['taste3']=[coil*.7,0,-coil*.47]
    p['spindle']=[0,0,claw*2.2]
    for i in range(2):p['plumb'+str(i)]=[-pitch*.91,-yaw*.7,lift*.76]
    return p

def moves():
    # Normalised strikes reach the first contact on frame 24. Sync code maps
    # them to the individual server warnings. Hits and feedback stay lockstep.
    p=pose
    rise=p((-5,-5,-3,0,-6,2),(4,6,6),(-8,-9,12,22),.15,12,4,8)
    wings=p((-10,-7,4,0,-11,5),(13,8,-9),(-9,-5,32,31),-.13,26,-11,19)
    shut=p((13,2,1,0,-4,-9),(-4,-2,7),(71,25,-2,21),-.03,-2,6,4)
    fall=p((14,1,-1,0,-4,-11),(-6,0,-3),(76,26,-4,21),-.03,-3,9,3)
    split=p((3,0,0,0,-4,-1),(6,-3,-5),(45,19,-3,-3),.06,5,4,6)
    back=p((-12,2,-1,0,-8,2),(12,-4,-5),(-57,-2,-4,-12),.03,9,-14,4)
    brace=p((-5,0,2,0,-5,4),(1,0,-12),(11,-6,8,7),.12,12,6,13)
    aim=p((-6,0,0,0,-5,6),(17,0,2),(26,4,8,12),.44,28,-9,16)
    fire=p((7,0,2,0,-4,-5),(7,0,-5),(24,16,-7,9),.51,33,12,4)
    recoil=p((-4,1,-1,0,-3,1),(3,-1,1),(14,7,5,12),.38,15,7,7)
    curl=p((2,-4,9,0,-5,0),(6,2,-16),(-1,4,5,11),.5,12,15,12)
    om=p((-7,12,12,0,-9,1),(12,-7,-13),(14,5,15,25),.59,14,-28,18)
    gyro=p((9,-13,-5,0,-4,-6),(-6,12,6),(28,13,3,7),-.64,32,26,17)
    spin=p((6,-17,-8,0,-4,-5),(-6,13,8),(33,11,7,5),-.7,25,32,9)
    tuck=p((8,0,1,0,-2,2),(6,3,-4),(20,-6,11,6),.07,8,6,5)
    hail=p((-9,0,0,0,-18,2),(11,0,7),(4,-28,39,33),0,26,-6,31)
    seize=p((15,1,-2,0,-6,-7),(12,0,-6),(33,27,-6,36),-.06,34,11,10)
    down=p((16,1,1,0,-5,-6),(10,0,-3),(35,28,-5,32),-.03,26,13,9)
    salute=p((1,1,-2,0,-3,0),(10,6,-6),(3,-7,13,9),-.9,4,4,6)
    point=p((4,-3,2,0,-2,-1),(14,0,9),(24,7,4,5),-.86,7,9,11)
    crack=p((-10,-7,-8,0,-10,1),(12,11,13),(-4,0,19,-6),.47,28,-17,12)
    sink=p((15,0,16,0,-5,1),(-9,5,-11),(8,0,6,6),-.54,26,19,12)
    shards={'mantle':[28,0,19,0,14,-1],'taste0':[-16,22,-14,5,-25,-6],'whorl':[-15,-24,24,16,0,22],
            'skull':[3,16,-33,-10,-3,-16],'drive':[40,22,14,-14,-2,20],
            'seal':[36,20,-45,15,-16,-11],'spindle':[-14,45,66,8,-21,-21]}
    for s,k in SIDES:
        shards['jaw'+k+'0']=[-16,9,-14*s,s*15,-8-s*17,s*6]
        shards['lid'+k]=[43,s*30,s*65,s*16,-12,-14]
        shards['jaw'+k+'3']=[23,6,27*s,s*9,-11,10]
        shards['curl'+k+'0']=[30,-20*s,6,s*17,-24,0]
        shards['rear'+k+'0']=[-8,s*4,-12*s,s*15,-14,4]
        shards['root'+k+'0']=[-24,3*s,5*s,s*10,-22,4]
    for i in range(0,22):
        a=-2.43-i*.306
        dx=27*cos(a);dy=-33*sin(a)
        shards['scale'+str(i)]=[i%3*21,38*(-1)**i,23+i,dx,dy,-15+i*1.8]
    return {
     'change':change(cracked()),
     'court':clip([(0,{}),(7,salute),(13,point),(17,point),(28,{})]),
     'strike1':clip([(0,{}),(9,rise),(16,wings),(20,wings),(24,shut),(26,fall),(30,split),(36,{})]),
     'strike2':clip([(0,{}),(9,brace),(18,aim),(22,aim),(24,fire),(26,fire),(31,recoil),(36,{})]),
     'strike3':clip([(0,{}),(7,curl),(15,om),(19,om),(24,gyro),(26,spin),(32,curl),(36,{})]),
     'strike4':clip([(0,{}),(7,tuck),(16,hail),(21,hail),(24,seize),(26,down),(31,split),(36,{})]),
     'reverse':clip([(0,{}),(11,rise),(17,rise),(24,back),(26,back),(36,{})]),
     'fall':clip([(0,{}),(6,crack),(9,crack),(13,sink),(20,shards)],True)
    }

def crest():
    pic=Image.new('RGBA',(128,128))
    d=ImageDraw.Draw(pic)
    c=(63.5,63.5)
    for i in range(20):
        def p(radius,step):return(64+round(radius*cos(pi*step*.1)),64+round(radius*sin(pi*step*.1)))
        d.polygon([p(49,i-.38),p(58,i-.27),p(58,i+.27),p(49,i+.38)],'#855331',outline='#edbc6c')
    for radius,color in [(51,'#1a1321'),(48,'#d7a065'),(45,'#774435'),(43,'#183532'),(37,'#0e1e21')]:
        d.ellipse((64-radius,64-radius,64+radius,64+radius),fill=color)
    pts=[]
    for i in range(166):
        t=i*.063
        r=44-i*.192
        pts.append((64+cos(t+2.6)*r,64+sin(t+2.6)*r))
    d.line(pts,'#60d7b3',3)
    for i in range(0,len(pts),8):
        x,y=pts[i];a=atan2(y-64,x-64)
        d.line((x+1.5*cos(a),y+1.5*sin(a),x+6*cos(a),y+6*sin(a)),'#fff2c4',2)
    d.polygon([(43,64),(64,52),(85,64),(64,76)],fill='#ffc25b',outline='#ffffbc')
    d.polygon([(64,54),(68,64),(64,74),(60,64)],fill='#221622')
    d.point((65,61),fill='#ffffff')
    pic.save(ASSETS/'textures/gui/gambit/nautilus.png')

if __name__=='__main__':
    save();crest();preview(3)
