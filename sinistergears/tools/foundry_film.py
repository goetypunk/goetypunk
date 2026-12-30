"""Silent edits of the in-engine cinematography. Only captured game frames
are shown. Caption bars are outside the 1600 by 900 viewport.

Usage: python tools/foundry_film.py E path/to/duel path/to/turn
Each path contains frames.json and a screenshots subdirectory. frames.json
maps shot names and tick numbers to screenshot file names. The logs that may
contain player or machine information are deliberately never bundled.
"""
import json,sys,bisect,subprocess,shutil
from functools import lru_cache
from pathlib import Path
from PIL import Image,ImageDraw
from casting_plate import label,gem,gold,brass,ivory,ink,pale
from nautilus import OUT
def encoder():
    exe=shutil.which('ffmpeg')
    if exe:return exe
    import imageio_ffmpeg
    return imageio_ffmpeg.get_ffmpeg_exe()

def sequence(hero):
    if hero=='E':
        return [
            ('monument',3.65,'白骨王朝','逆刻先王','六条机械长足，托起一具七格半高的王躯。'),
            ('mask',2.45,'白骨王朝','古王的遗容','象牙覆面，右手执刃，左手悬着一枚黑车。'),
            ('regentTable',2.35,'第一局','子落铸庭','执白先行。棋子就在脚下，每格宽五个方块。'),
            ('march',1.8,'白骨王朝','六足巡行','两组三足交替支撑，脚爪跟着关节收拢。'),
            ('hit1_1',3.15,'白骨王朝','断代斩','21 点   /   先王举剑时，绕过正面的扇形。'),
            ('hit1_2',2.45,'白骨王朝','残晷','17 点   /   沿两根指针之间的空隙撤离。'),
            ('hit1_3',2.4,'白骨王朝','六足朝仪','18 点   /   中心和六枚足印同时落下。'),
            ('hit1_4',3.4,'白骨王朝','王令 · 战车','24 点   /   王印锁定脚下一格，战车封住整行与整列。'),
            ('turn',3.45,'半血倒悬','王躯反折','原来的头颅沉向背后，倒置的第二张面孔转到眼前。'),
            ('reverseMonument',3.1,'倒悬王朝','金面朝前','胸腔倒悬，黑车的垛口沉下，主教的冠饰升起。'),
            ('reverseDetail',2.45,'倒悬王朝','颧骨错开','面具下的齿轮反转，第二道王令随之生效。'),
            ('return',2.25,'第二局','重回铸庭','实际最大生命的一半开启第二局。可点击跳过近景。'),
            ('hit2_1',3.65,'倒悬王朝','断代斩 · 回刃','回斩 16.8 点   /   避开第一刀后，贴近先王躲过反刃。'),
            ('hit2_2',3.3,'倒悬王朝','残晷 · 移针','补击 13.6 点   /   指针旋转三十度，轴心转为安全。'),
            ('hit2_3',3.6,'倒悬王朝','六足朝仪 · 收拢','补击 14.4 点   /   六足向内踏落，第一击后可退回圆心。'),
            ('hit2_4',5.35,'倒悬王朝','王令 · 主教','战车封直线，1.5 秒后主教封斜线。王印本身承受两击。'),
            ('reverseMonument',2.65,'第五候选','逆刻先王','沉日铸庭   /   诡厄动力   /   1.5.0-preview.3')
        ]
    return [
        ('entrance',3.45,'沉日铸庭','四十格棋盘','黑白两军列阵。每个棋格由二十五个真实方块铺成。'),
        ('shell',3.35,'旧潮','衔日螺祖','三十一节化石舱沿螺线生长，壳中藏着第二只眼。'),
        ('guide',2.85,'第一局','执白先行','选中己方棋子。青色标记可走的位置。'),
        ('take',2.45,'第一局','兵吃兵','白兵从 e4 进攻 d5。红色标记可以吃的子。'),
        ('capture',3.35,'第一局','一子一兵','先挥剑，再碎裂，最后走入空格。被吃的子在局后转为援军。'),
        ('approach1',1.8,'旧潮','走下黑方王座','试招用固定站位的无甲角色，展示实际命中。'),
        ('hit1_1',2.85,'旧潮','合颚','20 点   /   钳口张开时，绕到螺壳背后。'),
        ('hit1_2',2.8,'旧潮','折光棘轨','16 点   /   光线在地面折转，避开亮斑与折线。'),
        ('hit1_3',2.85,'旧潮','化石涡','18 点   /   落点绕成螺旋，向外穿过间隙。'),
        ('hit1_4',3.55,'旧潮','黑白日蚀','22 点   /   三十二格同时点亮，跨过格线躲开首击。'),
        ('late',2.55,'第二局','半血重摆','重新摆满三十二枚实体棋子。第一局的援军暂时停战。'),
        ('openShell',2.95,'蚀日','裂壳','钳颚向外翻，壳瓣错开，齿轮反向运转。'),
        ('approach2',1.6,'蚀日','第二拍','四种攻击都有补击，伤害为第一次的八成。'),
        ('hit2_1',3.55,'蚀日','合颚 · 背咬','背颚回扫 16 点   /   贴着侧面撤回前方。'),
        ('hit2_2',3.8,'蚀日','折光棘轨 · 岔路','补击 12.8 点   /   镜像折返，末端多出一条岔线。'),
        ('hit2_3',3.8,'蚀日','化石涡 · 回卷','补击 14.4 点   /   涡流反卷，第一击后回到涡心。'),
        ('hit2_4',5.15,'蚀日','黑白日蚀 · 反色','首击后 1.6 秒，另三十二格受到 17.6 点伤害。'),
        ('ash',2.65,'第四候选','衔日螺祖','沉日铸庭   /   诡厄动力   /   1.5.0-preview.2')
    ]
