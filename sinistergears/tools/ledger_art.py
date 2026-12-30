"""Hand-inked diagrams and portraits rendered from the actual articulated rigs."""
from PIL import Image,ImageDraw
from court import ASSETS,names
from court_preview import render,keypose
import math

root=ASSETS/'textures/gui/ledger'
root.mkdir(exist_ok=True,parents=True)
ink='#1a1823'
gold='#d8a560'
pale='#fff2bc'
cyan='#86e7d8'
def panel():
    global d,im
    im=Image.new('RGBA',(200,200),ink)
    d=ImageDraw.Draw(im)
    for y in range(10,191,12):
        d.line((10,y,190,y),'#282637')
        d.line((y,10,y,190),'#282637')
    for r in (42,62,69,87):
        d.ellipse((100-r,100-r,100+r,100+r),'#201d2b' if r==42 else None,outline='#433036')
def finish(k):
    for a,c,w in ((0,'#342026',3),(3,gold,2),(7,'#705240',1)):
        d.rectangle((a,a,199-a,199-a),outline=c,width=w)
    for x in (8,191):
        for y in (8,191):
            d.polygon([(x-6,y),(x,y-6),(x+6,y),(x,y+6)],fill=gold,outline=ink)
            d.rectangle((x-1,y-1,x+1,y+1),fill=cyan)
    # PageImage draws the first 200 by 200 texels of a 256-square sheet.
    # A 200-square file makes it crop the last 22% on both axes.
    sheet=Image.new('RGBA',(256,256))
    sheet.paste(im,(0,0))
    sheet.save(root/(k+'.png'))
