"""Silent director's cut. Input: directory containing frames.json mapping
scene -> tick -> local screenshot path. Supply the output MP4 as argument two.
No screenshots, local test profiles or logs are needed to build the mod."""
import json,sys,bisect,subprocess,shutil
from pathlib import Path
from PIL import Image,ImageDraw
from casting_plate import label,gem,gold,brass,ivory,ink,pale

# Gate, interior and hall are stills from the actual level. The following
# cuts use the two in-game camera tracks, each sampled once per game tick.
shots=[
('gate',46,'沉日铸庭','预言地图指向南门。在标记南侧下到 Y = -21，面北找青灯。',[]),
('corridor',38,'南门内廊','凿开两层青色玻璃，沿红砖向北。',[]),
('hall1',46,'白方走道','用双响棋钟右击走道中央的铁皮心脏。',[]),
('intro',84,'登临','传动脊柱撑起王躯，六足落地。',[]),
('walk1',86,'黑方入席','两组三足交替承重，走到黑方席前，转身面向棋盘。',[]),
('muster1',90,'铸令','兵线从中央向两翼展开，后排从双车向王与后合拢。',[]),
('table1',34,'第一局','三十二枚独立棋子就位，白方先行。',[]),
('turn',48,'倒悬','半血时，先王的胸腔翻转，第二张金面朝前。',[]),
('walk2',118,'归座','先王从战斗位置返回。这里从白方半场起步。',[]),
('muster2',90,'逆令','符印逆转，朱焰升起。头冠与面具落锁，最后一声钟响。',[]),
('table2',36,'第二局','棋局开始。点击可跳过演出，右下角可随时掀桌。',[])]
def bar(i):
    key,frames,name,note,hits=shots[i]
    late=i>=7
    color='#ff9f70' if late else '#85d8fb'
    strip=Image.new('RGB',(1600,122),ink)
    d=ImageDraw.Draw(strip)
    phase='倒悬王朝' if late else '白骨王朝' if i>=3 else '地底铸庭'
    d.line((0,0,1600,0),fill=brass,width=2)
    gem(d,58,60,27,color)
    label(d,(58,59),'II' if late else 'I',17,ivory,'b')
    label(d,(108,35),phase,22,color,'cnBold','lm',3)
    label(d,(106,77),name,31,ivory,'cnBold','lm',1)
    d.line((346,25,346,97),fill='#70553b')
    label(d,(387,60),note,25,pale,'m','lm')
    label(d,(1556,43),'沉日铸庭',24,gold,'cnBold','rm',4)
    label(d,(1556,82),'实机演出  /  局部慢放',16,'#c9b89d','m','rm')
    return strip,color

def nearest(ticks,t):
    j=bisect.bisect_left(ticks,t)
    if j>=len(ticks):return ticks[-1]
    if j==0:return ticks[0]
    return ticks[j-1] if t-ticks[j-1]<ticks[j]-t else ticks[j]
def emit(src,target):
    data=json.loads((src/'frames.json').read_text('utf8'))
    assert not target.exists() and all(data.get(s[0]) for s in shots)
    ff=shutil.which('ffmpeg')
    if not ff:
        import imageio_ffmpeg
        ff=imageio_ffmpeg.get_ffmpeg_exe()
    cmd=[ff,'-v','error','-n','-f','rawvideo','-pix_fmt','rgb24','-s','1600x1024','-r','20','-i','-','-an','-vcodec','libx264','-threads','4','-preset','veryfast','-crf','16','-movflags','+faststart','-pix_fmt','yuv420p','-metadata','title=沉日铸庭 · 诡厄动力 1.7.0',str(target)]
    proc=subprocess.Popen(cmd,stdin=subprocess.PIPE,creationflags=getattr(subprocess,'CREATE_NO_WINDOW',0))
    total=sum(s[1] for s in shots)
    stage=Image.new('RGB',(1600,1024),ink);draw=ImageDraw.Draw(stage)
    marks=[];now=0
    try:
        for i,(tag,count,title,subtitle,hits) in enumerate(shots):
            marks.append('%02d:%02d.%02d   %s'%(now//1200,(now//20)%60,now%20*5,title))
            still={int(k):src/f for k,f in data[tag].items()}
            ticks=sorted(still)
            barImage,col=bar(i)
            stage.paste(barImage,(0,900))
            chosen=None
            weights=[1+(.76 if any(abs(t-hit)<3 for hit in hits) else 0) for t in range(ticks[0],ticks[-1]+1)]
            cum=[0]
            for t in weights:cum.append(cum[-1]+t)
            for j in range(count):
                sample=ticks[0]+bisect.bisect_left(cum,cum[-1]*j/(count-1))
                key=nearest(ticks,sample)
                if chosen!=key:
                    with Image.open(still[key]) as im:
                        assert im.size==(1600,900),im.size
                        stage.paste(im,(0,0))
                    chosen=key
                now+=1
                draw.line((0,1022,int(1600*now/total),1022),fill=col,width=2)
                proc.stdin.write(stage.tobytes())
    finally:
        proc.stdin.close()
        if proc.wait():raise RuntimeError('encode failed')
    target.with_suffix('.txt').write_text('沉日铸庭 · 1.7.0　实机演示\n\n'+'\n'.join(marks)+'\n','utf8')
    print(now,now/20,'seconds',target.stat().st_size)
if __name__=='__main__':emit(Path(sys.argv[1]),Path(sys.argv[2]))
