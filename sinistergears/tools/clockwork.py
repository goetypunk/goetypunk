"""Baked mechanical beats, two-hand sword poses and independent rigid debris."""
from itertools import product
import math
import numpy as np
from royal import rot,armature,GRIP
from swordplay import clip,swordplay

def unit(f):
    return min(max(f,0),1)

def ramp(f):
    f=unit(f)
    return f*f*(3-2*f)

def interpolate(keys,t):
    left=keys[0]
    for key in keys[1:]:
        if t<=key[0]:
            return np.array(left[1:])+(np.array(key[1:])-left[1:])*ramp((t-left[0])/(key[0]-left[0]))
        left=key
    return np.array(left[1:])

axes=('rx','ry','rz','x','y','z')
def bake(times,values,hold=False):
    tracks={}
    for name,rows in values.items():
        a=np.around(np.array(rows,dtype=float),4)
        assert len(a)==len(times)
        for k,axis in enumerate(axes):
            if np.abs(a[:,k]).max()>.0001:tracks[name+'.'+axis]=a[:,k].tolist()
    cue=dict(times=times,joints=tracks)
    if hold:cue['hold']=True
    return cue

def sword_frames(times,states,hold=False):
    # IK samples keep both wrists at their grip marks during a three-axis swing.
    neutral=armature([*GRIP,0,0,0,0])
    rows={n:[] for n in neutral}
    for state in states:
        frame=armature(state)
        for n,(pos,angle) in frame.items():
            origin,axis=neutral[n]
            prev=rows[n][-1][:3] if rows[n] else np.zeros(3)
            if angle.ndim==2:
                angle=relative_angles(angle,axis+prev)
            angles=angle-axis
            angles-=360.*np.round((angles-prev)/360.)
            rows[n].append(np.r_[angles,(pos-origin)*[2,-2,-2]])
    return bake(times,rows,hold)

def sword_cycle(keys,extra=None,hold=False):
    times=[i/2 for i in range(keys[-1][0]*2+1)]
    ret=sword_frames(times,(interpolate(keys,t) for t in times),hold)
    for k,j in (extra or {}).items():
        ret['joints'][k]=[round(float(interpolate(j,t)[0]),4) for t in times]
    return ret

def doors(frames):
    return {tier+side+'.ry':[(t,sign*v) for t,v in frames]
            for tier in ('gate','cuirass') for side,sign in [('L',-1),('R',1)]}

def flowing(times, keys):
    """Monotone Hermite spans. Tangents vanish only at a change of direction."""
    data=np.array(keys,dtype=float)
    t,p=data[:,0],data[:,1:]
    dt=np.diff(t)[:,None]
    d=np.diff(p,axis=0)/dt
    slope=np.zeros_like(p)
    a,b=d[:-1],d[1:]
    np.divide(2*a*b,a+b,out=slope[1:-1],where=a*b>0)
    i=np.clip(np.searchsorted(t,times,side='right')-1,0,len(t)-2)
    u=np.clip((np.asarray(times)-t[i])[:,None]/dt[i],0,1)
    w=u*u*(3-2*u)
    return p[i]*(1-w)+p[i+1]*w+dt[i]*u*(1-u)*((1-u)*slope[i]-u*slope[i+1])

READY_GRIP=(-1.6,32.6,14.4)
READY_AIM=(42.,22.,-21.)
READY_ELBOW=(-4.,47.)

def sword_angles(elev,yaw,roll,prev):
    return relative_angles(rot([-90-elev,yaw,0])@rot([0,roll,0]),prev)

def change_grip():
    # The left hand never releases the pommel. Before the right thumb turns
    # over, the fingers open and the gauntlet slides outside the crossguard.
    times=[i/4 for i in range(33)]
    grip=flowing(times,[(0,*GRIP),(2,.4,33,16.9),(5,.1,33.9,17.2),(8,*READY_GRIP)])
    aim=flowing(times,[(0,-90,0,0),(2,-78,0,-1),(4,-37,4,-3),
                        (6,17,12,-11),(8,*READY_AIM)])
    hands=flowing(times,[(0,0,0,0),(1,0,.15,1),(2.5,0,1,1),(4,.55,1,1),
                         (5.25,1,1,1),(6.75,1,0,.5),(7.5,1,0,0),(8,1,0,0)])
    swivel=flowing(times,[(0,-26,26),(3,-14,31),(5.5,9,42),(8,*READY_ELBOW)])
    states=[]
    prev=np.zeros(3)
    for h,v,(q,d,_),pair in zip(grip,aim,hands,swivel):
        prev=sword_angles(*v,prev)
        states.append([*h,*prev,0,*pair,q,d])
    cue=sword_frames(times,states,True)
    cue['joints']['fingersR.ry']=np.round(hands[:,2]*48,4).tolist()
    cue['sampled']=True
    return cue

