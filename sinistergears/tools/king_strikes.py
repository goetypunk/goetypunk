"""Combat tracks for the Counterking. Times are real game ticks.

The shoulder initiates, the elbow leads the point, and the long steel
arrives last. The knuckle bearing (rollR) turns the complete hand about
the tang. A blade's sharpened -X edge must be leading at every cut.
"""
import numpy as np
from math import sin,cos,radians
from audition import clip
from procession import ik

def _frames(definition):
    """Shape-preserving cubic. Monotone arcs carry velocity across passing
    positions. Repeated keys and reversals stop the train at the detent."""
    t=np.array([i for i,_ in definition],float)
    assert t[0]==0 and all(np.diff(t)>0)
    names=sorted({k for _,pose in definition for k in pose})
    u=np.array([[(p.get(k,[])+[0]*6)[:6] for k in names] for _,p in definition],float)
    h=np.diff(t)[:,None,None]
    d=np.diff(u,axis=0)/h
    a,b=h[:-1]+2*h[1:],2*h[:-1]+h[1:]
    m=np.zeros_like(u)
    np.divide((a+b)*d[:-1]*d[1:],a*d[1:]+b*d[:-1],out=m[1:-1],where=d[:-1]*d[1:]>0)
    result=[]
    for i,dt in enumerate(np.diff(t).astype(int)):
        for f in range(dt):
            k=f/dt
            row=(1-k)**2*((1+2*k)*u[i]+k*dt*m[i])+k*k*((3-2*k)*u[i+1]-(1-k)*dt*m[i+1])
            result.append(dict(zip(names,row.tolist())))
    result.append(dict(zip(names,u[-1].tolist())))
    return result

legs={k+s+str(i):np.array(p)*[d,1,1] for s,d in [('R',-1),('L',1)] for k,links in (
    ('knee',((28,-16,-18),(46,-6,-4),(26,2,20))),('ankle',((-18,52,-24),(24,40,-6),(14,38,8))))
    for i,p in enumerate(links)}

# Angles at the shoulders, elbows and wrists; a fourth entry controls
# axial wrist rotation on the right or the height of the piece on the left.
Z=(0,0,0)
zero=(Z,Z,Z,0)

def key(base=Z,right=zero,left=zero,wind=0,gaze=0,feet=None,mad=0,spin=0):
    from regent import gesture
    pitch,yaw,lean=base[:3]
    arm,bend,wrist,roll=right
    point,elbow,tilt,lift=left
    p=gesture(base,arm,bend,wrist,point,elbow,tilt,lift,wind,gaze)
    p['rollR']=[0,roll,0]
    # The upper deck turns independently on the last vertebra. Unlike a
    # wind-up twist this full rotation never drags the six planted feet.
    p['carriage'][1]+=spin
    if len(base)>3:
        # The telescoping vertebrae share the displacement.
        delta=p['carriage'][3:]
        for i in range(8):
            b='column'+str(i)
            p[b]=p.get(b,[0.,0.,0.])+[t/8 for t in delta]
        p['carriage'][3:]=[0.,0.,0.]
    for s,k in ((-1,'R'),(1,'L')):
        vec=arm if s<0 else point
        p['pauldron'+k]=[-vec[0]*.78,-vec[1]*.77,-vec[2]*.74]
        p['pennon'+k+'0'][0]+=.32*vec[0]
        p['pennon'+k+'1'][0]+=.41*vec[0]
    if feet:
        for leg,lift,travel in feet:
            p['foot'+leg]=[lift,travel]
    if mad:
        p['ancestor'][2]+=mad*10
        p['ancestor'][0]-=abs(mad)*4
        for sign,side in ((-1,'R'),(1,'L')):
            p['ancestormandible'+side]=[-11*abs(mad),0,sign*8*abs(mad),sign*abs(mad),2*abs(mad),0]
            p['ancestorcheek'+side]=[0,sign*mad*10,sign*mad*8]
        p['aureole'][2]+=26*mad
    return p

