"""Silent director's cut. Input: directory containing frames.json mapping
scene -> tick -> local screenshot path. Supply the output MP4 as argument two.
No screenshots, local test profiles or logs are needed to build the mod."""
import json,sys,bisect,subprocess,shutil
from pathlib import Path
from PIL import Image,ImageDraw
from casting_plate import label,gem,gold,brass,ivory,ink,pale

# Duration in film frames, at 20 fps. Hold cuts briefly on impact.
shots=[
('intro',96,'登临','六足撑起王躯，背冠逐一锁定。第一声钟响。',[]),
('regentTable',32,'白方先行','第一局结束后，吃下的棋子会化为你的援军。',[]),
('hit1_1',69,'垂剑裁决','24 点　/　克制地蓄力，刀锋越过王冠后直劈。',[34]),
('hit1_2',68,'金阶敕令','18 点　/　高举左掌，三道长廊一同落下。',[40]),
('hit1_3',75,'御座震庭','19 ＋ 16 点　/　第一踏震内圈，第二道冲击冲向外环。',[28,43]),
('hit1_4',75,'王车封疆','24 点　/　黑车封锁王印所在的行与列。',[50]),
('hit1_5',72,'朝圣钟摆','22 点　/　腰脊带动肩肘，横扫正面两百度。',[38]),
('turn',56,'王躯倒悬','躯壳翻转，第二张金面朝前。主教从垛口中升起。',[]),
('invertedTable',32,'第二声钟响','半血重新开局，棋局结束后幸存的援军继续作战。',[]),
('hit2_1',86,'弑君连斩','14 ＋ 14 ＋ 24 点　/　连续左右斩，第三刀砸落。',[18,31,50]),
('hit2_2',62,'碎冠乱射','12 ＋ 12 ＋ 14 点　/　三次甩动，射线掠过左、中、右。',[16,27,38]),
('hit2_3',72,'百足暴动','14 ＋ 14 ＋ 20 点　/　左右足交替跺地，最后六足齐踏。',[16,28,43]),
('hit2_4',74,'倒悬敕杀','20 ＋ 24 点　/　先封斜线，一秒后黑车再封行列。',[24,44]),
('hit2_5',66,'断头轮舞','20 ＋ 18 点　/　旋斩一周，剑风继续扫向外圈。',[22,38]),
('death',109,'王朝倾覆','剑与黑棋坠地，冠片散落，最后一组承重腿断开。',[])]

def bar(i):
    key,frames,name,note,hits=shots[i]
    late=i>=7
    color='#ff9f70' if late else '#85d8fb'
    strip=Image.new('RGB',(1600,122),ink)
    d=ImageDraw.Draw(strip)
    phase='倒悬王朝' if late else '白骨王朝'
    d.line((0,0,1600,0),fill=brass,width=2)
    gem(d,58,60,27,color)
    label(d,(58,59),'II' if late else 'I',17,ivory,'b')
    label(d,(108,35),phase,22,color,'cnBold','lm',3)
    label(d,(106,77),name,31,ivory,'cnBold','lm',1)
    d.line((346,25,346,97),fill='#70553b')
    label(d,(387,60),note,25,pale,'m','lm')
    label(d,(1556,43),'逆刻先王',24,gold,'cnBold','rm',4)
    label(d,(1556,82),'实机试招  /  局部慢放',16,'#c9b89d','m','rm')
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
    cmd=[ff,'-v','error','-n','-f','rawvideo','-pix_fmt','rgb24','-s','1600x1024','-r','20','-i','-','-an','-vcodec','libx264','-threads','4','-preset','veryfast','-crf','16','-movflags','+faststart','-pix_fmt','yuv420p','-metadata','title=逆刻先王 · 诡厄动力 1.6.0',str(target)]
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
    target.with_suffix('.txt').write_text('逆刻先王 · 1.6.0　实机演示\n\n'+'\n'.join(marks)+'\n','utf8')
    print(now,now/20,'seconds',target.stat().st_size)
if __name__=='__main__':emit(Path(sys.argv[1]),Path(sys.argv[2]))
