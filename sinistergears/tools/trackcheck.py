"""Audit actual rendered hoof coordinates in a GaitTest log."""
from pathlib import Path
import argparse
import re
import numpy as np


def audit(path):
    log=path.read_text('utf8',errors='replace')
    assert 'SG GAIT END []' in log and 'SG GAIT FAILED' not in log
    assert 'SG GAIT PASS moving mounted strike, tick 3, damage 20.0' in log
    frames=[line.split()[3:] for line in log.splitlines() if line.startswith('SG GAIT SAMPLE ')]
    h=np.array([row[8:12] for row in frames],float)
    assert h.min()>=-.0005,frames[h.min(axis=1).argmin()]
    print('Forge live rig',len(h),'renders, minimum shoe clearance',round(h.min()/32,7),'blocks')
    for lane,(v,name,cycle) in enumerate(zip((.105,.255,.45,.815,.885),
            ('walk','trot','canter','gallop','mounted'),((1,2,4,8),(9,6),(1,6,8),(1,4,2,8),(1,4,2,8)))):
        end=70 if lane!=4 else 58
        rows=[f for f in frames if int(f[0])==lane and 28<=int(f[1])<=end]
        assert len(rows)>=32
        height=np.array([f[8:12] for f in rows],float)
        assert np.all(height.max(axis=0)>3.5) and np.all(height.min(axis=0)<.01)
        assert all(f[6]=='true' for f in rows)
        mean=np.mean([float(f[4]) for f in rows])
        assert abs(mean-v)<v*.12,(lane,mean)
        down=height<=.009
        if lane==0:assert np.all(down.sum(1)>=2)
        elif lane!=2:assert np.any(~down.any(axis=1))
        if lane==4:
            assert np.max(np.abs([float(f[12]) for f in rows]))==0
            assert np.ptp([float(f[15]) for f in rows])>1
        strike=(down[1:] & ~down[:-1])@np.array([1,2,4,8])
        hits=[int(x) for x in strike if x]
        # At ordinary frame rates a tick may be skipped. Require at least
        # two consecutive cycles of the requested beat including the pairs.
        match=any(list(cycle)*2==hits[j:j+2*len(cycle)] for j in range(len(hits)))
        assert match,(name,hits)
        names={1:'LH',2:'LF',4:'RH',8:'RF',9:'LH+RF',6:'RH+LF'}
        print('Live track PASS',name,round(float(mean)*20,2),'blocks/s',' '.join(names[i] for i in cycle))
    counts=[len(set(re.findall(r'SG gait_frame '+str(i)+r'_(\d+) ',log))) for i in range(5)]
    print('Recorded game ticks per lane including rest:',counts)

if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('log',type=Path)
    audit(parser.parse_args().log)
