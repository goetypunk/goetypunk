"""Sample the Counterking's in-game alternating tripod for Blockbench and WebGL."""
import numpy as np
from math import sin,pi,atan2,asin,degrees
from audition import clip

def unit(v):
    return v/np.linalg.norm(v)
def match(a,b):
    # Shortest world arc. The bend pole keeps the solution away from 180°.
    a=unit(a);b=unit(b)
    x,y,z=np.cross(a,b)
    skew=np.array([[0,-z,y],[z,0,-x],[-y,x,0]])
    return np.eye(3)+skew+skew@skew/(1+float(a@b))
def angles(m):
    return [degrees(d) for d in (atan2(m[2,1],m[2,2]),-asin(np.clip(m[2,0],-1,1)),atan2(m[1,0],m[0,0]))]
def ik(nodes,pose,k,lift,travel):
    a=nodes['knee'+k]
    b=nodes['ankle'+k]
    lo=np.linalg.norm(a);hi=np.linalg.norm(b)
    goal=a+b+[0.,-lift,travel]
    size=np.clip(np.linalg.norm(goal),abs(lo-hi)+.01,lo+hi-.01)
    axis=unit(goal)
    x=(size*size+lo*lo-hi*hi)/(2*size)
    pole=unit(a-(a@axis)*axis)
    elbow=axis*x+pole*np.sqrt(max(0,lo*lo-x*x))
    hip=match(a,elbow)
    shin=match(b,size*axis-elbow)
    pose['leg'+k]=angles(hip)
    pose['knee'+k]=angles(hip.T@shin)
    pose['ankle'+k]=angles(shin.T)
def march(data,late=False):
    nodes={p['name']:np.array(p['pivot'],float) for p in data['parts']}
    keys=[]
    for tick in range(33):
        a=tick/32
        sway=sin(a*2*pi);counter=sin(a*2*pi+pi/2)
        pose={'carriage':[degrees(.084 if late else .046),degrees(-.071*counter),degrees(.043*sway),
                          0,-1.23*abs(sway),0],
              'ancestor' if late else 'visage':[0,degrees(.056*counter),0],
              'upperR':[degrees(-.081-.073*sway),0,0],'upperL':[degrees(.084*sway-.047),0,0]}
        for i,k in enumerate('RL'):pose['flap'+k]=[degrees(.129+.062*sin(a*2*pi+i)),0,0]
        for i,k in enumerate(['R0','R1','R2','L0','L1','L2']):
            f=(a+(i%2)*.5)%1
            u=f/.56 if f<.56 else (f-.56)/.44
            travel=2*u-1 if f<.56 else 1-2*u*u*(3-2*u)
            height=0 if f<.56 else sin(pi*u)
            ik(nodes,pose,k,8.7*height,13.4*travel)
        keys.append((tick,pose))
    c=clip(keys)
    c['sampled']=True
    return c

def advance(pose,t,hits,step=.54,stop=99):
    """Blockbench preview of Verdict.distanceAt and RegentRig.closeIn.
    Simulate an unobstructed floor unless a shorter stride is specified."""
    from king_strikes import legs
    def ease(x):
        x=min(1.,max(0.,x))
        return x*x*(3-2*x)
    def dist(t):
        return min(stop,sum(step*ease((t-hit+9)/8) for hit in hits))
    root=dist(t)
    pose.setdefault('body',[0.]*6)[5]-=root*32
    press=pose.get('keel',[0.]*6)[4]
    for side in range(2):
        lift=shoe=0
        for i in range(side,len(hits)+1,2):
            recover=i==len(hits)
            begin=hits[-1]+4 if recover else hits[i]-11
            if t<=begin:break
            u=min(1.,(t-begin)/(8 if recover else 9))
            goal=dist(hits[-1] if recover else hits[i])
            if i+1<len(hits):goal+=.24*(dist(hits[i+1])-goal)
            scale=min(1.,abs(goal-shoe)/.42)
            shoe+=(goal-shoe)*ease(u)
            lift=(6.2 if recover else 10.1)*scale*sin(pi*u)
        for k in ('R0','R1','R2','L0','L1','L2')[side::2]:
            ik(legs,pose,k,press+lift,(root-shoe)*32)
            for joint in ('leg','knee','ankle'):pose[joint+k].extend([0.]*3)
