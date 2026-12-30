"""Run against the shipping solver, the rig and its actual inflated armour boxes."""
from itertools import combinations
import numpy as np
from gaits import BONES, LEGS, SPEEDS, RIG, samples, legs
from clearance import overlaps


def basis(rx,ry=0,rz=0):
    """ModelPart rotations: Rz Ry Rx."""
    sx,sy,sz=np.sin(rx),np.sin(ry),np.sin(rz)
    cx,cy,cz=np.cos(rx),np.cos(ry),np.cos(rz)
    return np.stack(np.broadcast_arrays(
        cz*cy,cz*sy*sx-sz*cx,cz*sy*cx+sz*sx,
        sz*cy,sz*sy*sx+cz*cx,sz*sy*cx-cz*sx,
        -sy,cy*sx,cy*cx),axis=-1).reshape(-1,3,3)


def geometry(rows):
    boxes={}
    origin=BONES['mount']['pivot']+np.outer(rows[:,2],[0,1,0])
    frame=basis(rows[:,3])
    for names,leg in zip(LEGS,legs(rows).transpose(1,0,2)):
        o,r=origin,frame
        for i,k in enumerate(names):
            n=BONES[k]
            pos=np.broadcast_to(n['pivot'],origin.shape).copy()
            if i==0:pos[:,1:]=leg[:,9:11]
            o=o+(r@pos[...,None])[...,0]
            r=r@(basis(leg[:,4],0,leg[:,11]) if i==0 else basis(leg[:,5]) if i==1
                  else basis(leg[:,6],leg[:,7],leg[:,8]))
            b=np.array(n['boxes'])
            h=b[:,3:6]/2+b[:,8:9]
            c=o[:,None,:]+(b[:,:3]+b[:,3:6]/2)@r.transpose(0,2,1)
            span=h@abs(r.transpose(0,2,1))
            boxes[k]=(c,h,r,(c-span).min(axis=1),(c+span).max(axis=1))
    return boxes


def collisions(boxes):
    def single(a,j):return (a[0][j],a[1],a[2][j],a[3][j],a[4][j])
    for n,m in combinations(LEGS,2):
        for i in n:
            for k in m:
                a,b=boxes[i],boxes[k]
                mask=((a[3]<b[4]) & (b[3]<a[4])).all(axis=-1)
                for j in np.flatnonzero(mask):
                    if overlaps(single(a,j),single(b,j)):yield (int(j),i,k)


def verify_castings(rows,travel=None):
    mats=geometry(rows)
    frames=legs(rows)
    assert np.isfinite(rows).all()
    collision=next(collisions(mats),None)
    assert collision is None,collision
    for i,(_,_,name) in enumerate(LEGS):
        centres,half,r,lo,hi=mats[name]
        # Lowest corner of the actual iron plate, including inflation.
        np.testing.assert_allclose(-hi[:,1],frames[:,i,0]+.004,atol=1.e-7)
        if travel is None:continue
        edge=-1 if travel>0 else 1
        anchor=centres[:,2,:]+r@np.array([0,half[2,1],edge*half[2,2]])
        planted=frames[:,i,0]<1.e-12
        z=anchor[:,2]-rows[:,0]*rows[:,1]*travel
        skid=np.diff(z)[planted[1:] & planted[:-1]]
        assert np.max(abs(skid))<1.e-8,(name,np.max(abs(skid)))


def check_phases():
    cases=[(v,0,1,mirror,rider) for v in SPEEDS.values() for mirror in (False,True) for rider in (False,True)]
    data=samples(cases,960)
    expected=[(1,2,4,8),(6,9),(1,6,8),(1,4,2,8)]
    for j,(case,r) in enumerate(zip(cases,data)):
        v,_,_,mirror,rider=case
        i=j//4
        verify_castings(r,1)
        assert np.allclose(r[:,14+i],1)
        if rider:
            assert np.all(r[:,3:6]==0)
            np.testing.assert_allclose(r[:,2],-.47*abs(np.cos(r[:,0]*np.pi*2)),atol=1.e-8)
        if mirror:
            np.testing.assert_allclose(legs(r)[:,:2],legs(data[j-2])[:,2:])
        # The last pose closes the cycle. A 90 degree turn is one repeat
        # of the alternating broad/narrow teeth around the fixed axle.
        np.testing.assert_allclose(r[0,1:12],r[-1,1:12],atol=1.e-8)
        np.testing.assert_allclose(r[0,13:],r[-1,13:],atol=1.e-8)
        assert np.all(np.diff(r[:,12])>=0) and abs(r[-1,12]-np.pi/2)<1.e-8
        assert np.mean(np.diff(r[:,12])==0)>.35
        hits=legs(r[:-1])[:,:,0]<1.e-12
        if mirror:hits=hits[:,[2,3,0,1]]
        land=(hits & ~np.roll(hits,1,axis=0))@np.array([1,2,4,8])
        assert tuple(land[land>0])==expected[i],(case,land[land>0])
        air=~np.any(hits,axis=1)
        assert (air & ~np.roll(air,1)).sum()==(0,2,1,1)[i]
        if i==0:assert set(hits.sum(1))=={2,3}
        if i==1:
            # The diagonal lands together. The propulsive hind leaves just
            # before its front partner finishes bearing weight.
            support=hits@np.array([1,2,4,8])
            assert set(support)=={0,6,9,2,8}
            assert .035<np.mean(hits.sum(1)==1)<.045
        if i>=2:
            # Hocks fold rearward, carpal joints forward. Force peaks in
            # the forelimb earlier in its own stance than at the hind.
            f=legs(r)
            for h,a in ((0,1),(2,3)):
                assert f[:,h,5].min()<-1.1 and f[:,a,5].max()>1.1
                assert f[:,a,0].max()>f[:,h,0].max()
                for k,ideal in ((a,.35),(h,.495)):
                    start=np.flatnonzero((f[:-1,k,0]==0)&(np.roll(f[:-1,k,0],1)>0))[0]
                    pressure=np.roll(f[:-1,k,1],-start)
                    centre=np.mean(np.flatnonzero(pressure>.9999))/np.sum(f[:-1,k,0]==0)
                    assert abs(centre-ideal)<.01,(k,centre)
        if not (mirror or rider):
            print(list(SPEEDS)[i],'masks',expected[i], 'flight %.1f%%'%(100*air.mean()),
                  'period %.3f s'%(r[0,1]/(640*v)))


