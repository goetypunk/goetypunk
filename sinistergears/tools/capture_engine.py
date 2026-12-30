"""Collect real Forge screenshots from an EngineTest run, preserving their game tick timing."""
import argparse
import re
import shutil
from pathlib import Path
from PIL import Image

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'gallery'/'魂焰引擎'


def files(folder,log,tag):
    found={}
    for tick,name in re.findall(r'SG engine_frame '+tag+r'_(\d+) .*?literal\{([\d_.-]+\.png)\}',log):
        path=folder/'screenshots'/name
        if path.is_file():found[int(tick)]=path
    return found


def film(found,target):
    # At 32 RPM one turn takes 37.5 game ticks. Keep 38 ticks, no added frames.
    ticks=sorted(i for i in found if 3<=i<41)
    assert len(ticks)>=30 and max(b-a for a,b in zip(ticks,ticks[1:]))<=3,ticks
    delays=[(b-a)*50 for a,b in zip(ticks,ticks[1:]+[ticks[0]+38])]
    frames=[]
    for i in ticks:
        with Image.open(found[i]) as im:
            w=1040
            frames.append(im.convert('RGB').resize((w,round(im.height*w/im.width)),Image.Resampling.LANCZOS))
    swatch=Image.new('RGB',(480*4,290*3))
    for j in range(12):
        im=frames[round(j*(len(frames)-1)/11)]
        swatch.paste(im.resize((480,290),Image.Resampling.LANCZOS),(480*(j%4),290*(j//4)))
    palette=swatch.quantize(256,method=Image.Quantize.MEDIANCUT)
    indexed=[im.quantize(palette=palette,dither=Image.Dither.NONE) for im in frames]
    indexed[0].save(target,save_all=True,append_images=indexed[1:],loop=0,disposal=1,duration=delays,optimize=False)
    with Image.open(target) as gif:
        duration=0
        for i in range(gif.n_frames):
            gif.seek(i)
            gif.load()
            duration+=gif.info['duration']
        assert duration==1900 and gif.n_frames>=25
        print(target.name,gif.n_frames,'frames',duration,'ms')


if __name__=='__main__':
    args=argparse.ArgumentParser()
    args.add_argument('log',type=Path,help='Console log in the dedicated test game directory')
    args.add_argument('--view',choices=['drive','lathe','detail','all'],default='all')
    cfg=args.parse_args()
    log=cfg.log.read_text('utf-8',errors='replace')
    assert 'SG ENGINE END []' in log
    OUT.mkdir(parents=True,exist_ok=True)
    for tag,name,pick in [('drive','输出轴',36),('detail','飞轮',13),('lathe','双匣试车',36)]:
        if cfg.view not in (tag,'all'):continue
        found=files(cfg.log.parent,log,tag)
        tick=min(found,key=lambda i:abs(i-pick))
        shutil.copyfile(found[tick],OUT/(name+'.png'))
        print(name,tick,found[tick].name)
        if tag=='detail':film(found,OUT/'运转.gif')
