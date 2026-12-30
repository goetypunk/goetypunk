"""Check the Queen's baked poses between keyframes with oriented box tests.

In rig coordinates X is left, Y is down and Z is back. Each mesh consists
of boxes in a shared local frame, including the small per-face UV inflation.
Run after court.py. This tests geometry, not approximate pivot distances.
"""
import numpy as np
from posecheck import frame

def boxes(pose):
    out={}
    for name,(origin,basis,raw) in pose.items():
        if not raw:continue
        data=np.asarray(raw)
        radius=data[:,3:6]/2+data[:,8:9]
        centers=origin+(data[:,:3]+data[:,3:6]/2)@basis.T
        span=radius@np.abs(basis.T)
        out[name]=(centers,radius,basis,(centers-span).min(axis=0),(centers+span).max(axis=0))
    return out

def overlaps(a,b,skip=0):
    c,h,r,lo,hi=a
    p,w,q,blo,bhi=b
    if np.any(hi<blo) or np.any(lo>bhi):return False
    # Separating axis test: both frames and non-parallel edge cross products.
    cross=np.cross(r.T[:,None,:],q.T[None,:,:]).reshape(-1,3)
    cross=cross[np.linalg.norm(cross,axis=1)>1.e-6]
    axes=np.vstack((r.T,q.T,cross/np.linalg.norm(cross,axis=1)[:,None])).T
    sep=np.abs((c[skip:]@axes)[:,None,:]-(p@axes)[None,:,:])
    span=(h[skip:]@np.abs(r.T@axes))[:,None,:]+(w@np.abs(q.T@axes))[None,:,:]
    return np.any((span-sep).min(axis=-1)>1.e-4)

def inspect():
    arms=[[joint+side for joint in ('arm','forearm','fist','fingers')] for side in 'RL']
    plates=['gateL','gateR','cuirassL','cuirassR']
    sword=['greatsword','swordWing1','swordWing-1']
    count=0
    for stage in range(3):
        for clip,duration in [('ready',8),('sweep',28)]:
            for i in range(duration*8+1):
                g=boxes(frame(4,clip,i/8,stage))
                # Exclude mating surfaces: the grip in the palm, the shoulder
                # axle in its own bearing and the shins under the skirt.
                trials=[(sword,[k for k in g if k not in sword]),
                    (arms[0],arms[1]),(arms[0]+arms[1],plates+['robe']),
                    (['forearmL','forearmR','fistL','fistR'],['chest','head']),
                    (['legL','legR'],plates)]
                for left,right in trials:
                    for n in left:
                        for k in right:
                            skip=5 if n=='greatsword' and k.startswith(('fist','fingers')) else 0
                            assert not overlaps(g[n],g[k],skip),(stage,clip,i/8,n,k)
                count+=1
    print('Queen grip and sweep clearance PASS',count,'poses at three damage stages')

if __name__=='__main__':inspect()