def brace(p,t,hits,heavy):
    """Spring pressure in the undercarriage, in 1/32 blocks. The leg
    assemblies absorb the reaction first. Loose plates trail the strike
    from the shoulder sockets to the ends of the aureole."""
    def fade(a,b):
        x=min(1.,max(0.,(t-a)/(b-a)))
        return x*x*(3-2*x)
    def peak(a,b,c):
        return fade(a,b)-fade(b,c)
    def add(part,axis,value):
        p.setdefault(part,[0.]*6)[axis]+=value
    pressure=0.
    for i,hit in enumerate(hits):
        power=(1 if heavy else .66)*(1 if i+1==len(hits) else .77)
        pressure+=power*(2.5*peak(hit-13,hit-9,hit-5)-1.4*peak(hit-7,hit-4,hit-1)
                    +5.4*peak(hit-2,hit+1,hit+6)-.84*peak(hit+4,hit+6,hit+10))
        lag=peak(hit-3,hit+2,hit+7)-.32*peak(hit+4,hit+7,hit+11)
        turn=1 if i%2==0 else -1
        for side,s in (('L',1),('R',-1)):
            add('flap'+side,0,9*lag*power)
            for k in range(2):
                tail=peak(hit-1,hit+2+k,hit+7+k)-.26*peak(hit+5,hit+8,hit+11)
                add('pennon'+side+str(k),2,(s*4+turn*6)*tail*power)
            for k in range(10):
                c=hit+1+k*.34
                add('tablet'+side+str(k),0,(-3.2-.34*k)*peak(c-3,c,c+5)*power)
        add('aureole',0,-2.5*lag*power)
        add('oracle',4,3.8*lag*power)
    if abs(pressure)<1e-6:return
    add('keel',4,pressure)
    for s in 'RL':
        for i in range(3):
            add('foot'+s+str(i),0,pressure)

def sequence(keys,hits,heavy):
    seq=_frames(keys)
    for t,p in enumerate(seq):
        brace(p,t,hits,heavy)
        for track in list(p):
            if track.startswith('foot'):
                ik(legs,p,track[4:],*p.pop(track)[:2])
    c=clip(list(enumerate(seq)))
    c['sampled']=True
    return c

# The crown and shoulder stay upright while the elbow pulls the blade
# back, then the spine compresses as the edge overtakes the hand.
rest=((-13,-2,7),(-4,1,7),(9,-1,1),2)
counter=((-11,-9,-9),(6,-4,-1),(2,8,2),2)
open_hand=((-14,8,13),(-4,-2,3),(16,-4,-9),3)
high=((-27,-10,0),(-10,-14,24),(38,-4,3),3)
raised=((-48,-27,-17),(23,6,49),(64,-36,13),-21)
drive=((-56,-32,-22),(59,9,51),(73,-41,29),-21)
hit=((-65,-14,-17),(83,10,33),(78,-43,33),-24)
follow=((-49,-17,-11),(66,3,28),(87,-44,26),-45)
recover=((-31,-9,-9),(39,7,23),(67,-28,20),-25)
high2=((-34,-19,-1),(-4,-21,24),(40,-4,6),10)
raised2=((-53,-38,-15),(28,-2,49),(63,-35,16),-12)
drive2=((-59,-41,-21),(59,3,48),(75,-42,32),-12)
hit2=((-61,-27,-17),(75,5,36),(81,-45,35),-17)
follow2=((-59,-31,-17),(73,1,37),(89,-48,34),-33)
sweep=((-41,-11,-8),(70,-2,27),(72,-33,29),-130)
left_sweep=((-42,-20,-9),(67,-6,27),(73,-35,33),-119)
right_sweep=((-38,-26,-13),(60,-8,36),(73,-37,34),53)
guard=((-25,9,-3),(7,-5,9),(27,-16,7),-54)
shelter=((-7,-7,11),(-14,-4,1),(24,11,-7),2)
back=((-19,-6,10),(-13,1,3),(18,-1,3),-5)

