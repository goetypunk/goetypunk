"""Inverse Watch / Blockbench free-format projects for the two Counterking skins.

Source tick numbers are used without rescaling. The late static .bbmodel
already includes the inverted skeleton, so only *additional* rotations are
stored in that project's clips.
"""
import json
import math
import uuid
from functools import lru_cache
from pathlib import Path
from procession import march,advance
from king_strikes import contacts

TOOLS=Path(__file__).resolve().parent
PROJECT=TOOLS.parent
ASSETS=PROJECT/'src/main/resources/assets/sinistergears'
OUT=PROJECT/'gallery/先王'
RIG='counterking'
LABELS=(('垂剑裁决','金阶敕令','御座震庭','王车封疆','朝圣钟摆'),
        ('弑君连斩','碎冠乱射','百足暴动','倒悬敕杀','断头轮舞'))

def uid(*path):
    return str(uuid.uuid5(uuid.NAMESPACE_URL,'sinistergears/counterking/1.6/'+'/'.join(str(p) for p in path)))

def ease(v):
    x=max(0,min(1,v))
    return x*x*(3-2*x)
def wheel(x,h=.7):
    n=math.floor(x)
    return n+ease((x-n-h)/(1-h))
def clip(pose,anim,t):
    times=anim['times']
    # Export the exact end key, including a full -360° shaft revolution.
    # Dropping to zero here would add a backwards spin in the last tick.
    if t<0 or t>times[-1] and not anim.get('hold'):return
    j=next((k for k,s in enumerate(times) if s>t),len(times)-1)
    f=min(1.,(t-times[j-1])/(times[j]-times[j-1]))
    if not anim.get('sampled'):f=ease(f)
    for channel,values in anim['joints'].items():
        name,axis=channel.split('.')
        d=pose.setdefault(name,[0.]*6)
        d[['rx','ry','rz','x','y','z'].index(axis)]+=values[j-1]+f*(values[j]-values[j-1])

@lru_cache(None)
def data():
    rig=json.loads((ASSETS/'rigs'/(RIG+'.json')).read_text('utf8'))
    rig['clips']['march']=march(rig)
    rig['clips']['march2']=march(rig,True)
    return rig

def pose(late,act,t):
    bank=data()['clips']
    out={}
    def r(name,k,x):
        out.setdefault(name,[0.]*6)[k]+=x
    if act=='fall':
        # The death clip solves its fragments in world space with the second face forward.
        if not late:clip(out,bank['change'],1)
        clip(out,bank['fall'],t)
        return out
    # In the game the escapement engages 35 ticks after the entrance.
    # The loose fabric and small suspension offsets follow entity age.
    clock=max(0,t-35) if act=='intro' else t
    reverse=(t/32>.52) if act=='shift' else late
    s=wheel(clock/14,.7)*(-1 if reverse else 1)
    for key,d in [('orrery',30),('watch',-45),('hiddenSun',-30),('bearingR',45),('bearingL',-45)]:r(key,2,s*d)
    life=ease((t-15)/30) if act=='intro' else 1
    r('oracle',4,-life*.91*math.sin(t*.082))
    r('aureole',2,math.degrees(life*.028*math.sin(t*.053)))
    r('carriage',4,-life*.64*math.sin(t*.067))
    for n,k in enumerate('RL'):
        r('flap'+k,0,math.degrees(life*math.sin(t*.094+n*2)*.049))
        r('pennon'+k+'1',2,math.degrees(life*math.sin(t*.085+n*1.1)*.045))
    if act=='court':r('ancestor' if late else 'visage',0,math.degrees(.108))
    if act=='shift':clip(out,bank['change'],t/32)
    elif act!='idle':clip(out,bank['march2' if act=='march' and late else act],t)
    if act in ('rage1','rage5'):advance(out,t,contacts[1][int(act[-1])-1])
    return out

def sequences(late):
    bank=data()['clips']
    def emit(act,label):return act,label,bank[act]['times'][-1]
    if not late:yield emit('intro','登场')
    yield 'idle','待机',120
    yield emit('march','六足巡行')
    yield emit('court','行棋')
    if not late:yield 'shift','半血 · 王躯倒悬',32
    for hit,name in enumerate(LABELS[late],1):
        yield emit(('rage' if late else 'strike')+str(hit),name)
    yield emit('fall','阵亡')

def animator(late,act,title,duration,order,byname):
    stem=str(order+1).zfill(2)+' '+title
    clipid=uid(late,act)
    obj=dict(uuid=clipid,name=stem,loop='hold' if act in ('shift','fall','intro') else 'once',override=False,
             length=duration/20,snapping=20,selected=order==0,saved=True,anim_time_update='',blend_weight='',
             start_delay='',loop_delay='',animators={})
    assert int(duration)==duration
    poses=[pose(late,act,t) for t in range(int(duration)+1)]
    for name in sorted(set(k for q in poses for k in q)):
        track=dict(name=name,type='bone',rotation_global=False,quaternion_interpolation=False,keyframes=[])
        for start,channel in [(0,'rotation'),(3,'position')]:
            values=[]
            for q in poses:
                x,y,z=q.get(name,[0.]*6)[start:start+3]
                if start==3:y=-y
                values.append([round(x,4),round(y,4),round(z,4)])
            if not any(any(v) for v in values):continue
            for t,v in enumerate(values):
                if 0<t<len(values)-1 and v==values[t-1]==values[t+1]:continue
                kf=dict(channel=channel,data_points=[dict(zip('xyz',v))],uuid=uid(clipid,name,channel,t),time=t/20,color=-1,interpolation='linear')
                track['keyframes'].append(kf)
        if track['keyframes']:obj['animators'][byname[name]]=track
    return obj

def model(late):
    f=RIG+('_cracked' if late else '')
    d=json.loads((PROJECT/'artwork/endgame'/(f+'.bbmodel')).read_text('utf8'))
    d['meta']['model_format']='free'
    d['name']='逆刻先王-'+('半血' if late else '常态')
    byname={}
    def add(o):
        if not isinstance(o,dict):return
        byname[o['name']]=o['uuid']
        for c in o['children']:add(c)
    for o in d['outliner']:add(o)
    d['animations']=[animator(late,act,title,end,j,byname) for j,(act,title,end) in enumerate(sequences(late))]
    base=OUT/'动作工程'
    base.mkdir(exist_ok=True,parents=True)
    file=base/(d['name']+'.bbmodel')
    file.write_text(json.dumps(d,ensure_ascii=False,separators=(',',':'))+'\n','utf8')
    print(file.name,len(d['animations']),sum(len(t['keyframes']) for a in d['animations'] for t in a['animators'].values()),file.stat().st_size)
if __name__=='__main__':
    for late in range(2):model(late)
