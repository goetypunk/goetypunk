"""Assemble a silent field reel using the game's own screenshots and authored rigs.
Run from the source folder with Pillow and FFmpeg or imageio-ffmpeg available.
"""
import argparse,json,subprocess,shutil,math
from pathlib import Path
from functools import lru_cache
from PIL import Image,ImageDraw,ImageFont
root=Path(__file__).resolve().parents[1]
parts=root/'gallery/棋庭'
data=json.loads((parts/'chapters.js').read_text('utf8').split(' = ',1)[1].split(';')[0])
fps=20
# Scene, duration in ticks including the final pause, playback, chapter,
# caption, explanation, sidebar model, end hold, optional footage slice.
CUTS=[
 ('clock',46,1,'Ⅰ   /   THE FIRST CHIME','终局司钟人','开战前，敲响棋钟。\n双方各有十六枚棋子。','dial0',0),
 ('world',49,.78,'Ⅱ   /   THE TABLE','执白先行','第一局约 700 分。\n在场边也能看见棋子\n出手、碎裂、落位。','man00',6),
 ('choice',23,1,'Ⅲ   /   PROMOTION','兵至底线','这次选择升变为后。','man40',0),
 ('promote',69,.5,'Ⅲ   /   PROMOTION','吃车升后','白兵先挥剑击碎黑车，\n最后登上底线。\n白方赢得一辆战车。','man30',12),
 ('battle',76,1,'Ⅳ   /   MUSTER','棋子入阵','双方吃掉的子逐一\n加入各自阵营。\n本次共 22 名援军。','man10',2),
 ('red',39,1,'Ⅴ   /   DEATH KNELL','半血开局','钟壳展开，魂火变红。\n第二盘约 1500 分。','dial1',0),
 ('queen',42,.75,'Ⅵ   /   COUNTERPLAY','白后应将','白后挥剑，吃掉黑后。\n临时皇后不占名额。','man40',4),
 ('mate',52,1,'Ⅶ   /   MATE','将死黑王','白后在 f7 将死黑王。\n司钟人停摆六秒。','man51',15),
 ('lines',66,1,'Ⅷ   /   FILE AND DIAGONAL','车象易位','先避开正十字。\n再换个方向，躲掉\n1.15 秒后的斜线。','dial2',3),
 ('bell',74,1,'Ⅸ   /   HOLLOW TOLL','空心丧钟','躲进空心处，\n等外环消失，\n迅速离开钟心。','dial1',5),
 ('last',102,1,'Ⅹ   /   REINFORCEMENTS','两军交锋','21 名幸存者，\n加上 22 名新援军。\n这一刻，43 名机兵\n在场上厮杀。','man21',4),
 ('fall',51,.68,'Ⅺ   /   THE LAST SECOND','钟声落幕','战斗结束。\n临时部队全部散架。\n带上先王刻印，\n还有国王和皇后的蓝图。','relic1',11)
]
theme={'bg':'#15131b','box':'#201c25','ink':'#faebd3','gold':'#eec582','copper':'#8c643f','gray':'#d7c6b6','jade':'#85dfda','red':'#fa8069'}
TOTAL=sum(c[1] for c in CUTS)
@lru_cache(None)
def font(size,family='msyh'):
    return ImageFont.truetype(str(opts.fonts/(family+('.ttf' if 'georgia' in family else '.ttc'))),size)
