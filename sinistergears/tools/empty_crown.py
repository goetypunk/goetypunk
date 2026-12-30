"""Generate the Counterking's socket, signet and royal drops. Python 3 + Pillow."""
from pathlib import Path
from PIL import Image,ImageDraw
import json
root=Path(__file__).resolve().parents[1]/'src/main/resources'
assets=root/'assets/sinistergears'
def write(path,data):
    path.parent.mkdir(exist_ok=True,parents=True)
    path.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n','utf-8')
def texture(section,name,im):
    path=assets/'textures'/section/(name+'.png')
    path.parent.mkdir(exist_ok=True,parents=True)
    im.save(path)

def crown():
    atlas=Image.new('RGB',(16,16))
    pen=ImageDraw.Draw(atlas)
    palettes=[
        ('1b1825','303040','454457','706473'),
        ('432222','804526','cc843d','ffce76'),
        ('44131f','91213a','db4352','ffae60'),
        ('132938','21636b','47b8bf','fff4c0')]
    for i,tones in enumerate(palettes):
        for y in range(16):
            for x in range(4):
                k=3 if y%8==0 else 0 if y%8==7 else 1+(x*7+y*13)%5//3
                if i>1:k=min(3,3-abs(y%8-3)//2)
                pen.point((4*i+x,y),'#'+tones[k])
    texture('block','empty_crown',atlas)
    parts=[]
    def box(x,y,z,X,Y,Z,material):
        uv=[4*material,0,4*material+4,8]
        faces={side:dict(uv=uv,texture='#iron') for side in ('up','down','east','west','north','south')}
        parts.append({'from':[x,y,z],'to':[X,Y,Z],'faces':faces})
    box(1,0,1,15,1,15,0)
    box(2,1,2,14,2,14,1)
    box(3,2,3,13,3,13,0)
    box(6,3,6,10,5,10,3)
    box(7,5,7,9,6,9,3)
    for i in range(4):
        def rim(x,y,z,X,Y,Z,material):
            for _ in range(i): x,z,X,Z=16-Z,x,16-z,X
            box(x,y,z,X,Y,Z,material)
        rim(3,2,2,13,5,4,0)
        rim(3,5,2,13,5.75,4,1)
        rim(6,3,1.5,10,7,2,1)
        rim(7,4,1,9,6,1.5,2 if i%2==0 else 3)
        h=[10,8,12,7][i]
        rim(7,5.75,2,9,h,4,1)
        rim(7.5,h,2.5,8.5,h+1,3.5,1)
        rim(2,2,2,4,7,4,1)
        rim(2.5,7,2.5,3.5,[9,10,8,11][i],3.5,1)
        for k in (4,11):rim(k,3,1.75,k+1,4,2,1)
    write(assets/'models/block/empty_crown.json',dict(textures=dict(iron='sinistergears:block/empty_crown',particle='sinistergears:block/empty_crown'),elements=parts))
    write(assets/'blockstates/empty_crown.json',{'variants':{'':{'model':'sinistergears:block/empty_crown'}}})
def signet():
    im=Image.new('RGBA',(32,32))
    g=ImageDraw.Draw(im)
    black='#181425'
    def ring(x,y,r,colors):
        for k,color in enumerate(colors):
            d=r-k
            g.polygon([(x-d,y-d//2),(x-d//2,y-d),(x+d//2,y-d),(x+d,y-d//2),
                       (x+d,y+d//2),(x+d//2,y+d),(x-d//2,y+d),(x-d,y+d//2)],color)
    ring(12,19,11,[black,'#915135','#ffc86e','#ae6032','#55304a',black,(0,0,0,0)])
    for i in range(4):
        g.line((3+i,15+i,6+i,12+i),'#ffe595')
        g.line((13+i,28-i,16+i,25-i),'#ffd184')
    ring(19,12,11,[black,'#794137','#d59649','#ffdd8d','#592938','#292439','#3b293e'])
    for x,y in [(10,12),(28,12),(19,3),(19,21)]:
        g.rectangle((x-1,y-1,x+1,y+1),black)
        g.point((x,y),'#72e9dd')
    g.polygon([(13,9),(16,12),(19,6),(22,12),(25,9),(23,16),(15,16)],'#df9140')
    g.line([(13,9),(16,12),(19,6),(22,12),(25,9)],'#fff0a5')
    g.line((15,18,23,18),'#ffdf95')
    g.polygon([(16,13),(19,9),(22,13),(19,16)],'#971d43')
    g.polygon([(18,13),(19,10),(20,13),(19,14)],'#ff6653')
    g.point((19,11),'#fff3c9')
    texture('item','regent_signet',im)
    write(assets/'models/item/regent_signet.json',{'parent':'minecraft:item/generated','textures':{'layer0':'sinistergears:item/regent_signet'}})
def drops():
    def pool(*names):
        return dict(rolls=1,entries=[dict(type='minecraft:item',name='sinistergears:'+n) for n in names])
    write(root/'data/sinistergears/loot_tables/entities/last_horologist.json',dict(type='minecraft:entity',pools=[
        pool('borrowed_second'),pool('regent_signet'),pool('false_king_blueprint','iron_queen_blueprint')]))
if __name__=='__main__':
    crown()
    signet()
    drops()