def bar(code,phase,title,note,colour):
    strip=Image.new('RGB',(1600,122),ink)
    d=ImageDraw.Draw(strip)
    d.line((0,0,1600,0),fill=brass,width=2)
    gem(d,56,60,25,colour)
    label(d,(56,59),code,16,ivory,'b')
    label(d,(106,37),phase,22,colour,'cnBold','lm',3)
    label(d,(105,77),title,30,ivory,'cnBold','lm',1)
    d.line((394,29,394,93),fill='#7f6646')
    label(d,(433,60),note,26,pale,'m','lm')
    label(d,(1556,44),'双响棋钟',23,gold,'cnBold','rm',4)
    label(d,(1557,81),'实机演示  ·  部分慢放',16,'#c9b89d','m','rm')
    return strip
def produce(code,records,dest):
    cmd=[encoder(),'-hide_banner','-loglevel','error','-n','-f','rawvideo','-pix_fmt','rgb24','-s','1600x1024','-r','20','-i','-','-an','-vcodec','libx264','-threads','3','-preset','veryfast','-crf','16','-movflags','+faststart','-pix_fmt','yuv420p','-metadata','title='+dest.stem,str(dest)]
    proc=subprocess.Popen(cmd,stdin=subprocess.PIPE,creationflags=getattr(subprocess,'CREATE_NO_WINDOW',0))
    plan=sequence(code)
    total=sum(round(t[1]*20) for t in plan);now=0
    frame=Image.new('RGB',(1600,1024),ink)
    captions=[]
    for n,(name,duration,phase,title,note) in enumerate(plan):
        paths=records[name]
        keys=sorted(paths.keys())
        if name.startswith('hit') and len(keys)>5:keys=keys[1:]
        if name=='turn' and len(keys)>6:keys=keys[2:]
        warm=phase in ('倒悬王朝','半血倒悬','第二局','第五候选','蚀日','第四候选')
        colour='#ff966c' if warm else '#8ed7ff' if code=='E' else '#7cddc6'
        lower=bar(code,phase,title,note,colour)
        frame.paste(lower,(0,900))
        last=-1
        sec=now/20; captions.append('%02d:%02d.%02d   %s   ·   %s'%(int(sec//60),int(sec%60),now%20*5,phase,title))
        count=round(duration*20)
        for k in range(count):
            # Preserve the order of every frame. Wait briefly on a marked
            # square on sparse live captures. No invented in-between images.
            i=round((len(keys)-1)*k/(count-1))
            index=keys[i]
            if index!=last:
                with Image.open(paths[index]) as image:
                    assert image.size==(1600,900),(name,image.size)
                    frame.paste(image,(0,0))
                last=index
            now+=1
            ImageDraw.Draw(frame).line((0,1022,round(1600*now/total),1022),fill=colour,width=2)
            proc.stdin.write(frame.tobytes())
    proc.stdin.close()
    if proc.wait():raise RuntimeError('Video encoding failed')
    dest.with_suffix('.txt').write_text('实机演示分段时间表\n\n'+'\n'.join(captions)+'\n','utf8')
    print(code,now,'frames',now/20,'seconds',dest.stat().st_size,flush=True)
if __name__=='__main__':
    hero=sys.argv[1]
    recordings={}
    for folder in sys.argv[2:]:
        p=Path(folder)
        for key,frames in json.loads((p/'frames.json').read_text('utf8')).items():
            recordings[key]={int(t):p/'screenshots'/name for t,name in frames.items()}
    f=OUT/('E-逆刻先王-实机.mp4' if hero=='E' else 'D-衔日螺祖-实机.mp4')
    produce(hero,recordings,f)
