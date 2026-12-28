"""Encode two silent, half-speed GIFs from consecutive probe captures without synthesizing frames."""
import argparse,re
from pathlib import Path
from PIL import Image

ROOT=Path(__file__).resolve().parents[1]
def gather(folder,log,tag,start,end):
    selected={}
    for tick,name in re.findall(r'SG rider_frame '+tag+r'_(\d+) .*?literal\{([\d_.-]+\.png)\}',log):
        i=int(tick)
        if start<=i<=end:
            selected[i]=folder/'screenshots'/name
    ticks=sorted(selected)
    assert len(ticks)>=.7*(end-start+1),(tag,ticks)
    assert max(b-a for a,b in zip(ticks,ticks[1:]))<=4,(tag,ticks)
    delays=[(b-a)*100 for a,b in zip(ticks,ticks[1:])]+[580]
    delays[0]+=320
    frames=[]
    for i in ticks:
        with Image.open(selected[i]) as im:
            width=960
            frames.append(im.convert('RGB').resize((width,round(width*im.height/im.width)),Image.Resampling.LANCZOS))
    return frames,delays

def sequence(folder,log,tag,start,end,target):
    frames,delays=gather(folder,log,tag,start,end)
    sample=Image.new('RGB',(480*3,290*4))
    for j in range(12):
        im=frames[round(j*(len(frames)-1)/11)]
        sample.paste(im.resize((480,290),Image.Resampling.LANCZOS),(480*(j%3),290*(j//3)))
    palette=sample.quantize(256,method=Image.Quantize.MEDIANCUT)
    indexed=[im.quantize(palette=palette,dither=Image.Dither.NONE) for im in frames]
    indexed[0].save(target,save_all=True,append_images=indexed[1:],loop=0,disposal=1,duration=delays,optimize=False)
    with Image.open(target) as gif:
        duration=0
        for i in range(gif.n_frames):
            gif.seek(i)
            gif.load()
            duration+=gif.info['duration']
        assert duration==sum(delays)
        print(target.name,len(frames),'captures',gif.n_frames,'frames',duration,'ms',target.stat().st_size,'bytes')

if __name__=='__main__':
    args=argparse.ArgumentParser()
    args.add_argument('log',type=Path,help='Console log in the isolated game folder, next to screenshots/.')
    args.add_argument('--dest',type=Path,default=ROOT/'gallery')
    p=args.parse_args()
    p.dest.mkdir(parents=True,exist_ok=True)
    s=p.log.read_text('utf8',errors='replace')
    for test in ('SG RIDE COLUMN PASS','SG RIDE LIFT PASS','SG RIDE FENDERS PASS','SG TEST END []'):
        assert test in s,test
    sequence(p.log.parent,s,'ram',4,35,p.dest/'灵魂战车冲阵.gif')
    sequence(p.log.parent,s,'fling',9,46,p.dest/'车头击飞实测.gif')