def greatsword_cut():
    # Time in game ticks. The weight transfers before the shoulders turn. Pull
    # the pommel with the left hand, push behind the guard with the right. The
    # tip is the LAST thing to change direction. Keep the cutting edge leading.
    times=[i/4 for i in range(28*4+1)]
    # Begin and end in the same point-up, thumb-forward travelling guard.
    # Grip xyz in shoulder space, in author pixels.
    grip=flowing(times,[(0,*READY_GRIP),(3,-2.4,34.2,16.4),(6,-3.4,39.4,20.1),
        (8.5,-3.6,41.4,20.4),(10,-3.7,39.2,20.1),(11.5,-3.5,35.6,18.7),
        (13,-2.8,30.3,17.46),(14.5,-3.6,30.4,17.46),(17,-4,30.7,17.24),
        (20,-3.7,31.2,17.52),(24,.2,32.9,18.75),(28,*READY_GRIP)])
    # Elevation, azimuth and roll about the long axis. Roll presents the narrow
    # edge to the descending cut without flipping a wrist through the grip.
    aim=flowing(times,[(0,*READY_AIM),(3,47,19,-22),(6,42,18,-23),
        (8.5,30,25,-22),(10,30.5,28,-22),(11.5,15,26,-20),
        (13,-7,13.4,-17),(14.5,-20,1,-13),(16.5,-24,-6,-8),
        (18,-23,-8,-3),(21,-16,-7,-4),(24,17,6,-13),(28,*READY_AIM)])
    # Pelvis yaw, shoulder yaw relative to hips, forward bend, side bend, lateral
    # and vertical weight shift, forward displacement (in model texels).
    core=flowing(times,[(0,0,0,0,0,0,0,0),(4,24,12,-2,-1,-1.3,1,.4),
        (7.5,44,21,-4,-3,-2.2,-1.4,-.9),(9,42,24,-4.5,-3.6,-2.4,-1.7,-1),
        (10.5,31,23,-2.5,-2,-1.8,-1,.3),(12,4,19,3,1,-.4,1.3,1.7),
        (13,-19,8,6.3,3,1.1,2.8,1.9),(14.5,-42,-13,9,4.6,2.6,3.8,1.3),
        (17,-55,-26,8,4,3.2,3,.8),(20,-46,-22,5,2.2,2,2.1,.7),
        (24,-14,-8,1,0,.4,.7,.5),(28,0,0,0,0,0,0,0)])
    # Short pivot steps keep both steel toes behind the lower doors. The
    # rear foot turns under load while the front tread plants before impact.
    step=flowing(times,[(0,0,0),(7,0,0),(9,1,1.45),(11.75,2.5,0),
        (19,2.5,0),(22,1.4,1.2),(25,0,0),(28,0,0)])
    swivel=flowing(times,[(0,*READY_ELBOW),(4,-12,41),(8,-25,62),(11,-14,79),
        (13,-25,48),(15,-42,32),(18,-38,34),(23,-27,43),(25,-3,45),(28,*READY_ELBOW)])
    states=[]
    prev=np.zeros(3)
    body={n:[] for n in ('body','chest','head','legR','legL')}
    for h,(elev,yaw,roll),(hips,twist,lean,tilt,x,y,z),(forward,lift) in zip(grip,aim,core,step):
        prev=sword_angles(elev,yaw,roll,prev)
        states.append([*h,*prev,0,*swivel[len(states)],1,0])
        body['body'].append([0,hips,0,0,0,0])
        body['chest'].append([lean,twist,tilt,x,y,-z])
        # Keep the mask on the opponent. A small residual turn leads the blade.
        body['head'].append([-lean*.72,-.88*(hips+twist),-tilt*.82,0,0,0])
        for side,s in [('R',-1),('L',1)]:
            p=rot([0,-hips*.12,0])@[s*5.971,0,-forward if s>0 else 0]
            body['leg'+side].append([0,-hips*.2,0,p[0]-s*5.971,-lift if s>0 else 0,
                                     p[2]+abs(hips)*.04+forward*.87])
    cut=sword_frames(times,states,True)
    cut['joints'].update(bake(times,body)['joints'])
    # Already eased on the authoring curves. Re-easing each IK sample would
    # introduce four tiny stops per tick, including the instant of contact.
    cut['sampled']=True
    return cut

