"""Audit production and optional studio files without Minecraft. Pure Python 3."""
import hashlib, base64, json, zipfile, struct, math, sys
from pathlib import Path
from collections import Counter

project=Path(__file__).resolve().parents[1]
import re
version=re.search(r"(?m)^version\s*=\s*'([0-9.]+)'",(project/'build.gradle').read_text('utf8'))[1]
jar=Path(sys.argv[1]) if len(sys.argv)>1 else project/'build/libs'/('sinistergears-1.20.1-'+version+'.jar')
res=project/'src/main/resources'
assets=res/'assets/sinistergears'
ids=('last_horologist','bastion_duke','string_madonna','eclipse_nautilus','counterking')
def obj(f):return json.loads(f.read_text('utf-8-sig'))
def pngsize(data):
    assert data.startswith(b'\x89PNG\r\n\x1a\n')
    return struct.unpack('>II',data[16:24])
def bones(entries):
    for p in entries:
        if isinstance(p,str):continue
        yield p
        yield from bones(p['children'])
def check_model(file,rig,role,suffix,moving):
    d=obj(file)
    keys={p['uuid']:p['name'] for p in bones(d['outliner'])}
    parts=rig['parts']
    assert len(d['elements'])==sum(len(p['boxes']) for p in parts)
    assert set(keys.values())==set(p['name'] for p in parts)
    assert len(keys)==len(parts)
    assert len(d['textures'])==1
    image=d['textures'][0]['source'].partition(',')[2]
    assert base64.b64decode(image)==(assets/'textures/entity'/(role+suffix+'.png')).read_bytes()
    if moving:
        assert d['meta']['model_format']=='free'
        for a in d['animations']:
            assert a['length']>0 and a['animators']
            for bid,an in a['animators'].items():
                assert keys[bid]==an['name']
                steps=set()
                for key in an['keyframes']:
                    assert 0<=key['time']<=a['length']
                    assert all(math.isfinite(v) for v in key['data_points'][0].values())
                    stamp=(key['channel'],key['time'])
                    assert stamp not in steps
                    steps.add(stamp)
        return len(d['animations'])
    return 0
with zipfile.ZipFile(jar) as j:
    names=j.namelist()
    assert len(names)==len(set(names)) and j.testzip() is None
    assert not any('sgtest/' in f or f.endswith(('.bbmodel','.java','.log','.txt','.mjs')) for f in names)
    assert ('version="'+version+'"') in j.read('META-INF/mods.toml').decode('utf8')
    for f in ['Gambit$ClockItem','Horologist','Verdict','HorologistRenderer$TrialRig','ClockScreen','ClockworkPlayer','Chess','SunkenCourt','EclipseRig','RegentRig','FoundryCamera','FoundryDial']:
        assert 'dev/sinistergears/'+f+'.class' in names,f
    resources=[p for p in res.rglob('*') if p.is_file()]
    for path in resources:
        data=path.read_bytes()
        assert j.read(path.relative_to(res).as_posix())==data,str(path)
        if path.suffix=='.json':obj(path)
        if path.suffix=='.png':pngsize(data)
    print('JAR',len(names),'entries,',len(resources),'byte-identical resources, release classes only')
    print('SHA256',hashlib.sha256(jar.read_bytes()).hexdigest())

wand_recipe=obj(res/'data/sinistergears/recipes/escapement_wand.json')
wand_id='sinistergears:escapement_wand'
unfinished='sinistergears:incomplete_wand'
assert wand_recipe['type']=='create:sequenced_assembly' and wand_recipe['loops']==1
assert wand_recipe['ingredient']=={'item':'goety:dark_wand'}
assert wand_recipe['transitionalItem']['item']==unfinished
steps=wand_recipe['sequence']
parts=['create:precision_mechanism','sinistergears:soul_cog','sinistergears:soul_cog',
       'create:brass_sheet','create:brass_sheet','sinistergears:dusk_escapement']
assert len(steps)==len(parts)
for step,part in zip(steps,parts):
    assert step['type']=='create:deploying' and not step.get('keepHeldItem', False)
    assert [ingredient['item'] for ingredient in step['ingredients']]==[unfinished,part]
    assert [result['item'] for result in step['results']]==[unfinished]
