"""Geometry and two-link kinematics for the clockwork royal household.
Authoring units are sixteenths of a block, with up and forward positive.
The lower hand supports the pommel while the sword hand changes its grip.
"""
import math
import numpy as np

# A pair of new die sizes. The drawings omit just the peripheral edge
# pixels and two empty rows so the eye and smile keep their stroke weight.
def plate_grid(king):
    return (list(range(1,19 if king else 15)),[i for i in range(18) if i not in (1,12 if king else 11)])

def head_fit(r,king):
    neck=32.5 if king else 45.5
    rim=42.2 if king else 55.
    def place(pos,crown):
        x,y,z=pos
        if crown:
            # Broaden the band and raise the outer spires. Keep the highest
            # tip at its old altitude so the collision shape remains valid.
            grow=1.115 if king else 1.075
            return (x*grow,neck+(rim-neck)*.90+(y-rim)*(1.13 if king else 1.15),z*1.04)
        return (x*.90,neck+(y-neck)*.90,z*.90)
    nodes={'head'}
    for n,node in r.nodes.items():
        if n not in nodes and node['parent'] not in nodes:continue
        nodes.add(n)
        if 'Arc' in n:continue
        top=n.startswith(('ray','crown','headSeal'))
        node['org']=place(node['org'],top)
        boxes=node['boxes']
        node['boxes']=[]
        for (mat,dims,dec),pos in boxes:
            crown=top or (n=='head' and pos[1]>rim-.25)
            scales=((1.115 if king else 1.075),1.13 if king else 1.15,1.04) if crown else (.9,.9,.9)
            w,h,d=[max(1,round(a*b))/2 for a,b in zip(dims,scales)]
            r.box(n,mat,*place(pos,crown),w,h,d,dec)

