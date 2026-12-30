"""The Counterking. An inverted effigy, armillary heart and a walking
orrery. Native rig source. Author units use 16 per world block and +Y up."""
import math, json, numpy as np
from pathlib import Path
from math import sin,cos,pi,sqrt,hypot,atan2,radians,degrees
from PIL import Image,ImageDraw
import court, audition
from court import Rig,ASSETS,MODELS,SKINS,gear
from audition import span, SIDES, clip, change, ramp, combine
from horologist import hoop, plate
from court_preview import render,keypose
from nautilus import OUT,half,along
E='counterking'

# A cobalt funerary glaze, smoked ivory and hammered electrum. Warm ink is
# deliberately retained in recesses of the cold enamel.
palette={
'oxide':'0a0c15 121726 212735 354051 586375 889aa0 bdccbd',
'lapis':'080c17 10182c 182847 263d69 3d6091 709cbc a0cfdf',
'umber':'100915 201420 40262d 654537 8d5940 ba8153 ddb27b',
'antique':'25151b 49312a 755137 a47847 cd9f5d e6c679 fbf1bb',
'shroud':'070b18 130e21 261a31 392744 5c425e 875570 c1878b',
'ivory':'30202a 573f43 886659 b08c71 d3b494 ebdbbe fff4dd',
'obsidian':'040710 090e1b 101420 181c29 2c3143 494c61 76768a',
'vein':'100917 25122c 3e2036 632c48 96405a cc6470 fa9888',
'cinder':'17191b 263230 40504b 526d60 719383 98b59a cce0a7',
}
court.ramps.update({k:ramp(v) for k,v in palette.items()})
paint0=court.paint
def paint(m,w,h,orn,face):
    im,g=paint0(m,w,h,'' if orn=='shard' else orn,face)
    def dot(i,j,mat,idx,emit=False):
        if not (0<=i<w and 0<=j<h):return
        c=court.ramps[mat][min(6,max(0,int(idx)))]
        im.putpixel((i,j),c)
        g.putpixel((i,j),c if emit else (0,0,0,0))
    def stroke(pts,m,t,shine=False):
        for (x,y),(a,b) in zip(pts,pts[1:]):
            n=max(abs(a-x),abs(b-y),1)
            for i in range(n+1):dot(round(x+(a-x)*i/n),round(y+(b-y)*i/n),m,t,shine)
    if m in ('ivory','antique','oxide','lapis') and min(w,h)>5:
        for i in range(1,w-1):
            for j in range(1,h-1):
                a=(i*3057+j*331+w*37+h*17)%137
                if a<3:dot(i,j,m,1 if a==0 else 5)
    if orn in ('cryptoglyph','lintel','claw') and face in ('front','back','left','right') and w>=5:
        for i in range(2,h-2):
            x=round(w*.5)
            if i%7 not in (2,4):dot(x,i,'obsidian',0)
            if i%7 in (2,3,4):
                t=abs(i%7-3)
                for s in (-1,1):dot(x+s*t,i,'antique',5 if i%7!=4 else 3)
            if i%7==3:dot(x,i,'soul',4,True)
            if w>=9:
                for s in (-1,1):
                    dot(x+s*3,i,m,2)
                    if i%11==3:dot(x+s*3,i,'antique',3)
    if orn in ('tessera','drape') and face in ('front','back','left','right'):
        for j in range(1,h-1):
            for i in range(1,w-1):
                a=(5*i//w+2*j//h)%5
                t=3+(a in (0,1))-(a in (3,4))+(j<h*.23)-(j>h*.87)
                dot(i,j,m,t)
                x=min(i,w-i-1)
                if x==1 and w>6:dot(i,j,'antique',4 if j%8 in (1,2) else 2)
                if h-j-3==x and j>h//2:dot(i,j,'antique',5)
                if h-j-5==x and j>h//2:dot(i,j,'antique',3)
    if orn=='edge' and face in ('front','back'):
        for j in range(h):
            for i in range(w):
                t=(i+j//11)%6
                dot(i,j,m,2+int(t<3)+int(t<2)+int(i==0)-int(i>=w-2))
        if w>5:
            x=w//2
            for y in range(h):
                dot(x,y,'obsidian',1)
                if y%12<8:dot(x+1,y,'soul',4,True)
                if y%12 in (1,5,9):
                    dot(x-1,y,'antique',4);dot(x+2,y,'antique',4)
    if orn in ('marrow','temples','shard','weeping','jawline','brow') and face in ('front','left','right'):
        for j in range(h):
            for i in range(w):
                rim=min(i,w-1-i)
                level=4+int(rim>=w*.23)+int(j<h*.18)-int(i==w-1)-int(j>h*.78)
                if i==0:level-=1
                if (i*149+j*173)%79<3:level-=1
                dot(i,j,m,level)
        if orn=='weeping':
            x=int(w*.38)
            stroke([(x,0),(x,2),(x+1,3),(x+1,max(3,h-2))],'obsidian',2)
            stroke([(x-1,0),(x-1,2),(x,3),(x,h-4)],'antique',4)
        if orn=='shard':
            stroke([(0,2),(2,3),(3,2),(4,6),(w-2,h-2)],'obsidian',1)
        if orn=='temples':
            stroke([(int(w*.34),0),(int(w*.34),3),(int(w*.64),5),(int(w*.52),h-1)],'umber',2)
        if orn=='brow' and w>6:
            stroke([(1,h-2),(w-3,h-2),(w-1,h-4)],'antique',3)
    return im,g

def recolor(src,name,late,emit=False):
    colors=({
        'soul':'062039 104262 1a77a4 35b9de 58ebff c1fdff fffff7',
        'ember':'4a1321 701d23 b74f24 f28626 ffc857 ffe996 fffbc9',
        'frost':'110a2b 482b66 79539b b77cdc d7b8f5 fdebfa ffffff'
    } if not late else {
        'soul':'400e21 851d39 c22646 f44352 ff8261 ffd68a fff3ce',
        'ember':'3b0818 83122b c82238 f33a31 ff6443 ffc74f fffff2',
        'lapis':'0b0917 180e23 311332 561e41 833254 b64b66 f49986',
        'shroud':'0c0914 1a101a 32121f 5a1731 85213a a23948 f38469',
        'antique':'301923 5a2a27 884428 b0632d e29541 ffc760 ffeea0',
        'ivory':'281020 452131 683236 995139 bf8658 e2be93 ffecd5',
        'cinder':'130d17 241321 361528 542235 822e45 b15759 e89072',
        'frost':'250c32 532953 a03972 f45589 ff8b92 ffd69d ffffff'
    })
    matrix={}
    for m,c in colors.items():matrix.update(zip(court.ramps[m],ramp(c)))
    result=src.copy()
    result.putdata([matrix.get(k,k) for k in (src.get_flattened_data() if hasattr(src,'get_flattened_data') else src.getdata())])
    return result

def mount(r,bone,key,x,y,z,size,metal='antique',jewel='soul'):
    w=half(size)
    plate(r,bone,key+'A',x,y,z,w,w,1.5,45,'obsidian')
    plate(r,bone,key+'B',x,y,z+.9,w-1,w-1,1,45,metal)
    plate(r,bone,key+'C',x,y,z+1.6,max(1,w-2.5),max(1,w-2.5),1,45,jewel)
def spoke(r,par,key,src,dst,w,armor='lapis',piston=True):
    a=np.array(src);b=np.array(dst)
    n=half(np.linalg.norm(b-a))
    mid=(a+b)*.5
    k=along(r,par,key,a,b,w,'obsidian',w,'bolts')
    def cover(m,u,length,lug,wide=0,orn=''):
        r.box(k,m,mid[0],mid[1]+u*n,mid[2],half(w+lug),half(n*length),half(w+lug+wide),orn)
    cover(armor,-.14,.58,1,1,'tessera')
    cover('antique',-.39,.14,1.5,1)
    cover('antique',.15,.095,1.5,1)
    cover('umber',.24,.15,.5,1,'vents')
    if piston:
        r.box(k,'ivory',mid[0],mid[1]+n*.36,mid[2],half(w*.72),half(n*.23),half(w+.5))
        r.box(k,'antique',mid[0],mid[1]+n*.43,mid[2],half(w+.5),1,half(w+1))
        r.box(k,'soul',mid[0],mid[1]+n*.32,mid[2]+w/2+.5,1,half(n*.14),.5)
    return k

# The six feet form two alternating tripods. Narrow lower shanks end in
# gold surveyor's points rather than horse shoes.
def procession(r):
    j,b=r.joint,r.box
    keel=j('keel','body',(0,20,0))
    b(keel,'obsidian',0,19,-2,19,10,19,'bolts')
    b(keel,'umber',0,16,-2,21,4,19,'vents')
    b(keel,'lapis',0,19.5,-1,22,6,16,'tessera')
    b(keel,'antique',0,22,-1,23,1.5,17)
    b(keel,'antique',0,16.3,-1,21,1,17)
    b(keel,'oxide',0,15,-9,16,6,9)
    b(keel,'obsidian',0,15,-11,14,9,10,'bolts')
    gear(r,keel,'differential',0,16,-16,6,mat='antique')
    b(keel,'lapis',0,21,-8,14,4,13,'tessera')
    mount(r,keel,'keystone',0,18.3,9.3,6)
    for s,k in SIDES:
        # front, middle, rear leg paths in their rest configuration
        for n,(depth,y,reach,pz,tx,ty,tz,ax,az,cx,cz) in enumerate((
            (6,39,23,15,14,13,27,19,32,17,36),
            (-1,34,32,1,44,14,4,50,5,47,10),
            (-8,30,22,-18,29,11,-22,35,-27,31,-31))):
            a=(s*9,31,depth);p=(s*reach,y,pz);q=(s*tx,ty,tz)
            hock=(s*ax,6.6,az);tip=(s*cx,1.45,cz)
            key=k+str(n);main='leg'+key;hinge='knee'+key;ank='ankle'+key
            j(main,keel,a);j(hinge,main,p);j(ank,hinge,q)
            b(main,'antique',*a,6,6,6)
            b(main,'obsidian',s*10,31.3,depth,6,5,7,'bolts')
            spoke(r,main,'femur'+key,a,p,4.5,'lapis')
            aa=np.array(a);pp=np.array(p);qq=np.array(q);hh=np.array(hock)
            along(r,main,'strut'+key,aa+[s,3,0],pp+[0,2,0],1.5,'antique')
            along(r,main,'lead'+key,aa+[0,-2,2],pp+[0,-2,2],.5,'soul')
            # An arched knee shell, exposed wheel and two opposed cylinders.
            b(hinge,'obsidian',*p,8,7.5,8,'bolts')
            b(hinge,'antique',s*reach,y+1,pz,8.5,5,7)
            b(hinge,'lapis',s*reach,y+2,pz,7.5,5,8,'tessera')
            b(hinge,'antique',s*reach,y+4.5,pz,5,1,6)
            plate(r,hinge,'barb'+key,s*(reach+1),y+5.73,pz,2.5,5.5,3,s*(29 if n==0 else 51),'ivory')
            if n==0 or n==1:gear(r,hinge,'lift'+key,s*reach,y,pz+4.8,4,mat='antique')
            else:mount(r,hinge,'pivot'+key,s*reach,y,pz+4.3,5)
            shin=spoke(r,hinge,'shin'+key,p,q,4,'oxide')
            mid=(pp+qq)*.5
            z0=mid[2]
            b(shin,'antique',mid[0],mid[1]-.5,z0+3.12,2.5,12,1,'cryptoglyph')
            b(shin,'ivory',mid[0]+s*1.6,mid[1]+1.5,z0+1.5,1.5,13,1.5)
            along(r,hinge,'ram'+key,pp+[-s*3,0,-2],qq+[-s*3,0,-2],1.5,'antique')
            # Stepped fossil scales taper into the ankle. Their width falls
            # off quickly so the knee reads as the heavy end of each leg.
            for f in range(3):
                w=7-f*1.5
                pivot=pp+(qq-pp)*(.23+.14*f)
                node=j('guard'+key+'q'+str(f),hinge,tuple(pivot),(-8 if n==0 else 4,0,s*(19 if n==0 else -28)))
                b(node,'lapis' if f==1 else 'oxide',pivot[0]+s*1.2,pivot[1],pivot[2]+2.5,w,5,3.5,'tessera')
                b(node,'ivory',pivot[0]+s*1.2,pivot[1]-1.8,pivot[2]+2.74,w+.5,1.5,4)
                b(node,'antique',pivot[0]+s*1.2,pivot[1]-.6,pivot[2]+4.37,1.5,1.5,1)
            b(ank,'obsidian',*q,5.5,5.5,5.5,'bolts')
            b(ank,'antique',q[0],q[1]-.13,q[2]+.1,6,3,5)
            mount(r,ank,'hockpin'+key,q[0],q[1],q[2]+2.9,3.5)
            # The final two links hook around the contact point. A shorter
            # spur floats behind the load-bearing edge.
            spoke(r,ank,'hock'+key,q,hock,3,'lapis',False)
            along(r,ank,'arctendon'+key,qq+[-s*1.5,2,-1],hh+[-s*1.5,1,-1],1,'antique')
            b(ank,'oxide',*hock,4,4,4)
            b(ank,'antique',hock[0],hock[1],hock[2],4.5,2.5,4.5)
            midtoe=hh*.56+np.array(tip)*.44+[s*1.43,0,0]
            along(r,ank,'talon'+key,hock,midtoe,3,'antique',3.5)
            along(r,ank,'sickle'+key,midtoe,tip,2,'ivory',2.5)
            along(r,ank,'spur'+key,hock,hh+[s*2,-3.87,-2],1.5,'antique',1.5)
            b(ank,'obsidian',tip[0],.77,tip[2],2.5,1.5,2.5)
            b(ank,'antique',tip[0]-.24*s,.53,tip[2]+.7,2,1,2.5)
        # Split funerary pall leaves the vertebral machinery exposed.
        tab=j('flap'+k,keel,(s*6,21,8),(-9,0,s*7))
        b(tab,'shroud',s*6,12,9,6.5,18,1.5,'drape')
        b(tab,'antique',s*6,20,10,6.5,1.5,1)
        b(tab,'vein',s*6,11,10,3.5,16,1,'drape')
        b(tab,'antique',s*6,3,10,5.5,1,1.5)
        b(tab,'antique',s*6,1.5,10,1,2.5,1)
    # Rise twelve pixels on the new leg geometry. The feet above are
    # already in ground space. The keel and its suspended cloth move as a unit.
    for name in ('keel','differential','keystoneA','keystoneB','keystoneC','flapR','flapL'):
        move_node(r.nodes[name],12)
    for name in r.nodes:
        if name.startswith('differentialt'):move_node(r.nodes[name],12)
    # Dorsal column with a deliberately displaced second axis.
    path=[(0,33,0),(-2.2,38,0),(-5,43,-1),(-4.1,48,-2),
          (0,53,-3),(2.65,58,-2),(1,63,-1),(0,68,0),(0,74,0)]
    node=keel
    for i,(p,q) in enumerate(zip(path,path[1:])):
        node=j('column'+str(i),node,p)
        key=along(r,node,'vertebra'+str(i),p,q,5.5,'obsidian',6)
        x,y,z=(np.array(p)+q)*.5
        b(key,'umber',x,y,z,8,2.5,7,'vents')
        b(key,'antique',x,y+.77,z,8.5,1,7.5)
        b(key,'ivory',x,y-.5,z+3.45,3.5,2,2,'strata')
        b(key,'soul',x,y-.5,z+4.52,1,1,.5)
        for s,k in SIDES:
            b(key,'lapis',x+4*s,y,z,2,3.5,3.5,'tessera')
            plate(r,key,'spine'+k+str(i),x+5.52*s,y+.97,z,3.5,1.5,2,-s*36,'ivory')
    for s,k in SIDES:
        line=[(s*5,33,-1),(s*10,39,-6),(s*11,48,-5),(s*7,53,-5),(s*6,59,-3)]
        for n,(p,q) in enumerate(zip(line,line[1:])):
            along(r,keel,'sinew'+k+str(n),p,q,1.5,'vein',2)
            b(keel,'antique',*p,2.5,2,2.5)
    return node

def vanes(r,parent):
    # A broken astrolabe. The northern arc is gone, leaving its twelve
    # calendrical tablets to swing on independent brass grips.
    j,b=r.joint,r.box
    loom=j('aureole',parent,(0,60,-11))
    for s,k in SIDES:
        along(r,loom,'buttress'+k,(s*4,50,-5),(s*20,60,-15),3.5,'oxide')
        along(r,loom,'circuit'+k,(s*5,51,-4),(s*20,60,-12),1,'antique')
        for q in range(10):
            a=29+q*12
            n=j('tablet'+k+str(q),loom,(0,60,-13.6),(0,0,s*a))
            b(n,'obsidian',0,85.5,-13.6,5.5,2,4.5,'bolts')
            b(n,'antique',0,86.5,-12,5.5,1,2.5)
            b(n,'soul',0,84.6,-11.65,5.5,.5,1)
            b(n,'antique',0,82.6,-13.6,5,1,1)
            if q>=7 or (q==5 and s==1):continue
            lon=[8,13,9,12,7,6,5][q]+((s<0 and q==1)*3)
            b(n,'antique',0,88,-13,3,5,2.5)
            b(n,'obsidian',0,90+lon*.45,-13,4,lon,3,'bolts')
            b(n,'lapis',0,90.5+lon*.45,-11.2,3.5,lon,1,'cryptoglyph')
            b(n,'antique',0,90+lon*.92,-13,4,1.5,3)
            b(n,'ivory',0,91.3+lon*.92,-13,1.5,2,2)
            if q in (1,3,6):
                b(n,'antique',0,93.1+lon*.92,-13,1,3,1)
                b(n,'soul',0,94.6+lon*.92,-13,1.5,1.5,1.5)
        # Two hoses with gilded compression nuts.
        for n in range(2):
            pts=[(s*15,59,-9-n*3),(s*18,48,-10-n*3),(s*(14+n*2),38,-8-n*2),
                 (s*(10+n*3),34-n*2,-6),(s*(5+n*2),35-n*2,-3),(s*4,39,-4)]
            for q,(p,end) in enumerate(zip(pts,pts[1:])):
                along(r,parent,'hose'+k+str(n)+'x'+str(q),p,end,1.5,'shroud' if n else 'umber')
                b(parent,'antique',*p,2.5,2,2.5)

def effigy(r,frame,rear=False):
    j,b=r.joint,r.box
    t='ancestor' if rear else 'visage'
    # The second mask is physically mounted upside down behind the lower
    # breastplate. Turning the axle through 172 degrees reveals it.
    y,z=(47,-9) if rear else (73,2)
    a=j(t,frame,(0,y,z),(180 if rear else 0,0,0))
    metal='antique' if rear else 'ivory'
    # A mortuary visage is carved in stepped planes around two actual
    # recessed sockets. Even the eyelids cast shadows. No square face card.
    b(a,'obsidian',0,y+1,z,13,14,10,'bolts')
    b(a,'oxide',0,y+2,z+2,12.5,12,9,'bolts')
    b(a,'lapis',0,y+3,z-2.6,15,12,6,'tessera')
    b(a,'obsidian',0,y-3.1,z+2,10,8,7)
    b(a,'obsidian',0,y-7,z+3.1,7,5.5,5)
    b(a,'obsidian',0,y+1.15,z+6.6,12.5,4.5,1.5)
    b(a,metal,0,y+5.25,z+6.37,11,5.5,3.5,'temples')
    b(a,metal,0,y+3.7,z+8.1,5,3.5,1,'marrow')
    b(a,'antique',0,y+4.4,z+8.78,1,5,1)
    # A pronounced bridge, sharp tip and narrow lip. The reverse side
    # removes the lip plate to show the escapement between two gilt jaws.
    j(t+'bridge',a,(0,y+1,z+8),(14,0,0))
    b(t+'bridge',metal,0,y+.34,z+8.1,2,6,2,'marrow')
    b(a,metal,0,y-1.42,z+9,1.5,3,2.5,'marrow')
    b(a,'umber',0,y-3,z+8.25,2.5,1,2)
    if not rear:
        b(a,'ivory',0,y-4.1,z+7.04,5,2.5,2.5,'marrow')
        b(a,'umber',0,y-5.3,z+7.8,4,1,1.5)
        b(a,'ivory',0,y-5.9,z+7.56,4.5,1,1.5,'jawline')
        b(a,'ivory',0,y-7.5,z+6.56,4.5,2.5,3,'marrow')
        b(a,'antique',0,y-9.22,z+6.46,3.5,1,2.5)
        b(a,'antique',0,y-10.17,z+6.36,2,1.5,1.5)
    else:
        b(a,'obsidian',0,y-5.15,z+5.71,7,8,3,'bolts')
        b(a,'ember',0,y-5.61,z+7.32,3,6,1)
        for i in range(-2,3):
            b(a,'obsidian',i,y-5.6,z+8.07,.5,5.5-abs(i)*.5,1)
        b(a,'antique',0,y-8.73,z+7.55,3.5,1.5,2)
        plate(r,a,'sunTeardrop',0,y-10.54,z+7.15,2.5,2.5,2,45,'ember')
    for s,k in SIDES:
        side=j(t+'side'+k,a,(s*5.2,y+.5,z+6.5),(0,-s*12,0))
        color='ember' if rear else 'soul'
        b(side,metal,s*6.66,y+4.12,z+6.1,2.5,5,2.5,'temples')
        b(side,'antique',s*7.68,y+1.5,z+5.7,1.5,8,2,'cryptoglyph')
        b(side,'obsidian',s*3.79,y+1.12,z+7.38,4.5,3.5,1.5)
        brow=j(t+'browline'+k,side,(s*3.46,y+2.55,z+8.1),(0,-s*7,s*(13 if rear else 4)))
        b(brow,metal,s*3.6,y+2.97,z+8.27,5.5,2,1.5,'brow')
        b(brow,'antique',s*3.37,y+2.04,z+8.47,5.5,.5,1.5)
        if rear:
            plate(r,side,t+'burn'+k,s*3.68,y+.67,z+8.08,1.5,2.5,1,45,color)
            b(side,'ivory',s*3.68,y+.67,z+8.6,.5,2,.5)
        else:
            lid=j(t+'lid'+k,side,(s*3.82,y+.72,z+8.07),(0,0,s*7))
            b(lid,color,s*3.82,y+.72,z+8.15,3,.5,.5)
            b(lid,color,s*3.77,y+.77,z+8.32,1,1,1)
            b(lid,'antique',s*4.99,y+1.58,z+8.47,2,.5,1)
        cheek=j(t+'cheek'+k,side,(s*4.6,y-.9,z+7.5),(0,-s*16,s*(17 if rear else 23)))
        b(cheek,metal,s*4.91,y-1.68,z+7.5,4.5,3,2,'shard' if rear else 'marrow')
        b(cheek,metal,s*4.91,y-3.8,z+7.36,3.5,4,2,'weeping' if not rear or s<0 else 'shard')
        b(cheek,'antique',s*6.44,y-3.7,z+7.46,1,5.5,1.5)
        b(cheek,metal,s*4.28,y-6.15,z+7.12,3,3,1.5,'jawline')
        b(cheek,'antique',s*5.78,y-6.37,z+7.09,1,4,2)
        plate(r,a,t+'mandible'+k,s*(3.25 if not rear else 4.12),y-6.36,z+6.8,2,6,3,s*(24 if not rear else 32),metal,'jawline')
        if rear:
            b(cheek,'ember',s*5.1,y-2.76,z+8.43,.5,4.5,.5)
            b(cheek,'antique',s*6.27,y-8.61,z+6.6,1.5,6,1.5)
            b(cheek,'ember',s*6.27,y-11.35,z+6.6,1,.5,1)
        else:
            plate(r,a,'malar'+k,s*2.7,y-2.21,z+7.48,2.5,3.5,1.5,18*s,metal,'marrow')
            plate(r,a,'dirge'+k,s*4.6,y-2.19,z+8.75,.5,4,.5,s*13,'antique')
        b(a,'antique',s*8.4,y+2,z+4,2,12,4,'cryptoglyph')
        b(a,'obsidian',s*9.3,y+.5,z+1,2.5,6.5,7,'bolts')
        b(a,'antique',s*9.3,y+.5,z+2,3.5,4,4)
        b(a,'soul',s*9.3,y+.5,z+4.22,1.5,2,1)
        chain=j(t+'chain'+k,a,(s*9.2,y-.5,z+3.1))
        for q in range(3):
            b(chain,'antique',s*9.2,y-2-2.15*q,z+3.3,1 if q!=1 else 2,2.5,1)
        plate(r,chain,t+'earring'+k,s*9.2,y-8.5,z+3.3,2,2,2,45,'ember' if rear else 'soul')
        # Funeral headcloth behind a tall articulated gold crown.
        for q in range(3):
            col=j(t+'rag'+k+str(q),a,(s*(7+q*.5),y+5,z+1-3*q),(7*q,0,s*(3+3*q)))
            b(col,'shroud' if q==1 else 'lapis',s*(7+q*.5),y-6,z+1-3*q,3,22+.5*q,3,'drape')
            b(col,'antique',s*(7+q*.5),y-17,z+1-3*q,3.5,1.5,3)
        if rear:
            lid=j('coffin'+k,a,(s*7,y,z+8.45))
            b(lid,'antique',s*3.6,y,z+9,7,17,2,'cryptoglyph')
            b(lid,'obsidian',s*6,y+1,z+10,1,16,1)
            b(lid,'soul',s*.75,y,z+10.1,.5,14,.5)
            b(lid,'antique',s*3.3,y-9.6,z+9,4,4,1.5)
    crown=j(t+'crown',a,(0,y+6,z))
    b(crown,'obsidian',0,y+7.9,z,17,4,15,'bolts')
    b(crown,'antique',0,y+7.2,z,18,1.5,16)
    b(crown,'antique',0,y+10,z,18,2,14)
    b(crown,'vein' if rear else 'lapis',0,y+8.75,z,18.5,1.5,15.5)
    for i,(x,h) in enumerate(zip((-9,-6,-3,0,3,6,9),[11,7,9,12,6,10,6] if rear else [7,11,4,14,7,5,12])):
        px=x*1.03
        pz=z+6.7-abs(x)*.53
        tip=j(t+'ray'+str(i),crown,(px,y+8,pz),(0,0,x*2.7))
        b(tip,'antique',px,y+10+h/2,pz,2.5,h,2.5,'cryptoglyph')
        b(tip,'obsidian',px,y+10+h/2,pz+.9,1,h-1,1)
        b(tip,'antique',px,y+9.5+h,pz,1.5,2,2)
        if i in (0,3,6):
            b(tip,'ember' if rear else 'soul',px,y+h+10.7,pz,1,1.5,1)
        if i==3:
            b(tip,'antique',px,y+h+12,pz,1,3,1)
    for s,k in SIDES:
        plate(r,crown,t+'brow'+k,s*4.44,y+6.5,z+8,9,1,2,s*-12,'antique')
        for q in range(3):
            b(crown,'antique',s*(3+2*q),y+8.58,z+8,1.5,1.5,1.5)
    mount(r,crown,t+'diadem',0,y+5.77,z+8.8,4.5,'antique','ember' if rear else 'soul')
    return a

def throne(r,parent):
    j,b=r.joint,r.box
    base=j('carriage',parent,(0,56,0))
    # The arm bearings straddle an empty central well.
    b(base,'obsidian',0,56,-2,34,6,6,'bolts')
    for s,k in SIDES:
        b(base,'antique',s*15.3,56,0,4,8,7,'vents')
        b(base,'umber',s*15.6,57.5,0,2.5,9,9)
        b(base,'lapis',s*16.1,56.5,0,4,6,9,'bolts')
        gear(r,base,'bearing'+k,s*16.4,56.3,5.1,4,mat='antique')
    a=j('cradle',base,(0,56,0))
    b(a,'obsidian',0,55,0,23,18,13,'bolts')
    b(a,'lapis',0,59,0,26,10,15,'tessera')
    b(a,'oxide',0,52.4,0,21,14,15,'vents')
    b(a,'obsidian',0,47,0,16,8,13,'vents')
    b(a,'antique',0,44.5,0,17,2,13)
    b(a,'umber',0,64,0,18,3.5,11,'tessera')
    b(a,'antique',0,65.6,.5,15,1.5,12)
    b(a,'obsidian',0,67,0,9,6,9,'vents')
    for s,k in SIDES:
        # Split rib cage above and below the armillary.
        for i in range(4):
            q=j('rib'+k+str(i),a,(s*(12-i),60.3-3.9*i,4),(0,s*7,s*(23-i*4)))
            b(q,'ivory',s*(8.4-i*.64),60-3.9*i,6.8,9,2,3,'strata')
            b(q,'antique',s*(11-i),59.8-3.9*i,5.1,2,2.5,6)
            b(q,'lapis',s*(11.7-i),59.8-3.9*i,1.5,2.5,3,8.5,'tessera')
        b(a,'antique',s*8.5,62.4,.1,8,1.5,14)
    # Recessed orbit, with the gold hand rotating against a moving planet.
    j('orrery',a,(0,54.1,8.3))
    b(a,'obsidian',0,54,8.25,11,11,3,'bolts')
    hoop(r,a,'bronzeCircle',0,54,9.5,7.7,20,1.5,2.5,'antique')
    hoop(r,a,'blueCircle',0,54,10.1,6.5,16,1,2,'lapis')
    hoop(r,a,'ringLight',0,54,10.5,5.65,16,.5,1,'soul')
    gear(r,a,'watch',0,54,10.8,4,mat='antique')
    bar='orrery'
    for q in range(12):
        spike=j('degree'+str(q),bar,(0,54,10.2),(0,0,q*30))
        b(spike,'ivory',0,61.7,11.0,1.5 if q%3==0 else .5,1.5,1)
    b(bar,'soul',0,54,12.8,4,4,2)
    b(bar,'ivory',0,54,14,1.5,2,.5)
    b(bar,'antique',0,57.7,13.3,1,5,1)
    b(bar,'antique',0,59.7,13.7,1.5,1.5,1.5)
    b(bar,'ember',0,59.7,14.55,1,1,1)
    effigy(r,a);effigy(r,a,True)
    gear(r,a,'hiddenSun',0,65.5,-8.5,6,mat='antique')
    b(a,'ember',0,65.5,-10.05,3,3,1)
    vanes(r,base)
    return base

def sundial(r,grip,x,y,z):
    # -X is the sharpened ivory edge, -Y the shaft in model space.
    # Roll the whole blade, guard and tang to put the edge forward.
    b,j=r.box,r.joint
    a=j('blade',grip,(x,y,z),(0,-90,0))
    b(a,'obsidian',x,y-.5,z,2.5,23,2.5,'vents')
    for i in range(-4,4):
        b(a,'antique' if i%2 else 'vein',x,y+i*2,z,3,1,3)
    b(a,'antique',x,y-11,z,4,3.5,4)
    mount(r,a,'pommel',x,y-11,z+1,3.5)
    b(a,'antique',x,y+6.6,z,13,2.5,4)
    b(a,'obsidian',x,y+8,z,9,2,4.5,'bolts')
    for s,k in SIDES:
        plate(r,a,'cross'+k,x+s*6,y+8.1,z,2,6,3,s*22,'antique')
        plate(r,a,'crossend'+k,x+s*7.7,y+11,z,1.5,3.5,2,s*25,'ivory')
    mount(r,a,'lock',x,y+7.7,z+2,5)
    b(a,'obsidian',x,y+26,z,6,35,3.5,'edge')
    b(a,'lapis',x+.6,y+26,z,4,34,4,'edge')
    b(a,'ivory',x-3.6,y+27,z,1.5,36,2)
    b(a,'antique',x-3,y+26,z,1,34,3)
    b(a,'antique',x+2.7,y+26,z,1,35,3)
    for i in range(5):
        h=y+11+i*6
        b(a,'antique',x+3.7,h,z,2,3.5,3,'cryptoglyph')
        b(a,'ivory',x+4.5,h+.7,z,1.5,1.5,2)
    b(a,'antique',x+.2,y+43,z,7,2,4)
    plate(r,a,'edgeTip',x-2.1,y+46,z,5.5,7.5,3,-23,'lapis','edge')
    plate(r,a,'goldTip',x-4.8,y+46.8,z,1.5,9.5,2,-18,'ivory')
    plate(r,a,'edgeFang',x-4.75,y+50.1,z,2,5,2,-23,'antique')
    b(a,'soul',x+.5,y+42.8,z+2.4,1.5,2,1.5)
    for i in range(2):
        rag=j('ribbon'+str(i),a,(x-6+i*1.6,y+7,z-1),(4-i*11,0,(i+1)*-17))
        b(rag,'vein' if i==0 else 'lapis',x-6+i*1.6,y-.5-i*.5,z-1.6,2,14+i,1,'drape')
        b(rag,'antique',x-6+i*1.6,y-7-i,z-1.6,2.5,1,1.5)

def chessman(r,hand,x,y,z):
    j,b=r.joint,r.box
    for i in range(4):
        # Articulated fingers frame the suspended black rook.
        a=x-3+i*2
        k=j('digit'+str(i),hand,(a,y,z+2.5),(0,(i-1.5)*7,0))
        b(k,'antique',a,y,z+4,1.5,2,3.5)
        b(k,'obsidian',a,y,z+6,1.5,2,1)
        n=j('tip'+str(i),k,(a,y,z+6),(-16+i*7,0,0))
        b(n,'ivory',a,y+1,z+6,1.5,3,1.5)
        b(n,'antique',a,y+2.4,z+5.73,1.5,1.5,1.5)
    b(hand,'antique',x-4.6,y+1,z-.5,2,3,2)
    b(hand,'ivory',x-5,y+2.6,z+.23,2,2,2)
    n=j('oracle',hand,(x,y+10,z))
    hoop(r,n,'orbit',x,y+12.5,z-.5,8,16,.5,1,'antique')
    b(n,'soul',x,y+4.35,z,5,1,5)
    b(n,'antique',x,y+5.2,z,7,1,7)
    b(n,'obsidian',x,y+6.25,z,6,1.5,6,'bolts')
    b(n,'lapis',x,y+9.5,z,4.5,6,4.5,'cryptoglyph')
    b(n,'antique',x,y+12.4,z,6,1.5,6)
    b(n,'obsidian',x,y+13.6,z,7,1.5,7)
    battlements=j('battlements',n,(x,y+14,z))
    for i in (-1,1):
        for k in (-1,1):
            b(battlements,'lapis',x+i*2.35,y+15,z+k*2.35,2.5,2.5,2.5)
            b(battlements,'antique',x+i*2.35,y+16,z+k*2.35,2.5,1,2.5)
    b(n,'soul',x,y+14.8,z,1.5,2,1.5)
    mitre=j('mitre',n,(x,y+10,z))
    b(mitre,'antique',x,y+10,z,3.5,4,3.5,'cryptoglyph')
    b(mitre,'ivory',x,y+12.4,z,2.5,2,2.5)
    b(mitre,'ember',x,y+13.8,z,1,1.5,1)
    b(mitre,'antique',x,y+14.6,z,2.5,1,1)
    b(mitre,'ember',x,y+15.2,z,1,1,1)

def arms(r,base):
    b,j=r.box,r.joint
    for s,k in SIDES:
        a=(s*18,59,0)
        e=(s*24,42.5,2)
        h=(s*31.5,40 if s<0 else 41,17.5)
        x,y,z=h
        arm=j('upper'+k,base,a)
        elbow=j('elbow'+k,arm,e)
        wrist=j('wrist'+k,elbow,h)
        # Exposed elbow, paired piston rods and locking wrist collars.
        spoke(r,arm,'humerus'+k,a,e,5,'oxide')
        for side in (-1,1):
            along(r,arm,'tendon'+k+str(side+1),np.array(a)+[side*3,0,3],
                  np.array(e)+[side*2,0,3],1.5,'antique',1.5)
        b(elbow,'obsidian',*e,8,8,8,'bolts')
        b(elbow,'antique',e[0],e[1],e[2],9,5.5,6)
        gear(r,elbow,'eccentric'+k,e[0]+s*4.86,e[1],e[2],4,'x','antique')
        spoke(r,elbow,'ulna'+k,e,h,5.5,'lapis')
        along(r,elbow,'piston'+k,(e[0],e[1]+3,e[2]),(x,y+3,z),1.5,'antique')
        along(r,elbow,'wire'+k,(e[0],e[1]-3,e[2]),(x,y-2,z),1.5,'vein')
        # A rotary clutch turns the entire gauntlet around the tang, so
        # changing from vertical to flat cuts cannot slip the hilt loose.
        # The palm's inverse mounting angles restore the old neutral fist.
        if s<0:
            socket=j('bladeMount',wrist,h,(5,0,-18))
            clutch=j('rollR',socket,h)
            wrist=j('gloveR',clutch,h,(-4.756434,1.543311,17.9359))
        b(wrist,'obsidian',*h,6.5,6.5 if s<0 else 4,6.5,'bolts')
        if s<0:
            b(wrist,'lapis',x-1.2,y,z,6,7,6,'tessera')
            for n in range(4):
                digit=j('phalanx'+str(n),wrist,(x-3,y+2.6-n*1.7,z+1))
                b(digit,'antique',x-2.6,y+2.6-n*1.7,z+2.6,3,1.5,3.5)
                b(digit,'ivory',x-.15,y+2.6-n*1.7,z+3.4,3.5,1.5,2)
                b(digit,'antique',x+1.6,y+2.6-n*1.7,z+2.64,1.5,1.5,2)
            plate(r,wrist,'thumb',x+2.85,y+1.6,z+2,2.5,4.5,2,27,'antique')
            sundial(r,clutch,x,y,z)
        else:
            b(wrist,'antique',x,y-.5,z,8,2,7)
            chessman(r,wrist,x,y,z)
        pa=j('pauldron'+k,arm,a,(0,0,s*(6 if s<0 else 12)))
        u=a[0]
        b(pa,'oxide',u+s*2,59.7,0,12,10,14,'bolts')
        b(pa,'antique',u+s*2.1,62.2,0,13,5,15,'bolts')
        b(pa,'lapis',u+s*2,64,0,12.5,6,14,'tessera')
        b(pa,'antique',u+s*2,67,0,12.5,1.5,14)
        b(pa,'obsidian',u+s*2,58,6,10,7,5,'bolts')
        mount(r,pa,'brooch'+k,u+s*2.7,60,8.5,6.5,'antique','soul' if s<0 else 'ember')
        for i in range(3):
            plate(r,pa,'feather'+k+str(i),u+s*(6+i*.8),60-i*2.4,1,6,4,11,s*31,'ivory' if i==0 else 'lapis','tessera')
            px=u+s*(i*3.5-1.5)
            ht=[7,12,9][i] if s<0 else [5,3,7][i]
            horn=j('spear'+k+str(i),pa,(px,65,0),(0,0,s*(13+i*11)))
            b(horn,'antique',px,67,0,4,5,5)
            b(horn,'ivory',px,68+ht*.5,0,2.5,ht,3.5,'cryptoglyph')
            b(horn,'antique',px,68+ht,0,1.5,3,2)
        for i in range(2):
            ribbon=j('pennon'+k+str(i),pa,(u+s*(4+i*3),60,-4),(-8-i*8,0,s*(-3+9*i)))
            length=22+6*i-(6 if s>0 else 0)
            b(ribbon,'vein' if i else 'lapis',u+s*(5+i*3),60-length/2,-5,4,length,2,'drape')
            b(ribbon,'antique',u+s*(5+i*3),60-length,-5,4.5,1,2)
            b(ribbon,'ivory',u+s*(5+i*3),58-length,-5,1.5,3,1.5)
def move_node(n,dy):
    x,y,z=n['org'];n['org']=(x,y+dy,z)
    n['boxes']=[(key,(px,py+dy,pz)) for key,(px,py,pz) in n['boxes']]

def build():
    r=Rig(E)
    parent=procession(r)
    raised=set(r.nodes)
    base=throne(r,parent)
    arms(r,base)
    for name,n in r.nodes.items():
        if name not in raised:move_node(n,20)
    return r
def reversed_pose():
    pose={'cradle':[-172,0,1,0,-2,-1],'aureole':[5,0,9],
          'ancestor':[1,-4,-7],'visage':[-13,0,6],
          'oracle':[0,14,0,0,-2,0],'mitre':[0,0,0,0,-4,0],'battlements':[0,0,0,0,3.4,0],'watch':[0,0,12],
          'column1':[-3,0,-14],'column3':[7,0,26],'column5':[-6,0,-11],
          'rollR':[0,-12,0]}
    for s,k in SIDES:
        pose['coffin'+k]=[4,s*92,-18*s,s*2.5,-1,-1]
        pose['ancestorcheek'+k]=[7,-s*22,s*(12 if s>0 else 21),s*2.6,.7 if s>0 else 4,-2]
        pose['pauldron'+k]=[7,0,s*7]
        pose['upper'+k]=[0,s*-11,s*5]
        for q in range(10):
            pose['tablet'+k+str(q)]=[s*5*(q%3-1),0,s*(q-2)*1.28,s*sin(q)*3,-3*cos(q),0]
        for i in range(4):pose['rib'+k+str(i)]=[0,-s*19,-s*12]
    return pose
def save():
    prev=audition.recolor,audition.skin
    audition.recolor=recolor;audition.skin=paint
    try:audition.export(build(),moves(),reversed_pose())
    finally:audition.recolor,audition.skin=prev
def preview(scale=3,faces='fqb'):
    for late in (0,1):
        for label,az,el in [('f',0,2),('q',-19,9),('b',155,8)]:
            if label in faces:
                render(E,az,el,pose=reversed_pose() if late else {},damage=late,S=scale,ao=True).save(OUT/f'E{late}{label}.png')

def gesture(body=(0,0,0),arm=(0,0,0),bend=(0,0,0),grip=(0,0,0),
            point=(0,0,0),extend=(0,0,0),tilt=(0,0,0),lift=0,wind=0,vis=0):
    p={'carriage':list(body),'upperR':list(arm),'elbowR':list(bend),'wristR':list(grip),
       'upperL':list(point),'elbowL':list(extend),'wristL':list(tilt),
       'oracle':[0,wind*2,0,0,-lift,0],
       'visage':[vis,-body[1]*.6,-body[2]*.63],
       'ancestor':[vis,-body[1]*.56,-body[2]*.72],
       'aureole':[-body[0]*.74,body[1]*-.14,wind*.52],
       'orrery':[0,0,wind],'watch':[0,0,-wind*1.35],'hiddenSun':[0,0,wind*1.45],
       'column2':[body[0]*.22,body[1]*.08,body[2]*.23],
       'column4':[body[0]*.13,body[1]*.12,body[2]*.23]}
    for s,k in SIDES:
        p['bearing'+k]=[0,0,-s*wind*1.5]
        p['eccentric'+k]=[0,0,s*wind*.87]
        p['flap'+k]=[wind*.23,0,-body[2]*.42]
        for i in range(2):
            p['pennon'+k+str(i)]=[-body[0]*.62+s*wind*.26,0,wind*.17+body[2]*-.36]
            p['ribbon'+str(i)]=[-arm[0]*.23,0,body[1]*-.32]
        for i in range(4):p['rib'+k+str(i)]=[0,-s*lift*.7,s*wind*.26]
        for i in range(10):p['tablet'+k+str(i)]=[s*wind*.17,0,s*lift*(.5-i*.055)]
    for i in range(4):
        p['digit'+str(i)]=[-lift*.81,wind*.21*(i-1.5),0]
        p['tip'+str(i)]=[lift*.38,0,0]
    return p

def turn():
    # The two faces are bolted onto opposite sides of one rotating chest.
    # Withdraw the shoulders first, turn the torso past horizontal, then
    # swing its two funeral shutters open and extend the mitre.
    peak=reversed_pose()
    lift={'carriage':[-4,0,-3,0,-4,0],'cradle':[8,0,0,0,-4,0],
          'upperR':[-6,0,-22],'upperL':[-6,0,22],'visage':[14,0,0],
          'oracle':[0,12,0,0,-6,0],'orrery':[0,0,-36],'aureole':[6,0,-7]}
    flip={'carriage':[0,0,5,0,-6,0],'cradle':[-91,0,0,0,-5,0],
          'upperR':[-12,0,-25],'upperL':[-10,0,25],'visage':[-13,0,8],
          'oracle':[0,84,0,0,-10,0],'orrery':[0,0,-122],'aureole':[0,0,-11]}
    settle=combine(peak,{'cradle':[-6,0,-3],'upperR':[-11,0,-12],'upperL':[-8,0,10],
                         'carriage':[5,0,1,0,2,0]})
    for s,k in SIDES:
        settle['coffin'+k]=[1,s*11,0,0,0,0]
        for q in range(10):flip['tablet'+k+str(q)]=[18,0,s*(q-2)*1.6,s*5,-3,0]
    return clip([(0,{}),(.17,lift),(.48,flip),(.77,settle),(1,peak)],True)

def moves():
    from king_story import story
    from king_strikes import strikes
    g=gesture
    oath=g((5,4,3),(-4,1,-3),(-5,0,5),(-2,3,5),(-16,3,5),(5,-1,0),(4,-3,-4),2,-9,8)
    order=g((2,12,-2),(-5,-4,-6),(-3,0,5),(0,2,3),(-36,8,9),(8,-4,-11),(22,-6,-3),3,8,4)
    return {'change':turn(),
        'court':clip([(0,{}),(7,oath),(12,order),(16,order),(27,{})]),
        **story(), **strikes()}

def crest():
    pic=Image.new('RGBA',(128,128))
    d=ImageDraw.Draw(pic)
    gold='#ddab61';ice='#82edff';shade='#1e1520';dark='#0a1527'
    for i in range(12):
        def tip(radius,rot):return(64+round(radius*cos(pi*rot/6)),64+round(radius*sin(pi*rot/6)))
        d.polygon([tip(47,i-.26),tip(59,i-.19),tip(59,i+.19),tip(47,i+.26)],'#835331',outline=gold)
    for radius,c in [(51,shade),(48,gold),(45,dark),(40,'#283859'),(39,dark)]:
        d.ellipse((64-radius,64-radius,64+radius,64+radius),fill=c)
    d.polygon([(34,34),(46,45),(55,40),(64,26),(73,40),(82,45),(94,34),(85,58),(43,58)],gold,outline='#fff2c4')
    d.polygon([(43,69),(85,69),(94,94),(82,83),(73,88),(64,102),(55,88),(46,83),(34,94)],'#b45c52',outline='#fcd479')
    for s in (-1,1):
        d.line((27,64+s*2,101,64+s*2),gold,2)
    d.polygon([(48,64),(64,48),(80,64),(64,80)],shade,outline=gold,width=3)
    d.polygon([(55,64),(64,55),(73,64),(64,73)],ice)
    pic.save(ASSETS/'textures/gui/gambit/regent.png')

if __name__=='__main__':save();crest();preview(4)