def downward(panic=False):
    a=key
    if panic:
        return [
            (41,a((-6,6,-3,0,-2,-1),high2,shelter,-35,11,mad=1)),
            (44,a((-7,5,-4,0,-3,-1),high2,shelter,-48,16,mad=1.2)),
            (45,a((-1,-1,-1,0,-1,-2),((-43,-29,-10),(11,-8,42),(46,-27,9),1),counter,-31,10,mad=1)),
            (46,a((0,-4,0,0,0,-3),raised2,counter,-24,8,mad=.8)),
            (48,a((4,-10,2,0,1,-4),drive2,counter,14,2,mad=.6)),
            (50,a((15,-18,2,0,9,-4),hit2,counter,42,-7,mad=-1.1)),
            (51,a((17,-19,4,0,12,-4),follow2,counter,55,-11,mad=-1.3)),
            (53,a((16,-19,4,0,11,-4),follow2,counter,57,-12,mad=-1.2)),
            (56,a((13,-16,3,0,8,-3),hit2,counter,43,-9,mad=-.82)),
            (61,a((4,-4,3,0,2,0),recover,open_hand,18,-2,mad=.4)),
            (66,{})]
    return [
        (0,{}),
        (8,a((4,3,-2),rest,open_hand,-6,4)),
        (19,a((-6,6,-3,0,-2,-1),high,shelter,-24,12)),
        (25,a((-6,6,-3,0,-2,-1),high,shelter,-33,12)),
        (28,a((-4,4,-3,0,-2,-1),high,counter,-35,10)),
        (29,a((-1,-1,-1,0,-1,-2),((-36,-19,-10),(5,-1,42),(43,-27,9),-8),counter,-31,9)),
        (30,a((0,-4,0,0,0,-3),raised,counter,-23,6)),
        (32,a((4,-10,2,0,1,-4),drive,counter,8,1)),
        (34,a((15,-18,2,0,9,-4),hit,counter,29,-5)),
        (35,a((17,-19,4,0,12,-4),follow,counter,39,-9)),
        (37,a((17,-19,4,0,12,-4),follow,counter,42,-10)),
        (40,a((16,-18,3,0,10,-4),hit,counter,37,-9)),
        (46,a((6,-8,2,0,4,-2),recover,open_hand,12,-5)),
        (51,a((-1,1,-1),rest,open_hand,-3,0)),
        (54,{})]

def pendulum():
    a=key
    # The pivot crosses the board normal at 38. The edge leads the turn.
    return [
        (0,{}),(8,a((2,-5,1),rest,open_hand,6,0)),
        (18,a((-4,14,-4),guard,shelter,-19,4,spin=44)),
        (27,a((1,2,-3),sweep,shelter,-36,2,spin=100)),
        (31,a((1,2,-3),sweep,shelter,-40,4,spin=103)),
        (35,a((6,-18,3,0,3,-4),sweep,shelter,-18,0,spin=78)),
        (38,a((6,-18,3,0,3,-4),sweep,shelter,17,-4,spin=0)),
        (41,a((6,-18,3,0,3,-4),sweep,shelter,38,-7,spin=-84)),
        (44,a((5,-9,4,0,2,-2),sweep,shelter,47,-7,spin=-103)),
        (47,a((3,-4,5),sweep,shelter,40,-4,spin=-101)),
        (53,a((-3,2,-1),guard,shelter,14,2,spin=-34)),
        (58,{})]

def massacre():
    a=key
    keys=[
        (0,{}),(6,a((-6,12,-4),guard,open_hand,-14,4,mad=-1,spin=41)),
        (12,a((6,-18,3,0,3,-4),left_sweep,shelter,-37,7,mad=-1.1,spin=93)),
        (15,a((6,-18,3,0,3,-4),left_sweep,shelter,-19,1,mad=-.5,spin=77)),
        (18,a((6,-18,3,0,3,-4),left_sweep,shelter,16,-7,mad=.8)),
        (21,a((6,-18,3,0,3,-4),left_sweep,shelter,37,-7,mad=1.3,spin=-81)),
        (23,a((7,-12,3,0,3,-4),left_sweep,shelter,45,-4,mad=1.2,spin=-101)),
        (26,a((7,-12,3,0,3,-4),right_sweep,shelter,36,-4,mad=.9,spin=-103)),
        (28,a((6,-18,3,0,3,-4),right_sweep,shelter,19,1,mad=.3,spin=-84)),
        (31,a((6,-18,3,0,3,-4),right_sweep,shelter,-18,-3,mad=-1)),
        (34,a((6,-18,3,0,3,-4),right_sweep,shelter,-38,-4,mad=-1.25,spin=74)),
        (36,a((4,-12,1),right_sweep,shelter,-48,-2,mad=-1.1,spin=88)),
        (39,a((-5,0,-3),raised2,shelter,-40,5,mad=.5,spin=38)),
        (40,a((-6,4,-3,0,-1,-1),((-43,-29,-10),(11,-8,42),(46,-27,9),1),shelter,-37,8,mad=.77,spin=12)),
        *downward(True)]
    # Swing the right mourning veil inwards to clear the rising elbow.
    for t,p in keys:
        d=min(1.,max(0.,(t-36)/4),max(0.,(61-t)/6))
        if d:
            p['coffinR']=[-8*d,0,-36*d]
            p['ancestorragR0']=[5*d,0,-23*d]
    return keys

