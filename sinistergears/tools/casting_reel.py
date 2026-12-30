"""Camera reel for the trial. Source clips are raw screenshots and timestamps
from the isolated WagerTest film probe, at Minecraft's 20 logical ticks/s.
No imported footage or music. Supply --shots with (A|B|C)/screenshots and
(A|B|C)/film.log, or use the three --run arguments for development.
"""
from pathlib import Path
import math,io,sys,json,subprocess,re,argparse
from PIL import Image,ImageDraw,ImageFilter
import imageio_ffmpeg
from casting_plate import label,font,gem,stroke,corners,trio,latin,tone,late,ink,gold,ivory,pale,dark,brass,mix
from casting_art import here,cache,ASSETS
from functools import lru_cache

fps=20
w,h=1600,900
guests='ABC'
glyphs=['seal','bastion','strings']
clock=['初响','封城','起幕']
end=['丧钟','开炉','断面']
movelist=[['摆镰','车阵','马踏','空心丧钟'],['双槌落城','垛口齐射','围城迫击','王车易位'],['双刃剪','操偶线','悬丝落子','蛛网大幕']]
damage=[[16,14,15,18],[22,16,18,20],[16,12,14,15]]
zones=json.loads((Path(__file__).parent/'plate_zones.json').read_text('utf8'))

def read(log):
    root=log.parent
    journal=log.read_text('utf8',errors='ignore')
    shots=re.findall(r"SG WAGER PHOTO (\S+) (\d+) [^\n]+?literal\{([0-9._-]+[.]png)\}",journal)
    assert 'SG WAGER END []' in journal and 'All dimensions are saved' in journal
    groups={}
    for key,time,path in shots:
        name,_,age=key.partition('_')
        source=root/'screenshots'/path
        assert source.is_file(),source
        groups.setdefault(name,[]).append((int(time),int(age or 0),source))
    for k in groups:groups[k].sort()
    return groups

def lineup(rows):
    # Role, source, first/end ticks, middle caption, dodge caption.
    # An empty span uses only genuine, consecutively captured game images.
    def take(i,key,text,hint,a=0,b=1000,slow=1,hold=4):
        wave=key.startswith('wave')
        phase=1 if key.split('x')[0].endswith('2') else 0
        idx=int(key[-1])-1 if wave else -1
        table='table' in key
        entries=rows[i][key]
        timeline={(age if wave else t-entries[0][0]):file for t,age,file in entries}
        # A screenshot can be stamped one tick before the client switches cameras.
        # Skip the GUI opening and the brief interpolation at the start of each view.
        lo=max(a,5 if wave else 6 if table else 2,min(timeline))
        hi=min(b,max(timeline))
        assert lo<hi
        def closest(x):return min(timeline,key=lambda j:abs(j-x))
        frames=[]
        samples=round((hi-max(a,min(timeline))+1)*slow)
        for n in range(samples):
            j=closest(lo+(hi-lo)*n/(samples-1))
            frames.append((timeline[j],j))
        frames+=frames[-1:]*hold
        title=movelist[i][idx] if wave else '棋庭入席' if table and not phase else '半血形态' if table else '机芯停转'
        return (i,phase,idx,title,text,hint,frames)
    return [
     take(0,'table1','终局司钟人','开战前先对弈，吃下的棋子会为你而战。',2,45,1.3,9),
     take(0,'wave1x1','摆镰','镰刃扫过正面。绕到身后，避开刃弧。',1,32,1.55,5),
     take(0,'wave1x3','马踏','三个蹄印同时落下，离开亮起的圆圈。',1,41,1.27,5),
     take(0,'table2','丧钟','生命降至一半时，瓷盘裂开，第二局开始。',0,45,1.15,5),
     take(0,'wave2x2','车阵','正十字先落，斜十字随后补击。',1,64,1.16,4),
     take(0,'wave2x4','空心丧钟','第一声贴近钟心，第二声向外撤。',5,71,1.22,6),
     take(0,'death2','机芯停转','最后一响，摆镰垂落。',0,18,1.63,6),
     take(1,'table1','铸垒公爵','四足承重，双肩是塔，拳底藏着炮口。',2,45,1.32,10),
     take(1,'wave1x1','双槌落城','绕到背后。最后一击过后，等门开再反击。',1,73,1.18,7),
     take(1,'wave1x4','王车易位','离开冲道，公爵会尝试移到空出的落点。',3,62,1.18,7),
     take(1,'table2','开炉','半血后铜门常开，等过热提示再打。',12,58,1.22,6),
     take(1,'wave2x2','垛口齐射','先躲进空隙，第一轮结束后回到原位。',1,67,1.24,6),
     take(1,'wave2x3','围城迫击','五发迫击落成十字，下一轮改落在斜角。',1,69,1.19,7),
     take(1,'death2','机芯停转','蒸汽散尽，重拳和塔楼一起倾倒。',0,18,1.75,7),
     take(2,'table1','牵丝圣母','上手持傀儡，中手拨丝，下手执剪。',2,45,1.35,9),
     take(2,'wave1x1','双刃剪','剪刀翻向前方，横移避开交叉的刃口。',1,33,1.8,5),
     take(2,'wave1x2','操偶线','三股细线汇合。被丝线命中会被拉向圣母。',1,41,1.55,7),
     take(2,'table2','断面','半血后瓷面分开，所有招式都有回针。',0,51,1.19,6),
     take(2,'wave2x3','悬丝落子','首击会把原落点和你现在的位置连起来。',1,63,1.44,6),
     take(2,'wave2x4','蛛网大幕','找到空格。红线固定后，横向走出针脚。',2,73,1.36,8),
     take(2,'death2','机芯停转','提线垂落，拱冠和剪刃向两侧散开。',0,18,1.74,7)]