def open_cuirass(keys,extra):
    times=[i/4 for i in range(keys[-1][0]*4+1)]
    poses=flowing(times,keys)
    cue=sword_frames(times,poses,True)
    for k,j in extra.items():
        cue['joints'][k]=np.round(flowing(times,j).ravel(),4).tolist()
    cue['joints']['fingersL.ry']=np.round(-32*poses[:,6],4).tolist()
    cue['sampled']=True
    return cue

def royal_actions():
    still=(*GRIP,0,0,0,0)
    raise_hilt=(0,34.,15.,-4,0,0,0)
    # The sword moves clear before the steel doors unlock. Her right hand
    # keeps hold of the weapon, and her left follows the hinge outwards.
    forward=(*READY_GRIP,*sword_angles(*READY_AIM,np.zeros(3)),0,*READY_ELBOW,1,0)
    clear=(-15.,33.6,12.4,-130,28,12,1,-7,26,1,0)
    side=(-17.,32.6,11.8,-130,32,12,1,-6,26,1,0)
    lift=(-6.8,34.2,18.25,-124,32,16,.50,-8,34,1,0)
    return dict(
        ready=change_grip(),
        idle=sword_cycle([(0,*still),(4,*raise_hilt),(10,*raise_hilt),
            (13,0,35,15,-4,0,0,0),(22,0,35,15,-4,0,0,0),
            (25,*raise_hilt),(29,*raise_hilt),(33,*still)],
            {'head.rx':[(0,0),(5,0),(9,6),(23,6),(27,0)]}),
        sweep=greatsword_cut(),
        imprison=open_cuirass([(0,*forward),(2,*lift),(4,*clear),(7,*side),(12,*side),(16,*clear)],
            {**doors([(0,0),(3,0),(7,99),(11,99),(14,0),(15,2),(16,0)]),
             'head.rx':[(0,0),(5,10),(10,10),(15,5)]}),
        release=open_cuirass([(0,*clear),(4,*side),(8,*side),(11,*clear),(14,*lift),(18,*forward)],
            {**doors([(0,0),(3,86),(7,86),(11,0)]),'head.rx':[(0,5),(5,10),(10,10),(16,0)]}),
        cast=open_cuirass([(0,*forward),(4,*lift),(7,*clear),(13,*clear),(17,*lift),(22,*forward)],
            {**doors([(0,0),(5,0),(9,50),(12,50),(16,0)]),
             'head.rx':[(0,0),(5,7),(9,7),(11,-6),(14,-6),(19,0)]}))

def waiting(role):
    # A click, a catch, a second click, then a long dwell at the neutral pose.
    keys={
        'cursed_soldier':{
            'armL.rx':(-11,-17,-6),'shield.rx':(9,12,4),'head.ry':(0,-14,-14),
            'armR.rx':(-4,-4,-1),'forearmR.rx':(-3,-8,-3),'fistR.rx':(4,6,2)},
        'ominous_knight':{
            # Counter-rotate the pastern while testing the ground. Keep the
            # steel toe clear even between the last held pose and rest.
            'foreL.rx':(-10,-23,-9),'kneeL.rx':(17,45,19),'foreL.y':(-.7,-2.05,-.8),
            'shoeL.rx':(-3,-7,-5),
            'head.rx':(5,9,4),'head.ry':(0,7,7),'tail.rz':(-4,-8,2),
            'forearmR.rx':(-4,-10,-3),'armL.rx':(-3,-5,-5)},
        'profane_bishop':{
            'armL.rx':(-6,-14,-6),'missal.rx':(-2,-4,-2),'missal.ry':(4,9,4),
            'missal.rz':(-2,-6,-2),'head.rx':(3,12,8),
            'head.ry':(-6,-18,-8),'armR.rx':(-2,-3,-1),'cross.rx':(2,3,1)},
        'soul_chariot':{
            'head.ry':(-13,-18,11),'ram.z':(2,3,-.6),'chest.y':(.4,1.3,-.8),
            'head.rx':(4,9,1),'clock.z':(-.5,-1.7,-.5)},
        'false_king':{
            'armL.rx':(-9,-17,-10),'orb.rx':(9,17,10),'orb.ry':(28,85,125),
            'armR.rz':(4,9,6),'head.rz':(-4,-8,-3),'head.ry':(-9,-15,-15)}}
    return clip([0,4,9,12,22,25,30,34],
        {k:[0,a,a,b,b,c,c,0] for k,(a,b,c) in keys[role].items()})

