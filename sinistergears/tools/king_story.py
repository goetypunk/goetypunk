"""The king assembles from the floor. When the mainspring fails the parts
leave their sockets independently. All coordinates here are 32 units/block,
negative Y up, negative Z forward. The same samples drive Java and Blockbench.
"""
import numpy as np
from itertools import product
from math import sin,cos,pi
from procession import angles,ik
from audition import clip

def ease(a):
    t=min(1.,max(0.,a))
    return t*t*(3-2*t)
def fade(t,a,b):return ease((t-a)/(b-a))
def mat(r):
    x,y,z=np.radians(r)
    a,b,c=np.cos([x,y,z]);d,e,f=np.sin([x,y,z])
    return np.array([[b*c,c*d*e-a*f,a*c*e+d*f],[b*f,a*c+d*e*f,a*e*f-c*d],[-e,b*d,a*b]])
def padded(p,n):
    a=p.get(n,[])
    return np.array([*a,*([0.]*(6-len(a)))],float)
def wrap(v,last):
    return v+360*np.round((last-v)/360)
def authored(frames,hold=False):
    data=clip(frames,hold)
    data['sampled']=True
    return data
def press(joints,pose,drop,front=0):
    pose['keel']=[0,0,0,0,drop,0]
    for side in 'RL':
        for i in range(3):
            key=side+str(i)
            ik(joints,pose,key,drop+(front if i==0 else .2*front if i==1 else 0),0.)
        pose['flap'+side]=[drop*1.04,0,0]
def stack(p,d):
    for i in range(1,8):
        p['column'+str(i)]=[0,0,0,0,d/7,0]
    # The six-sided flexible vent pipes telescope alongside the vertebrae.
    for s in 'RL':
        for i in range(4):p['sinew'+s+str(i)]=[0,0,0,0,(.13+i*.227)*d,0]

def entrance(joints):
    frames=[]
    for t in range(85):
        # A low reliquary. First the core turns, then the legs take the
        # load, then the upper body rises to full height in two hard stops.
        wake=fade(t,4,19)
        low=1-.21*fade(t,13,22)-.79*fade(t,23,41)
        spine=1-.34*fade(t,15,23)-.66*fade(t,25,48)
        snap=sin(pi*fade(t,40,52))
        salute=fade(t,36,55)-fade(t,66,79)
        openHand=fade(t,41,61)-fade(t,67,84)
        nod=fade(t,55,66)-fade(t,69,82)
        shut=1-fade(t,20,45)
        p={'carriage':[12*shut-4*snap,0,0,0,-3*snap,0],
           'cradle':[9*shut,0,0],'visage':[24*(1-fade(t,9,29))+14*nod-7*snap,0,0],
           'upperR':[-11*shut-21*salute,7*shut,-19*shut+7*salute],
           'elbowR':[9*shut-14*salute,-12*shut+9*salute,4*salute],
           'wristR':[22*shut+26*salute,7*salute,16*shut+17*salute],
           'upperL':[7*shut-24*openHand,-9*shut+15*openHand,17*shut+7*openHand],
           'elbowL':[-12*shut-8*openHand,0,0],'wristL':[4*shut+31*openHand,-10*openHand,0],
           'oracle':[0,120*(1-wake)-22*openHand,0,0,6*shut-12*openHand,0],
           'orrery':[0,0,180*(1-wake)+65*spine],
           'watch':[0,0,-265*spine-90*(1-wake)],
           'aureole':[0,0,16*shut,0,0,12*shut]}
        press(joints,p,22*low,6*(fade(t,17,26)-fade(t,27,34)))
        stack(p,30*spine)
        for k,s in [('R',-1),('L',1)]:
            p['bearing'+k]=[0,0,150*s*spine]
            for i in range(4):p['rib'+k+str(i)]=[0,s*13*(1-wake),s*11*shut]
            for i in range(10):
                # Alternating ratchet: plates unlock from the central crown down.
                u=1-fade(t,18+i*2,36+i*2)
                lock=sin(pi*fade(t,31+i*2,42+i*2))
                p['tablet'+k+str(i)]=[u*29,0,s*((98-12*i)*u+4*lock),s*4*u,11*u,8*u]
        frames.append((t,p))
    return authored(frames)

# First unplug the weapon, then the dial, then the face and shoulders.
# Each part retains the velocity of an independent rigid object after release.
def wreckage():
    drops={
        # bone: release, impact, target X,Z, added rotation, lift
        'blade':(12,33,-99,-78,[4,0,-85],5),
        'oracle':(15,35,80,-91,[128,143,45],16),
        'upperR':(27,46,-101,-19,[39,24,-55],11),
        'upperL':(24,44,105,-20,[16,-46,71],12),
        'ancestor':(39,59,15,-97,[52,37,44],19),
        'visage':(38,59,-38,65,[-47,-28,28],13),
        'hiddenSun':(30,54,-32,-86,[45,31,96],29),
        'aureole':(34,54,10,89,[79,-7,14],4)}
    for k,s in [('R',-1),('L',1)]:
        # The load-bearing legs shear in pairs. Set them down across the
        # floor instead of letting the empty undercarriage keep standing.
        for i in range(3):
            start=36+2*i+(2 if k=='R' else 0)
            drops['leg'+k+str(i)]=(start,start+16, s*(68 if i==1 else 54), (i-1)*60,
                    [(-1+i)*12,s*(5-22*i),s*(64+i*6)],2.2+i)
        for i in range(10):
            a=pi*(.061+i*.086);r=112+(i*17)%47
            start=22+i+(3 if s>0 else 0)
            drops['tablet'+k+str(i)]=(start,start+23+i%4,s*r*sin(a),r*cos(a),
                  [s*(67+i*11),i*9-19,s*(140-i*5)],14+(i%3)*5)
    return drops

