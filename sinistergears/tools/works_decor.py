"""Original 32-pixel foundry tiles. Pixel grids, stepped brass rings and cold
reflected highlights are baked here so the fittings need no special renderer."""
from PIL import Image,ImageDraw
from math import hypot,atan2,cos,sin,pi
from pathlib import Path
import random,json
from blueprint_assets import A,D,R,write
names={
'riveted_plate':('铆接钢板','Riveted Steel Plate','minecraft:iron_ingot',4),
'verdigris_plate':('铜绿蒙板','Verdigris Plate','minecraft:copper_ingot',4),
'soot_vent':('积灰通风栅','Sooted Vent','minecraft:iron_bars',4),
'warning_plate':('斜纹警示板','Hazard Plate','minecraft:yellow_dye',4),
'flanged_pipe':('法兰束管','Flanged Pipe','create:copper_sheet',4),
'fluted_column':('束槽铁柱','Fluted Iron Column','create:andesite_alloy',4),
'pressure_dial':('黄铜压力表','Brass Pressure Dial','minecraft:clock',2),
'gear_relief':('咬合齿轮浮雕','Gear Relief','create:cogwheel',2),
'ember_lamp':('余烬笼灯','Ember Cage Lamp','minecraft:lantern',2),
'vigil_lamp':('守夜笼灯','Vigil Cage Lamp','minecraft:soul_lantern',2)}
def rgb(h):return tuple(bytes.fromhex(h))
def shade(c,x):
    return tuple(max(0,min(255,round(a+x))) for a in c)
