"""Build the offline guide from the actual rigs and unmodified gameplay frames.
Examples in README. Requires the probe logs with adjacent screenshots and mods.
"""
from pathlib import Path
import argparse, re, json, hashlib, shutil
from PIL import Image
from court import ROOT, ASSETS, names
from court_preview import render, keypose
from horologist import ID, latepose

storage=ROOT/'gallery'/'棋庭'

def art():
    storage.mkdir(exist_ok=True,parents=True)
    for n,(yaw,el,poses) in enumerate([(-12,5,{}),(18,4,latepose()),
            (16,6,{**latepose(), **keypose(ID,'reap',20.5)})]):
        layer=render(ID,yaw,el,pose=poses,damage=0 if n==0 else 1,S=7.5,ao=True)
        layer.thumbnail((1030,1040),Image.Resampling.LANCZOS)
        layer.save(storage/f'dial{n}.png',optimize=True)
    for k,item in enumerate(['duel_clock','borrowed_second']):
        shutil.copyfile(ASSETS/'textures/item'/(item+'.png'),storage/('relic%d.png'%k))
    shutil.copyfile(ASSETS/'textures/gui/gambit/seal.png',storage/'seal.png')
    for k,name in enumerate(names):
        for j,team in enumerate(('ivory','onyx')):
            unit=render(name,az=24*(1 if not j else -1),el=9,skin=team+'/'+name,S=3.0,ao=True)
            unit.thumbnail((295,301),Image.Resampling.LANCZOS)
            unit.save(storage/f'man{k}{j}.png',optimize=True)

def frames(path):
    log=path.read_text('utf8',errors='ignore')
    assert 'SG WAGER END []' in log and 'Exception stopping' not in log,path
    assert not any(key in log for key in ['SG WAGER FAILED','---- Minecraft Crash','ConcurrentModificationException'])
    pairs=re.findall(r'SG WAGER PHOTO (\S+) (\d+) [^\n]+?literal\{([0-9._-]+[.]png)\}',log)
    assert pairs,path
    release,=list((path.parent/'mods').glob('sinistergears-1.20.1-*.jar'))
    return hashlib.sha256(release.read_bytes()).hexdigest(),sorted([(int(t),key,path.parent/'screenshots'/p) for key,t,p in pairs])

def film(logs):
    storage.mkdir(exist_ok=True,parents=True)
    sets=[frames(path) for path in logs]
    assert len(sets)==3 and len(set(k for k,clips in sets))==1
    main,study,clash=[s[1] for s in sets]
    index={}
    def write(code,shots,rate=1,span=999,width=1024):
        assert shots,code
        n=shots[0][0]
        shots=[s for s in shots if s[0]<=n+span]
        selected=[]
        for t,key,path in shots:
            if not selected or t-selected[-1][0]>=rate:selected.append((t,key,path))
        print(code,len(selected),selected[0][:2],selected[-1][:2],flush=True)
        table=[]
        for i,(t,key,path) in enumerate(selected):
            im=Image.open(path).convert('RGB')
            assert im.size==(1280,800)
            if width<1280:im=im.resize((width,width*5//8),Image.Resampling.LANCZOS)
            im.save(storage/f'{code}-{i}.webp',quality=91,method=3)
            table.append(t-n)
        index[code]=table
    def at(series,key):
        return [s for s in series if s[1].startswith(key)]
    def during(series,start,end):
        return [s for s in series if start<=s[0]<=end]
    def exchange(series,key):
        s=at(series,key)
        first=s[0][1].rsplit('_',1)[0]
        return [x for x in s if x[1].rsplit('_',1)[0]==first]
    write('start',at(main,'phase0')[-1:],width=1280)
    write('board',at(main,'phase3')[3:4],width=1280)
    write('world',exchange(main,'strike1_2268_'),width=1280)
    write('clock',at(main,'phase3')[-1:],width=1280)
    write('red',at(main,'phase15')[35:36],width=1280)
    write('choice',at(main,'phase6')[:1],width=1280)
    write('promote',exchange(main,'strike1_24113_')+at(main,'phase9')[:1],width=1280)
    write('queen',exchange(main,'strike2_707_'),width=1280)
    check=exchange(main,'strike2_3431_')
    write('mate',check+at(main,'outcome')[:1],width=1280)
    for i,series in enumerate(['sweep','lines','fork','bell']):
        write(series,at(main,'cast%d_'%(i+1)),rate=3,width=960)
    for k,group in enumerate(sorted(set(x[1].rsplit('_',1)[0] for x in at(study,'strike1_')),
                                    key=lambda q:min(s[0] for s in at(study,q+'_')))):
        write('play'+str(k),at(study,group+'_'),width=960)
    write('battle',during(clash,91,178),rate=3,width=960)
    write('last',during(clash,216,337),rate=3,width=960)
    write('fall',during(clash,337,366),rate=3,width=960)
    (storage/'chapters.js').write_text('const FILM = '+json.dumps(index,separators=(',',':'))+
        ';\nconst EDITION = '+json.dumps(sets[0][0])+';\n','utf8')

if __name__=='__main__':
    args=argparse.ArgumentParser()
    args.add_argument('--art',action='store_true')
    args.add_argument('--film',nargs=3,type=Path,metavar=('WAGER','ETUDE','CLASH'))
    opt=args.parse_args()
    if opt.art:art()
    if opt.film:film(opt.film)
