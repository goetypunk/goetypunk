"""One-file offline Counterking inspector. Run after regent.py and PlateData."""
from pathlib import Path
import base64, json, re
from casting_studio import ASSETS, PROJECT, TOOLS, OUT, RIG, LABELS, data, sequences
from procession import advance
from audition import clip
from copy import deepcopy

def embed(path):
    return 'data:image/png;base64,'+base64.b64encode(path.read_bytes()).decode('ascii')

def export():
    model=deepcopy(data())
    model['skin']=[embed(ASSETS/'textures/entity'/(RIG+suffix+'.png')) for suffix in ('','_glow','_cracked','_red_glow')]
    model['poster']=[embed(PROJECT/'gallery/沉日铸庭'/f'E{k}q.png') for k in range(2)]
    model['count']=sum(len(p['boxes']) for p in model['parts'])
    model['titles']=LABELS
    model['duration']={key:duration for k in range(2) for key,_,duration in sequences(k)}
    zones=json.loads((TOOLS/'plate_zones.json').read_text('utf8'))
    assert len(zones)==2
    for late,phase in enumerate(zones):
        assert len(phase)==5
        for i,v in enumerate(phase,1):
            key=('rage' if late else 'strike')+str(i)
            assert v['end']==model['duration'][key],(key,v['end'],model['duration'][key])
            assert all(0<b['hit']<v['end'] and b['damage']>0 and b['zones'] for b in v['beats'])
            if key in ('rage1','rage5'):
                joints=model['clips'][key]['joints']
                frames=[]
                hits=[b['hit'] for b in v['beats']]
                for t,y in enumerate(joints['keel.y']):
                    frame={'keel':[0,0,0,0,y,0]}
                    advance(frame,t,hits)
                    assert abs(frame['body'][5]/32+v['travel'][t])<.0001
                    frames.append((t,frame))
                joints.update(clip(frames)['joints'])
    def dump(o):return json.dumps(o,separators=(',',':'),ensure_ascii=False,allow_nan=False)
    page=(TOOLS/'plate.html').read_text('utf-8-sig')
    version=re.search(r"(?m)^version\s*=\s*'([^']+)'",(PROJECT/'build.gradle').read_text('utf-8-sig'))[1]
    page=page.replace('FORGE_MOD_VERSION',version)
    page=page.replace('VIEWER_LOGIC',(TOOLS/'plate.js').read_text('utf-8-sig'))
    page=page.replace('KING_SEAL',embed(ASSETS/'textures/gui/gambit/regent.png'))
    page=page.replace('RIG_DATA',dump(model)).replace('ZONE_DATA',dump(zones))
    assert not re.search('(?:RIG_DATA|ZONE_DATA|KING_SEAL|VIEWER_LOGIC)',page)
    OUT.mkdir(exist_ok=True,parents=True)
    file=OUT/'逆刻先王.html'
    file.write_text(page,'utf8')
    print(file.name,file.stat().st_size)
if __name__=='__main__':export()