def relative_angles(m,previous):
    y=math.asin(float(np.clip(-m[2,0],-1.,1.)))
    if math.hypot(m[2,1],m[2,2])<1e-7:
        x=math.radians(previous[0])
        z=math.atan2(-m[0,1],m[1,1])+math.copysign(1.,y)*x
    else:
        x=math.atan2(m[2,1],m[2,2])
        z=math.atan2(m[1,0],m[0,0])
    a=np.degrees([x,y,z])
    b=np.array([180+a[0],180-a[1],a[2]+180])
    def nearest(v):return v-360*np.round((v-previous)/360)
    return min((nearest(a),nearest(b)),key=lambda v:np.linalg.norm(v-previous))

def collapse(parts):
    # Each record is (delay, flight time, horizontal drift X Z, spin X Y Z).
    # All drift and spin are world-space displacements in the rest pose.
    # Convert the simulated pivots back through the moving parent transforms.
    # Falling armor bounces once and lies flat without crossing the ground.
    motion={
        'head':(3,12,16,-25,-93,-48,32),'chest':(3,11,0,3,-76,12,-5),
        'clock':(0,12,-9,34,32,14,244),'mount':(3,9,-2,7,5,4,36),
        'cape':(2,12,6,25,38,19,4),'tail':(2,9,-13,22,54,32,19),
        'blade':(0,13,-30,-16,-31,31,-81),'shield':(1,11,31,-20,96,12,-24),
        'greatsword':(0,12,-14,-26,-4,12,86),'robe':(1,11,-4,18,87,20,6),
        'cross':(1,13,-27,-14,-4,17,89),'missal':(0,12,28,-20,-71,13,28),
        'ram':(1,10,-10,-20,-25,19,8),'orb':(0,14,19,-28,-76,45,144)}
    for side,s in [('R',-1),('L',1)]:
        motion.update({
            'leg'+side:(0,9,s*19,s*11,54*s,28,-43*s),
            'arm'+side:(2+s,11,s*22,5-9*s,-64,21*s,-51*s),
            'forearm'+side:(1+s,12,s*26,13*s,38,-25*s,72*s),
            'fist'+side:(1,12,22*s,-20,117,43*s,36),
            'fore'+side:(0,10,19*s,-21,-81,23*s,62*s),
            'hind'+side:(1,9,24*s,22,66,34,-74*s),
            'flank'+side:(0,12,25*s,7,82,21*s,116*s),
            'gate'+side:(0,12,29*s,-14,18,35*s,-88*s),
            'cuirass'+side:(1,11,26*s,8,-51,32*s,-68*s),
            'wheel'+side+'0':(1,10,26*s,-20,172,26*s,-67*s),
            'wheel'+side+'1':(2,11,27*s,19,-142,32*s,-77*s)})
    bind={None:(np.zeros(3),np.eye(3))}
    owners={None:None}
    corners={}
    signs=np.array(list(product([0,1],repeat=3)))
    for p in parts:
        n,parent=p['name'],p['parent']
        o,r=bind[parent]
        pp=o+r@p['pivot']
        rr=r@rot(p['rotation'])
        bind[n]=pp,rr
        owner=owners[n]=n if n in motion else owners[parent]
        if owner is None:continue
        for b in p['boxes']:
            pts=b[:3]+signs*b[3:6]+(signs*2-1)*b[8]
            corners.setdefault(owner,[]).extend(pts@rr.T+pp)
    centers={}
    for n,pts in corners.items():
        a=np.array(pts)
        centers[n]=(a.min(axis=0)+a.max(axis=0))/2.
        corners[n]=a-centers[n]
    frames=[i*.5 for i in range(41)]
    rows={n:[] for n in corners}
    for t in frames:
        curr={None:bind[None]}
        for p in parts:
            n,parent=p['name'],p['parent']
            po,pr=curr[parent]
            if n not in corners:
                curr[n]=po+pr@p['pivot'],pr@rot(p['rotation'])
                continue
            o,r=bind[n]
            c=centers[n]
            delay,dur,dx,dz,*spin=motion[n]
            a=unit((t-delay)/dur)
            b=unit((t-delay-dur)/4)
            turn=rot(np.array(spin)*(ramp(a)+.045*math.sin(math.pi*b)))
            floor=-(corners[n]@turn[1]).max()-.25
            y=c[1]+(floor-c[1])*a*a-8*a*(1-a)-2.4*4*b*(1-b)
            step=a*(1.55-.55*a)+b*.075
            point=np.array([c[0]+step*dx,min(y,floor),c[2]+step*dz])
            if a==0:point=c
            curr[n]=z,rr=point-turn@(c-o),turn@r
            prev=rows[n][-1][:3] if rows[n] else np.zeros(3)
            angle=relative_angles(pr.T@rr,prev+p['rotation'])
            rows[n].append(np.r_[angle-p['rotation'],pr.T@(z-po)-p['pivot']])
    return bake(frames,rows,True)

