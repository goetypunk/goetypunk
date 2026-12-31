"""Optional standalone audit after a local build. No client or network access."""
from pathlib import Path
import json,sys,zipfile,hashlib
root=Path(__file__).resolve().parents[1]
import re
version=re.search(r"(?m)^version\s*=\s*'([0-9.]+)'",(root/'build.gradle').read_text('utf8'))[1]
jar=Path(sys.argv[1]) if len(sys.argv)>1 else root/f'build/libs/sinistergears-1.20.1-{version}.jar' 
res=root/'src/main/resources'
def read(p):return json.loads(p.read_text(encoding='utf-8-sig'))
a=res/'assets/sinistergears'
with zipfile.ZipFile(jar) as j:
    names=j.namelist()
    assert not any(n.endswith("recipes/duel_clock.json") for n in names)
    assert not any(b"sinistergears:duel_clock" in j.read(n) for n in names if "/patchouli_books/" in n and n.endswith(".json"))
    assert len(set(names))==len(names) and not any('sgtest/' in n for n in names)
    assert f'version="{version}"' in j.read('META-INF/mods.toml').decode('utf8')
    for role in ('Horologist','RegentRig','Verdict','Ceremony','ClockScreen','FoundryCamera','SunkenCourt','BuriedCourt','MusterTiming','MusterForge','Procession','EmptyCrown','RegentSpell','RegentSpell$Edict','RegentSpell$Exchange','RegentSpell$Guard','RoyalGuard','RoyalGuardRenderer','ChessMotion','CrownBar','CrownDebris','CourtMilestones'):
        assert 'dev/sinistergears/'+role+'.class' in names
    for p in res.rglob('*'):
        if p.is_file():assert j.read(p.relative_to(res).as_posix())==p.read_bytes(),p
    print('Release JAR',hashlib.sha256(jar.read_bytes()).hexdigest())
for language in ('zh_cn','en_us'):
    lang=read(a/'lang'/(language+'.json'))
    for milestone in ('find_sunken_court','defeat_counterking'):
        assert lang['adv.sinistergears.'+milestone] and lang['adv.sinistergears.'+milestone+'.desc']
        assert read(res/'data/sinistergears/advancements/workshop'/(milestone+'.json'))['criteria']['get']['trigger']=='minecraft:impossible'
    for k in ('vote','voted','watching','watch_hint','zoom_hint'):assert lang['gambit.sinistergears.'+k]
    for key in ('afraid','late_cost1','late_cost2','white_crown','black_crown'):
        assert lang['gambit.sinistergears.'+key]
    if language=='zh_cn':assert lang['gambit.sinistergears.afraid']=='怕了？'
    folder=a/'patchouli_books/shift_ledger'/language/'entries/gambit'
    for k in ('chime','requiem','foundry','divination'):
        for page in read(folder/(k+'.json'))['pages']:
            for asset in page.get('images',[]):assert (a/asset.partition(':')[2]).is_file()
rig=read(a/'rigs/counterking.json')
studio=root/'gallery/先王'
for idx,prefix in enumerate(('strike','rage')):
    plan=read(root/'tools/plate_zones.json')[idx]
    assert len(plan)==5
    for i,tail in enumerate(((54,58,60,68,58),(66,50,57,58,54))[idx],1):
        assert rig['clips'][prefix+str(i)]['times'][-1]==tail
    file=studio/'动作工程'/('逆刻先王-'+('常态','半血')[idx]+'.bbmodel')
    if file.exists():
        motion=read(file)
        assert len(motion['animations'])==(11,9)[idx]
        assert len(motion['elements'])==sum(len(b['boxes']) for b in rig['parts'])
assert rig['clips']['fall']['times'][-1]==78 and rig['clips']['intro']['times'][-1]==84
print('Counterking: release, resources and animation timings OK')