def wheel():
    a=key
    # Never wrap Y mid-turn. -360 is physically identical to a resting
    # carriage and blends with the next clip without a rewind.
    return [
        (0,{}),(6,a((-4,5,-4),guard,open_hand,-9,6,mad=1,spin=17)),
        (13,a((0,-4,-4),left_sweep,shelter,-40,8,mad=1,spin=103)),
        (17,a((2,-9,-2,0,1,-1),left_sweep,shelter,-55,4,mad=.6,spin=108)),
        (20,a((6,-18,3,0,3,-4),left_sweep,shelter,-27,-5,mad=-.6,spin=59)),
        (22,a((6,-18,3,0,3,-4),left_sweep,shelter,9,-7,mad=-1)),
        (26,a((6,-18,3,0,3,-4),left_sweep,shelter,40,-4,mad=-1,spin=-116)),
        (30,a((6,-18,3,0,3,-4),left_sweep,shelter,59,-3,mad=-.6,spin=-194)),
        (33,a((5,-11,3,0,2,-4),left_sweep,open_hand,71,0,mad=.7,spin=-225)),
        (36,a((6,-18,3,0,3,-4),left_sweep,shelter,51,-1,mad=.4,spin=-293)),
        (38,a((6,-18,3,0,3,-4),left_sweep,shelter,16,-5,mad=-1,spin=-360)),
        (41,a((6,-18,3,0,3,-4),left_sweep,shelter,-21,-8,mad=-1.3,spin=-438)),
        (44,a((5,-8,3,0,2,-2),left_sweep,shelter,-33,-8,mad=-.8,spin=-454)),
        (48,a((3,-3,1),guard,shelter,-8,-4,mad=.22,spin=-414)),
        (54,{'carriage':[0,-360,0]})]

# The palm cradles the suspended piece. Counter-rotation at the wrist
# stops it turning upside down even when the elbow snaps out straight.
offer=((-25,9,7),(-3,-8,2),(27,-2,-6),5)
lifted=((-55,9,9),(-9,-7,-5),(61,-7,-6),10)
edict=((-60,7,5),(36,-16,10),(19,12,-16),2)
seal=((-48,10,-10),(48,-10,1),(-3,4,8),3)
solemn=((-21,-6,9),(0,-5,9),(23,4,0),3)
wide=((-32,6,-14),(13,-5,9),(24,-6,9),-6)
cast=((-44,0,9),(31,-6,14),(35,-3,8),-17)
swing=((-55,-2,7),(27,-12,7),(21,13,-14),6)

def arcade():
    a=key
    return [
        (0,{}),
        (9,a((2,-4,-1),rest,offer,-8,8)),
        (24,a((-6,-15,2,0,-4,0),solemn,lifted,-26,13)),
        (33,a((-6,-15,2,0,-4,0),solemn,lifted,-34,11)),
        (37,a((-3,-9,2,0,-3,0),back,lifted,-31,5)),
        (40,a((7,13,-3,0,3,-4),back,edict,18,-6)),
        (42,a((9,15,-4,0,5,-4),back,edict,30,-9)),
        (46,a((7,14,-3,0,3,-4),back,edict,31,-7)),
        (52,a((1,2,-1),rest,offer,11,0)),
        (58,{})]