def scene(n):
    code,duration,speed,kicker,title,caption,art,hold=CUTS[n]
    c=theme
    canvas=Image.new('RGB',(1600,900),c['bg'])
    d=ImageDraw.Draw(canvas)
    hue=c['jade' if n<5 else 'red']
    def write(x,y,s,size=22,fill=c['ink'],family='msyh',anchor='mm'):
        d.text((x,y),s,font=font(size,family),fill=fill,anchor=anchor)
    def icon(f,x,y,bound):
        im=Image.open(parts/(f+'.png')).convert('RGBA')
        if f.startswith('relic'):
            im=im.resize((150,150),Image.Resampling.NEAREST)
        else:
            im.thumbnail((bound,bound),Image.Resampling.LANCZOS)
        canvas.paste(im,(x-im.width//2,y-im.height//2),im)
    d.rectangle((1280,0,1599,899),c['box'])
    d.line((1280,0,1280,899),c['copper'],2)
    d.line((0,48,1280,48),c['copper'],2)
    d.line((0,850,1280,850),c['copper'],2)
    write(26,23,'诡厄动力   /   双响棋庭',23,c['gold'],'msyhbd','lm')
    write(1252,24,'SINISTER GEARS     ·     1.5.0',20,c['gray'],'georgia','rm')
    write(26,874,'Minecraft 1.20.1    /    Forge',18,c['gray'],'georgia','lm')
    write(1251,874,'独立版实机演示     ·     测试棋例与战斗片段',18,c['gray'],'msyh','rm')
    write(1440,64,f"{n+1:02d}   /   "+kicker.split('/')[1].strip(),16,c['gold'],'georgia')
    for y in (105,447):
        d.line((1310,y,1570,y),c['copper'])
        d.polygon([(1432,y),(1440,y-8),(1448,y),(1440,y+8)],hue)
    for i in range(60):
        a,b=math.cos(i*math.pi/30),math.sin(i*math.pi/30)
        t=125 if i%5 else 116
        d.line((1440+t*a,276+t*b,1440+131*a,276+131*b),fill=c['copper'],width=1 if i%5 else 3)
    icon(art,1440,276,258)
    write(1440,507,title,38,c['ink'],'msyhbd')
    for k,line in enumerate(caption.splitlines()):
        write(1440,594+k*42,line,22,c['gray'])
    write(1440,798,('初响　·　执白' if n<5 else '丧钟　·　执白'),19,hue,'msyhbd')
    for i in range(len(CUTS)):
        x=1311+i*22
        d.rectangle((x,854,x+17,858),hue if i==n else '#bd955a' if i<n else '#584537')
    return canvas
def frames():
    for n,(code,duration,speed,kicker,title,caption,art,hold) in enumerate(CUTS):
        canvas=scene(n);times=data[code]
        last=-1
        for i in range(duration):
            q=min(times[-1],i*speed)
            if i>=duration-hold:q=times[-1]
            k=min(range(len(times)),key=lambda j:abs(q-times[j]))
            if k!=last:
                im=Image.open(parts/(code+'-'+str(k)+'.webp')).convert('RGB')
                if im.size!=(1280,800):
                    im=im.resize((1280,800),Image.Resampling.LANCZOS)
                canvas.paste(im,(0,50));last=k
                content=canvas.tobytes()
            yield content
def encoder():
    if shutil.which('ffmpeg'):return shutil.which('ffmpeg')
    import imageio_ffmpeg
    return imageio_ffmpeg.get_ffmpeg_exe()
if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('output',type=Path)
    parser.add_argument('--fonts',type=Path,default=Path('C:/Windows/Fonts'))
    parser.add_argument('--proof',action='store_true')
    opts=parser.parse_args()
    if opts.proof:
        for i in [0,3,7,10,11]:
            x=scene(i);code=CUTS[i][0]
            im=Image.open(parts/(code+'-'+str(len(data[code])//2)+'.webp')).convert('RGB')
            x.paste(im.resize((1280,800),Image.Resampling.LANCZOS),(0,50))
            x.save(opts.output/f'reel{i}.png')
    else:
        assert not opts.output.exists()
        args=[encoder(),'-n','-loglevel','error','-f','rawvideo','-s','1600x900','-pixel_format','rgb24','-framerate',str(fps),'-i','pipe:0','-an','-vcodec','libx264','-preset','fast','-crf','16','-threads','4','-pix_fmt','yuv420p','-movflags','+faststart',str(opts.output)]
        with subprocess.Popen(args,stdin=subprocess.PIPE) as p:
            for buf in frames():p.stdin.write(buf)
            p.stdin.close()
            assert p.wait()==0
        print('H.264',TOTAL,'frames',TOTAL/fps,'seconds',opts.output.stat().st_size)