def motions(role,parts):
    clips=swordplay(role)
    if role=='iron_queen':clips.update(royal_actions())
    else:clips['idle']=waiting(role)
    if role=='profane_bishop':
        clips['cast']=clip([0,3,5,7,10,13,16,19,23,26],{
            'armL.rx':[0,-9,-17,-19,-19,-19,-19,-12,-4,0],
            'missal.rx':[0,-3,-5,-5,-5,-5,-5,-4,-1,0],
            'missal.ry':[0,6,10,11,11,11,11,8,2,0],
            'missal.rz':[0,-4,-7,-7,-7,-7,-7,-5,-2,0],
            'cover.ry':[0,0,-66,-157,-157,-157,-157,-104,-4,0],
            'leaf.ry':[0,0,0,-5,-86,-149,-149,-93,0,0],
            'armR.rx':[0,-6,-15,-26,-26,-15,-6,-6,-2,0],
            'cross.rx':[0,5.7,14.2,24.9,24.9,14.2,5.7,5.7,2,0],
            'cross.ry':[0,2.1,5.1,8.4,8.4,5.1,2.1,2.1,.7,0],
            'cross.rz':[0,.5,1.7,3.8,3.8,1.7,.5,.5,.2,0],
            'head.rx':[0,5,11,15,15,9,9,4,2,0],
            'head.ry':[0,-6,-13,-13,-13,-9,-9,-3,0,0]})
    if role=='false_king':
        clips['decree']=clip([0,5,7,10,19,23,26,32,36],{
            'armL.rx':[0,-6,-6,-17,-17,-17,-9,-9,0],
            'forearmL.rx':[0,-13,-13,-28,-28,-28,-11,-11,0],
            'fistL.rx':[0,19,19,45,45,45,20,20,0],
            'orb.y':[0,-1,-1,-3,-5,-3,-1,-1,0],
            'orb.ry':[0,12,12,62,88,88,36,36,0],
            'armR.rx':[0,-3,-3,-12,-12,-12,-5,-5,0],
            'forearmR.rx':[0,-11,-11,-30,-30,-30,-7,-7,0],
            'armR.rz':[0,6,6,20,20,20,9,9,0],
            'fistR.rx':[0,11,11,32,32,32,9,9,0],
            'head.rx':[0,2,2,-12,-12,-12,-6,-6,0]})
        for i in [-1,0,1]:
            clips['decree']['joints']['digitR'+str(i)+'.rx']=[0,-14,-14,-39,-39,-39,-8,-8,0]
    for name,c in clips.items():
        if role in ('iron_queen','soul_chariot') or name=='decree':continue
        # Split the stroke into upper arm, hinged forearm and wrist.
        # The old authored net twist is retained so the book and crozier
        # remain aligned to the palm. Sword arms already have all three.
        for side in ('R','L'):
            if role in ('cursed_soldier','ominous_knight') and side=='R':continue
            k='arm'+side+'.rx'
            if k not in c['joints']:continue
            lift=np.array(c['joints'][k])
            ratios=(.51,.66,-.17) if role=='profane_bishop' else (.49,.77,-.26)
            for joint,q in zip(('arm','forearm','fist'),ratios):
                c['joints'][joint+side+'.rx']=np.round(lift*q,4).tolist()
    clips['death']=collapse(parts)
    return clips
