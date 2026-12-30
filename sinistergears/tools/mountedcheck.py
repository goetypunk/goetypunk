"""Compare the released mounted attack to the previous standalone source and executable."""
from pathlib import Path
import argparse, io, json, os, re, subprocess, zipfile
from PIL import Image

ROOT=Path(__file__).resolve().parents[1]
PACKAGE='dev.sinistergears.'
def code(jar,cls,method):
    javap=Path(os.environ['JAVA_HOME'])/'bin/javap' if 'JAVA_HOME' in os.environ else 'javap'
    s=subprocess.check_output([javap,'-p','-classpath',str(jar),'-c',PACKAGE+cls]).decode('utf8',errors='replace')
    block=s.replace('\r\n','\n').split(' '+method+'(',1)[1].split('Code:',1)[1].split('\n\n')[0]
    # Compare symbolic targets and constant values, ignoring only pool slots,
    # relocated byte offsets and the short/long ldc encoding.
    lines=[x.strip() for x in block.splitlines() if re.match(r'^\s*\d+:',x)]
    addr={x.split(':')[0]:j for j,x in enumerate(lines)}
    out=[]
    for line in lines:
        op=' '.join(line.split(':',1)[1].strip().replace('ldc_w','ldc').split())
        op=re.sub(r'#\d+','',op)
        if re.match(r'^(?:if\w+|goto) ',op):
            tag,pos=op.split()
            op=tag+' '+str(addr[pos])
        out.append(op)
    assert out
    return out

def compare(old,now,src):
    with zipfile.ZipFile(src) as z:
        def sources(cls):
            path='src/main/java/dev/sinistergears/'+cls+'.java'
            return z.read('sinistergears/'+path).decode().replace('\r\n','\n'),(ROOT/path).read_text('utf8')
        for cls in ('CourtServant','CourtMotion'):
            a,b=sources(cls)
            assert a==b,cls
        a,b=sources('CourtRenderer')
        def span(s,start,end):return s[s.index(start):s.index(end,s.index(start))]
        for start,end in [('float pace =','if (ridden && !unit.onGround())'),
                          ('if (ridden) chest.getChild("cape")','float step ='),
                          ('else if (action==CUT && t<17)','} else if (k==BISHOP)')]:
            assert span(a,start,end)==span(b,start,end),start
        assert 'if (ridden) mount.y -= Math.abs(swing)*.47f;' in b
        assert 'if (!ridden) swing=knight.gait.active' in b
        a,b=sources('KnightServant')
        assert a[a.index('private void guardRider()'):]==b[b.index('private void guardRider()'):]
    for cls,method in [('CourtRenderer$Rig','riderArm'),('KnightServant','guardRider'),('CourtServant','startCut')]:
        ref=code(old,cls,method)
        new=code(now,cls,method)
        assert ref==new,(method,next(((i,p,q) for i,(p,q) in enumerate(zip(ref,new)) if p!=q),None))
        print('Mounted bytecode PASS',method,len(new),'instructions')
    with zipfile.ZipFile(old) as baseline, zipfile.ZipFile(now) as candidate:
        def model(z):
            path='assets/sinistergears/'
            data=json.loads(z.read(path+'rigs/ominous_knight.json'))
            skin=Image.open(io.BytesIO(z.read(path+'textures/entity/ominous_knight.png'))).convert('RGBA')
            return data['clips'],{p['name']:p for p in data['parts']},skin
        clips,a,first=model(baseline)
        after,b,last=model(candidate)
        assert clips['cut']==after['cut'] and clips['leap']==after['leap']
        assert abs(b['mount']['pivot'][1]-a['mount']['pivot'][1]+2.6)<1.e-6
        chain=['chest','armR','forearmR','fistR','blade','armL','forearmL','fistL']
        for k in chain:
            for field in ('parent','pivot','rotation'):assert a[k][field]==b[k][field],(k,field)
            def geometry(p,skin):
                for block in p['boxes']:
                    x,y,z,w,h,d,u,v,inflate=block
                    pixels=skin.crop((u,v,u+2*(w+d),v+h+d)).tobytes()
                    yield (x,y,z,w,h,d,inflate,pixels)
            assert list(geometry(a[k],first))==list(geometry(b[k],last)),k
        print('Mounted rig PASS cut, leap, both grips and sword unchanged, including UV pixels')
if __name__=='__main__':
    cli=argparse.ArgumentParser()
    cli.add_argument('previous',type=Path,help='Folder with the 1.4.0 jar and source zip')
    cli.add_argument('--current',type=Path,default=ROOT/'build/libs/sinistergears-1.20.1-1.4.1.jar')
    p=cli.parse_args()
    compare(p.previous/'sinistergears-1.20.1-1.4.0.jar',p.current,p.previous/'SinisterGears-1.4.0-source.zip')
