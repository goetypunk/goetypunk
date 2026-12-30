"""Two original interchangeable chess-boss rigs. Author axes: right, up, forward.
One author unit is 1/16 block. Animation channels are rotations in degrees and
Java model offsets at 1/32 block. No opaque mesh imports or external textures.
"""
from pathlib import Path
import math, io, json, sys, shutil
import court
from court import Rig,ASSETS,SKINS,MODELS,gear,crest
from PIL import Image,ImageDraw
from horologist import hoop,plate
from court_preview import render,keypose
import numpy as np
B,C='bastion_duke','string_madonna'
SIDES=((-1,'R'),(1,'L'))
original_paint=court.paint
ramp=lambda text:[tuple(bytes.fromhex(c))+(255,) for c in text.split()]
court.ramps.update({
  'cast':ramp('0b0c14 161820 222630 323945 454d5a 667481 a0acb2'),
  'verdigris':ramp('081117 102125 1d3938 23514b 387a65 65ac89 b4e5ac'),
  'onyx':ramp('080715 0e1020 13152a 20213c 363553 544771 9588a4'),
  'purple':ramp('120920 211135 301947 4a2361 653582 9252a4 cd81c2'),
  'bisque':ramp('292032 50404f 80616c a98082 d8aaa3 f3d9bb fff9e1'),
  'wire':ramp('3e221e 714634 93684c c69f64 e9ce8d f6dfaa fff8c8'),
  'lead':ramp('161220 28212a 382d37 4e4044 746051 a7866d d8b58c')
})

