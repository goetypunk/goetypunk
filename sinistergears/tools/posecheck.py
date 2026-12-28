"""Production animation checks, using Minecraft axes and 32 rig units per block."""
import numpy as np
from court_preview import names,keypose,rot
from blades import parts,blade

def frame(unit,clip,time,stage=0,stride=0):
    role=names[unit]
    pose=keypose(role,clip,time)
    mats={}
    for part in parts(role):
        if not part['damage']<=stage<=part.get('until',2):continue
        n=part['name']
        if part['parent'] and part['parent'] not in mats:continue
        o,r,b=mats.get(part['parent'],(np.zeros(3),np.eye(3),[]))
        motion=pose.get(n,[0]*6)
        if n=='armR':motion[0]+=stride
        mats[n]=o+r@(np.array(part['pivot'])+motion[3:]),r@rot(np.array(part['rotation'])+motion[:3]),part['boxes']
    return mats

def gap(points,mats,targets):
    gap=(1e6,'')
    for n in targets:
        if n not in mats:continue
        start,basis,boxes=mats[n]
        if not boxes:continue
        pts=(points-start)@basis
        b=np.array(boxes)
        radius=b[:,3:6]/2+b[:,8:9]
        c=b[:,:3]+b[:,3:6]/2
        diff=np.abs(pts[:,None,:]-c)-radius
        gap=min(gap,(np.linalg.norm(np.maximum(diff,0),axis=-1).min(),n))
    return gap

def inspect():
    hit=blade(names[1],'leap',20)[0]/np.array([32,-32,-32])
    print('Knight landing XYZ',np.round(hit,4))
    assert abs(hit[2]-2.875)<.09 and abs(hit[0])<.42 and 0<hit[1]<.85
    clear,align,base=(999.,''),1.,999
    for stage in range(3):
        for clip,length in [('idle',34),('cast',26)]:
            for t in range(length*4+1):
                for gait in ((-4,0,4) if clip=='idle' and not t else (0,)):
                    mats=frame(2,clip,t*.25,stage,gait)
                    p,m,_=mats['cross']
                    a=p+m@[0,28.2,0]
                    b=p+m@[0,-52.,0]
                    base=min(base,-a[1])
                    targets=['head','chest','chasubleR','tornSleeveR','chasubleCuffR','tornSleeveCuffR',
                             'armR','forearmR','robe','skirtR','cope','remnantR']
                    delta,nearest=gap(np.linspace(a,b,144),mats,targets)
                    clear=min(clear,(delta,f'{clip} {stage} {t/4} {nearest}'))
                    if clip=='cast' and 7<=t*.25<=16:
                        book,cover,_=mats['missal']
                        h,r,_=mats['head']
                        gaze=h+r@[0,-7,-7.7]-book
                        align=min(align,float(-gaze@cover[:,2]/np.linalg.norm(gaze)))
                        assert abs(keypose(names[2],clip,t*.25)['cover'][1])>=150
    print('Bishop shaft center to robe or head, min floor clearance, reading cosine',clear,base,align)
    assert clear[0]>2.14 and base>0 and align>.96
    wrist,reach=0.,0.
    for cue,last in [('idle',33),('sweep',24),('imprison',16),('release',18),('cast',22)]:
        for i in range(last*8+1):
            m=frame(4,cue,i/8)
            grip,r,_=m['greatsword']
            if cue=='sweep' and i==80:
                point=grip+r@[0,60.46,0]
                reach=np.linalg.norm(point[[0,2]])/32
            for side,s in [('R',-1),('L',1)]:
                palm=m['fist'+side][0]
                if side=='R' or cue in ('sweep','idle'):
                    assert np.linalg.norm(grip+r@[0,-4.52*s,0]-palm)<.25
                o,axis,_=m['forearm'+side]
                elbow=m['arm'+side]
                wrist=max(wrist,np.linalg.norm(o+axis@[0,28,0]-palm),
                          np.linalg.norm(elbow[0]+elbow[1]@[0,23,0]-o))
    print('Queen maximum wrist and elbow error',round(wrist/32,5),'reach',round(reach,3))
    assert 2.8<reach<3.12 and wrist<1.
    for i,role in enumerate(names):
        end=frame(i,'death',20,2)
        assert np.linalg.norm(end['head'][0]-frame(i,'death',0,2)['head'][0])>16
        points=[]
        for start,r,boxes in end.values():
            for b in boxes:
                half=np.array(b[3:6])*.5
                pivot=start+r@(np.array(b[:3])+half)
                points.append(pivot[1]+np.abs(r[1])@(half+b[8]))
        assert max(points)<.1,(role,max(points))
    print('Six death clips finish above the floor.')

if __name__=='__main__':inspect()
