"""Indexed enamel, engraved walnut and stone for the Last Horologist's table."""
from pathlib import Path
from PIL import Image,ImageDraw,ImageFilter
import math, random, json
from court import ASSETS,ROOT
GUI=ASSETS/'textures/gui/gambit'
ITEM=ASSETS/'textures/item'
GUI.mkdir(parents=True,exist_ok=True)
ink='#100e19';dark='#241a26';iron='#373044';brass='#a36636';gold='#e5ae58';lit='#ffe5a0'
rust='#703b30';ruby='#c93243';aqua='#60f7e1';pale='#fff4d3'

def gem(d,x,y,r,c):
    for rad,col in [(r+2,ink),(r+1,gold),(r,rust),(r-1,c)]:
        d.polygon([(x,y-rad),(x+rad,y),(x,y+rad),(x-rad,y)],fill=col)
    d.point((x-1,y-1),pale)

def wood(w,h,table):
    rand=random.Random(12345)
    image=Image.new('RGBA',(w,h))
    p=image.load()
    for y in range(h):
        for x in range(w):
            amp=rand.gauss(0,2)+2*math.cos(.7*x+.08*math.cos(.41*y))+1.8*math.sin(y*.14+x*.8)
            amp+=5*math.sin(x*.012+y*.006)+2*math.cos(.02*y)
            p[x,y]=tuple(int(c+amp) for c in ((39,27,34) if table else (32,27,37)))+(255,)
    d=ImageDraw.Draw(image)
    def frame(i,color,stroke=1):d.rectangle((i,i,w-1-i,h-1-i),outline=color,width=stroke)
    frame(0,ink,3);frame(3,rust,3);frame(5,gold,2);frame(7,brass,2);frame(9,ink,2)
    if table:
        frame(26,ink,3);frame(28,brass,2);frame(30,lit);frame(31,rust)
    else:
        frame(14,'#5e3931')
        frame(16,'#412631')
        for y in range(52,h-40,25):
            for x in (8,w-9):
                d.line((x,y,x,y+13),brass,2)
                d.point((x,y),lit)
    for x in (0,w-1):
        for y in (0,h-1):
            sx=1 if x==0 else -1;sy=1 if y==0 else -1
            def pos(i,j):return x+sx*i,y+sy*j
            d.polygon([pos(i,j) for i,j in [(0,0),(46,0),(33,9),(28,9),(28,18),(18,28),(9,28),(9,33),(0,46)]],fill=ink,outline=brass)
            d.line([pos(i,j) for i,j in [(3,28),(3,3),(29,3)]],gold,3)
            for i in range(3):
                d.line([pos(9+i*6,7),pos(7,9+i*6)],brass,2)
            gem(d,*pos(15,15),7,aqua if y!=0 else ruby)
            d.line([pos(19,24),pos(24,19)],gold,2)
    return image