def pal(txt):return [rgb(v) for v in txt.split()]
steel=pal('100f17 171924 272a36 3d4550 555f69 82868b c3b699')
brass=pal('251923 45272a 6b3825 94552b c88339 efb866 ffe3a1')
patina=pal('10171a 15252b 1c3d42 27605f 42847b 74b29a bbd1a2')
def tile(key):
    rng=random.Random('bell.'+key)
    im=Image.new('RGB',(32,32),steel[0]);d=ImageDraw.Draw(im)
    def pix(x,y,c):im.putpixel((x,y),c)
    def rect(x,y,r,b,c):d.rectangle((x,y,r,b),c)
    def line(x,y,r,b,c):d.line((x,y,r,b),c)
    def bevel(x,y,r,b,p,n=1):
        for i in range(n):
            line(x+i,y+i,r-i,y+i,p[5-i]);line(x+i,y+i,x+i,b-i,p[4-i])
            line(x+i,b-i,r-i,b-i,p[1+i]);line(r-i,y+i,r-i,b-i,p[0+i])
    def bolt(x,y,p=brass):
        rect(x-1,y-1,x+1,y+1,p[0]);rect(x-1,y-1,x,y,p[4])
        pix(x-1,y-1,p[6]);pix(x,y,p[3])
    def ring(x,y,r,p,teeth=0,offset=0):
        for a in range(32):
            for b in range(32):
                u,v=a-x,b-y
                i=atan2(v,u)
                t=r-hypot(u,v)
                if teeth and cos(i*teeth+offset)>.07:t+=2.2
                if -.4<t<3.6:
                    l=cos(i+pi*.72)
                    j=0 if t<.4 else (5 if l>0 else 2) if t<1.3 else (3 if l<0 else 4) if t<2.8 else (1 if l>0 else 5)
                    pix(a,b,p[j])
    p=patina if key=='verdigris_plate' else steel
    for x in range(1,31):
        for y in range(1,31):
            value=p[3]
            if key=='verdigris_plate' and sin(x*.41+y*.24)+cos(x*.62-y*.28)+sin(y*.57)+rng.random()*.55>1.68:
                value=brass[3 if y<15 else 2]
            pix(x,y,shade(value,rng.randint(-6,6)+7-y*.51+(2 if (x+y)%11==0 else 0)))
    bevel(1,1,30,30,p)
    if key in ['riveted_plate','verdigris_plate']:
        bevel(4,4,27,27,p[::-1])
        for x,y in [(8,6),(15,21),(23,11)]:
            line(x,y,x+2,y-1,shade(p[3],8))
        if key=='riveted_plate':
            for j in (3,28):bolt(16,j,p)
    if key=='soot_vent':
        rect(3,4,28,27,steel[0]);bevel(3,3,28,28,steel[::-1])
        for i in range(5,27,4):
            line(5,i,26,i,steel[4]);line(5,i+1,26,i+1,steel[3])
            line(5,i+2,26,i+2,steel[1]);line(6,i,12,i,steel[5])
        rect(14,3,17,28,steel[2]);bevel(14,3,17,28,steel)
    if key=='warning_plate':
        for y in range(5,27):
            for x in range(1,31):
                c=brass[5] if ((x+y)//8)%2 else steel[1]
                if rng.random()<.05:c=steel[3]
                pix(x,y,shade(c,rng.randint(-13,10)-.9*y))
        line(1,4,30,4,steel[1]);line(1,27,30,27,steel[1])
    if key in ('ember_lamp','vigil_lamp'):
        cool=key=='vigil_lamp'
        h=pal('144359 198ba6 47dbe0 96f8ed efffee') if cool else pal('853524 c05e19 fea12d ffd364 fff1b6')
        rect(3,3,28,28,brass[1]);bevel(3,3,28,28,brass,2)
        for x in range(5,27):
            for y in range(5,27):
                u,v=abs(x-15.5),abs(y-15.5)
                j=max(0,min(4,int(5.5-max(u*.42,v*.40)-rng.random())))
                pix(x,y,h[j])
        for x in [9,20]:
            rect(x,4,x+2,27,brass[1]);line(x+1,4,x+1,27,brass[3])
        for y in [7,24]:
            line(5,y,26,y,brass[1]);line(5,y-1,26,y-1,brass[4])
        for y in range(8,24):
            l=int(abs(y-15.5)*.62)
            for x in [10+l,21-l]:pix(x,y,brass[2])
        rect(14,14,17,17,brass[2]);rect(15,15,16,16,h[4])
    if key in ('flanged_pipe','fluted_column'):
        tube=key=='flanged_pipe'
        for x in range(32):
            w=(x if tube else x%8)
            c=([1,2,2,3,4,4,5,4,4,3,3,3,3,3,3,3,3,3,3,3,2,2,2,2,2,2,2,3,2,2,1,1][w] if tube else [1,3,4,4,3,2,2,1][w])
            for y in range(32):pix(x,y,shade(steel[c],rng.randint(-5,5)))
        if tube:
            for x in (4,25):line(x,0,x,31,brass[4]);line(x+1,0,x+1,31,brass[2])
        for y in [0,27]:
            rect(0,y,31,y+4,brass[3] if tube else steel[2])
            bevel(0,y,31,y+4,brass if tube else steel)
            for x in (4,15,27):bolt(x,y+2,steel if tube else brass)
        return im
    if key in ('flanged_pipe_end','fluted_column_end'):
        if 'pipe' in key:
            d.ellipse((4,4,27,27),steel[0]);ring(15.5,15.5,14,brass)
            ring(15.5,15.5,10,steel)
            for i in range(8):bolt(round(15.5+12*cos(i*pi/4)),round(15.5+12*sin(i*pi/4)),steel)
        else:
            bevel(5,5,26,26,steel,2);rect(7,7,24,24,steel[2]);bevel(10,10,21,21,brass)
    if key=='pressure_dial':
        d.ellipse((3,3,28,28),brass[6]);ring(15.5,15.5,14,brass)
        for i in range(13):
            a=pi*(.78+i*.12)
            def ptr(r):return round(15.5+cos(a)*r),round(15.5+sin(a)*r)
            d.line([ptr(6.6 if i%3==0 else 8),ptr(9.8)],steel[1] if i<9 else rgb('a73627'))
        rect(12,21,19,23,steel[1]);line(13,22,17,22,patina[5])
        d.line([(13,19),(21,10)],fill=rgb('941a26'),width=2);bolt(16,16,steel)
    if key=='gear_relief':
        rect(3,3,28,28,steel[1]);bevel(3,3,28,28,steel[::-1])
        for x,y,r,n,col in [(12,13,8,10,brass),(22,21,5,7,patina)]:
            for i in range(5):
                a=i*.4*pi
                d.line([(x,y),(round(x+r*.75*cos(a)),round(y+r*.75*sin(a)))],col[3],width=2)
            ring(x,y,r,col,n);bolt(x,y,col)
    for x in (3,28):
        for y in (3,28):bolt(x,y,brass if key not in ('riveted_plate','soot_vent') else steel)
    return im
def asset(id):
    ns='sinistergears:'
    path=ns+'block/'+id
    tile(id).save(A/'textures/block'/(id+'.png'))
    textures={'all':path}
    model=dict(parent='minecraft:block/cube_all',textures=textures)
    variants={'':dict(model=path)}
    plate='sinistergears:block/riveted_plate'
    if id in ('pressure_dial','gear_relief'):
        model=dict(parent='minecraft:block/orientable',textures=dict(front=path,side=plate,top=plate,particle=plate))
        variants={'facing='+f:dict(model=path,y=i*90) for i,f in enumerate(['north','east','south','west'])}
    elif id in ('fluted_column','flanged_pipe'):
        tile(id+'_end').save(A/'textures/block'/(id+'_end.png'))
        model=dict(parent='minecraft:block/cube_column',textures=dict(side=path,end=path+'_end'))
        variants={'axis=y':dict(model=path),'axis=z':dict(model=path,x=90),'axis=x':dict(model=path,x=90,y=90)}
    elif id in ('soot_vent','warning_plate'):
        model=dict(parent='minecraft:block/cube_column',textures=dict(side=path,end=plate))
    write(A/'models/block'/(id+'.json'),model)
    write(A/'models/item'/(id+'.json'),dict(parent=path))
    write(A/'blockstates'/(id+'.json'),dict(variants=variants))
    loot=D/'loot_tables/blocks'
    (loot/(id+'.json')).write_text((loot/'hexed_casing.json').read_text('utf8').replace('hexed_casing',id),'utf8')
    base='minecraft:deepslate_bricks' if id in ('riveted_plate','verdigris_plate') else ns+'riveted_plate'
    around='minecraft:polished_andesite' if id=='riveted_plate' else 'minecraft:cyan_dye' if id=='verdigris_plate' else 'minecraft:iron_nugget'
    write(D/'recipes'/(id+'.json'),dict(type='minecraft:crafting_shaped',pattern=[' A ','BXB',' A '],
        key={'A':{'item':around},'B':{'item':base},'X':{'item':names[id][2]}},
        result={'item':ns+id,'count':names[id][3]}))
def build():
    for k in names:asset(k)
    pick=R/'data/minecraft/tags/blocks/mineable/pickaxe.json'
    values=json.loads(pick.read_text('utf8'))
    values['values']=list(dict.fromkeys(values['values']+['sinistergears:'+i for i in names]))
    write(pick,values)
    for i,lang in enumerate(['zh_cn','en_us']):
        language=A/'lang'/(lang+'.json');d=json.loads(language.read_text('utf8'))
        for k,v in names.items():d['block.sinistergears.'+k]=v[i]
        write(language,d)
        pages=[dict(type='patchouli:text',title=('旧厂的五金','Fittings')[i],text=(
            '废旧工业设施里的装饰方块均可用镐回收，也能在工作台制作。$(br2)法兰束管和束槽铁柱沿放置面转向；压力表和齿轮浮雕朝向放置者。表盘和管道只作装饰。两种笼灯会照亮走廊。'.replace('；','。'),
            'Reclaim these fittings with a pickaxe or craft them. Flanged pipes and columns follow placement axes. Dials and gear reliefs face the builder. Pipes and dials are decorative. Both lamps emit level 15 light.')[i])]
        keys=list(names)
        for k in range(0,10,2):
            pages.append(dict(type='patchouli:crafting',recipe='sinistergears:'+keys[k],recipe2='sinistergears:'+keys[k+1]))
        folder=A/'patchouli_books/shift_ledger'/lang/'entries'
        if not i and (folder/'foundry/works_decor.json').exists():continue
        write(folder/'foundry/works_decor.json',dict(name=('废厂装饰','Industrial fittings')[i],
            category='sinistergears:foundry',icon='sinistergears:pressure_dial',sortnum=12,pages=pages))
if __name__=='__main__':build()