def scattershot():
    a=key
    # Swing the mitre-side vanes, then the sword-side vanes, then
    # cross the torso bearings for the converging centre burst.
    left=((-45,4,21),(11,-4,-1),(27,0,-14),4)
    right=((-36,8,-17),(29,-22,14),(34,9,3),-10)
    keys=[
        (0,{}),
        (5,a((-5,7,5),wide,offer,-12,8,mad=-1.05)),
        (11,a((-12,17,9,0,-4,-1),solemn,lifted,-35,7,mad=-1.6)),
        (14,a((-9,9,6,0,-4,-1),solemn,left,-29,6,mad=-.94)),
        (16,a((8,-24,-8,0,5,-5),back,left,13,-5,mad=1.28)),
        (18,a((6,-31,-10,0,2,-2),wide,swing,36,-8,mad=1.41)),
        (22,a((-9,-27,-8,0,-5,-1),wide,open_hand,52,10,mad=1.51)),
        (25,a((-6,-11,-4),right,counter,41,3,mad=.77)),
        (27,a((7,24,8,0,4,-4),right,counter,-19,-6,mad=-1.25)),
        (29,a((7,31,9),cast,offer,-42,-9,mad=-1.33)),
        (33,a((-12,7,2,0,-6,0),wide,lifted,-60,10,mad=-.77)),
        (36,a((-9,3,1,0,-5,0),wide,lifted,-49,14,mad=.64)),
        (38,a((12,0,0,0,8,-6),cast,edict,18,-8,mad=1.17)),
        (40,a((14,-2,-2,0,10,-7),cast,edict,45,-11,mad=1.33)),
        (44,a((5,-6,-2),back,offer,35,-6,mad=.69)),
        (50,{})]
    for t,p in keys[1:-1]:
        for side,sg,first in [('L',1,16),('R',-1,27)]:
            for i in range(10):
                lead=first+i*.33
                lead2=38+i*.15
                kick=sum(max(0,1-abs(t-c)/6) for c in (lead,lead2))
                p['tablet'+side+str(i)]=[-27*kick,sg*kick*21,sg*kick*(i-4)*5,sg*kick*5,0,11*kick]
    return keys

def crown():
    a=key
    raised=((-13,-6,-14),(-15,1,3),(19,-4,12),2)
    return [
        (0,{}),(11,a((3,-4,1),rest,offer,-4,14)),
        (21,a((-2,-15,5,0,-2,-1),solemn,lifted,-19,8)),
        (33,a((-9,-8,8,0,-6,-2),raised,lifted,-40,4)),
        (42,a((-9,-8,8,0,-6,-2),raised,lifted,-47,8)),
        (46,a((-6,0,6,0,-3,-1),back,swing,-31,10)),
        (50,a((11,16,-7,0,8,-2),back,seal,26,-6)),
        (52,a((14,17,-8,0,10,-2),back,seal,43,-9)),
        (56,a((13,16,-7,0,8,-2),back,seal,46,-7)),
        (61,a((4,4,-1),rest,offer,19,-2)),
        (68,{})]

def execution():
    a=key
    brace=((-34,1,14),(-23,2,7),(45,-4,-1),-13)
    snatch=((-61,7,14),(-17,5,-13),(73,-9,-5),14)
    hard=((-45,8,-12),(48,-12,1),(-4,1,12),2)
    keys=[
        (0,{}),(6,a((9,8,-3),rest,offer,-6,-9,mad=.64)),
        (12,a((-9,-23,10,0,-4,0),wide,snatch,-39,8,mad=-1.28)),
        (17,a((-12,-36,13,0,-5,-1),wide,snatch,-57,16,mad=-1.54)),
        (20,a((-3,-17,9,0,-1,-1),back,snatch,-37,6,mad=-.78)),
        (24,a((14,27,-10,0,9,-3),brace,hard,31,-11,mad=1.26)),
        (26,a((13,36,-12,0,10,-2),brace,hard,57,-13,mad=1.43)),
        (30,a((3,26,-6),guard,offer,42,5,mad=.87)),
        (35,a((-7,-16,7,0,-2,0),guard,snatch,-48,10,mad=-1.05)),
        (39,a((-11,-28,11,0,-5,-2),wide,snatch,-64,14,mad=-1.37)),
        (42,a((0,-7,8),wide,swing,-27,3,mad=-.49)),
        (44,a((15,18,-9,0,10,-6),brace,seal,23,-11,mad=1.49)),
        (46,a((16,21,-10,0,11,-5),brace,seal,57,-12,mad=1.63)),
        (50,a((12,13,-6,0,6,-2),brace,seal,36,-8,mad=.81)),
        (58,{})]
    # The rear king brandishes the bishop first. The mitre telescopes
    # back into its stem before his second blow, exposing the rook.
    for t,p in keys:
        k=min(1.,max(0.,(t-24)/6),max(0.,(58-t)/8))
        if k:
            p['mitre']=[0,0,0,0,4*k,0]
            p['battlements']=[0,0,0,0,-3.4*k,0]
    return keys

