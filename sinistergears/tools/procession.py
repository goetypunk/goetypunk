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
def march(data):
    nodes={p['name']:np.array(p['pivot'],float) for p in data['parts']}
    keys=[]
    for tick in range(33):
        a=tick/32
        pose={'carriage':[0,0,degrees(.043*sin(a*2*pi)),0,-1.23*abs(sin(a*2*pi)),0]}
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
