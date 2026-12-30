"""Two matching 256 x 32 boss frames, ivory and inverted. No scaled sprite fonts."""
from PIL import Image,ImageDraw
from pathlib import Path
import math
target=Path(__file__).resolve().parents[1]/'src/main/resources/assets/sinistergears/textures/gui/gambit/crown_bar.png'
def frame(late):
    im=Image.new("RGBA",(256,32))
    g=ImageDraw.Draw(im)
    black,coal,iron,steel='#100f19','#272330','#514353','#977873'
    umber,copper,gold,edge='#532d28','#965133','#d49346','#ffe597'
    ink='#1c1219' if late else '#121725'
    shade,mid,fire=('#7b1c2a','#fb3d2c','#ffbe55') if late else ('#164550','#29bcc8','#bcfff1')
    def line(p,c):g.line(p,c)
    def rect(x,y,u,v,c):g.rectangle((x,y,u,v),fill=c)
    def ring(x,y,r,c):
        d=(r+1)//2
        g.polygon([(x-r,y-d),(x-d,y-r),(x+d,y-r),(x+r,y-d),(x+r,y+d),(x+d,y+r),(x-d,y+r),(x-r,y+d)],c)
    def gem(x,y,r):
        for i,col in enumerate((black,gold,shade,mid,fire)):
            d=r-i
            if d<0:break
            g.polygon([(x-d,y),(x,y-d),(x+d,y),(x,y+d)],col)
    # Hammered, winged brass lintel around the name plate.
    g.polygon([(20,14),(37,2),(50,1),(205,1),(218,2),(235,14),(235,24),(20,24)],black)
    rect(33,6,222,17,umber)
    rect(40,2,215,14,ink)
    rect(42,1,213,1,copper)
    rect(43,2,212,2,umber)
    rect(41,13,214,13,umber)
    for x in range(45,212,12):rect(x,1,x+1,1,gold)
    rect(21,14,234,25,black)
    for i,c in enumerate([gold,umber,black,iron,coal,iron,coal,black,umber,gold,copper,black]):
        rect(24,14+i,231,14+i,c)
    rect(28,16,227,22,ink)
    for x in range(28,228):
        if (x%13)<4:rect(x,14,x,14,edge)
        if (x%13)<5:rect(x,23,x,23,copper)
    for i in range(1,20):
        x=28+i*10
        rect(x,23,x,24,gold if i%5 else edge)
        if i%5==0:rect(x-1,24,x+1,25,copper)
    for side in [0,1]:
        def flip(x):return 255-x if side else x
        def stroke(x,y,u,v,col):line([(flip(x),y),(flip(u),v)],col)
        for k in range(4):
            x=22+4*k
            stroke(x,13,x+11,2,black)
            stroke(x+1,13,x+12,2,copper)
            stroke(x+2,13,x+12,3,edge if k==3 else gold)
        for k in range(3):
            stroke(20+k*5,25,25+k*5,30,black)
            stroke(21+k*5,25,26+k*5,30,gold)
            stroke(27+k*5,29,31+k*5,25,umber)
        gem(flip(33),10,4)
        for k in range(4):
            stroke(22+k,14,22+k,24,(umber,edge,gold,copper)[k])
        for y in [15,23]:g.point((flip(23),y),fire)
    # The centre hinge is also the exact half-health mark.
    gem(127,26,5)
    line((127,27,127,11),black)
    line((128,27,128,11),edge)
    line((125,13,130,13),gold)
    for x in (13,242):
        for k in range(12):
            a=math.pi*k/6
            q=x+round(12*math.cos(a));v=17+round(12*math.sin(a))
            rect(q-1,v-1,q+1,v+1,black)
            g.point((q,v),gold)
        for r,c in enumerate([black,copper,gold,umber,coal,steel,ink]):ring(x,17,11-r,c)
    # Clock, twelve applied indices. The hands reverse after the second bell.
    for k in range(12):
        a=math.pi*k/6
        g.point((242+round(7*math.cos(a)),17+round(7*math.sin(a))),edge if k%3==0 else gold)
    line((242,17,246 if late else 238,13),edge)
    line((242,17,238 if late else 245,22 if late else 12),mid)
    gem(242,17,2)
    g.point((242,17),fire)
    # Tiny three-spired skull crown and its broken, inverted gold mask.
    rect(7,12,19,19,umber)
    rect(8,12,18,19,gold if late else '#d3bda1')
    rect(9,13,17,18,'#ffb854' if late else '#fff3d4')
    rect(10,19,16,22,gold if late else '#c2aa91')
    for s in (-1,1):
        x=13+s*3
        rect(x-2,15,x+2,17,black)
        line((x-1,16,x+1,16),fire)
        g.point((x,16),mid)
        line((13+s*5,14,13+s*2,15),copper if late else steel)
    for x in (11,13,15):rect(x,20,x,22,umber)
    for k in range(5):
        x=5+4*k
        y=[4,6,1,6,4][k]
        if late and k in (0,3):y+=4
        g.polygon([(x-2,10),(x-1,y),(x+1,y),(x+2,10)],black)
        line((x,y+1,x,10),edge)
        line((x+1,y+3,x+1,10),copper)
    rect(5,9,21,11,black)
    rect(6,9,20,10,gold)
    rect(7,9,19,9,edge)
    gem(13,9,4)
    if late:
        line([(14,4),(12,8),(15,12),(13,14),(14,18),(11,20)],black)
        line([(15,5),(13,8),(16,12),(14,14)],mid)
        line([(247,9),(244,13),(246,15),(244,18)],mid)
    return im

if __name__=='__main__':
    atlas=Image.new("RGBA",(256,64))
    for k in range(2):atlas.paste(frame(k),(0,32*k))
    atlas.save(target)