def arc(r,parent,king,y,z,broken=False):
    """Hinged facets traced along a shallow arc, textured from a continuous drawing.
    Use the *outer* surface as the hinge so the crescents touch without gaps.
    """
    cols,rows=plate_grid(king)
    width=len(cols)
    neck=32.5 if king else 45.5
    y=neck+(y-neck)*.90
    z=z*.90+.09
    half=width//2
    mid=4
    outer=3 if king else 2
    bounds=[0,outer,half-mid//2,half+mid//2,width-outer,width]
    angles=[24,11.5,0,-11.5,-24]
    depth=1 if broken else 1.5
    x=0
    z0=z
    joints={}
    for k in (2,3,4):
        length=(bounds[k+1]-bounds[k])*.5
        a=math.radians(angles[k])
        u=x if k==2 else x+length*.5*math.cos(a)
        v=z0 if k==2 else z0+length*.5*math.sin(a)
        for side in (-1,1) if k!=2 else (1,):
            i=k if side>0 else 4-k
            origin=(side*u,y,v)
            key=parent+'Arc'+str(i)
            r.joint(key,parent,origin,(0,angles[i],0))
            r.nodes[key]['damage']=2 if broken else 0
            r.nodes[key]['until']=2 if broken else 1
            joints[i]=(key,*origin)
        x=u+length*.5*math.cos(a)
        z0=v+length*.5*math.sin(a)
    def plate(start,end,top,bottom):
        start,end=[sum(x<t for x in cols) for t in (start,end)]
        top,bottom=[sum(x<t for x in rows) for t in (top,bottom)]
        if top==bottom or start==end:return
        for i,(l,h) in enumerate(zip(bounds,bounds[1:])):
            f,g=max(start,l),min(end,h)
            if f>=g:continue
            key,xx,yy,zz=joints[i]
            name=('shardK' if king else 'shardQ')+'_'+str(f)+'_'+str(top)
            r.box(key,'gold' if king else 'silver',xx+(f+g-l-h)*.25,yy+(len(rows)-top-bottom)*.25,
                zz-depth/2,(g-f)/2,(bottom-top)/2,depth,name)
    return plate

def reveal(r,king):
    head=r.nodes['head']
    y=38.0 if king else 50.2
    z=4.96 if king else 5.47
    # Keep the original painted face intact through the first damage threshold.
    shell=r.joint('masque','head',(0,y,z))
    r.nodes[shell]['until']=1
    pieces=[]
    for key,pos in head['boxes']:
        mat,dims,dec=key
        if dec in ('king','maiden'):
            arc(r,shell,king,pos[1],z+.28)(0,20 if king else 16,0,18)
            continue
        if not king and mat=='enamel':
            pos=(pos[0],pos[1],pos[2]+.27)
        if (not king and (mat in ('enamel','worn') or (mat=='steel' and pos[2]>3))) or (
                king and ((mat=='bronze' and dims[0]>18) or (mat=='brass' and abs(pos[0])<.1 and pos[2]>3))):
            r.nodes[shell]['boxes'].append((key,pos))
        else:
            if mat=='pitch' and dims[2]>=15 and pos[2]<0:
                pos=(pos[0],pos[1],pos[2]-1.5)
            pieces.append((key,pos))
    head['boxes']=pieces
    face=r.joint('underface','head',(0,y,z))
    r.nodes[face]['damage']=2
    b=r.box
    br='gold' if king else 'silver'
    edge='brass' if king else 'worn'
    s=1 if king else -1
    surface=face
    def add(mat,x,dy,dz,w,h,d):
        b(surface,mat,s*x,y+dy,z+dz,w,h,d)
    # A recessed dark skull, bolted temple rails, crossed tendons and a toothed jaw.
    add('pitch',0,.32,-1.48,9,8,2.5)
    add('plate',0,2.73,-.63,8,1.5,1.5)
    add('steel',0,3.54,-.48,6,.5,1)
    for sign in (-1,1):
        add('steel',3.69*sign,.14,-.46,.5,5.5,1)
        add('worn',3.84*sign,-.58,.1,1.5,1.5,1)
        add('pitch',3.81*sign,-.55,.69,.5,.5,.5)
        add('steel',2.93*sign,-2.16,-.02,.5,3.5,.5)
        add('bronze',3.41*sign,-1.66,-.16,.5,2,.5)
        add('worn',2.81*sign,-3.04,.12,1.5,1.5,1)
        add('steel',2.57*sign,-1.05,.34,1.5,.5,.5)
        add('plate',1.72*sign,-.62,.01,1,.5,.5)
        for k in range(2):
            add('copper' if k else 'steel',sign*(.44+k*.43),2.71,-.1,.5,1.5,.5)
    add('pitch',0,-2.53,-.42,5.5,3,1.5)
    add('steel',0,-3.62,.05,5,1,1)
    add('blue',0,-4.05,.1,3.5,.5,1)
    add('worn',0,-1.34,.32,4.5,.5,1)
    for i in range(-3,4):
        h=.5 if (king and i==1) or (not king and i in (-2,2)) else 1
        add('silver' if i%2 else 'steel',i*.66,-1.5-h/2,.67,.5,h,.5)
        if i not in (2,-3):
            add('steel' if king else 'worn',i*.66,-2.91,.54,.5,.5,.5)
    add('worn',0,.41,.13,1,2,1.5)
    add('steel',0,-.52,.62,1.5,.5,.5)
    for sign in (-1,1):add('pitch',.63*sign,-.72,.8,.5,.5,.5)
    # Both sockets need a real lens when the player removes the entire mask.
    # The smaller queen lens normally sits behind the surviving porcelain.
    for sign in (-1,1):
        x=sign*2.08
        big=sign<0
        a=3.5 if big else 3.
        add('steel',x,1.14,-.07,a,2,1.5)
        add('worn',x,1.14,-.08,2,a,1.5)
        add('pitch',x,1.14,.42,a-.5,a-1,.5)
        add('pitch',x,1.14,.43,a-1,a-.5,.5)
        rim='bronze' if king else 'steel'
        add(rim,x,1.14,.66,2 if big else 1.5,1.5,.5)
        add(rim,x,1.14,.69,1.5,2 if big else 1.5,.5)
        add('pitch',x,1.14,.88,1.5,1.5,.5)
        color='ember' if (not king or big) else 'soul'
        add(color,x,1.14,1.14,1,1,.5)
        add('frost' if color=='soul' else 'ember',x-.15,1.32,1.34,.5,.5,.5)
        for k in (-1,1):add(edge,x+k*.68,2.87,.37,.5,.5,.5)
    # Sheared cheek plates and a stair-stepped crack under the brow.
    # Attach the torn lip to the removable mask instead of the exposed skull.
    shell=r.joint('relic','head',(s*3.5,y+2.7,z+1.6),(.6,s*1.6,-s*1.4))
    r.nodes[shell]['damage']=2
    surface=shell
    if king:
        add('gold',3.99,2.36,.62,1.5,3.5,1)
        add('gold',2.9,3.27,.68,2,1,1)
        add('brass',4.26,.15,.65,1,1.5,1)
        add('gold',3.34,-.6,.89,1,.5,.5)
        add('gold',-3.98,-2.51,.44,1,2,1)
        add('brass',-3.31,-3.56,.39,1.5,1,1)
        for i in range(4):add('gold',-3.9+.5*i,3.55+i*.19,.32,.5,1,.5)
    else:
        add('silver',2.91,1.47,.73,2.5,5,1)
        add('enamel',1.85,2.15,.84,1.5,3.5,1)
        add('silver',1.07,3.24,.74,.5,1.5,1)
        add('enamel',2.59,-1.21,.85,1.5,1.5,1)
        add('silver',3.43,-1.9,.8,1,2,1)
        add('silver',-3.52,2.97,.45,1.5,2,.5)
        add('enamel',-2.46,3.51,.55,1,.5,.5)
        add('pitch',2.38,.79,1.37,1.5,.5,.5)
        add('pitch',3.43,1.13,1.34,.5,.5,.5)
        add('worn',2.35,.2,1.35,1.5,.5,.5)
        add('steel',2.12,-.72,1.45,.5,1,.5)
    for i in range(3):add(br,-4.06+i*.43,3.71+i*.13,.5,.5,1,.5)

    # Reuse the painted mask at exact texel positions. The king loses an eye
    # socket and cheek. The queen has an oblique break from brow to jaw.
    spans=(
        [(0,2,4,5),(2,3,4,7),(3,4,3,7),(4,5,2,8),(5,7,0,9),(7,9,0,8),
         (9,10,1,7),(10,11,0,6),(11,12,0,8),(12,13,2,7),(13,14,4,6),
         (14,16,0,0),(16,17,1,3),(17,18,0,3)] if king else
        [(0,1,14,16),(1,3,12,16),(3,4,11,15),(4,5,10,15),(5,6,9,16),
         (6,9,9,16),(9,10,10,16),(10,11,9,15),(11,12,8,16),(12,13,6,16),
         (13,14,7,16),(14,15,9,16),(15,16,8,15),(16,18,10,16)])
    width=20 if king else 16
    fragments=arc(r,shell,king,y+.13,z+2.06,True)
    count=0
    for top,bottom,left,right in spans:
        count+=(bottom-top)*(right-left)
        for start,end in ((0,left),(right,width)):
            if end<=start:continue
            fragments(start,end,top,bottom)
    assert .20<count/(width*18)<.47
    if not king:
        b(shell,'enamel',-.13,y-.30,z+2.02,.5,2,.5)
    for dx,dy in ([(.82,2.38),(1.54,3.04),(.91,-.76),(2.14,-2.36)] if king else
                  [(-.72,2.7),(-1.28,3.15),(-.28,-1.52),(.97,-2.37)]):
        b(shell,edge,s*(-dx),y+dy,z+1.79,.5,.5,.5)

    head_fit(r,king)

SHOULDER_X=9.56
SHOULDER_Y=41.05
GRIP=(0.,32.,16.)
UPPER,LOWER=11.5,14.
def wrist(side):
    # The hinge is on the outside heel of the gauntlet. Solving an arm to
    # the centre of its fist would send the cuff straight into the hilt.
    return [side*1.85,0,1.84]
def rot(v):
    x,y,z=np.deg2rad(v)
    cx,cy,cz=np.cos((x,y,z))
    sx,sy,sz=np.sin((x,y,z))
    return np.array([[cz,-sz,0],[sz,cz,0],[0,0,1]])@np.array([[cy,0,sy],[0,1,0],[-sy,0,cy]])@np.array([[1,0,0],[0,cx,-sx],[0,sx,cx]])

def aim(delta):
    a=delta/np.linalg.norm(delta)
    return np.array([math.degrees(math.asin(np.clip(a[2],-1,1))),0,math.degrees(math.atan2(-a[0],a[1]))])

def armature(state):
    x,y,z,rx,ry,rz,*loose=state
    change,lift=loose[3:5] if len(loose)>=5 else (0,0)
    axis=np.array([1.,-1.,-1.])
    grip=np.array([x,y,z])*axis
    basis=rot([rx,ry,rz])
    pose={'greatsword':(grip*axis,np.array([rx,ry,rz]))}
    for side,s in [('R',-1),('L',1)]:
        shoulder=np.array([s*SHOULDER_X,-SHOULDER_Y,-.4])
        palm=grip+basis@[0,-2.26*s,0]
        if s<0 and lift:
            # The right gauntlet clears the leather. Keep the left hand on
            # the pommel while the sword rotates up past the open fingers.
            # Draw sideways first. Sliding down the handle while turning the
            # right palm would sweep its fingertips through the supporting hand.
            palm+=lift*(basis@[-7.62,(-1.86+.68*change)*lift,4.42])
        if s==1 and loose:
            free=np.array([15.8,-28.3,-11.9])
            palm+=loose[0]*(free-palm)+basis@[0,4.4*loose[0]*(1-loose[0]),0]
        held=1-loose[0] if s==1 and loose else 1
        # A forehand grip puts BOTH thumbs at the crossguard end. The
        # anatomical right thumb points down the handle in the rest pose.
        # Rotate the detached hand through 180 degrees, then close it with
        # the heel behind the guard. The supporting hand rolls in place.
        turn=[180*change,-60*change,0] if s<0 else [0,76*change*held,0]
        hand=rot(np.array([rx,ry,rz])*held)@rot([turn[0],0,0])@rot([0,turn[1],0])
        hinge=palm+hand@wrist(s)
        d=hinge-shoulder
        length=np.linalg.norm(d)
        assert abs(UPPER-LOWER)+.1<length<UPPER+LOWER,(state,side,length)
        u=d/length
        pole=np.array([s*.87,1.,-.10])
        perp=pole-u*(pole@u)
        # Swivel about the shoulder-to-wrist line without changing the reach.
        a=math.radians(loose[1 if s<0 else 2] if len(loose)>1 else s*26)
        perp=perp*math.cos(a)+np.cross(u,perp)*math.sin(a)
        angle=(UPPER**2-LOWER**2+length**2)/(2*length)
        elbow=shoulder+u*angle+perp/np.linalg.norm(perp)*math.sqrt(UPPER**2-angle**2)
        pose['arm'+side]=(shoulder*axis,aim(elbow-shoulder))
        pose['forearm'+side]=(elbow*axis,aim(hinge-elbow))
        pose['fist'+side]=(palm*axis,hand if change else np.array([rx,ry,rz])*held)
    return pose

def articulated_doors(r):
    """Split the long iron doors at the waist. The upper pintles belong
    to the shoulder frame, so the breastplate can follow a two-hand cut."""
    for side,s in [('R',-1),('L',1)]:
        skirt='gate'+side
        # The lower plates stay on the skirt, the short upper ones rotate
        # about the same hinge axis when the cabinet opens to take a captive.
        upper=r.joint('cuirass'+side,'chest',(s*5.96,32.4,5.25),(0,-s*4,0))
        stock=r.nodes[skirt]['boxes']
        r.nodes[skirt]['boxes']=[]
        for i,((mat,dims,orn),(x,y,z)) in enumerate(stock):
            w,h,d=np.array(dims)/2
            if i<3:
                # Break the panel, hinge pin and meeting stile along one seam.
                base,top=y-h/2,y+h/2
                low=max(.5,round((23.3-base)*2)/2)
                high=max(.5,round((top-23.55)*2)/2)
                r.box(skirt,mat,x,base+low/2,z,w,low,d,orn)
                if i==0:x-=s*.29;w-=.5
                if i==1:x-=s*.74;w=1.
                r.box(upper,mat,x,top-high/2,z+.32,w,high,d,orn)
            elif y>=23.25:
                if abs(x)>6:x-=s*.95;w=min(1.,w)
                if z>8.6:z-=.74;d=1.
                r.box(upper,mat,x,y,z+.32,w,h,d,orn)
            else:r.box(skirt,mat,x,y,z,w,h,d,orn)
        # The overlapping waist lamella covers the sliding joint and
        # prevents the large chest setting from surfacing through a door.
        r.box(upper,'plate',s*3.48,24.8,6.32,6,2.5,2)
        r.box(upper,'worn',s*3.48,23.71,6.43,6,.5,2.5)
        r.box(skirt,'blue',s*3.92,22.94,5.39,7,1.5,2.5)
    for name,bone in r.nodes.items():
        if name.startswith('chestSeal'):
            x,y,z=bone['org']
            bone['org']=(x,y,z-1.6)
            bone['boxes']=[(key,(u,v,w-1.6)) for key,(u,v,w) in bone['boxes']]

def sword(r):
    b=r.box
    articulated_doors(r)
    pose=armature([*GRIP,0,0,0])
    # Bronze ribs and the soul rail on the inside of the split cuirass.
    for s in (-1,1):
        b('robe','pitch',s*3.86,19,4.92,1,25,.5)
        b('robe','bronze',s*3.86,19,5.21,.5,25,.5)
        for i in range(6):
            y=8+4.25*i
            b('robe','steel',s*3.05,y,5.44,2.5,1,.5)
            b('robe','worn',s*1.69,y-.51,5.44,1,.5,.5)
            b('robe','ember',s*3.83,y,5.67,.5,.5,.5)
    b('robe','pitch',0,19,4.97,1.5,28,.5)
    for i in range(6):b('robe','soul',0,8.2+i*4.25,5.29,.5,2,.5)
    def joint(name):
        p,v=pose[name]
        bone=r.joint(name,'chest',tuple(map(float,p)),tuple(map(float,np.round(v,5))))
        return (bone,*p)
    for side,s in [('R',-1),('L',1)]:
        x=s*SHOULDER_X
        cape='chest'
        # Steel spaulders stay on the shoulder bearing, independent of the elbow.
        for j in range(3):
            y=41.3+1.68*j
            w=6-1*j
            b(cape,'blue' if j!=2 else 'plate',x,y,0,w,2,7-j)
            b(cape,'worn',x,y-.89,0,w+.5,.5,7.5-j)
        b(cape,'steel',x,46.6,0,1,3.5,1)
        b(cape,'bronze',x,44.88,0,2.5,1.5,2.5)
        b(cape,'steel',x,41.68,3.46,1.5,1.5,.5)
        a,x,y,z=joint('arm'+side)
        b(a,'pitch',x,y-5.8,z,3.5,11.5,3.5,'flutes')
        b(a,'plate',x,y-4.42,z,4.5,5.5,4.5)
        b(a,'worn',x,y-6.81,z,5,1,5)
        b(a,'steel',x+s*1.5,y-8.5,z,1.5,3.5,2.5)
        b(a,'blue',x,y-10.9,z,4.5,3.5,4.5)
        b(a,'steel',x+s*2.16,y-10.84,z,1,2.5,2.5)
        b(a,'bronze',x+s*2.7,y-10.84,z,.5,1.5,1.5)
        a,x,y,z=joint('forearm'+side)
        # A reduced wrist journal occupies the last three pixels, leaving
        # the off hand space to pull the pommel across the body.
        b(a,'pitch',x,y-5.22,z,2.5,10.5,2.5,'flutes')
        b(a,'bronze',x,y-2.5,z,4,1.5,4)
        b(a,'blue',x,y-5.5,z,5,6,5)
        b(a,'worn',x,y-3,z,5.5,1,5.5)
        b(a,'plate',x,y-8.2,z,3.5,2.5,3.5)
        b(a,'silver',x,y-9.6,z,3,1,3)
        b(a,'steel',x,y-12,z,2,3.5,2)
        b(a,'worn',x,y-6.58,z+2.42,1.5,7,1)
        a,x,y,z=joint('fist'+side)
        b(a,'pitch',x+s*.08,y,z+.12,3.5,3.5,3.5)
        b(a,'steel',x+s*1.6,y,z,1.5,3.5,3.5)
        fingers=r.joint('fingers'+side,a,(x+s*1.63,y,z+1.23))
        for k in (-1,0,1):
            b(fingers,'worn',x+s*.2,y+k*1.12,z+1.32,3.5,1,1.5)
            b(fingers,'plate',x-s*1.4,y+k*1.12,z+.31,1,1,1.5)
        b(a,'steel',x-s*1.39,y-.71*s,z-.36,1.5,1.5,2)
        b(a,'silver',x-s*1.45,y-1.11*s,z+.77,1.5,1.5,1.5)
    a,x,y,z=joint('greatsword')
    b(a,'pitch',x,y+.2,z,1.5,12.5,1.5)
    for h in [-4.25,0,4.34,5.47]:b(a,'bronze',0,y+h,z,1.5 if h>0 else 2,.5,1.5 if h>0 else 2)
    b(a,'worn',0,y+6.58,z,2,2,2)
    b(a,'steel',0,y+7.82,z,1.5,.5,1.5)
    b(a,'soul',0,y+6.58,z+1.06,1.5,1.5,.5)
    # Quillons, chappe, armour-piercing central ridge and two tapering steel edges.
    b(a,'pitch',0,y-5.47,z,15.5,2,2.5)
    b(a,'worn',0,y-5.38,z,13,1.5,3)
    for s in (-1,1):
        q=r.joint('swordWing'+str(s),a,(s*4.48,y-5.5,z),(0,0,-s*18))
        b(q,'steel',s*6.79,y-5.55,z,6,1.5,2.5)
        b(q,'silver',s*8.46,y-4.9,z,3,1,2)
        b(q,'bronze',s*8.82,y-5.81,z,1.5,2,3)
    b(a,'blue',x,y-6.22,z,5,4,3.5)
    b(a,'steel',x,y-6.46,z,3.5,4,4)
    b(a,'pitch',x,y-6.08,z,2.5,3.5,4.5)
    b(a,'soul',x,y-6.08,z,1.5,2.5,5)
    for cy,w,h in [(13.,5.,12.),(22.,4.,6.),(26.,3.,3.),(28.,2.,2.),(29.48,1.,1.5)]:
        b(a,'steel',0,y-cy,z,w,h,1.5,'sword')
        for s in (-1,1):
            b(a,'silver',s*w/2,y-cy,z,.5,h,1)
        if w>=3:
            b(a,'blue',0,y-cy,z,2,h,2)
            b(a,'worn',0,y-cy,z,.5,h,2.5)
    for dy in [9.44,11.66,13.88]:
        b(a,'frost',0,y-dy,z,1,1,2.5)