def skin(mat,w,h,orn,face):
    if orn in ('madonnaL','madonnaR') and face=='front':
        im,glow=skin(mat,20,h,'madonna',face)
        x=10 if orn.endswith('L') else 0
        return im.crop((x,0,x+w,h)),glow.crop((x,0,x+w,h))
    im,glow=original_paint(mat,w,h,orn,face)
    if orn=='strike_plate' and face=='bottom':
        # The fist is also the muzzle. Leave a dark concentric bore inside
        # an octagonal brass rim, with a hot throat and four locking dogs.
        for y in range(h):
            for x in range(w):
                a,b=abs(x-w*.5+.5),abs(y-h*.5+.5)
                d=max(a,b,(a+b)*.7)
                bright=int(y<h*.5)+int(x<w*.5)
                if d>13:continue
                if d>11:m,t='patina',1+bright
                elif d>9:m,t='bronze',min(5,2+bright+int(d>10))
                elif d>7:m,t='pitch',1+int(d<8.5)
                elif d>5:m,t='steel',4-bright
                elif d>3:m,t='pitch',0
                else:m,t='ember',6-int(d)
                if min(a,b)<2 and 5<d<=12:m,t='lead',2+int(d>=11)
                if 8<d<11 and max(a,b)-min(a,b)<2:m,t='ember',4
                pixel=court.ramps[m][t]
                im.putpixel((x,y),pixel)
                if m=='ember':glow.putpixel((x,y),pixel)
    if orn=='madonna' and face=='front':
        # The lids and painted mask occupy exactly twenty columns.
        assert (w,h)==(20,22)
        def ink(x,y,name,t):
            im.putpixel((x,y),court.ramps[name][t])
        for y in range(h):
            for x in range(w):
                d=min(x,19-x)
                c=[1,3,4,4,5,5,5,6,6,5][d]-int(y>17)-int(y>19)-int(y<3)-int(x>11)
                ink(x,y,'bisque',max(0,c))
        for s in (-1,1):
            p=lambda k:9-k if s<0 else 10+k
            for i,y in enumerate([8,7,6,6,6,6,7]):
                ink(p(1+i),y,'lead',3)
            for i,y in enumerate([10,10,11,11,11,10,10,9]):
                ink(p(1+i),y,'onyx',0)
                if i not in (0,7):ink(p(1+i),y-1,'purple',2)
                if i in (3,4,6):ink(p(1+i),y+1,'bisque',6)
            for y in range(12,17):
                ink(p(6),y,'wire',4)
            ink(p(7),14,'bisque',2)
            ink(p(6),17,'purple',3)
            ink(p(6),18,'wire',6)
            ink(p(2),17,'lead',3)
            for i in range(2):
                ink(p(i),17,'lead',1)
                ink(p(i),18,'bisque',3)
                ink(p(i),19,'bisque',6)
            ink(p(1),15,'bisque',2)
        for y in range(10,15):ink(9,y,'bisque',6);ink(10,y,'bisque',4)
        for y in range(4):
            for x in range(9-min(3-y,y),11+min(3-y,y)):
                ink(x,2+y,'wire',3 if y>1 else 5)
    if orn=='lozenge' and face in ('front','back'):
        # Woven part-coloured silk with a stack of three diamond medallions.
        pen=ImageDraw.Draw(im)
        for x in (1,w-2):pen.line((x,0,x,h),fill=court.ramps['wire'][3])
        for k in range(w//2,h-2,max(8,w-3)):
            a=w//2-2
            if a<2:continue
            u=w//2
            pen.line([(u,k-a),(u+a,k),(u,k+a),(u-a,k),(u,k-a)],fill=court.ramps['wire'][3])
            if a>=3:pen.rectangle([u-1,k-1,u,k],fill=court.ramps['wire'][5])
    if orn=='quarry' and face not in ('top','bottom') and min(w,h)>5:
        pen=ImageDraw.Draw(im)
        for y in range(2,h,6):
            pen.line((0,y,w,y),fill=court.ramps['pitch'][0])
            pen.line((0,y+1,w,y+1),fill=court.ramps['cast'][4])
            for x in range(((y//6)%2)*6,w,12):
                pen.line((x,y,x,y+6),fill=court.ramps['pitch'][1])
    return im,glow

def span(r,parent,key,a,b,w,mat,depth=None,orn=''):
    # Rigid beam between two endpoints. Set orientation in Java's ZYX Euler frame.
    v=np.multiply(np.subtract(b,a),[1,-1,-1])
    x,y,z=v
    n=float(np.linalg.norm(v))
    angle=math.degrees(math.atan2(-x,y))
    pitch=math.degrees(math.atan2(z,math.hypot(x,y)))
    m=tuple(float(i+j)/2 for i,j in zip(a,b))
    p=r.joint(key,parent,m,(pitch,0,angle))
    r.box(p,mat,*m,w,max(.5,round(n*2)/2),depth or w,orn)
    return p

def tower(r,parent,k,x,y,z,size):
    # A ring of crenels, leaded lancets, a verdigris spire and a brass pin.
    a=r.joint(k,parent,(x,y,z))
    b=r.box
    w=size
    b(a,'cast',x,y+6,z,w,12,w,'cathedral')
    b(a,'lead',x,y+2,z,w+1,2,w+1,'bolts')
    for s in (-1,1):
        for t in (-1,1):
            b(a,'patina',x+s*(w/2-.2),y+7,z+t*(w/2-.2),1.5,10,1.5,'flutes')
    b(a,'bronze',x,y+12,z,w+1.5,1.5,w+1.5)
    b(a,'gold',x,y+12.9,z,w+1,1,w+1)
    for i in range(4):
        level=w+1-i*2
        if level<=0:break
        b(a,'verdigris',x,y+14+i*2,z,level,2.5,level,'flutes')
    b(a,'bronze',x,y+21.5,z,2.5,2,2.5)
    b(a,'gold',x,y+24,z,1,5,1)
    return a


def duke():
    r=Rig(B)
    b,j=r.box,r.joint
    j('carriage','body',(0,14,0))
    j('vault','carriage',(0,20,0))
    # Four independently sprung, piston-driven bastion feet.
    for sign,k in SIDES:
        for fore,t in [(1,'F'),(-1,'H')]:
            key=k+t
            x,z=sign*(10.5 if fore>0 else 16.75),fore*10.25
            leg=j('strut'+key,'carriage',(sign*8,15,fore*6))
            foot=j('boot'+key,leg,(x,8,z))
            span(r,leg,'suspension'+key,(sign*8.15,15,fore*6.4),(x,11,z),5,'lead',6,'flutes')
            span(r,leg,'track'+key,(sign*7.6,17,fore*6.5),(x,13,z+fore*2),1.5,'steel')
            b(leg,'pitch',x,12,z,9,10,9,'bolts')
            b(leg,'steel',x+sign*3.5,12,z+fore*1.5,2,12,3,'flutes')
            b(leg,'bronze',x,15.5,z,10,3,10,'bolts')
            gear(r,leg,'wheel'+key,x+sign*5,10,z,4,'x','patina')
            b(foot,'pitch',x,3.8,z+fore,10,7,12)
            b(foot,'cast',x,1.25,z+fore,12,2.5,14,'bolts')
            b(foot,'patina',x,2.4,z+fore,12,1,14.5)
            b(foot,'cast',x,7,z,11,7,10,'quarry')
            for n in (-1,0,1):
                b(foot,'worn',x+n*3.6,3.3,z+fore*6,3.5,5,5,'flutes')
                b(foot,'bronze',x+n*3.6,2.7,z+fore*7.9,3,1.5,1.5)
            b(foot,'lead',x,9.4,z,11.5,2,11,'bolts')
            b(foot,'plate',x,11,z+fore*5,9,7,2,'bars')
            b(foot,'brass',x,13,z+fore*5.8,10,1,2)
            for n in (-1,1):
                b(leg,'cast',x+n*3.5,16,z+fore*4,2.5,6,3)
                b(leg,'patina',x+n*3.5,18.5,z+fore*4,3,1,3.5)
    b('carriage','pitch',0,13,0,23,10,17,'flutes')
    b('carriage','patina',0,13.2,0,28,2,20,'bolts')
    b('carriage','cast',0,17,0,29,6,22,'quarry')
    b('carriage','bronze',0,19.5,0,31,2,23,'bolts')
    b('carriage','brass',0,20.6,0,31,.5,23)
    b('carriage','wine',0,11,10.6,9,14,2,'banner')
    for s,k in SIDES:
        b('carriage','gold',s*4.4,11,11.3,.5,14,1)
        b('carriage','bronze',s*6,14,10.4,2,5,2)
        b('carriage','pitch',s*6,12,11,1,3,1)
        for i in range(3):b('carriage','brass',s*(.65+i*1.4),3.7+.3*i,11,1,1,1.5)
    # Bronze turntable under the tilting glacis. The skirt overlaps the
    # carriage in full recoil so daylight never shows through the waist.
    b('carriage','pitch',0,21.5,0,23,5,16,'flutes')
    b('carriage','lead',0,21.45,0,24,1,16.5,'bolts')
    for s,k in SIDES:
        b('carriage','steel',s*8.5,21.9,8.2,3.5,5,2,'flutes')
        b('carriage','bronze',s*8.5,21.35,8.4,4,1,2.5)
        b('carriage','ember',s*8.5,22.4,8.4,3.5,.5,2.5)
    # Steam manifold, rocking turret and cooling doors.
    b('vault','lead',0,43.2,0,12,6,11,'flutes')
    b('vault','cast',0,43,0,17,2,14,'bolts')
    b('vault','pitch',0,29,0,29,18,18,'flutes')
    b('vault','cast',0,35,0,34,11,19,'bolts')
    b('vault','lead',0,39.5,0,36,3,20,'bolts')
    b('vault','wine',0,41,0,27,3,19,'braid')
    b('vault','bronze',0,42.5,0,24,1,19)
    b('vault','pitch',0,29,9.1,19,17,2)
    hoop(r,'vault','boiler',0,29,10.8,8,16,2,2,'brass')
    j('impeller','vault',(0,29,11))
    for i in range(10):
        p=j('blade'+str(i),'impeller',(0,29,11),(0,0,i*36))
        b(p,'ember',0,34,11,3,4,1.5)
        b(p,'lead',1.2,33.5,11.85,1,5,1)
    b('impeller','ember',0,29,11,7,7,2)
    crest(r,'impeller',29,12,1,'bronze','soul')
    # Gate leaves part laterally in the lower half of the fight.
    for s,k in SIDES:
        door=j('port'+k,'vault',(s*8.6,29,13))
        b(door,'cast',s*4.7,29,12.95,9,16,1.5,'quarry')
        b(door,'pitch',s*4.7,29,13.85,8,12,1)
        for i in range(3):
            b(door,'ember',s*(2.5+i*2.15),29,14.1,1,10-i*1.5,1)
            b(door,'lead',s*(1.9+i*2.15),29,14.5,.5,11-i,1)
        b(door,'patina',s*4.6,29,14.8,9,2,1.5,'bolts')
        b(door,'bronze',s*8.55,29,14.8,1,17,1.5,'flutes')
        b(door,'brass',s*.8,29,14.7,1,16,1.5)
        for u in (-1,1):
            b(door,'brass',s*4.5,29+u*7.2,14.45,8.5,1,1)
            b(door,'worn',s*8.6,29+u*5.3,14.8,2,2.5,2.5)
            plate(r,door,'brace'+k+str(u),s*4.4,29+u*4.8,14.9,8,1.5,1.5,-u*s*27,'bronze')
        b('vault','cast',s*12.7,30,9,6.5,20,5,'quarry')
        b('vault','brass',s*12.7,21.5,9,7,1.5,6)
        b('vault','bronze',s*12.7,39,9,7,1.5,6)
        b('vault','wine',s*12.7,31,11.7,5,15,1,'lozenge')
        for q in (-1,1):
            b('vault','steel',s*12.7+q*2.45,31,11.85,1,17,1)
        for n in range(3):
            b('vault','pitch',s*(11+n*2.3),42.6,8.5,1.5,4,3)
            b('vault','patina',s*(11+n*2.3),44.4,8.5,2,1,3)
        # Side towers are anchored to the body, not the raising arms.
        tower(r,'vault','spire'+k,s*14,38.2,-4,8)
        b('vault','cast',s*15.25,28,-6,5,18,8,'bars')
        flue=j('flue'+k,'vault',(s*9,37,-10))
        for i in range(2):
            x=s*(7.4+i*3.6)
            y=52-i*5
            b(flue,'pitch',x,40,-11,3,2*(y-40),4,'flutes')
            for yy in (35,41,y-1):b(flue,'bronze',x,yy,-11,4,1.5,5)
            b(flue,'ember',x,y,-11,3.5,1,4.5)
            b(flue,'steel',x,y+1,-11,4,1,5)
            b(flue,'pitch',x,y+1.6,-11,3,.5,4)
        drape=j('tail'+k,'vault',(s*10,36,-10),(8,0,s*7))
        b(drape,'wine',s*10,25,-12,9,24,2,'lozenge')
        b(drape,'gold',s*10,13,-12,9,1,2.5)
        for n in range(2):b(drape,'wine',s*(8+3.5*n),11+n,-12,3.5,4,1)
        b('vault','lead',s*17,34,-1,4,10,13,'bars')
    gear(r,'vault','flywheel',0,30,-10,7,'z','bronze')
    b('vault','lead',0,30,-11.2,6,6,3,'bolts')
    b('vault','ember',0,30,-13,3,3,1)
    # Heavy sallet with a hollow eye slit, seven visor vents and a crenellated coronet.
    j('collar','vault',(0,42,2))
    j('helm','collar',(0,42,2))
    b('helm','lead',0,45,2,12,7,11,'flutes')
    b('helm','cast',0,49,2,15,11,13,'bolts')
    b('helm','pitch',0,47.5,8,13,10,4)
    b('helm','lead',0,44.5,10,11,5,2,'bars')
    b('helm','bronze',0,43.5,10.9,10,1,1.5)
    b('helm','pitch',0,48.4,9.9,14,3,1.5)
    for s,k in SIDES:
        plate(r,'helm','brow'+k,s*3.5,50,10.7,8,2,2,s*13,'cast','bolts')
        plate(r,'helm','eye'+k,s*3.2,48.3,10.7,5,1,1,s*11,'soul')
        plate(r,'helm','lip'+k,s*3.4,47.2,10.9,7,1,1,s*10,'bronze')
        plate(r,'helm','cheek'+k,s*6.6,46.6,7.7,3.5,9,6,-s*12,'cast','flutes')
        b('helm','brass',s*7.4,49,4,2,5,5,'bolts')
        plate(r,'helm','horn'+k,s*8,53,4,2.5,11,3,s*21,'brass','flutes')
        plate(r,'helm','tip'+k,s*10,59,4,1.5,5,2,s*7,'gold')
    b('helm','patina',0,48.5,11.5,2,10,2)
    b('helm','brass',0,48,12.5,1,9,1)
    b('helm','brass',0,52.4,2.5,16,2,14,'bolts')
    b('helm','cast',0,54,2.5,15,2,13,'quarry')
    b('helm','bronze',0,55.25,2.5,16,1,14)
    for i in range(-2,3):
        h=[6,3,4][abs(i)]
        b('helm','brass',i*3.25,55+h/2,8,2,h,3,'flutes')
        b('helm','gold',i*3.25,55.4+h,8,2.5,1,3)
    for s,k in SIDES:
        for z in (-3,1,4.5):
            b('helm','bronze',s*6.5,57,z,2,4,2)
            b('helm','gold',s*6.5,59,z,2.5,1,2)
    crest(r,'helm',54.5,10,1,'gold','ember')
    b('vault','wine',0,41,9,17,3.5,4,'braid')
    b('vault','brass',0,39,10,19,1,4,'bolts')
    # A pair of displacement hammers inside iron rook-shaped cuffs. Shoulders,
    # elbows, telescopic wrists and fingers all have separate articulation.
    for s,k in SIDES:
        x=25*s
        arm=j('arm'+k,'vault',(18*s,35,0),(-6,0,-s*5))
        b(arm,'lead',19.7*s,35,.5,10,11,12,'flutes')
        b(arm,'pitch',x,30.5,1,9,14,10)
        for n in (1,-1):
            b(arm,'steel',x+3.3*n,29,4,1.5,12,2)
            b(arm,'copper',x+3.3*n,27,4,2.5,6,3,'flutes')
        b(arm,'cast',x,37,0,13,12,15,'quarry')
        b(arm,'patina',x,32.4,0,14,2,16,'bolts')
        b(arm,'bronze',x,41.6,0,14,2,16,'bolts')
        b(arm,'brass',x,42.6,0,14,1,16)
        for i in (-1,0,1):
            for z in (-6,6):
                b(arm,'cast',x+5*i,44.4,z,3.5,4,3)
                b(arm,'patina',x+5*i,46.4,z,4,1,3.5)
        b(arm,'cast',x+5*s,44.5,0,3.5,4,4)
        b(arm,'patina',x+5*s,46.4,0,4,1,4.5)
        b(arm,'wine',x,35,8,7.5,13,1,'banner')
        b(arm,'bronze',x,40.5,8.5,9,1.5,1.5,'bolts')
        gear(r,arm,'sprocket'+k,x+6.6*s,37,0,5,'x','bronze')
        fore=j('fore'+k,arm,(x,24.5,1),(-11,0,s*7))
        b(fore,'pitch',x,24,2,10,9,10,'bolts')
        gear(r,fore,'elbow'+k,x+5*s,24,2,4,'x','brass')
        for i in (-1,1):
            b(fore,'steel',x+3*i,19,6,2,10,2,'flutes')
        b(fore,'bronze',x,20,6,12,3,12,'bolts')
        sleeve=j('ram'+k,fore,(x,18,6))
        b(sleeve,'steel',x,18,6,6,13,7,'flutes')
        b(sleeve,'patina',x,16,6,8.5,2,9,'bolts')
        b(sleeve,'ember',x,15,6,8,.5,8)
        wrist=j('piston'+k,fore,(x,18,6))
        b(wrist,'steel',x,17,6,8,12,8,'flutes')
        b(wrist,'cast',x,14,8,13,10,14,'vents')
        b(wrist,'patina',x,17,8,14,2,14.5,'bolts')
        b(wrist,'pitch',x,9.5,9,14,5,16,'quarry')
        b(wrist,'bronze',x,8.3,9,14.5,2.5,16.5,'bolts')
        b(wrist,'steel',x,6.6,9,14,2,16,'strike_plate')
        for n in range(-1,2):
            finger=j('claw'+k+str(n+1),wrist,(x+4.4*n,14,14.5))
            b(finger,'cast',x+4.4*n,12,15.5,4,7,4,'flutes')
            b(finger,'brass',x+4.4*n,10.2,16,3.5,1,4)
            b(finger,'pitch',x+4.4*n,8,16,3.5,3.5,4)
            b(finger,'lead',x+4.4*n,7.3,17,4,1.5,3,'bolts')
            b(wrist,'ember',x+4.4*n,18.8,12.4,1.5,2.5,2)
        b(wrist,'patina',x-s*6.6,11.5,12,3,6,6,'bolts')
        crest(r,arm,35.8,8.45,1,'brass','ember',x)
    # Lift the entire crown, keeping the collar and tabard bolted to the vault.
    moving={'helm'}
    for name,p in r.nodes.items():
        if p['parent'] in moving:moving.add(name)
        if name in moving:
            def raised(v):return (v[0],v[1]+2.5,v[2])
            p['org']=raised(p['org'])
            p['boxes']=[(key,raised(loc)) for key,loc in p['boxes']]
    return r


def opened():
    table={}
    for sign,k in SIDES:
        table['port'+k]=[0,-sign*18,sign*4,sign*15,0,-1.7]
        table['flue'+k]=[0,0,sign*9,0,-9,0]
        table['spire'+k]=[0,0,sign*10,0,-2,0]
        table['arm'+k]=[1,0,-sign*6]
    return table



def puppet(r,bar,s,key,x,y,z):
    # The wooden cross, strings and the doll share one plumb joint. Cuts of the
    # hand balance each other, keeping both line ends on their puppets' wrists.
    j,b=r.joint,r.box
    br=j('control'+key,bar,(x,y,z))
    b(br,'patina',x,y,z,13,1.5,1.5,'bolts')
    b(br,'wire',x,y+.42,z+.8,11,.5,.5)
    b(br,'bronze',x,y,z,1.5,1.5,8)
    for d in (-1,1):
        b(br,'gold',x+6*d,y,z,1.5,2,2)
        b(br,'frost',x+6*d,y-.7,z+.5,1,1.5,1.5)
    joint=j('marionette'+key,br,(x,y-1,z))
    base=y-21
    light=s<0
    metal='bisque' if light else 'onyx'
    gem='soul' if light else 'frost'
    for d,l in SIDES:
        edge=(x+d*5.2,base-1,z+.3)
        span(r,joint,'gut'+key+l,(x+d*6,y-1,z),edge,.5,'wire')
        span(r,joint,'baud'+key+l,(x+d*1.6,base-4.1,z+.3),edge,1.5,metal,2)
        b(joint,'gold',*edge,1.5,1.5,1.5)
        b(joint,'lead',x+d*1.55,base-8.8,z,1.5,4,2)
        b(joint,metal,x+d*1.55,base-10.9,z+.35,2.5,2,3)
    b(joint,'pitch',x,base-4.3,z,4,6,3)
    b(joint,metal,x,base-4.7,z+.4,5,4.5,4,'bolts')
    b(joint,'gold',x,base-6.75,z,5.5,1,4.5)
    b(joint,gem,x,base-4.5,z+2.35,1.5,1.5,.5)
    b(joint,metal,x,base,z,5,5,4.5,'bolts')
    b(joint,'pitch',x,base,z+2,4.5,1.5,1)
    for d in (-1,1):
        b(joint,gem,x+d,base,z+2.5,1,.5,.5)
    if light:
        # Ivory pawn, bent kettle helm.
        b(joint,'wire',x,base+1.5,z,6,1,5.5)
        b(joint,metal,x,base+2.5,z,4,1.5,4)
        b(joint,'wire',x,base+3.6,z,1,1.5,1)
    else:
        # The paired puppet is a black king, recognizable by its forked crown.
        b(joint,'gold',x,base+2.4,z,6,1.5,5)
        for t in (-1,0,1):b(joint,'wire',x+t*2.35,base+3.7,z+.75,1,3 if not t else 2,2)
        b(joint,'frost',x,base+3.1,z+2.6,1,1,1)
        b(joint,'purple',x,base-5.7,z-2.2,6,10,1,'lozenge')

def hand(r,parent,key,start,end,side,long=False):
    x,y,z=end
    b,j=r.box,r.joint
    palm=j('palm'+key,parent,start)
    span(r,palm,'hand'+key,start,end,3.5,'silver',2,'flutes')
    b(palm,'wire',*end,3.5,1.5,2.5)
    for n in range(3):
        q=x+(n-1)*1.25
        if long:
            digit=j('finger'+key+str(n),palm,(q,y,z),(8+8*n,0,side*(3-n*3)))
            b(digit,'bisque',q,y-1.6,z,1,3,1)
            b(digit,'wire',q,y-3,z,1,1,1.5)
            b(digit,'silver',q,y-3.9,z+.6,1,1.5,1)
        else:
            b(palm,'bisque',q,y+.3,z+.9,1,2.5,1)
            b(palm,'wire',q,y-.95,z+.75,1,1,1)
    b(palm,'bisque',x-side*1.9,y+.12,z,1.5,2.5,1.5)
    return palm

def madonna():
    r=Rig(C);j,b=r.joint,r.box
    j('suspended','body',(0,33,0))
    j('bodice','suspended',(0,35,0))
    j('nun','bodice',(0,49,1))
    # A vacant bell skirt. Each rib is suspended separately and the interior
    # spindle remains visible through the slit in the black velvet.
    b('suspended','pitch',0,33,0,10,5,9,'flutes')
    b('suspended','gold',0,32.5,0,13,1,11)
    b('suspended','lead',0,29,0,11,6,9)
    b('suspended','onyx',0,26,0,13,4,10,'flutes')
    b('suspended','wire',0,27,0,14,1,11)
    j('bobbin','suspended',(0,21,0))
    for yy,w in [(26,9),(16,8),(10,6)]:
        b('bobbin','lead',0,yy-1,0,w,3,w)
        b('bobbin','gold',0,yy,0,w+1,1,w+1)
        b('bobbin','frost',0,yy-2,0,w-2,1.5,w-2)
    b('bobbin','silver',0,17,0,3,19,3,'flutes')
    b('bobbin','soul',0,6.6,0,2,4,2)
    b('bobbin','gold',0,4.5,0,1,3,1)
    # Bell gores splayed in a continuous circle; the front is an open lancet.
    for i,angle in enumerate([20,49,78,107,136,165,195,224,253,282,311,340]):
        at=j('gore'+str(i),'suspended',(0,29,0),(0,angle,0))
        root=j('silk'+str(i),at,(0,29,4.5),(-15 if i in (0,11) else -21,0,0))
        edge=abs(180-angle)/180
        n=22 if i in (0,11) else 24.5 if i in (1,10) else 26
        for k in range(3):
            y=29-(k+.5)*n/3
            width=4+2*k
            b(root,'onyx' if i%2 else 'velvet',0,y,5,width,round((n/3+1)*2)/2,2,'flutes')
            b(root,'lead',2.2+k,y,5.5,1,round((n/3+1)*2)/2,1.5)
        b(root,'purple' if i%2 else 'onyx',0,29-n*.6,6.2,4.5,round(n*1.5)/2,1,'lozenge')
        b(root,'wire',0,29-n,5.7,8.5,1,2)
        b(root,'silver',0,30-n,5.4,8.5,1,1.5)
        b(root,'lead',0,28-n,5,6,2,2)
        b(root,'wire',0,26.8-n,5,3,1,1.5)
        b(root,'frost',0,26-n,5,1.5,1.5,1.5)
        if i not in (0,11):
            b(root,'wire',-2,28.5-n,5,1,2.5,1)
            b(root,'silver',2,27.5-n,5,.5,4.5,.5)
    for s,k in SIDES:
        span(r,'suspended','rib'+k,(s*2,30,6),(s*11,12,10),1,'wire')
        span(r,'suspended','thorn'+k,(s*11,12,10),(s*12,6,11),1.5,'silver')
    gear(r,'suspended','rose',0,29,6,4,'z','wire')
    crest(r,'suspended',29,7,1,'silver','frost')
    for s,k in SIDES:
        b('bodice','lead',s*3.35,39,-.5,2,13,4,'flutes')
        b('bodice','gold',s*3.35,38,1.35,1,10,1)
        b('bodice','onyx',s*4,43,.5,6,9,7,'bolts')
        b('bodice','purple',s*5.1,45,2,5,4,6,'braid')
        for n in range(5):
            plate(r,'bodice','corset'+k+str(n),s*(2.5+.54*n),34.8+n*2.05,4.2,6.5+n*.5,1,1.5,21*s,'wire' if n in (0,4) else 'silver')
        sash=plate(r,'bodice','stole'+k,s*7.9,37,4.2,3,21,1,s*5,'purple','lozenge')
        b(sash,'wire',s*7.9,26.8,4.2,3,1,1.5)
        b(sash,'frost',s*7.9,25.25,4.2,1.5,2,1.5)
    b('bodice','onyx',0,39.2,.1,8,13,7,'flutes')
    b('bodice','soul',0,38.5,3.9,1.5,12,1)
    b('bodice','steel',0,46,-.1,17,3,7,'bolts')
    b('bodice','onyx',0,47,1,13,3,9)
    b('bodice','wire',0,48,1,12,1,10)
    crest(r,'bodice',43,6,1,'gold','soul')
    # Escapement spine visible from the back.
    for i in range(3):
        gear(r,'bodice','spine'+str(i),0,34+i*6,-5,3.5,'z','wire' if i%2 else 'patina')
    b('bodice','onyx',0,40,-5.7,2,20,1,'flutes')
    for i in range(3):b('bodice','soul',0,34+i*6,-6.5,1.5,2,1)


    # A pointed double arch behind the face, rather than a solid disc.
    for s,k in SIDES:
        cage=j('relic'+k,'bodice',(s*5,45,-6))
        for layer in (0,1):
            points=[(5,43),(12,49),(15,58),(14,64),(9,70),(0,77)]
            points=[(s*(x*(1-.18*layer)),y-(.9*layer if y>62 else 0),-7+layer) for x,y in points]
            for i,(p,q) in enumerate(zip(points,points[1:])):
                span(r,cage,'arch'+k+str(layer)+'_'+str(i),p,q,1.5 if not layer else .5,'wire' if not layer else 'silver',1.5)
            if not layer:
                for i,(x,y,z) in enumerate(points[1:-1]):
                    plate(r,cage,'gilt'+k+str(i),x,y,z,3,3,2,45,'wire')
                    plate(r,cage,'amethyst'+k+str(i),x,y,z+1,1.5,1.5,1,45,'frost')
        for n in range(3):
            x=s*(16.1-2*n*n*.58)
            y=62.5+4.4*n
            length=5+n
            span(r,cage,'pinion'+k+str(n),(x-s*2,y-2,-7),(x+s*3.5,y+length,-7),1,'silver')
            span(r,cage,'pinionC'+k+str(n),(x-s*2,y-2,-7),(x+s*1.6,y+length-1,-7),1,'wire')
            plate(r,cage,'star'+k+str(n),x+s*3.4,y+length,-7,1.5,1.5,2,45,'soul')
        b(cage,'wire',s*16,54,-7,.5,10,.5)
        b(cage,'frost',s*16,48.5,-7,1.5,2,1.5)
    b('nun','lead',0,50,1,5,6,6,'flutes')
    b('nun','wire',0,50,1,7,1.5,7)
    b('nun','onyx',0,57,-1,13,16,11,'flutes')
    b('nun','purple',0,63,0,13,5,10,'flutes')
    b('nun','onyx',0,66,-.5,10,3,9)
    b('nun','wire',0,64,5,12,2,2)
    b('nun','pitch',0,57,4.4,11,13,4)
    for s,k in SIDES:
        b('nun','silver',s*4.85,56.5,5.25,2,10,3,'flutes')
        b('nun','gold',s*5.7,57,4,1,12,2)
        b('nun','wire',s*6,56,1.5,2,4,5,'bars')
        b('nun','soul',s*6.8,56,2,1.5,2,2)
        # Veil falls along the cheeks in layers. Its pins fan back on the second toll.
        veil=j('veil'+k,'nun',(s*6,63,-.5),(-5,0,s*-10))
        for n in range(3):
            b(veil,'onyx' if n!=1 else 'purple',s*(6.85+n*.95),54+n*.5,2.4-3*n,3,22-n,4,'flutes')
        b(veil,'wire',s*6,54,4.5,1,22,1)
        b(veil,'lead',s*7.5,54,4.2,1,22,1,'flutes')
        b(veil,'gold',s*7,43,3.8,3,2,2)
        for n in (0,1):
            b(veil,'wire',s*(6.5+n*1.4),41-n*1.5,3.4,.5,4+3*n,.5)
            b(veil,'soul',s*(6.5+n*1.4),38.5-n*3,3.4,1,2,1)
        panel=j('train'+k,'nun',(s*4,63,-5),(11,0,-s*6))
        b(panel,'onyx',s*4,47,-6,9,35,3,'flutes')
        b(panel,'purple',s*5,49,-7.3,5,31,1,'lozenge')
        b(panel,'wire',s*8.15,47,-7,.5,34,.5)
        b(panel,'wire',s*4,30.5,-6,9,1,3)
        b(panel,'silver',s*4,28,-6,5,4,2)
        b(panel,'frost',s*4,25,-6,1.5,3,1.5)
    # A fired porcelain mask, framed with black ebony fittings. Below it a hollow face.
    gear(r,'nun','facial',0,57.4,6.6,4,'z','patina')
    b('nun','onyx',0,54.1,7,6,4,2,'bars')
    b('nun','frost',0,58,7.8,6,1,1)
    b('nun','soul',0,57,8.1,2,4,1)
    for s,k in SIDES:
        mask=j('visor'+k,'nun',(s*5,57.1,8.65))
        b(mask,'bisque',s*2.5,57.1,8.65,5,11,1.5,'madonna'+k)
        b(mask,'bisque',s*1.75,51.5,8.6,3.5,1.5,1)
        b(mask,'wire',s*1.25,50.75,8.5,2.5,.5,1)
        b(mask,'wire',s*5,57.75,8.6,.5,10,1.5)
        b(mask,'lead',s*4.65,52,8.1,1,2,1)
        plate(r,'nun','needle'+k,s*2.75,58.8,7.4,4,1,1,s*19,'wire')
        b('nun','frost',s*3.2,56.8,7.5,1,2.5,1)
        b('nun','silver',s*2.9,54.1,7.3,1,4,1)
        plate(r,'nun','band'+k,3.65*s,62.6,8.15,8,1.5,2,s*19,'wire')
        plate(r,'nun','diadem'+k,4.1*s,66.1,4,2,10,2,s*22,'silver','flutes')
        plate(r,'nun','diademTip'+k,6.5*s,72.15,4,1,6,1,s*24,'wire')
        b('nun','wire',2*s,66,4,1,9,1)
    crest(r,'nun',63.1,8.6,1,'wire','frost')
    b('nun','wire',0,68.5,5,1.5,10,1.5)
    b('nun','silver',0,68,5.1,5,1,1)
    b('nun','frost',0,73.6,5,1.5,2,1.5)
    # Six complete shoulder / elbow / wrist chains. Top hands carry the puppet
    # crosses, middle hands spread their claws and lower hands wield scissors.
    for s,k in SIDES:
        def vec(x,y,z):return (s*x,y,z)
        rows=[('high',vec(8,46,-2),vec(20.5,50,-1),vec(26.5,60,3),vec(31,59,5)),
              ('mid',vec(8,43,.5),vec(17,37,-.3),vec(20,46,5.5),vec(22,46.6,9)),
              ('low',vec(6,39,2),vec(13.5,32,5),vec(6.5,27.5,11),vec(3.5,26,13))]
        for part,a,e,w,v in rows:
            arm=j(part+k,'bodice',a)
            b(arm,'wire',*a,4.5,5,5,'bolts')
            b(arm,'onyx',a[0],a[1],a[2]+2.4,3.5,3.5,1)
            b(arm,'frost',a[0],a[1],a[2]+3.1,1.5,1.5,1)
            span(r,arm,'sleeve'+part+k,a,tuple((x*.43+y*.57) for x,y in zip(a,e)),3.5,'onyx',4.5,'flutes')
            span(r,arm,'link'+part+k,tuple(x*.55+y*.45 for x,y in zip(a,e)),e,2.5,'silver',3,'flutes')
            span(r,arm,'strut'+part+k,tuple(z+u for z,u in zip(a,[0,1,-1.7])),tuple(z+u for z,u in zip(e,[0,1,-1.7])),1,'wire')
            el=j('elbow'+part+k,arm,e)
            b(el,'patina',*e,4,4,4,'bolts')
            b(el,'wire',e[0],e[1],e[2]+2,3,3,1)
            b(el,'soul',e[0],e[1],e[2]+3,1.5,1.5,1)
            span(r,el,'radius'+part+k,e,w,2,'silver',2.5,'flutes')
            span(r,el,'ulna'+part+k,(e[0]-s,e[1],e[2]+1.5),(w[0]-s,w[1],w[2]+1.5),1,'wire')
            span(r,el,'vambrace'+part+k,tuple(x*.6+y*.4 for x,y in zip(e,w)),tuple(x*.1+y*.9 for x,y in zip(e,w)),3.5,'purple',3.5,'lozenge')
            b(el,'wire',*w,3.5,2,3.5)
            h=hand(r,el,part+k,w,v,s,part=='mid')
            if part=='high':puppet(r,h,s,k,*v)
            if part=='mid':
                span(r,h,'nail'+k,(v[0],v[1]+1,v[2]+1),(v[0]+s*1.5,51.5,9),1,'wire')
                b(h,'soul',v[0]+s*1.5,52,9,1.5,1.5,1.5)
    # The shears cross at a brass pin. Each real handle belongs to one blade.
    j('shears','bodice',(0,22.5,13.2))
    for s,k in SIDES:
        blade=j('blade'+k,'shears',(0,22.5,13.2),(0,0,s*21))
        z=13.45+.4*s
        hoop(r,blade,'loop'+k,0,27,z,2.45,12,1,1,'wire')
        b(blade,'gold',0,23.5,z,1.5,3,1)
        for n in range(3):
            b(blade,'silver',s*(.65-.18*n),19.7-n*5,z,2.5-n*.5,5.5,1)
            b(blade,'wire',s*(1.85-.44*n),19.7-n*5,z+.1,.5,5.5,1)
        b(blade,'silver',0,6.5,z,1,2.5,1)
    crest(r,'shears',22.5,14,1,'wire','soul')
    return r

def released():
    shifts={'nun':[4,0,0]}
    for s,k in SIDES:
        shifts['visor'+k]=[0,-s*62,s*13,5*s,-.6,-1.4]
        shifts['veil'+k]=[0,0,-s*14]
        shifts['relic'+k]=[0,0,s*20]
        shifts['train'+k]=[6,0,-s*9]
        shifts['mid'+k]=[-8,0,s*6]
    for i in range(12):shifts['silk'+str(i)]=[-5,0,0]
    return shifts

def recolor(source,role,late,emit=False):
    data=list(source.get_flattened_data() if hasattr(source,'get_flattened_data') else source.getdata())
    palette=(
        {'soul':'511125 831827 b93028 ef5224 ff9524 ffd25c fffdbc','ember':'3b1320 72172b b02d26 eb4b28 ff813b ffc25c fff8ac'} if not late else
        {'soul':'640b1b 8b1720 d83213 f47318 ffb22f fff699 fffff4','ember':'410f10 86121a c52119 e8350d f76420 ffd03a ffffca','verdigris':'190d17 2b131c 491e22 6a2221 99372a cd5a31 f68a3a'}
    ) if role==B else (
        {'soul':'190b38 282466 1753a1 209cc2 56dbf4 a6fcff f5ffff','frost':'110f2b 321c74 6432c1 984fed bd90ff ebd1ff fffbff','ember':'321224 722651 962868 b73473 dc538b ff94b9 ffdcec'} if not late else
        {'soul':'320e3e 62105b 891168 b8146e ef3a7d ff87ad fff4de','frost':'2a0a23 430d48 8d1c5f c02582 f64194 ff8cc3 ffe1ea','purple':'130a1a 250920 3e102a 651631 851835 a02c48 ed5561'}
    )
    table={}
    for m,pal in palette.items():table.update(zip(court.ramps[m],ramp(pal)))
    out=source.copy()
    out.putdata([table.get(v,v) for v in data])
    return out

def export(r,clips,phase):
    before_paint=court.paint
    before_clip=court.motions
    court.paint=skin
    court.motions=lambda role,parts:clips
    try:data=r.build()
    finally:
        court.paint=before_paint
        court.motions=before_clip
    for name,c in clips.items():
        assert all(len(tr)==len(c['times']) for tr in c['joints'].values()),name
        assert all(a<b for a,b in zip(c['times'],c['times'][1:]))
    (ASSETS/'rigs'/(r.id+'.json')).write_text(json.dumps(data,separators=(',',':'))+'\n','utf8')
    models=MODELS/'endgame'
    models.mkdir(exist_ok=True,parents=True)
    for late,suffix in enumerate(['','_cracked']):
        image=recolor(r.image,r.id,late)
        image.save(SKINS/(r.id+suffix+'.png'))
        glow=recolor(r.emit,r.id,late,True)
        glow.save(SKINS/(r.id+('_red' if late else '')+'_glow.png'))
        src=io.BytesIO()
        image.save(src,format='PNG')
        bb=r.bbmodel(data,src.getvalue(),0,suffix)
        els={e['uuid']:e for e in bb['elements']}
        def move(n,delta):
            if isinstance(n,str):
                el=els[n]
                for key in ['from','to','origin']:el[key]=[round(a+b,4) for a,b in zip(el[key],delta)]
                return
            pose=(phase.get(n['name'],[]) if late else [])+[0]*6
            delta=[a+b*c for a,b,c in zip(delta,pose[3:6],[-1,-1,1])]
            n['origin']=[round(a+b,4) for a,b in zip(n['origin'],delta)]
            n['rotation']=[round(a+b*c,4) for a,b,c in zip(n['rotation'],pose[:3],[-1,-1,1])]
            for child in n['children']:move(child,delta)
        for node in bb['outliner']:move(node,[0,0,0])
        (models/(r.id+suffix+'.bbmodel')).write_text(json.dumps(bb,separators=(',',':'))+'\n','utf8')
    print(r.id,len(els),'cuboids',len(data['parts']),'joints, sheet',r.sz,'clips',len(clips),flush=True)

def contact(name,phase,output,ex=None,sz=3.0):
    out=Image.new('RGB',(1740,615),'#282630')
    for i,angle in enumerate([0,-31,141]):
        pose=phase if i==1 else {}
        if ex and i==1:pose=combine(phase,keypose(name,*ex))
        im=render(name,angle,4 if i==0 else 10,pose=pose,damage=int(i==1),S=sz,ao=True)
        im.thumbnail((570,590),Image.Resampling.LANCZOS)
        out.paste(im,(i*580+(580-im.width)//2,(615-im.height)//2),im)
    out.save(output/(name+'.png'))

def combine(p,q,scale=1.):
    return {k:[a+b*scale for a,b in zip(p.get(k,[])+[0]*6,q.get(k,[])+[0]*6)][:6] for k in p.keys()|q.keys()}

def change(table):
    return dict(times=[0,1],hold=True,joints={k+'.'+c:[0,v] for k,pose in table.items() for c,v in zip(('rx','ry','rz','x','y','z'),pose) if v!=0})

# Action poses. Each arm is a parent -> elbow -> piston or hand chain.
# All four attacks meet the ground mark at frame 24. Runtime retiming
# preserves each weapon's follow-through independently of warning length.
def clip(frames,hold=False):
    channels=('rx','ry','rz','x','y','z')
    joints={}
    for name in sorted({k for t,p in frames for k in p}):
        rows=[(pose.get(name,[])+[0]*6)[:6] for _,pose in frames]
        for c,values in zip(channels,zip(*rows)):
            if any(abs(v)>.0001 for v in values):
                joints[name+'.'+c]=[round(float(v),4) for v in values]
    return dict(times=[t for t,p in frames],hold=hold,joints=joints)

def duke_pose(torso=(0,0,0,0,0,0),look=0,left=(0,0,0,0,0),right=None,steam=0):
    # Shoulder lift, elbow, square wrist, piston stroke, abduction.
    pose={'vault':list(torso),'helm':[look,-torso[1]*.6,-torso[2]*.4]}
    for s,k in SIDES:
        arm,elbow,wrist,stroke,wing=left if k=='L' or right is None else right
        pose['arm'+k]=[arm,0,-s*wing]
        pose['fore'+k]=[elbow,0,s*wing*.48]
        pose['ram'+k]=[0,0,0,0,stroke*.48,0]
        pose['piston'+k]=[wrist,0,s*wing*.35,0,stroke,0]
        pose['sprocket'+k]=[elbow*.65,0,0]
        pose['elbow'+k]=[arm*.7,0,0]
        pose['tail'+k]=[min(13,torso[0]*.85),0,s*(wing*.36-torso[2])]
        pose['flue'+k]=[0,0,s*steam*.4,0,-steam,0]
        for n in range(3):pose['claw'+k+str(n)]=[min(10,-elbow*.42)-stroke*.65,0,0]
    return pose

def duke_actions():
    p=duke_pose
    pull=p((-7,0,0,0,-.8,0),8,(-18,-16,11,-4,4),steam=2)
    raised=p((-11,0,0,0,-2,1.8),13,(-71,-27,34,-4,6),steam=3)
    split=p((-7,0,0,0,-1,0),9,(-45,-20,32,-1,6),steam=1)
    fall=p((6,0,0,0,2,-2),-1,(-48,-24,36,1,4))
    strike=p((21,0,0,0,3,-4),-12,(-26,-13,35,19,1),steam=8)
    recoil=p((12,0,0,0,1.5,-2),-8,(-21,-10,28,5,3),steam=5)
    aim=p((0,3,1,0,2,1),2,(-37,-28,28,-1,6),(-25,-14,19,-1,5),steam=4)
    cannons=p((3,0,0,0,1,1),-2,(-54,-33,9,4,0),steam=6)
    kick=p((-7,0,0,0,-1,4),4,(-47,-38,3,-4,5),steam=11)
    command=p((-3,-7,4,0,0,0),9,(0,-6,9,0,5),(-60,-32,23,-2,7))
    volley=p((-6,-6,3,0,-1,0),13,(-11,-9,12,0,6),(-101,-12,28,1,6),7)
    hammer=p((11,9,-4,0,1,-1),-6,(-12,-19,20,1,10),(-30,-18,41,9,0),8)
    brace=p((8,0,0,0,3,0),-8,(-20,-14,15,-.5,13),steam=7)
    lunge=p((13,0,0,0,1,-4),-9,(8,-19,21,0,9),steam=11)
    return {
     'change':change(opened()),
     'strike1':clip([(0,{}),(7,pull),(16,raised),(20,raised),(22,fall),(24,strike),(26,strike),(29,recoil),(36,{})]),
     'strike2':clip([(0,{}),(8,aim),(17,cannons),(23,cannons),(24,kick),(27,kick),(31,split),(36,{})]),
     'strike3':clip([(0,{}),(8,command),(17,volley),(21,volley),(24,hammer),(26,hammer),(30,command),(36,{})]),
     'strike4':clip([(0,{}),(6,pull),(14,brace),(20,brace),(23,lunge),(24,strike),(26,recoil),(31,brace),(36,{})]),
     'court':clip([(0,{}),(6,p((-2,-4,2),1,(-34,-22,13,0,5))),(13,p((5,4,-1),-3,(-32,-13,10,5,3))),(16,p((3,3,0),-2,(-27,-11,11,2,4))),(28,{})]),
     'fall':clip([(0,{}),(4,brace),(7,p((-9,0,3,0,-2,2),-3,(-47,-20,16,2,11),steam=9)),
        (13,{'vault':[14,7,-4,0,9,0],'collar':[18,0,0],'armL':[-6,0,-14,6,0,0],'armR':[9,0,21,-7,0,0]}),
        (19,{'vault':[32,8,2,0,16,-3],'collar':[29,0,11,0,0,-7],'armL':[-8,4,-25,19,3,2],'armR':[-9,-15,28,-18,1,3],
              'flueL':[12,0,35,5,-12,0],'flueR':[8,2,-38,-6,-10,0],'portL':[15,0,-26,5,0,-9],'portR':[20,0,28,-5,0,-11]})],True)
    }

def align(a,b):
    # Shortest swing taking one bone vector to another.
    a,b=a/np.linalg.norm(a),b/np.linalg.norm(b)
    x,y,z=np.cross(a,b)
    skew=np.array([[0,-z,y],[z,0,-x],[-y,x,0]])
    return np.eye(3)+skew+skew@skew/(1+a@b)

def angles(m):
    return list(np.degrees([math.atan2(m[2,1],m[2,2]),math.asin(np.clip(-m[2,0],-1,1)),math.atan2(m[1,0],m[0,0])]))

def shears(pose,opening,pitch,lift,reach):
    # Two independent arms reach their own grip on a single pin. Solve in
    # bodice-local Java coordinates and keep each hand tangent to its ring.
    from court_preview import rot
    turn=rot((pitch,0,0))
    advance=np.array([0,-lift,-reach])
    pose['shears']=[pitch,0,0,*advance]
    for s,k in SIDES:
        j=lambda x,y,z:np.array([s*x,-y,-z])*2.
        a,e,w,h=j(6,39,2),j(13.5,32,5),j(6.5,27.5,11),j(3.5,26,13)
        pin=j(0,22.5,13.2)
        grip=turn@rot((0,0,opening*s))
        tip=pin+advance+grip@(h-pin)
        # Wrist can pitch independently of the upper arm.
        palm=rot((pitch*.5,0,opening*s*.62))
        end=tip-palm@(h-w)
        v=end-a
        u=v/np.linalg.norm(v)
        r1,r2=np.linalg.norm(e-a),np.linalg.norm(w-e)
        reach2=np.linalg.norm(v)
        assert abs(r1-r2)<reach2<r1+r2,(s,opening,pitch,reach2,r1+r2)
        plane=e-a-u*((e-a)@u)
        x=(r1*r1-r2*r2+reach2*reach2)/(2*reach2)
        bend=a+u*x+math.sqrt(max(0,r1*r1-x*x))*plane/np.linalg.norm(plane)
        arm=align(e-a,bend-a)
        fore=align(w-e,end-bend)
        pose['low'+k]=angles(arm)
        pose['elbowlow'+k]=angles(arm.T@fore)
        pose['palmlow'+k]=angles(fore.T@palm)
        pose['blade'+k]=[0,0,s*opening]
        assert np.linalg.norm(a+arm@(e-a)+fore@(w-e)+palm@(h-w)-tip)<.001

def madonna_pose(torso=(0,0,0),look=0,left=(0,0,0,0,0),right=None,tools=None,hover=0):
    from court_preview import rot
    pose={'bodice':list(torso),'nun':[look,-torso[1]*.6,-torso[2]*.75],
          'suspended':[0,0,0,0,-hover,0]}
    for s,k in SIDES:
        # The upper wrists lead, while the little courtiers stay on a plumb line.
        lift,thrust,relax,draw,swing=left if k=='L' or right is None else right
        pose['high'+k]=[-thrust*.18,s*thrust,-s*lift]
        pose['elbowhigh'+k]=[-thrust*.28,-s*thrust*.19,s*lift*.52]
        pose['palmhigh'+k]=[thrust*.32,0,s*lift*.28]
        m=rot(torso[:3])
        for name in ['high','elbowhigh','palmhigh']:m=m@rot(pose[name+k])
        pose['control'+k]=angles(m.T@rot((0,s*thrust*.5,s*swing*.2)))
        pose['marionette'+k]=[swing*.32,0,s*swing]
        pose['mid'+k]=[0,s*draw*.33,s*relax]
        pose['elbowmid'+k]=[draw*.53,s*draw*.9,-s*(relax*.92+draw*.27)]
        pose['palmmid'+k]=[-draw*.47,0,s*relax*.5]
        for n in range(3):pose['fingermid'+k+str(n)]=[-draw*.6-(n-1)*relax*.38,0,s*relax*.32]
        pose['train'+k]=[hover*.55,0,s*lift*.2]
    if tools:shears(pose,*tools)
    return pose

def madonna_actions():
    p=madonna_pose
    pull=p((-5,-5,2),6,(6,3,-7,7,-4),tools=(8,-17,4,0),hover=2)
    open_=p((-4,-7,2),6,(13,5,-11,11,7),tools=(25,-47,9,3),hover=5)
    snip=p((12,8,-2,0,0,-3),-6,(-11,11,8,19,-7),tools=(-18,-76,10,7),hover=-.5)
    follow=p((7,4,-1),-3,(-5,7,5,11,-3),tools=(-16,-59,8,6),hover=.1)
    reset=p((1,1,1),2,(3,3,2,3,3),tools=(-9,-27,4,3),hover=1)
    gather=p((-3,0,0),8,(7,7,4,14,4),hover=2)
    reach=p((6,0,0,0,0,-1),-2,(9,16,6,36,6),hover=5)
    tug=p((-7,0,0),11,(14,-4,-12,-12,-10),hover=7)
    white=p((2,-4,-3),5,(-5,5,14,4,3),(16,4,-7,17,6),hover=2)
    black=p((-4,4,3),6,(21,12,8,21,6),(-3,4,6,11,-3),hover=5)
    plunge=p((11,0,0,0,0,-3),-3,(-18,10,13,28,-5),hover=-.25)
    crown=p((-4,0,0),3,(21,3,11,6,6),hover=6)
    web=p((3,0,0),3,(-8,3,-18,18,-6),hover=1)
    return {
     'change':change(released()),
     'strike1':clip([(0,{}),(7,pull),(16,open_),(21,open_),(24,snip),(26,snip),(29,follow),(32,reset),(36,{})]),
     'strike2':clip([(0,{}),(7,gather),(15,reach),(22,reach),(24,tug),(27,tug),(31,gather),(36,{})]),
     'strike3':clip([(0,{}),(8,white),(17,black),(21,crown),(24,plunge),(27,plunge),(31,gather),(36,{})]),
     'strike4':clip([(0,{}),(6,white),(11,black),(18,crown),(21,crown),(24,web),(27,web),(32,gather),(36,{})]),
     'needle':clip([(0,{}),(11,white),(18,reach),(22,reach),(24,tug),(28,gather),(36,{})]),
     'court':clip([(0,{}),(6,white),(11,p((0,3,-1),4,(0,1,3,11,0),(-9,8,8,29,-5),hover=.6)),(19,black),(28,{})]),
     'fall':clip([(0,{}),(4,reach),(7,crown),(11,{'nun':[27,0,4],'suspended':[7,0,2,0,3,0],
              'highL':[-10,7,42],'highR':[-10,-7,-43],'relicL':[3,0,31],'relicR':[3,0,-31]}),
        (19,{'nun':[38,7,-5],'suspended':[13,0,4,0,20,0],'highL':[-12,8,69],'highR':[-12,-8,-69],
              'relicL':[8,4,58,14,9,0],'relicR':[8,-4,-57,-14,9,0],'visorL':[7,13,16,10,15,-9],
              'visorR':[7,-13,-16,-10,15,-9],'bladeL':[0,0,45,11,5,0],'bladeR':[0,0,-48,-12,6,0]})],True)
    }

def actions(role):
    return duke_actions() if role==B else madonna_actions()

if __name__=='__main__':
    for role,model,transform in [(B,duke,opened),(C,madonna,released)]:
        export(model(),actions(role),transform())