result,=wand_recipe['results']
assert result['item']==wand_id and result.get('count',1)==1 and result.get('chance',1)==1
langs=[obj(assets/'lang'/(code+'.json')) for code in ('en_us','zh_cn')]
assert langs[0].keys()==langs[1].keys()
for code,lang in zip(('en_us','zh_cn'),langs):
    keys=['host1','host2','host3','host4','hot','needle','early1','late1','early2','late2']
    keys+=['afraid','watch_hint','resume_hint','vote_hint','voted','vote','watching','leave_view','white_turn','zoom_hint']
    assert not any('gambit.sinistergears.'+p+str(n) in lang for n in range(5) for p in ('clock','selected'))
    assert all(lang['adv.sinistergears.'+k].strip() for k in ('find_sunken_court','defeat_counterking'))
    keys+=[p+str(n)+s for p in ('strings','bastion','spiral','decree','warning') for n in range(1,5) for s in ('','b')]
    assert all(lang['gambit.sinistergears.'+k].strip() for k in keys)
    entries=[obj(p) for p in (assets/'patchouli_books/shift_ledger'/code/'entries').rglob('*.json')]
    assert len(entries)==35 and sum(len(e['pages']) for e in entries)==168
    staff_name='特斯拉法杖' if code=='zh_cn' else 'Tesla Staff'
    assert lang['item.sinistergears.escapement_wand']==staff_name
    magic={e['icon']:e for e in entries if e['category']=='sinistergears:magic'}
    wand=magic['sinistergears:escapement_wand']
    assert staff_name in lang['item.sinistergears.incomplete_wand'] and wand['name']==staff_name
    intro=wand['pages'][0]
    assert intro['type']=='patchouli:spotlight' and intro['item']==wand_id and 'recipe' not in intro
    assert '$(l:sinistergears:assembly/escapement)' in intro['text']
    gear='齿轮系' if code=='zh_cn' else 'Gear'
    for name in ('corvid_focus','flywheel_focus','polarity_focus','regent_focus','castle_focus','guard_focus'):
        spell=magic['sinistergears:'+name]['pages']
        assert gear in spell[0]['text']
        assert any('$(l:sinistergears:magic/escapement_wand)' in page.get('text','') for page in spell)
        assert '$(l:sinistergears:magic/'+name+')' in wand['pages'][1]['text']
    order=magic['sinistergears:regent_focus']['pages']
    assert '45' in order[0]['text'] and '24' in magic['sinistergears:castle_focus']['pages'][0]['text']
    rook,bishop=('战车','主教') if code=='zh_cn' else ('rook','bishop')
    assert order[1]['text'].index(rook)<order[1]['text'].index(bishop)
    assert '$(l:sinistergears:magic/escapement_wand)' in magic['sinistergears:corvid_focus']['pages'][2]['text']
    assert not any('spawn_egg' in json.dumps(e) for e in entries)
    for entry in entries:
        for page in entry['pages']:
            for img in page.get('images',[]):
                if img.startswith('sinistergears:'):assert (assets/img.partition(':')[2]).is_file(),img
    print(code,len(lang),'translations; 35 entries, 168 pages')
studio=project/'gallery/沉日铸庭/动作工程'
total=0
for i,role in enumerate(ids):
    d=obj(assets/'rigs'/(role+'.json'));parts=d['parts'];clips=d['clips']
    sz=d['size'];seen=set()
    for part in parts:
        assert part['parent'] is None or part['parent'] in seen
        assert part['name'] not in seen;seen.add(part['name'])
        for x,y,z,w,h,b,u,v,margin in part['boxes']:
            assert min(w,h,b)>0 and min(u,v)>=0 and u+2*w+2*b<=sz and v+h+b<=sz
    if i:assert {'strike1','strike2','strike3','strike4','court','fall','change'}<=set(clips)
    for name,c in clips.items():
        t=c['times']
        assert t[0]==0 and all(a<b for a,b in zip(t,t[1:]))
        for ch,values in c['joints'].items():
            bone,axis=ch.split('.')
            assert bone in seen and axis in ('rx','ry','rz','x','y','z')
            assert len(values)==len(t) and all(math.isfinite(x) for x in values)
    for suffix in ('','_glow','_cracked','_red_glow'):
        assert pngsize((assets/'textures/entity'/(role+suffix+'.png')).read_bytes())==(sz,sz)
    for suffix in ('','_cracked'):
        check_model(project/'artwork/endgame'/(role+suffix+'.bbmodel'),d,role,suffix,False)
        if studio.is_dir():
            match=list(studio.glob('ABCDE'[i]+'-*-'+('半血' if suffix else '常态')+'.bbmodel'))
            assert len(match)==1
            total+=check_model(match[0],d,role,suffix,True)
    print(role,len(parts),'bones,',sum(len(p['boxes']) for p in parts),'cuboids,',len(clips),'motion clips')
if studio.is_dir():
    assert total==80
    print('STUDIO',total,'editable timelines; ten static and ten animated Blockbench projects')
print('TRIAL CHECK PASS')