def board():
    sheet=wood(576,576,True)
    p=sheet.load();d=ImageDraw.Draw(sheet)
    rand=random.Random(83)
    for i in range(64):
        x=i%8*64+32;y=i//8*64+32
        dark=(i%8+i//8)%2
        base=(86,114,124) if dark else (190,160,119)
        for j in range(64):
            for k in range(64):
                t=rand.gauss(0,2.1)+math.sin(.018*(x+k)+.062*(y+j))*3.8
                t+=math.sin((y+j)*.5+(x+k)*.35)*1.6 + 4*(1-j/32)
                if (3*k+j+(x-y)*2)%87<2:t+=4
                p[x+k,y+j]=tuple(int(c+t) for c in base)+(255,)
        d.rectangle((x,y,x+63,y+63),outline='#49343a' if not dark else '#2a3743',width=1)
        d.line([(x+1,y+62),(x+1,y+1),(x+62,y+1)],'#89a3a2' if dark else '#efd299',2)
        d.line([(x+2,y+62),(x+62,y+62),(x+62,y+2)],'#3c515f' if dark else '#8a6349',2)
        for a,b in [(6,6),(57,6),(6,57),(57,57)]:
            d.point((x+a,y+b),'#b2b9b1' if dark else '#f7d99c')
    for n in range(1,8):
        for a,b in [(16,32+n*64),(32+n*64,16),(559,32+n*64),(32+n*64,559)]:
            gem(d,a,b,3,brass)
    for z in range(8):
        for k in range(-4,5):
            n=z*64+64+k*4
            d.line((n,9,n,11+(4-abs(k))*2),brass if k else gold,2)
            d.line((565,n,563-(4-abs(k))*2,n),brass if k else gold,2)
    sheet.save(GUI/'table.png')
    wood(256,512,False).save(GUI/'folio.png')
    Image.new('RGBA',(2,2),'white').save(GUI/'plain.png')

def tokens():
    image=Image.new('RGBA',(192,64))
    for row in (0,1):
        front,edge,detail=('#faebbd','#342033','#9c6238') if not row else ('#231c32','#f3c672','#df6045')
        for i in range(6):
            tile=Image.new('RGBA',(32,32))
            d=ImageDraw.Draw(tile)
            def slab(x,y,w,h):d.rectangle((x,y,x+w-1,y+h-1),front)
            def poly(*points):d.polygon(points,front)
            if i==0:
                d.ellipse((10,5,21,16),front)
                slab(10,15,12,3)
                poly((13,16),(18,16),(22,24),(9,24))
                d.line((12,18,19,18),detail)
            elif i==1:
                poly((6,24),(15,19),(15,14),(10,17),(5,15),(10,7),(9,3),(15,6),(17,3),(18,6),(23,9),(25,15),(25,24))
                d.line([(17,7),(21,10),(23,16),(23,20)],detail,2)
                d.rectangle((11,9,13,10),detail)
            elif i==2:
                poly((16,3),(23,12),(21,17),(18,19),(21,24),(10,24),(13,19),(10,17),(8,12))
                slab(9,17,14,2)
                d.line((19,7,15,12),detail,2)
                d.line((12,20,20,20),detail,1)
                d.ellipse((14,2,17,5),front)
            elif i==3:
                poly((7,10),(24,10),(21,14),(21,22),(24,25),(7,25),(10,22),(10,14))
                slab(6,5,5,6);slab(14,5,4,6);slab(21,5,5,6)
                d.line((10,14,21,14),detail,2)
                d.line((10,21,21,21),detail)
            elif i==4:
                poly((5,9),(11,14),(15,5),(21,14),(27,9),(21,21),(23,24),(8,24),(10,21))
                for x,y in [(5,7),(15,4),(27,7)]:d.ellipse((x-2,y-2,x+2,y+2),front)
                d.line((10,20,22,20),detail,2)
                d.rectangle((15,13,16,16),detail)
            else:
                slab(14,2,4,11);slab(10,5,12,3)
                d.ellipse((5,10,17,20),front);d.ellipse((14,10,26,20),front)
                poly((6,17),(25,17),(21,22),(22,24),(9,24),(10,22))
                d.line((16,12,16,19),detail,2);d.line((10,21,21,21),detail)
            slab(7,24,18,2);slab(5,26,22,3)
            d.line((7,26,24,26),detail)
            shade=Image.new('RGBA',(32,32),edge)
            shade.putalpha(tile.getchannel(3).filter(ImageFilter.MaxFilter(5)))
            shade.alpha_composite(tile);image.alpha_composite(shade,(i*32,row*32))
    image.save(GUI/'men.png')

def badge():
    seal=Image.new('RGBA',(128,128))
    d=ImageDraw.Draw(seal)
    def pt(i,r):return (64+round(math.cos(i*math.pi/12)*r),64+round(math.sin(i*math.pi/12)*r))
    def ring(r,c):d.ellipse([64-r,64-r,64+r,64+r],fill=c)
    for i in range(24):
        d.polygon([pt(i-.26,46),pt(i-.23,59),pt(i+.23,59),pt(i+.26,46)],brass,outline=gold)
    for r,c in [(53,ink),(50,gold),(48,rust),(45,ink),(42,brass),(40,dark)]:ring(r,c)
    for i in range(24):d.line((pt(i,44),pt(i,37 if i%2 else 32)),lit if not i%2 else brass,3 if not i%2 else 1)
    for i in range(0,24,6):gem(d,*pt(i,52),8,ruby if i<12 else aqua)
    d.pieslice((32,32,96,96),90,270,fill='#d4c197')
    d.pieslice((32,32,96,96),270,450,fill='#253040')
    d.line([(52,40),(64,64),(87,49)],brass,7)
    d.line([(52,40),(64,64),(87,49)],lit,3)
    d.line([(64,64),(64,88)],ruby,2)
    gem(d,64,64,8,ruby)
    seal.save(GUI/'seal.png')

def items():
    def clock(d,x,y,r,white):
        for dx,col in [(0,ink),(1,brass),(2,lit if white else gold),(3,'#e1d8be' if white else '#312436')]:
            k=r-dx;d.ellipse((x-k,y-k,x+k,y+k),fill=col)
        d.line([(x-2,y-2),(x,y),(x+1,y-3)],fill=ink if white else pale,width=1)
        d.point((x,y),ruby if white else aqua)
    image=Image.new('RGBA',(32,32));d=ImageDraw.Draw(image)
    d.rectangle((1,12,30,26),ink);d.rectangle((2,12,29,25),rust)
    d.line((2,24,29,24),gold,1)
    for i in (0,1):
        x=9+i*13
        d.rectangle((x-2,7+i,x+2,11),ink);d.rectangle((x-1,8+i,x+1,11),brass)
        d.rectangle((x-4,5+i,x+4,8+i),ink);d.rectangle((x-3,6+i,x+3,7+i),gold if not i else '#576778')
        d.line((x-2,6+i,x+2,6+i),lit if not i else '#adb3c5')
        clock(d,x,16,8,not i)
        d.rectangle((x-5,25,x+4,27),ink);d.line((x-4,26,x+3,26),brass,1)
    gem(d,15,23,2,aqua)
    image.save(ITEM/'duel_clock.png')
    image=Image.new('RGBA',(32,32));d=ImageDraw.Draw(image)
    d.ellipse((10,0,20,10),outline=ink,width=4);d.ellipse((11,1,19,9),outline=gold,width=2)
    clock(d,15,18,13,False)
    for i in range(12):
        a=math.pi*i/6
        d.line([(15+round(math.sin(a)*r),18+round(math.cos(a)*r)) for r in (7,9)],brass if i%3 else lit)
    d.line((10,12,15,18,22,14),lit,2);d.line((15,18,12,25),ruby,1)
    gem(d,15,18,2,aqua)
    gem(d,15,6,2,gold)
    image.save(ITEM/'borrowed_second.png')

def book():
    import ledger_art as ledger
    from court_preview import render
    from court import names
    from horologist import ID
    ledger.panel()
    v=render(ID,-12,4,S=4,ao=True)
    v.thumbnail((173,177),Image.Resampling.LANCZOS)
    ledger.im.alpha_composite(v,(100-v.width//2,100-v.height//2))
    ledger.finish('clockmaker')
    ledger.panel()
    for x,side,a in [(53,'ivory',28),(147,'onyx',-28)]:
        v=render(names[1],a,5,S=4,skin=side+'/'+names[1],ao=True)
        v.thumbnail((91,139),Image.Resampling.LANCZOS)
        ledger.im.alpha_composite(v,(x-v.width//2,90-v.height//2))
        for i in range(-2,3):
            y=168
            ledger.d.rectangle((x+15*i-7,y-7,x+15*i+7,y+7),('#865c48','#3c424e')[int(side=='ivory')^abs(i%2)])
        gem(ledger.d,x,168,7,aqua if side=='ivory' else ruby)
    ledger.finish('ivory')

if __name__=='__main__':board();tokens();badge();items();book()