def fracture(t,joints):
    clutch=fade(t,0,7)-fade(t,11,20)
    wrench=fade(t,6,15)-fade(t,20,34)
    snap=fade(t,16,22)-fade(t,25,32)
    stagger=fade(t,24,36)
    drop=fade(t,39,55)
    clang=sin(pi*fade(t,55,62))+.28*sin(pi*fade(t,62,68))
    final=drop-.089*clang
    p={'carriage':[-9*clutch+12*wrench-6*snap+14*final,-16*wrench+8*stagger,8*clutch-9*stagger+26*final],
        'cradle':[13*clutch-19*snap+9*stagger,0,7*wrench],
        'ancestor':[13*clutch-19*wrench,8*wrench,4*clutch],
        'upperR':[-19*clutch,6*clutch,-17*clutch],
        'elbowR':[-12*clutch,0,0],'wristR':[13*clutch,0,18*clutch],
        'upperL':[-27*wrench,0,22*wrench],'wristL':[17*wrench,0,0],
        'orrery':[0,0,-169*stagger],'watch':[0,0,280*stagger],
        'hiddenSun':[0,0,-125*clutch-280*wrench],
        'aureole':[-8*wrench,0,-21*stagger]}
    press(joints,p,13*stagger+23*final,6*wrench)
    stack(p,13*stagger+37*final)
    for k,s in [('R',-1),('L',1)]:
        p['flap'+k][0]+=38*final
        p['bearing'+k]=[10*stagger,s*38*final,s*113*stagger,11*s*stagger,0,0]
        for j in range(4):
            p['rib'+k+str(j)]=[s*20*snap,s*41*stagger,12*stagger]
    return p

def bind(rig):
    what=rig.nodes
    def pos(k):return np.array(what[k]['org'] if k else (0,0,0))*[2,-2,-2]
    return {k:pos(k)-pos(x['parent']) for k,x in what.items()}

def ruin(rig,joints,late):
    # Compute matrix chains in Java order ZYX. Freeze each rigid body's
    # centre at release, then express its ballistic path in parent space.
    nodes=rig.nodes
    drops=wreckage()
    corners=np.array(list(product([-.5,.5],repeat=3)))
    chunks={}
    owner={None:None}
    for k,v in nodes.items():
        key=owner[k]=k if k in drops else owner[v['parent']]
        if key and v['boxes']:
            chunks[k]=np.concatenate([(np.array(c)-v['org'])*[2,-2,-2]+corners*key_uv[1] for key_uv,c in v['boxes']])
    future={};prev={};frames=[]
    def world(pose,t):
        out={None:(np.eye(3),np.zeros(3))}
        for k,v in nodes.items():
            r,o=out[v['parent']]
            base=padded(late,k)
            x=padded(pose,k)+base
            if k in future:
                start,stop,tx,tz,rot,loft=drops[k]
                spin,origin,cloud,centroid=future[k]
                u=min(1.,(t-start)/(stop-start))
                bounce=max(0,t-stop)
                jump=(sin(pi*min(1,bounce/7))+.22*sin(pi*min(1,max(0,bounce-7)/4)))
                m=mat(np.array(rot)*(u+.035*jump))@spin
                centre=origin.copy()
                centre[[0,2]]+=(np.array([tx,tz])-origin[[0,2]])*u*(1.72-.72*u)
                ground=-.25-(cloud@m[1]).max()
                centre[1]=min(ground,origin[1]+(ground-origin[1])*u*u-4*loft*u*(1-u)-jump*(2+loft*.24))
                shift=centre-m@centroid
                ang=wrap(np.array(angles(r.T@m))-v['rot']-base[:3],prev[k])
                prev[k]=ang
                pose[k]=[*ang,*(r.T@(shift-o)-joints[k]-base[3:])]
            else:
                m=r@mat(x[:3]+v['rot']);shift=o+r@(joints[k]+x[3:])
            out[k]=(m,shift)
            if k in drops and t==drops[k][0]:prev[k]=padded(pose,k)[:3]
        return out
    for t in range(79):
        p=fracture(t,joints)
        # Descendants of a detached assembly retain their release angles.
        for key,root in owner.items():
            if root in future and key!=root:
                p[key]=frames[drops[root][0]][1].get(key,[])
        transforms=world(p,t)
        for k,(start,*_) in drops.items():
            if t!=start:continue
            r,o=transforms[k]
            vertices=np.concatenate([(mesh@transforms[name][0].T+transforms[name][1]-o)@r for name,mesh in chunks.items() if owner[name]==k])
            centre=.5*(vertices.min(axis=0)+vertices.max(axis=0))
            future[k]=(r,o+r@centre,vertices-centre,centre)
        frames.append((t,p))
    return authored(frames,True)
def story():
    from regent import build,reversed_pose
    rig=build()
    nodes=bind(rig)
    return {'intro':entrance(nodes),'fall':ruin(rig,nodes,reversed_pose())}
