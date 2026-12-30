"""Lay out four synchronized Forge track captures. Keep the actual game ticks and camera."""
from pathlib import Path
import argparse, re
from PIL import Image,ImageDraw,ImageFont

ROOT=Path(__file__).resolve().parents[1]
def compare(log,dest,fonts):
    raw=log.read_text('utf8',errors='replace')
    assert 'SG GAIT END []' in raw and 'SG GAIT PASS moving mounted strike, tick 3, damage 20.0' in raw
    shots={(int(n),int(i)):log.parent/'screenshots'/file for n,i,file in re.findall(
        r'SG gait_frame (\d+)_(\d+) .*?literal\{([\d_.-]+\.png)\}',raw)}
    assert all(p.is_file() for p in shots.values())
    dest.mkdir(exist_ok=True,parents=True)
    total=43
    ticks=range(26,26+total)
    sources=[[j for j in ticks if (n,j) in shots] for n in range(4)]
    for s in sources:
        assert len(s)>=35 and max(b-a for a,b in zip(s,s[1:]))<=3,s
    # Hold a dropped frame until the next available tick. No generated poses.
    first=max(x[0] for x in sources)
    end=min(x[-1] for x in sources)
    W,H=1200,860
    sw,sh=572,344
    gold,paper,cyan,dust='#d7a464','#f0e2c6','#7de6d4','#b4b1b1'
    def font(n,h):return ImageFont.truetype(str(fonts/n),h)
    cn,caption,mono,serif=(font('STZHONGS.TTF',33),font('msyh.ttc',17),font('consola.ttf',17),font('georgia.ttf',18))
    page=Image.new('RGB',(W,H),'#11141d')
    d=ImageDraw.Draw(page)
    def text(pos,s,fn,color=paper,anchor='lm'):d.text(pos,s,font=fn,fill=color,anchor=anchor)
    text((23,31),'黑骑步态',cn)
    text((198,34),'SINISTER GEARS    /    1.4.1',mono,gold)
    text((W-24,33),'游戏实录    ·    半速回放',caption,cyan,'rm')
    d.line((22,59,W-22,59),'#735641')
    pos=[]
    for n,(name,en,hint) in enumerate([
            ('四拍常步','WALK','依次落蹄，交替承重'),
            ('对角快步','TROT','对角同落，短暂腾空'),
            ('三拍跑步','CANTER','后蹄先落，中间一拍对角同落'),
            ('四拍疾驰','GALLOP','后肢蹬伸，前蹄依次接地')]):
        x=22+(n%2)*(sw+12)
        top=70+(n//2)*(sh+46)
        d.rectangle((x,top,x+sw-1,top+sh+37),fill='#1d222d',outline='#575056')
        d.rectangle((x+1,top+1,x+3,top+36),fill=gold)
        text((x+16,top+18),name,caption)
        text((x+103,top+18),en,serif,gold)
        text((x+sw-14,top+18),hint,caption,dust,'rm')
        pos.append((x,top+38))
    def frame(t):
        sheet=page.copy()
        for n,(x,y) in enumerate(pos):
            i=max(j for j in sources[n] if j<=t)
            with Image.open(shots[n,i]) as im:
                sheet.paste(im.convert('RGB').resize((sw,sh),Image.Resampling.LANCZOS),(x,y))
        dr=ImageDraw.Draw(sheet)
        dr.line((22,852,W-22,852),'#514439',2)
        dr.line((22,852,round(22+(W-44)*(t-first+1)/(end-first+1)),852),gold,2)
        return sheet
    sample=Image.new('RGB',(600*2,430*3))
    for j in range(6):
        pic=frame(round(first+j/5*(end-first)))
        sample.paste(pic.resize((600,430),Image.Resampling.LANCZOS),(j%2*600,j//2*430))
    pal=sample.quantize(256,method=Image.Quantize.MEDIANCUT)
    source=[frame(i) for i in range(first,end+1)]
    preview=dest/'黑骑步态.webp'
    source[0].save(preview,save_all=True,append_images=source[1:],loop=0,duration=100,
                   method=4,quality=86,minimize_size=True)
    with Image.open(preview) as a:
        assert a.n_frames==len(source) and a.size==(W,H)
        for i in range(a.n_frames):
            a.seek(i);a.load()
        print('WebP PASS',a.n_frames,'frames',preview.stat().st_size,'bytes')
    frames=[f.quantize(palette=pal,dither=Image.Dither.NONE) for f in source]
    path=dest/'黑骑步态.gif'
    frames[0].save(path,save_all=True,append_images=frames[1:],loop=0,disposal=1,duration=100,optimize=False)
    with Image.open(path) as a:
        elapsed=0
        for i in range(a.n_frames):
            a.seek(i);a.load()
            elapsed+=a.info['duration']
        assert elapsed==len(frames)*100 and a.size==(W,H)
        print('Four lanes PASS, captures',list(map(len,sources)),'ticks',first,end,'GIF frames',a.n_frames,
              'ms',elapsed,'bytes',path.stat().st_size)

if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('log',type=Path)
    p.add_argument('--dest',type=Path,default=ROOT/'gallery')
    p.add_argument('--fonts',type=Path,default=Path('C:/Windows/Fonts'))
    args=p.parse_args()
    compare(args.log,args.dest,args.fonts)