def cover(final=False):
    im=Image.new("RGB",(w,h),ink)
    d=ImageDraw.Draw(im)
    d.rectangle((19,19,w-20,h-20),outline=brass,width=2)
    d.rectangle((26,26,w-27,h-27),outline=dark,width=1)
    corners(d,19,19,w-20,h-20)
    label(d,(800,75),'SINISTER GEARS   /   '+('II' if final else 'I'),22,gold,'l',spacing=6)
    label(d,(800,152),'双响棋钟' if not final else '棋庭三席',76,ivory,'cnBold',spacing=10)
    for s in (-1,1):
        stroke(d,800+220*s,150,800+490*s,dark)
    for i,x in enumerate((309,800,1291)):
        color,pad=(late if final else tone)[i]
        for r in (201,205,172,168):
            d.ellipse((x-r,441-r,x+r,441+r),outline=mix(ink,color,.22),width=1)
        if i:d.line((x-246,279,x-246,751),fill=dark,width=1)
        hero=Image.open(cache/(guests[i]+str(int(final))+'.png'))
        hero.thumbnail((458,451),Image.Resampling.LANCZOS)
        im.paste(hero,(x-hero.width//2,664-hero.height),hero)
        label(d,(x,717),guests[i]+'   '+trio[i],42,color,'cnBold',spacing=2)
        label(d,(x,773),(['摆镰与钟声','过热反击','牵引与回针'] if final else ['现版','新稿','新稿'])[i],25,pale,'m',spacing=3)
    label(d,(800,834),'潜行右击双响棋钟选人，松开潜行在平地敲钟。' if final else '诡厄动力    /    Forge 1.20.1    /    试装版实机慢放',25,gold,'m',spacing=2)
    return im

def page(cut,idx):
    i,phase,spell,title,text,hint,shots=cut
    im=Image.new("RGB",(1600,900),ink)
    d=ImageDraw.Draw(im)
    color=(tone if not phase else late)[i][0]
    d.rectangle((1280,0,1599,899),fill='#19161c')
    d.rectangle((1282,0,1283,899),fill=brass)
    d.line((0,48,1280,48),fill=brass,width=2)
    d.line((0,851,1280,851),fill=brass,width=2)
    label(d,(24,23),'诡厄动力     /     双响棋钟',21,gold,'cnBold','lm',3)
    label(d,(1260,24),'FORGE  1.20.1      ·      1.5.0-preview.1',19,brass,'l','rm',2)
    label(d,(640,874),hint,27,ivory,'m',spacing=3)
    d.rectangle((1300,21,1580,878),outline=dark)
    corners(d,1300,21,1580,878)
    c=1440
    seal=Image.open(ASSETS/'textures/gui/gambit'/(glyphs[i]+'.png')).convert('RGBA')
    im.paste(seal,(c-64,63),seal)
    label(d,(c,226),guests[i]+('  /  现版' if not i else '  /  新稿'),24,color,'cn',spacing=4)
    label(d,(c,289),trio[i],42,ivory,'cnBold',spacing=2)
    label(d,(c,353),('常态   ·   '+clock[i] if not phase else '半血   ·   '+end[i]),23,color,'cn')
    stroke(d,c-91,413,c+91,brass)
    gem(d,c,413,12,color)
    label(d,(c,478),'招式  '+['I','II','III','IV'][spell] if spell>=0 else ('落幕' if title=='机芯停转' else ('第二局' if phase else '第一局')),23,gold,'cn',spacing=2)
    label(d,(c,539),title,39,ivory,'cnBold')
    if spell>=0:
        label(d,(c,610),'基础伤害   '+str(damage[i][spell]),23,pale,'m')
    else:
        label(d,(c,610),['镰刃  /  沙漏','塔楼  /  双槌','傀儡  /  剪刃'][i],22,pale,'m')
    label(d,(c,830),'%02d   /   21'%(idx+1),21,brass,'l',spacing=2)
    return im

def signal(d,cut,progress,j):
    i,p,k,title,_,_,_=cut
    color=(tone if not p else late)[i][0]
    if k>=0:
        z=zones[i][p][k]
        echo=z['again']
        last=max(z['hit'],echo)
        gap=j-last
        if gap>=4 and gap<44 and i==1:
            card='过热   × 1.5'
            color='#ffce61'
        elif j>=last:card='冲击' if gap<5 else '收招'
        elif j>=z['hit'] and echo>0:
            card=['第二响','补击','回针'][i]
        else:card='起势'
    elif title=='机芯停转':card='战斗结束'
    else:card='约 1500 分' if p else '约 700 分'
    label(d,(1440,716),card,28,color,'cnBold')
    d.line((1330,771,1550,771),fill=dark,width=3)
    d.line((1330,771,1330+220*progress,771),fill=color,width=3)
    gem(d,1330+220*progress,771,7,color)

@lru_cache(40)
def getpic(path):
    im=Image.open(path).convert('RGB')
    if im.size!=(1280,800):im=im.resize((1280,800),Image.Resampling.LANCZOS)
    return im

def place(base,cut,i):
    im=base.copy()
    frames=cut[-1];file,age=frames[i];image=getpic(file)
    im.paste(image,(0,50))
    d=ImageDraw.Draw(im);signal(d,cut,(i+1)/len(frames),age)
    return im

def frames(cuts):
    for bookend in [False,True]:
        im=cover(bookend)
        # Camera footage occupies the whole middle. Both title cards hold still.
        if not bookend:
            for _ in range(56):yield im
            for idx,cut in enumerate(cuts):
                base=page(cut,idx)
                print(idx,cut[0:4],len(cut[-1]),flush=True)
                for j in range(len(cut[-1])):yield place(base,cut,j)
        else:
            for _ in range(66):yield im

def main():
    parser=argparse.ArgumentParser()
    parser.add_argument('--run',nargs=3,type=Path)
    parser.add_argument('--shots',type=Path)
    parser.add_argument('--output',type=Path,required=True)
    parser.add_argument('--proof',action='store_true')
    args=parser.parse_args()
    logs=args.run or [args.shots/key/'film.log' for key in 'ABC']
    cuts=lineup([read(f) for f in logs])
    if args.proof:
        imgs=[cover()]+[place(page(cut,idx),cut,len(cut[-1])//2) for idx,cut in enumerate(cuts)]+[cover(True)]
        out=Image.new('RGB',(3*448,8*252),ink)
        for i,im in enumerate(imgs):
            out.paste(im.resize((448,252),Image.Resampling.LANCZOS),(i%3*448,i//3*252))
        out.save(args.output)
        return
    assert not args.output.exists()
    total=0
    cmd=[imageio_ffmpeg.get_ffmpeg_exe(),'-n','-loglevel','error','-f','rawvideo','-s','1600x900','-pixel_format','rgb24','-framerate',str(fps),'-i','pipe:0','-an','-vcodec','libx264','-preset','fast','-crf','16','-threads','4','-pix_fmt','yuv420p','-movflags','+faststart',str(args.output)]
    with subprocess.Popen(cmd,stdin=subprocess.PIPE) as proc:
        for im in frames(cuts):
            proc.stdin.write(im.tobytes()); total+=1
        proc.stdin.close()
        assert proc.wait()==0
    print('H.264',total,'frames',total/fps,'seconds',args.output.stat().st_size)
if __name__=='__main__':main()