def check_ranges():
    tested=0
    for direction,rider in ((0,False),(0,True),(180,False),(180,True),(20,False),
                            (-35,False),(60,True),(90,True),(-135,True)):
        cases=[(n/1000,direction,1,False,rider) for n in range(40,991,5)]
        for case,r in zip(cases,samples(cases,144)):
            try:verify_castings(r,{0:1,180:-1}.get(direction))
            except AssertionError as exc:raise AssertionError(case) from exc
            tested+=len(r)
    print('Armour clearance, sole height and straight-line stance PASS',tested,'poses')


def check_changes():
    # Slow acceleration and deceleration, an actual rider's sprint input,
    # braking to rest, packet corrections, a turn, an airborne interval,
    # a teleport and a fresh departure in reverse.
    velocity=np.r_[np.zeros(6),np.arange(.015,.89,.02),np.full(12,.883),
                   np.arange(.87,0,-.045),np.zeros(8),.418,.654,.801,.85,np.full(31,.885),
                   .482,.262,.143,.078,.043,.023,.013,.007,.004,np.zeros(7),
                   .28,.39,np.full(7,.42),.63,.88,.84,.21,.084,.043,.037,.008,np.zeros(14)]
    path=[(0,v,0,0,1,0,0) for v in velocity]
    path.extend((np.sin(a)*.35,np.cos(a)*.35,0,0,1,1,-.4) for a in np.linspace(0,2*np.pi,80))
    path.extend([(0,.5,0,0,0,1,0)]*12+[(0,12,0,0,1,0,0)])
    path.extend([(0,-.21,0,0,1,1,0)]*35+[(0,0,0,0,1,1,0)]*7)
    q=samples(path,12,track=True)
    r=q.reshape(-1,q.shape[-1])
    verify_castings(r[r[:,0]>=0])
    assert np.all(q[:6,:,0]<0) and np.all(q[-3:,:,0]<0)
    assert np.all(q[-55:-42,:,0]<0)
    # Sampling the same pose on opposite sides of a tick must agree.
    ends=q[:-1,-1];starts=q[1:,0]
    ok=(ends[:,0]>=0)&(starts[:,0]>=0)
    np.testing.assert_allclose(ends[ok],starts[ok],atol=1.e-8)
    print('Departure, braking, turning, teleport, flight and tick continuity PASS',len(path),'ticks')


def check_idle():
    # Check the slow pawing action too, especially the last step back to
    # neutral when the creature stops just inside its random idle window.
    clip=RIG['clips']['idle']
    frames=np.linspace(0,clip['times'][-1],1089)
    phase=np.interp(frames,clip['times'],np.arange(len(clip['times'])))
    whole=np.floor(phase)
    part=phase-whole
    t=whole+part**2*(3-2*part)
    def channel(key):
        track=clip['joints'].get(key,[0]*len(clip['times']))
        return np.interp(t,np.arange(len(track)),track)
    rows=np.zeros((len(t),66))
    for k,names in enumerate(LEGS):
        f=legs(rows)[:,k,:]
        for i,name in enumerate(names):
            f[:,4+i]=np.deg2rad(BONES[name]['rotation'][0]+channel(name+'.rx'))
        f[:,9]=channel(names[0]+'.y')
        f[:,10]=BONES[names[0]]['pivot'][2]
    parts=geometry(rows)
    lowest=min(-parts[k][4][:,1].max() for _,_,k in LEGS)
    assert 0<lowest<.04 and next(collisions(parts),None) is None
    print('Idle hoof clearance PASS',len(t),'poses, minimum',round(lowest/32,6),'blocks')


if __name__=='__main__':
    check_idle()
    check_phases()
    check_ranges()
    check_changes()