def model(i,xy,box,az,el,damage,clip=None,time=0,face=False):
    a=render(names[i],az,el,S=5,damage=damage,pose=keypose(names[i],clip,time) if clip else {})
    if face:
        w,h=a.size
        a=a.crop((w//2-89,0,w//2+89,217))
    a.thumbnail(box,Image.Resampling.LANCZOS)
    im.alpha_composite(a,(xy[0]-a.width//2,xy[1]-a.height//2))
def lines(heart):
    panel()
    def sprite(k,x,y):
        pic=Image.open(ASSETS/'textures/item'/(k+'.png')).crop((0,0,16,16)).resize((32,32),Image.Resampling.NEAREST)
        im.alpha_composite(pic,(x-16,y-16))
    def diamond(x,y,w,bg,fg):
        d.polygon([(x,y-w),(x+w,y),(x,y+w),(x-w,y)],bg,fg,width=2)
    def watch(x,y,master):
        diamond(x,y,14,'#654228','#f8c071')
        diamond(x,y,10,'#392147','#e8a94d')
        diamond(x,y,6,cyan if master else '#a485c2','#f4e3bf')
        if master:d.rectangle((x-2,y-2,x+2,y+2),pale)
    for i,x in enumerate((31,77,123)):
        d.rectangle((x-19,16,x+19,56),fill='#2d2b3f',outline='#69524e')
        d.line((x,56,x,68),gold,2)
        d.polygon([(x,72),(x-4,66),(x+4,66)],gold)
        d.rectangle((x-12,76,x+12,91),'#72504a',gold,2)
        d.rectangle((x-6,92,x+6,101),'#91604c',gold)
        d.rectangle((x-9,102,x+9,108),gold,pale)
        d.rectangle((x-14,108,x-5,115),gold)
        d.rectangle((x+5,108,x+14,115),gold)
        if i==(0 if heart else 1):sprite('soul_cog',x,36)
        if heart and i==1:
            diamond(x,38,12,'#8e192b','#d43637')
            d.rectangle((x-3,31,x+3,39),'#fb5a46')
            d.rectangle((x-12,44,x+13,48),'#b32c21')
        if heart and i==2:sprite('mourning_sheet',x,36)
        if not heart and i==0:watch(x,36,True)
        if not heart and i==2:
            d.polygon([(x-14,38),(x-1,24),(x+14,33),(x+1,47)],gold,pale,width=2)
    d.rectangle((155,51,183,85),'#665463',gold,2)
    d.rectangle((163,86,175,105),'#9d968e','#fff4d8')
    d.rectangle((150,104,188,115),'#6b6674','#c5c6c5',2)
    d.rounded_rectangle((14,122,186,141),radius=10,fill='#584040',outline='#d7a262',width=2)
    for x in range(22,184,9):d.line((x,125,x,138),'#271d24')
    for x in (29,76,122,169):
        d.line((x-5,127,x+2,131,x-5,135),pale,2)
    sprite('incomplete_heart' if heart else 'incomplete_core',30,167)
    d.line((53,167,133,167),cyan,2)
    d.polygon([(140,167),(130,161),(130,173)],cyan)
    if heart:
        diamond(165,167,15,'#af5143',gold)
        diamond(165,167,9,'#276765',ink)
        diamond(165,167,5,cyan,pale)
    else:watch(165,167,True)
    finish('hearts' if heart else 'cores')
def altar():
    sheet=Image.new('RGBA',(256,256))
    g=ImageDraw.Draw(sheet)
    copper='#854d3c'
    for d0 in (11,13,28,30):
        g.ellipse((40-d0,40-d0,40+d0,40+d0),outline=copper)
    for x,y in [(40,10),(70,40),(40,70),(10,40),(19,19),(61,19),(61,61),(19,61)]:
        g.line((40,40,x,y),copper)
        g.rounded_rectangle((x-9,y-9,x+9,y+9),3,'#d8b27f',copper)
    g.polygon([(40,24),(56,40),(40,56),(24,40)],'#ecd89f','#3e645d')
    g.line((82,40,90,40),copper,2)
    g.polygon([(91,40),(85,35),(85,45)],copper)
    g.rounded_rectangle((92,30,112,50),3,'#fbeab3','#366766',2)
    sheet.save(root/'altar.png')

def gallop():
    # Actual four contact tracks for a right-leading stride. The gold
    # cursor points at the exact phase rendered above the tracks.
    from gaits import SPEEDS,legs,pose,samples
    v=SPEEDS['gallop']
    frames=samples([(v,0,1,False,False)],160)[0]
    tick=99
    panel()
    d.ellipse((25,18,173,143),outline='#63423a')
    d.ellipse((25,134,173,141),fill='#100e19')
    d.line((15,138,184,138),'#956748')
    for x in range(20,185,10):d.line((x,138,x-3,141),gold)
    figure=render(names[1],-80,3,pose=pose(frames[tick],v),S=5,ao=True)
    figure.thumbnail((165,124),Image.Resampling.LANCZOS)
    im.alpha_composite(figure,((200-figure.width)//2,139-figure.height))
    for j,k in enumerate([0,2,1,3]):
        y=146+10*j
        d.rectangle((15,y,24,y+6),'#392b2c',gold)
        d.line((17,y+2,22,y+2),pale)
        d.point((19,y+4),cyan)
        for i,row in enumerate(legs(frames)):
            color=cyan if row[k,0]<1.e-7 else '#46373e'
            d.line((28+i,y,28+i,y+6),color)
    x=28+tick
    d.line((x,143,x,186),pale,2)
    d.polygon([(x-4,143),(x+4,143),(x,147)],fill=gold)
    finish('gallop')

if __name__=='__main__':
    gallop()
    altar()
    lines(True)
    lines(False)
    panel()
    for i in range(40):
        a=i*math.pi/39
        x,y=100-83*math.cos(a),172-128*math.sin(a)
        d.rectangle((x-1,y-1,x+1,y+1),gold)
    model(1,(99,103),(175,170),-65,4,0,'leap',17.5)
    finish('dive')
    panel()
    model(4,(99,100),(175,176),-14,4,0,'imprison',8)
    finish('vault')
    panel()
    model(5,(100,102),(169,181),-25,5,0)
    finish('king')
    panel()
    model(4,(56,99),(89,132),-9,1,2,face=True)
    model(5,(145,99),(89,132),8,1,2,face=True)
    for y in (37,163):
        d.line((40,y,160,y),gold)
        d.rectangle((96,y-4,104,y+4),cyan,ink)
    finish('masks')
    panel()
    model(2,(55,99),(88,163),-7,1,0)
    model(2,(143,99),(88,163),5,1,2)
    finish('bishop')
