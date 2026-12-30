"""Build the portable combat viewer from an isolated FieldTest run.

Images are original client captures. Use the actual server tick for playback
timing, including gaps caused by slower rendering. Do not invent missing frames.
"""
import argparse,base64,hashlib,io,json,re,shutil
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from PIL import Image
from capture_charge import sequence

root=Path(__file__).resolve().parents[1]
def main():
    parser=argparse.ArgumentParser()
    parser.add_argument('log',type=Path)
    parser.add_argument('--gait',type=Path,required=True,help='Passing GaitTest from this build')
    parser.add_argument('--alternate',type=Path,help='A second passing run of this same JAR for complete clips')
    parser.add_argument('--dest',type=Path,default=root)
    args=parser.parse_args()
    def captures(path):
        log=path.read_text('utf8',errors='replace')
        assert 'SG FIELD END []' in log and 'SG FIELD FAIL' not in log
        frames={int(i):path.parent/'screenshots'/name for i,name in re.findall(
            r'SG field_frame (\d+) .*?literal\{([\d_.-]+\.png)\}',log)}
        assert frames and all(p.is_file() for p in frames.values())
        return path.parent,log,frames
    runs=[captures(args.log)]
    def build(folder):
        jar,=(folder/'mods').glob('sinistergears-*.jar')
        return hashlib.sha256(jar.read_bytes()).digest()
    if args.alternate:
        runs.append(captures(args.alternate))
        assert build(runs[0][0])==build(runs[1][0]),'Two different game builds'
    folder,log,main_frames=runs[0]
    out=args.dest/'gallery'/'铁骑出阵'
    out.mkdir(exist_ok=True,parents=True)
    stills=dict(main_frames)
    def near(tick):
        n=min(stills,key=lambda k:abs(k-tick))
        assert abs(n-tick)<=2,(tick,n)
        return n
    for tick,name in [(65,'盾牌破损'),(110,'不祥黑骑'),(467,'骑乘视野'),(479,'俯视'),(535,'第三人称')]:
        shutil.copyfile(stills[near(tick)],out/(name+'.png'))
    selected={}
    def picture(tick):
        selected[tick]=stills[tick]
        return tick
    def encode(path):
        with Image.open(path) as im:
            b=io.BytesIO()
            im.convert('RGB').save(b,'WEBP',quality=90,method=4)
            return 'data:image/webp;base64,'+base64.b64encode(b.getvalue()).decode('ascii')
    def movie(a,b,name=None):
        # Choose a whole continuous action, never interleave separate runs.
        options=[]
        for directory,raw,frames in runs:
            ticks=sorted(i for i in frames if a<=i<=b)
            if len(ticks)>=.7*(b-a+1) and max(y-x for x,y in zip(ticks,ticks[1:]))<=4:
                options.append((ticks,directory,raw,frames))
        assert options,(a,b,'no usable run')
        ticks,directory,raw,frames=max(options,key=lambda item:len(item[0]))
        stills.update({tick:frames[tick] for tick in ticks})
        assert len(ticks)>=.7*(b-a+1) and max(y-x for x,y in zip(ticks,ticks[1:]))<=4,(a,b,ticks)
        if name:
            sequence(directory,raw.replace('SG field_frame ','SG rider_frame court_'),'court',a,b,out/(name+'.gif'))
        return list(map(picture,ticks))
    entries=[
        ['骑乘挥剑','不祥黑骑','20 点近战','黑骑能转身护住两侧，骑手仍可控制前进方向。切换剑手的攻击方向，对照剑锋从准星下方扫过的瞬间。',
         movie(487,505,'骑乘挥剑')],
        ['骑乘视野','不祥黑骑','免鞍骑乘','切换直视、俯视、窄视野、宽视野和第三人称。只有骑手的第一人称会隐藏盔甲和马身。其他玩家仍能看到全身。',
         [picture(near(i)) for i in (467,479,516,525,535)]],
        ['马铠与蹄铁','不祥黑骑','正面与侧面','头盔略微收窄，马身和四肢加长。前膝与后腿的跗关节朝向不同，小腿逐渐收细，三段马尾从披甲尾根垂下。',[picture(near(110))]],
        ['腾跃劈斩','不祥黑骑','跳劈 25 点','黑骑从 18 格外接近，进入跳程后跃起 5 格。看后腿收拢、马尾拖后，落地时剑锋劈中目标。切换至 0.25 倍速可以细看蹄铁落地的过程。',movie(652,711,'黑骑跳劈')],
        ['战车越障','灵魂战车','目标后方 4 格','先过一格宽的沟，再登上一格高的平台。目标在第 9 格，战车沿起步时锁定的方向冲至第 13 格。沿途两名非友方各受一次 28 点伤害。',movie(414,439,'战车越障')],
        ['施法避箭','亵渎主教','每发 13 点','主教横移时仍会翻开经书射击。侧面有箭飞来时，他会先检查脚下的路，再尝试闪开。障碍和狭窄的桥面会限制他的动作。',movie(220,247)],
        ['逼近斜斩','铁面皇后','远射 20 · 斜斩 40','皇后边射击边走近目标，进入 6 格后准备近战。前脚落地，胸门沿腰部错动，正握双手剑斜斩前方。遇到高低差时仍可远射。',movie(124,184)],
        ['三次格挡','诅咒机兵','一锭修一档','从左到右为完好、侧沿崩落、盾面开裂和碎盾。四名机兵均为满血。亮起的盾钉数就是剩余的格挡次数。',[picture(near(65))]]]
    html=Path(__file__).with_name('field_layout.html').read_text('utf8')
    assert log.count('SG FIELD PASS mounted flank ')==2
    assert 'SG FIELD PASS Knight approach from 18 blocks' in log
    flanks=[movie(545,562),entries[0][-1],movie(572,589)]
    g=args.gait.read_text('utf8',errors='replace')
    assert build(folder)==build(args.gait.parent)
    assert 'SG GAIT END []' in g and 'SG GAIT PASS moving mounted strike, tick 3, damage 20.0' in g
    gait_info=[
        ('四拍常步','逐蹄承重','左后、左前、右后、右前依次接地。左右交替承重，始终有两蹄或三蹄支撑。留意蹄铁翻起时的支点和胯侧齿轮的短暂停顿。'),
        ('对角快步','两拍交替','左后和右前一起落地，随后换另一对。两拍之间有短暂腾空，后蹄先离地，斜对面的前蹄再抬起。'),
        ('三拍跑步','右前领步','左后蹄先落地，右后和左前组成中间一拍，最后落下右前蹄。前腿屈膝接重，后腿向腹下回收。'),
        ('四拍疾驰','后蹬与腾空','后两蹄相继落地、后蹬。两只前蹄分开接重，最后一只前蹄离地后进入腾空。尾根先抬起，末端的钢索随后摆动。')]
    for lane in range(5):
        base=1000+100*lane
        shots={int(t):args.gait.parent/'screenshots'/name for t,name in re.findall(
            r'SG gait_frame '+str(lane)+r'_(\d+) .*?literal\{([\d_.-]+\.png)\}',g) if 26<=int(t)<=68}
        ticks=sorted(shots)
        assert len(ticks)>=32 and max(y-x for x,y in zip(ticks,ticks[1:]))<=4,(lane,ticks)
        for t in ticks:stills[base+t]=shots[t]
        clip=[picture(base+t) for t in ticks]
        if lane==4:
            flanks.append(clip)
        else:
            title,value,detail=gait_info[lane]
            entries.append([title,'不祥黑骑',value,detail,clip])
    with ThreadPoolExecutor(max_workers=4) as threads:
        images=dict(zip(selected,threads.map(encode,selected.values())))
    data=json.dumps(dict(entries=entries,images=images,flanks=flanks,starts=[545,487,572,1426]),ensure_ascii=False,separators=(',',':'))
    assert html.count('/*FIELD_DATA*/')==1
    (args.dest/'实机回放.html').write_text(html.replace('/*FIELD_DATA*/',data),'utf8')
    print('Field replay',len(entries),'scenes',len(images),'actual captured frames')
if __name__=='__main__':main()
