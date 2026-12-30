"""Audit lift, stance and edge direction of both advancing sword sequences.

Sample the real rig every eighth tick. A supporting tripod must stay level
and fixed in world coordinates through full, shortened and interrupted steps.
"""
from itertools import product
import numpy as np
from king_story import mat
from king_strikes import contacts
from procession import advance
from casting_studio import data, clip

rig=data()
parts={p['name']:p for p in rig['parts']}
legs=['R0','R1','R2','L0','L1','L2']
corners=np.array(list(product([0,1],repeat=3)))
blade=np.concatenate([np.array(b[:3])+corners*b[3:6] for b in parts['blade']['boxes']])

def frame(name,t,step,stop):
    pose={}
    clip(pose,rig['clips']['change'],1)
    clip(pose,rig['clips'][name],t)
    advance(pose,t,hits,step,stop)
    fk={None:(np.zeros(3),np.eye(3))}
    def part(k):
        if k not in fk:
            node=parts[k]
            pos,rot=part(node['parent'])
            delta=np.array(pose.get(k,[0.]*6))
            fk[k]=pos+rot@(node['pivot']+delta[3:]),rot@mat(node['rotation']+delta[:3])
        return fk[k]
    feet=np.stack([part('ankle'+k)[0] for k in legs])
    o,m=part('blade')
    return feet,o+m@[-9.5,-100,0],-m[:,0],-np.max((o+blade@m.T)[:,1])

for i in [1,5]:
    name='rage'+str(i)
    hits=contacts[1][i-1]
    duration=rig['clips'][name]['times'][-1]
    for step,stop in [(.54,99),(.26,99),(.54,.69)]:
        rest=frame(name,0,step,stop)[0]
        locks=[]
        floor=[]
        edge=[]
        for t in np.arange(0,duration+.01,1/8):
            feet,tip,normal,height=frame(name,t,step,stop)
            diff=feet-rest
            grounded=np.abs(diff[:,1])<.0001
            assert np.all(diff[:,1]<.0001) and np.count_nonzero(grounded)>=3,(name,t,diff)
            if t:
                holds=grounded & previous
                assert holds.any()
                locks.append(np.max(np.abs(feet[holds]-old[holds])))
            previous=grounded
            old=feet
            floor.append(height)
            if t in hits:
                vel=frame(name,t+.05,step,stop)[1]-frame(name,t-.05,step,stop)[1]
                edge.append(normal@vel/np.linalg.norm(vel))
        end=min(step*len(hits),stop)
        assert np.allclose(diff,[0,0,-end*32],atol=.0001)
        assert min(floor)>10 and min(edge)>.88 and max(locks)<.0001
        print(f'{name} {end:.2f}m | stance drift {max(locks)/32:.2g}m | blade clearance {min(floor)/32:.3f}m | leading edge cosine {min(edge):.3f}')
