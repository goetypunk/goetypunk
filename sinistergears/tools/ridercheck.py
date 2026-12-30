"""Mounted camera test for the hand and blade in CourtRenderer.Rig.riderArm.

Report a lower bound on reticle clearance. Projecting each part's boxes
separately is conservative: their screen rectangles contain the actual mesh.
The rider's own equipped item and camera effects are outside this model.
"""
from itertools import product
import numpy as np
from blades import parts
from court_preview import rot

def geometry():
    frames={}
    sleeve,gauntlet,blade=[],[],[]
    signs=np.array(list(product([-.5,.5],repeat=3)))
    for part in parts('ominous_knight'):
        key=part['name']
        if key=='forearmR':
            origin,basis=np.zeros(3),np.eye(3)
        elif part['parent'] in frames:
            origin,basis=frames[part['parent']]
            origin=origin+basis@part['pivot']
            if key=='fistR':
                wrist=origin
            else:
                basis=basis@rot(part['rotation'])
        else:
            continue
        assert part['damage']==0 and part.get('until',2)==2, key
        frames[key]=(origin,basis)
        boxes=sleeve if key=='forearmR' else gauntlet if key=='fistR' else blade
        for b in part['boxes']:
            size=np.array(b[3:6])
            corners=np.array(b[:3])+size*.5+(size+2*b[8])*signs
            boxes.append(corners@basis.T+origin)
    assert wrist[0]==wrist[2]==0 and sleeve and gauntlet and blade
    return np.array(sleeve)-wrist,np.array(gauntlet+blade)-wrist,len(gauntlet)

def ease(x):
    a=min(max(x,0),1)
    return a*a*(3-2*a)

def cycle(t,u,h,e):
    return ease(t/u)*(1-ease((t-h)/(e-h)))

def pose(sleeve,hand,t,aim,beat):
    # Mirror the four curves and wrist rotations in riderArm. Aim is in radians.
    lift=cycle(t,1.42,1.62,2.68)
    stroke=cycle(t,3.15,3.32,9.4)
    sweep=cycle(t-1.76,1.4,1.56,7.64)
    follow=cycle(t-2.85,2.4,3.4,10.6)
    low=follow*(1+.8*(1-follow))
    x=.315+.155*lift-.139*sweep-.292*follow+.09*aim*sweep
    y=.564-.143*lift-.06*stroke+.024*beat
    fore=rot([-127-9*lift,-34-28*stroke-22*follow,0])
    fist=rot([52-33*lift+31*stroke+38*low+2*beat,
              26+15*lift-34*sweep-57*follow+13*aim*sweep,0])
    fist=fist@rot([0,-24-54*stroke-64*follow,0])
    xyz=np.concatenate((sleeve@fore.T,hand@fist.T))*(.634/32)
    return (x,y,.68+.072*stroke),xyz

def inspect():
    sleeve,hand,n=geometry()
    # Locomotion is zero during the attack. Include the two extremes of the
    # gait separately, and test the full allowable aim range including zero.
    frames=[(0,0,i) for i in [-1,0,1]]
    frames.extend((t/32,np.deg2rad(aim),0) for t in range(1,17*32+1)
                  for aim in np.linspace(-55,55,9))
    wrist,box=map(np.array,zip(*(pose(sleeve,hand,*p) for p in frames)))
    x,y,z=wrist.T[:,:,None,None]
    fist=slice(len(sleeve),len(sleeve)+n)
    for w,h in [(960,720),(1380,830),(1920,1080),(2520,1080)]:
        aspect=w/h
        dx=x*z*aspect-box[:,:,:,0]
        dy=y*z+box[:,:,:,1]
        gaps=[]
        for fov in (42,70,90):
            depth=z-np.tan(np.deg2rad(fov/2))*box[:,:,:,2]
            assert depth.min()>.05
            u,v=dx/depth,dy/depth
            # All the fingers should stay inside the viewport.
            assert np.abs(u[:,fist]).max()<aspect and np.abs(v[:,fist]).max()<1
            def gap(coords):
                return np.maximum(0,np.maximum(coords.min(axis=2),-coords.max(axis=2)))
            pixels=np.hypot(gap(u),gap(v)).min()*h/2
            assert pixels>.025*h,(w,h,fov,pixels)
            gaps.append(round(float(pixels),1))
        print(f'{w}x{h} reticle clearance lower bounds at FOV 42/70/90 in pixels',gaps)
    print('Mounted gauntlet and sword PASS',len(frames),'poses, 12 camera settings')

if __name__=='__main__':inspect()