def shoes(raiseL,raiseR,mid=.0):
    return [(s+'0',n,-.44*n) for s,n in [('L',raiseL),('R',raiseR)]]+[
        (s+'1',n*mid,-.19*n*mid) for s,n in [('L',raiseL),('R',raiseR)]]

def tremor():
    a=key
    return [
        (0,{}),(7,a((7,0,0,0,3,0),rest,open_hand,-7,-4)),
        (16,a((-6,0,0,0,-4,0),wide,offer,-18,8,shoes(23,23))),
        (22,a((-9,0,0,0,-7,0),wide,offer,-32,13,shoes(38,38))),
        (25,a((-7,0,0,0,-6,0),wide,offer,-34,10,shoes(35,35))),
        (28,a((11,0,0,0,8,-5),rest,seal,21,-9)),
        (30,a((14,0,0,0,11,-6),rest,seal,36,-12)),
        (34,a((8,0,0,0,8,-4),rest,open_hand,23,-6)),
        (39,a((5,0,0,0,6,-3),solemn,offer,-7,0)),
        (43,a((-4,0,0,0,-3,0),wide,lifted,-27,6)),
        (46,a((-7,0,0,0,-6,0),wide,lifted,-35,9)),
        (51,a((-5,0,0,0,-2,0),wide,offer,-21,6)),(60,{})]

def riot():
    a=key
    shield=((-31,10,-9),(13,-5,1),(14,0,8),3)
    return [
        (0,{}),(6,a((4,8,-8),rest,offer,-13,-4,shoes(17,0,.52),-.31)),
        (12,a((-5,15,-9,0,-5,0),back,lifted,-38,11,shoes(39,0,.68),-1.42)),
        (14,a((-4,9,-6),back,offer,-24,8,shoes(31,0,.61),-.96)),
        (16,a((9,-13,8,0,7,-4),solemn,seal,21,-5,mad=1.12)),
        (18,a((11,-16,9,0,9,-6),solemn,seal,28,-7,mad=1.23)),
        (23,a((-6,-18,11,0,-5,0),wide,shield,46,9,shoes(0,39,.68),1.45)),
        (26,a((-3,-9,8),wide,shield,33,7,shoes(0,30,.61),1.13)),
        (28,a((9,15,-7,0,8,-5),cast,offer,-19,-8,mad=-1.21)),
        (30,a((11,19,-10,0,9,-6),cast,offer,-33,-10,mad=-1.35)),
        (36,a((-9,-3,-3,0,-6,0),wide,lifted,-47,12,shoes(35,35,.28),-.58)),
        (39,a((-12,1,1,0,-8,0),wide,lifted,-59,13,shoes(45,45,.4),.62)),
        (41,a((-6,1,2,0,-4,0),wide,offer,-38,9,shoes(31,31,.27),.81)),
        (43,a((13,1,0,0,10,-5),cast,seal,28,-9,mad=1.22)),
        (45,a((15,2,-1,0,12,-6),cast,seal,53,-13,mad=1.43)),
        (49,a((8,3,-1,0,6,-4),back,open_hand,22,-7,mad=.64)),
        (53,a((-3,2,1),rest,offer,-7,3,mad=-.27)),(57,{})]

contacts=(((34,),(40,),(28,43),(50,),(38,)),
          ((18,31,50),(16,27,38),(16,28,43),(24,44),(22,38)))

def strikes():
    # Keep the clips independent. No time-warping a primary attack or
    # replaying its release backwards for the later reign.
    return {k+str(i):sequence(fn(),contacts[k=='rage'][i-1],i in (1,3,5))
            for k,forms in [('strike',(downward,arcade,tremor,crown,pendulum)),
                            ('rage',(massacre,scattershot,riot,execution,wheel))]
            for i,fn in enumerate(forms,1)}
