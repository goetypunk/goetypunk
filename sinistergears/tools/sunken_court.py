"""Build the Sunken Foundry, Java 1.20.1. No air, fluids or entities are written.
Origin is the joint of d4/e5. Integer coordinates address the lower corner of a block.
The top of the playing surface is at +1. The white pieces look towards -Z.
"""
from pathlib import Path
from math import hypot,atan2,pi,sin,cos,sqrt
from collections import Counter
import gzip,json
from thinking_structures import tag
from PIL import Image,ImageDraw
ROOT=Path(__file__).resolve().parents[1]
RES=ROOT/'src/main/resources'
A=RES/'assets/sinistergears'
DATA=RES/'data/sinistergears'
SC=ROOT/'schematics'
SZ=(104,50,80)
OFFSET=(52,5,40)
# All structural blocks are obtainable in the standard four namespaces.
dark='goety:crypt_stone_polished'
ivory='goety:marble'
black='goety:crypt_tiles'
rib='goety:crypt_pillar'
cap='goety:crypt_plinth'
bricks='goety:crypt_bricks'
mask='goety:crypt_stone_chiseled'
gray='goety:ominous_stone_tiles'
keystone='goety:chiseled_ominous_stone_bricks'
pillar='goety:ominous_stone_pillar'
wall='goety:ominous_stone_bricks'
casing='sinistergears:hexed_casing'
heart='sinistergears:tin_heart[facing=south,guide=0]'
sockets=('sinistergears:jet_seal','sinistergears:ivory_seal')
brass='create:brass_block'
trim='create:railway_casing'
iron='create:industrial_iron_block'
rivets='create:weathered_iron_block'
wood='create:brass_casing'
copper='create:waxed_copper_tiles'
green='create:waxed_oxidized_copper_tiles'
roof='create:waxed_weathered_copper_shingles'
blackglass='black_stained_glass'
goldglass='orange_stained_glass'
blueglass='cyan_stained_glass'
amber='shroomlight'
dawn='ochre_froglight'
jade='sea_lantern'
ink='black_concrete'
chain='chain'
fire='lantern'
soul='soul_lantern'
obs='polished_blackstone'
fence='iron_bars'
wax='waxed_oxidized_cut_copper'
blocks={}
def setb(x,y,z,block):
    assert -52<=x<52 and -5<=y<45 and -40<=z<40,(x,y,z,block)
    assert all(type(v)==int for v in (x,y,z))
    if block is None: blocks.pop((x,y,z),None)
    else: blocks[x,y,z]=block if ':' in block else 'minecraft:'+block
def cub(x1,y1,z1,x2,y2,z2,b):
    for y in range(min(y1,y2),max(y1,y2)+1):
        for z in range(min(z1,z2),max(z1,z2)+1):
            for x in range(min(x1,x2),max(x1,x2)+1):setb(x,y,z,b)
def reflect(i,s):return i if s>0 else -i-1
def shell(x,y,z,w,h,d,m):
    cub(x-w,y,z-d,x+w,y+h-1,z+d,m)
def plumb(x,y0,y1,z,material):cub(x,y0,z,x,y1,z,material)
def glow(x,y,z,hue=amber,direction='z'):
    setb(x,y,z,hue)
def post(x,z,h,soulfire=False):
    for y,b in enumerate([cap,iron,trim,mask][:h]):setb(x,1+y,z,b)
    if h>4:plumb(x,5,h,z,rib)
    setb(x,h+1,z,'goety:blackstone_soul_brazier[lit=true]' if soulfire else 'goety:blackstone_brazier[lit=true]')
def board():
    # Mortised brass rule at the edge of each rank. Four clipped corners of
    # every square stay in the same colour family as their centre.
    for x in range(-26,26):
        for z in range(-26,26):
            a,c=abs(x+.5),abs(z+.5)
            r=int(max(a,c))
            u=int(min(a,c))
            if r<20:
                f,b=(x+20)//5,(19-z)//5
                t=(f+b)&1
                m=ivory if t else dark
                if x%5==2 and z%5==2:m=sockets[t]
                elif x%5 in (0,4) and z%5 in (0,4):m='smooth_quartz' if t else black
            elif r==20:m=brass if u%5==2 else trim
            elif r==21:m=keystone if u%5==2 else iron
            elif r==22:m=gray if u%5 in (1,2,3) else black
            elif r==23:m=black if u%5 in (1,2,3) else bricks
            elif r==24:m=trim if u%5==2 else rivets
            else:m=iron
            if r>=20 and u>=20:
                m=(brass if r==u==22 else casing if r==u or (u==20 and r==25) else
                   trim if r==24 or u==21 else black)
            # Ivory and black gnomons at the player and boss ends.
            if r>20 and a<3 and r==int(c):
                if z>=0 and a<1 and r==22:m=heart
                elif r==22 and a<2:m=brass
                elif r==23 and a<2 or r==21 and a<1:m=ivory if z>=0 else dark
                else:m=trim if r==23 else casing
            setb(x,0,z,m)
            if r>=20 and r in (21,24) and u%5==2 and u<20:
                setb(x,-1,z,amber if r==24 else jade)
                if r==24:setb(x,0,z,blackglass)
            # A continuous underfloor directly backs the seals and bridges.
            if r>=19 or int(a)%5==0 or int(c)%5==0:setb(x,-1,z,bricks)
            setb(x,-5,z,bricks if r%5 else iron)
            if x%5==2 and z%5==2 and r<=20:plumb(x,-4,-1,z,rib)
            if r==25:
                plumb(x,-4,-1,z,iron)
                if u>=5 or a>c:
                    setb(x,1,z,'polished_blackstone_brick_wall')
                    if u%5==2:
                        setb(x,1,z,cap);setb(x,2,z,fire)
                    if u==22:post(x,z,2,z>0)
    # Bridge to a raised balcony at the south and to the gear pedestal.
    for s in (-1,1):
        for z0 in range(25,40):
            z=reflect(z0,s)
            y=min(5,max(0,(z0-26)//2)) if s>0 else 0
            for x in range(-5,5):
                mat=trim if abs(x+.5)>3 else 'red_nether_bricks' if s>0 else black
                if s>0 and z0>=28 and z0<=36 and z0%2==0:
                    mat='polished_blackstone_brick_stairs[facing=south,half=bottom,shape=straight]'
                setb(x,y,z,mat)
                setb(x,y-1,z,gray)
                if z0%3==0:plumb(x,-4,y-2,z,bricks)
            for x in (-6,5):
                setb(x,y,z,cap);setb(x,y+1,z,'polished_blackstone_brick_wall')
                if z0%4==0:
                    setb(x,y+1,z,iron);setb(x,y+2,z,fire)
    # Slag race. Floor glass closes the gutter so it cannot trap units.
    for x in range(-35,35):
        for z in range(-39,39):
            a,c=int(abs(x+.5)),int(abs(z+.5))
            r=max(a,c);u=min(a,c)
            if r<26 or (a<6 and c>=25):continue
            setb(x,-5,z,iron if r%3 else bricks)
            if r<30:
                setb(x,-3,z,amber if r==27 and u%3 else 'magma_block')
                setb(x,-2,z,goldglass if r==27 else blackglass)
                setb(x,0,z,blackglass if u%4 else iron)
            else:
                if r==30:plumb(x,-4,0,z,bricks)
                setb(x,0,z,gray if r%2 else black)
    # Cast reliefs and riveted treads sit clear of the board.
    for s in (-1,1):
        for t in (-1,1):
            for v in (7,17,22):
                for x,z in [(reflect(26,s),reflect(v,t)),(reflect(v,s),reflect(26,t))]:
                    plumb(x,-3,1,z,iron)
                    post(x,z,2+(v==22),v!=17)
            for d in (4,14,24):
                cub(reflect(26,s),0,reflect(d,t),reflect(30,s),0,reflect(d+1,t),trim)

def contour(x,y):
    # Recessed riveted skin backed by an inner ring and exposed daylight shutters.
    return gray if (x+y//4)%4==0 else wall
def lamp(x,z,y0,y1,blue=False):
    plumb(x,y0+2,y1,z,chain)
    setb(x,y0+2,z,trim)
    setb(x,y0+1,z,jade if blue else dawn)
    setb(x,y0,z,'polished_blackstone_brick_slab[type=top]')
    setb(x,y0-1,z,(soul if blue else fire)+'[hanging=true]')
def pier(x,z,h):
    shell(x,0,z,2,3,2,bricks)
    shell(x,3,z,2,1,2,iron)
    shell(x,4,z,1,h-3,1,rib)
    for k in (6,13,20,h-2,h):
        shell(x,k,z,2,1,2,iron if k not in (6,h) else cap)
        for i in (-2,2):
            for j in (-2,2):setb(x+i,k,z+j,trim)
    for d in (-1,1):
        for v in (-1,1):plumb(x+d,7,h-1,z+v,pillar)
        for a,b in [(d,0),(0,d)]:
            for y in (4,5,9,10,11,15,16,17,18,22,23,24,25):
                if y>=h:continue
                setb(x+2*a,y,z+2*b,copper if y in (4,5,9,11,15,18,22,25) else amber)
                if y in (10,16,17,23,24):setb(x+3*a,y,z+3*b,goldglass)
            for y in (7,14,21):
                setb(x+2*a,y,z+2*b,casing)
    for i in (-2,2):
        for j in (-2,2):
            plumb(x+i,7,h,z+j,chain)
            for k in (6,13,20,h-2,h):setb(x+i,k,z+j,trim)
    shell(x,h+1,z,2,1,2,rivets)
    shell(x,h+2,z,2,1,2,cap)

def vault():
    for x in range(-36,36):
        a=int(abs(x+.5))
        y=44-round(16*(a/35.)**1.5)
        for z in range(-40,40):
            c=int(abs(z+.5))
            # Boilerplates close the hall against the sky even at noon.
            if a<3 and c<35 and c%10 in (1,2,3,4,5,6,7,8):
                setb(x,y,z,amber if a==0 else wax if a==1 else iron)
                if not a:setb(x,y-1,z,goldglass)
            else:setb(x,y,z,roof if a%7 else iron)
            if a<35:
                ny=44-round(16*((a+1)/35.)**1.5)
                for k in range(ny+1,y):setb(x,k,z,green)
            if c==39:
                for k in range(0,y):
                    if z>0 and a<5 and 6<=k<15-a:continue
                    setb(x,k,z,contour(a,k))
            if a==35:
                for k in range(-4,y):
                    if k in (0,6,13,20,27):b=iron
                    elif 6<k<26 and (c%10) in (3,4,5,6):
                        b=amber if (c%10) in (4,5) else obs
                    else:b=contour(c,k)
                    setb(x,k,z,b)
    for x in range(-36,36):
        setb(x,-5,39,rivets);setb(x,-5,-40,rivets)
        for y in range(-4,0):
            setb(x,y,-40,bricks)
            if abs(x+.5)>5:setb(x,y,39,bricks)
    # Cruciform trusses climb into a pointed ridge. The centre remains free
    # of hangers along the whole camera ray bundle, including the near rank.
    for z in (-31,-21,-11,-1,0,10,20,30):
        if z==0:continue
        for sign in (-1,1):
            x=reflect(30,sign)
            pier(x,z,26)
            for a in range(34):
                x=reflect(a,sign)
                h=42-round(16*(a/31.)**1.28)
                for k in (-1,0,1):
                    setb(x,h+k,z,iron if k==0 else black)
                    if a in (4,12,18,24,28,30):setb(x,h+k,z,trim)
                for j in (-1,1):
                    setb(x,h,z+j,trim if a%6==0 else rivets)
                    if a%6==2: setb(x,h-1,z+j,copper)
                if a<25:
                    setb(x,h-2,z,green if a%6!=1 else casing)
                if a>=18:
                    h2=h-2-round(((a-18)/13)**2*10)
                    plumb(x,h2,h-2,z,rib if a%3==0 else bricks)
                    setb(x,h2-1,z,iron)
                    setb(x,h2-2,z,copper if a%3 else bronze)
            lamp(reflect(25,sign),z,9 if abs(z)<30 else 12,24,abs(z)>15)
            lamp(reflect(23,sign),z,17,27,True)
            if abs(z)>=30:lamp(reflect(12,sign),z,22,36,False)
        cub(-2,40,z,1,41,z,trim)
    # The two engine galleries, linked by a horizontal drive and braced flues.
    for s in (-1,1):
        for z in range(-36,36):
            for h in (6,13,20,26):
                x=reflect(31,s)
                cub(x,h,z,reflect(34,s),h,z,iron if h==6 else black)
                setb(x,h,z,trim if z%5==2 else copper)
                if h in (13,20):setb(x,h+1,z,fence)
        for z in (-26,-16,-6,5,15,25):
            for dz in range(-3,4):
                x=reflect(34,s)
                plumb(x,7,25,z+dz,blueglass if abs(dz)==2 else goldglass if abs(dz)<2 else iron)
                if abs(dz)==2:
                    plumb(reflect(33,s),7,24,z+dz,chain)
            for j,d in enumerate((-2,0,2)):
                x=reflect(32 if j==1 else 33,s)
                h=(14,23,17)[j]
                plumb(x,2,h,z+d,green if j!=1 else copper)
                for k in (3,7,11,15,19,h):
                    if k<=h:setb(x,k,z+d,trim if j==1 else iron)
                setb(x,h+1,z+d,amber)
            for k in (4,17,24):
                x=reflect(30,s)
                m='create:large_cogwheel[axis=x]'
                setb(x,k,z,m)
                setb(reflect(31,s),k,z,'create:shaft[axis=x]')
                setb(reflect(32,s),k,z,casing)
                if k==17:
                    setb(x,k-2,z+2,m)
                    setb(reflect(31,s),k-2,z+2,'create:shaft[axis=x]')
                    setb(reflect(32,s),k-2,z+2,casing)
            for i in (-1,1):
                for y in range(8,13):
                    setb(reflect(31,s),y,z+i*(y-8)//2,trim if y==11 else rivets)
            for z0 in (z-1,z+1):
                lamp(reflect(28,s),z0,4,13)
                setb(reflect(28,s),13,z0,trim)
                cub(reflect(28,s),13,z0,reflect(31,s),13,z0,iron)
        # North/south pairs of blind lancets with a fluted pipe organ.
        for face in (-1,1):
            for a in (10,19,27):
                x=reflect(a,s)
                z=reflect(35,face)
                pier(x,z,24 if a>20 else 28)
            for a in (6,14,23,31):
                for b in (-2,-1,0,1,2):
                    x=reflect(a+b,s)
                    z=reflect(37,face)
                    h=21+(a%4)*2-abs(b)*3
                    for y in range(2,h+2):
                        if y in (3,9,16,h):m=iron
                        elif b==0:m=amber
                        else:m=copper if b%2 else green
                        setb(x,y,z,m)
                        if b==0:setb(x,y,reflect(36,face),goldglass if y%5 else trim)
                x=reflect(a,s)
                plumb(x,4,29,reflect(32,face),chain)
                lamp(x,reflect(32,face),5,26,True)
    # Landing arch with an open, traversable doorway.
    for i in (-1,1):
        x=reflect(6,i)
        pier(x,35,16)
        for d in range(7):
            x=reflect(d,i);h=16-d if d<5 else 11
            cub(x,h,36,x,h+3,39,black)
            setb(x,h,35,trim)
            setb(x,h+2,35,green)
            if d in (2,4):setb(x,h+1,35,amber)
    for a in range(-9,9):
        x=a
        h=23-round(abs(x+.5)*.8)
        cub(x,h,35,x,h+1,38,iron)
        setb(x,h,34,copper)
        if abs(a+.5)<1:plumb(x,16,h,35,trim)
    # A caged descending counterweight over the entry.
    for k in (-1,1):
        for d in (1,3):
            x=reflect(d,k)
            plumb(x,19,39,33,chain)
            setb(x,38,33,iron)
        for d in range(4):
            x=reflect(d,k)
            for h in range(17+d,26-d):
                setb(x,h,33,amber if d<2 else jade)
                if d==0 or h in (17+d,25-d):setb(x,h,32,trim)
                else:setb(x,h,32,blueglass if d>=2 else goldglass)
bronze='waxed_cut_copper'

def rose():
    # A two-block central meridian keeps the horizontal axis exactly on the
    # centreline of the chessboard. The moving escapement runs in front of it.
    for x in range(-19,19):
        for y in range(1,38):
            dx,dy=x+.5,y-17.5
            r=hypot(dx,dy)
            angle=atan2(dy,dx)
            tooth=cos(24*angle)>-.1
            ray=cos(12*angle)
            if r>15.9+(1.8 if tooth else 0):continue
            for z in range(-36,-32):
                setb(x,y,z,iron if r>13 else ink)
            if r>=15.85:
                setb(x,y,-32,rivets);setb(x,y,-31,trim if r>17 else iron)
            elif r>14.45:
                setb(x,y,-32,obs);setb(x,y,-31,copper if ray>.48 else rivets)
            elif r>13.65:
                setb(x,y,-32,amber);setb(x,y,-31,brass if tooth else goldglass)
            elif r>12.55:
                setb(x,y,-32,green);setb(x,y,-31,trim if ray>.65 else green)
            elif r>11.45:
                setb(x,y,-32,iron if tooth else amber)
                setb(x,y,-31,trim if tooth else goldglass)
            elif r>10.55:
                setb(x,y,-32,amber);setb(x,y,-31,goldglass)
            elif r>8.3:
                setb(x,y,-32,obs)
                setb(x,y,-31,black if ray<.25 else iron if ray<.79 else trim)
            elif r>7.5:
                setb(x,y,-32,jade);setb(x,y,-31,blueglass)
            elif r>6.35:
                setb(x,y,-32,rivets);setb(x,y,-31,trim if tooth else green)
            else:
                setb(x,y,-32,ink)
                if abs(dy)+.57*abs(dx)<3.54:
                    setb(x,y,-32,amber)
                    setb(x,y,-31,ink if abs(dx)<1 and abs(dy)<2.7 else dawn if abs(dx)<2 else goldglass)
                else:setb(x,y,-31,brass if abs(dy)+.57*abs(dx)<4.4 else ink)
    for s in (-1,1):
        for a in range(19):
            x=reflect(a,s)
            # Half-step pedestal. The boss stands in front of it, clear of the stairway.
            for z in range(-32,-26):
                h=max(1,(-z-26))
                if a<9 or a<14 and h<=3:
                    plumb(x,0,h-1,z,black)
                    setb(x,h,z,trim if a in (2,7,10) else 'polished_blackstone_brick_stairs[facing=north]')
            if a in (6,12,17):
                z=-28 if a!=6 else -29
                shell(x,0,z,1,3,1,iron)
                shell(x,3,z,1,1,1,trim)
                post(x,z,5 if a!=17 else 7,a==6)
            if a in (3,10,16):
                plumb(x,28,38,-30,chain)
                setb(x,38,-30,trim)
        # Hanging paired plumb weights turned into warm furnace organ pipes.
        for i in range(6):
            a=19+i*2;x=reflect(a,s)
            h=10+round(11*sin((i+1)*pi/7))
            z=-30-i%2
            for k in range(1,h+1):
                m=copper if i%2==0 else green
                if k%6==0:m=trim
                setb(x,k,z,m)
                setb(x,k,z+1,amber if k in (3,h-2,h-1) else iron if k%5==1 else m)
            setb(x,h+1,z,trim)
            plumb(x,h+2,29,z,chain)
            setb(x,30,z,iron)
            setb(x,h+1,z+1,'create:large_cogwheel[axis=z]')
        # Steam valves and opposing teeth frame the fixed outer ring.
        for y in (6,17,28):
            x=reflect(15 if y==17 else 13,s)
            setb(x,y,-29,'create:large_cogwheel[axis=z]')
            setb(x,y,-30,'create:shaft[axis=z]')
            setb(x,y,-31,casing)
            setb(x,y,-28,'create:shaft[axis=z]')
        for a in (7,16,24):
            x=reflect(a,s)
            for y in (3,9,15,21,27,33):
                for i in range(3):
                    setb(x,y,-38,amber if i==1 else iron)
                    setb(x,y,-37,trim)

def crypts():
    """Paired ossuaries, chapels and crown vaults down two candlelit aisles.
    No data-bearing containers in the player schematic. SunkenCourt fills
    each of these six chests only during worldgen or /sgcourt build.
    """
    ns='sinistergears:'
    plate=ns+'riveted_plate'
    patina=ns+'verdigris_plate'
    column=ns+'fluted_column[axis=y]'
    pipe=ns+'flanged_pipe[axis=y]'
    candle='candle[candles=3,lit=true]'
    candle2='black_candle[candles=2,lit=true]'
    slab='polished_blackstone_brick_slab[type=bottom]'
    for sign in (-1,1):
        face='east' if sign<0 else 'west'
        emblem=ns+'gear_relief[facing='+face+']'
        glass=blueglass if sign<0 else goldglass
        glow=ns+('vigil_lamp' if sign<0 else 'ember_lamp')
        tile=patina if sign<0 else bronze
        runner='cyan_terracotta' if sign<0 else 'red_nether_bricks'
        def x(d):return reflect(d,sign)
        def put(d,y,z,b):setb(x(d),y,z,b)
        def fill(d,y,z,D,Y,Z,b):cub(x(d),y,z,x(D),Y,Z,b)
        def column_at(d,z,h):
            for y in range(1,h+1):
                put(d,y,z,cap if y in (1,h) else plate if y in (2,h-1) else column)

        # Mortuary gallery. Low vaults make the central chamber feel taller.
        for z in range(-33,34):
            for d in range(36,52):
                edge=d==51 or abs(z)==33
                divider=d==40 or (d>40 and abs(z) in (11,32))
                h=7 if d<=40 else 13-min(4,abs(d-46)*3//4)
                put(d,-1,z,bricks)
                put(d,0,z,trim if d in (36,39,40) else runner if d in (37,38) else black)
                put(d,h,z,iron if d in (40,46) or z%5==0 else wall)
                if edge or divider:
                    for y in range(1,h):put(d,y,z,trim if y in (1,6) else mask if y==3 and z%4==0 else bricks)
                if d>40 and not edge:
                    # Deep springers close the steps of the ribbed roof.
                    put(d,h-1,z,cap if z%5==0 else black)
                if d<=40 and z%5==0:put(d,6,z,trim)
            if z%5==0:
                column_at(36,z,5)
                put(36,3,z,glow)
                put(39,5,z,slab)
            if z%10==0:lamp(x(38),z,4,6,sign<0)
        for z in (-32,32):
            for d in (36,39):
                column_at(d,z,6)
                put(d,3,z,glow)
            for d in (37,38):
                put(d,1,z,cap)
                put(d,2,z,candle)

        # Doorways bridge the slag gutters at two existing rail bays.
        # Raise the crank and rehang both ward lamps clear of the arch.
        for door in (-16,15):
            for d in range(25,37):
                for off in range(-1,2):
                    fill(d,1,door+off,d,4,door+off,None)
                    put(d,0,door+off,runner if off==0 else trim)
                    put(d,-1,door+off,bricks)
                if d>=30:
                    put(d,5,door,plate if d in (30,35) else black)
                    for off in (-1,1):put(d,5,door+off,trim)
            for off in (-2,2):
                z=door+off
                for d in (25,34,36):
                    column_at(d,z,4 if d==25 else 6)
                    put(d,3,z,glow)
                put(25,5,z,'goety:blackstone_soul_brazier[lit=true]')
                put(34,2,z,emblem)
                put(34,4,z,tile)
            for off in (-1,1):lamp(x(28),door+off,6,13,sign<0)
            put(30,5,door,'create:large_cogwheel[axis=x]')
            put(31,5,door,'create:shaft[axis=x]')
            put(32,5,door,casing)
            # A matching pair of high mourning cloths, brass lozenge over
            # a bone white stripe. These flank rather than obscure the gears.
            for side in (-1,1):
                centre=door+4*side
                for off in (-1,0,1):
                    z=centre+off
                    put(26,19,z,trim)
                    for y in range(8+abs(off),19):
                        cut=abs(y-15)+abs(off)*2
                        colour=('yellow_terracotta' if cut==2 or y==18 else
                                'bone_block' if off==0 and 10<=y<=12 else
                                'black_terracotta' if off else runner)
                        put(26,y,z,colour)
                    fill(26,20,z,26,22,z,chain)
                    fill(26,23,z,30,23,z,plate)
            # An unobstructed line through the centre of the passage.
            fill(36,1,door-1,36,4,door+1,None)

        for centre in (-22,0,22):
            # Inner arch and axial path to the offering chest.
            for off in range(-2,3):
                z=centre+off
                for d in range(39,51):
                    put(d,0,z,runner if abs(off)<2 else trim if d%2 else plate)
                h=6-abs(off)
                if abs(off)<2:
                    fill(40,1,z,40,h-1,z,None)
                    put(40,h,z,trim)
                else:
                    column_at(40,z,5)
                    put(40,3,z,glow)
                    put(40,4,z,emblem)
            put(40,6,centre,mask)
            for off in (-9,-3,3,9):
                z=centre+off
                for d in (41,50):
                    column_at(d,z,8)
                    put(d,4,z,glow)
                for d in range(41,51):
                    h=11-min(4,abs(d-46)*3//4)
                    put(d,h-1,z,trim)
                    put(d,h,z,plate)
                if abs(off)==3:
                    lamp(x(46),z,6,12,sign<0)
            # The sealed end is marked by a tall brass and glass lancet.
            for off in range(-2,3):
                z=centre+off
                h=9-abs(off)*2
                fill(50,1,z,50,h,z,black)
                for y in range(2,h):
                    inlay=abs(off)+abs(y-5)
                    put(50,y,z,trim if inlay==2 else glass if inlay<2 else tile)
                    put(51,y,z,glow if inlay<2 else bricks)
                put(50,h,z,trim)
                if abs(off)==2:
                    put(49,1,z,cap)
                    put(49,2,z,candle)
            put(50,5,centre,emblem)
            put(49,1,centre,mask)
            put(49,2,centre,candle2)
            put(48,1,centre,'chest[facing='+face+',type=single]')
            for side in (-1,1):
                def row(n):return centre+side*n
                # Bone niches, sealed with old bars and blackstone mullions.
                for d in range(42,50):
                    for y in range(1,7):
                        put(d,y,row(10),plate if y in (1,4) else bricks)
                    if d in (42,49,45,46):
                        column_at(d,row(9),7)
                        put(d,3,row(9),mask)
                    else:
                        for y in (2,3,5,6):
                            put(d,y,row(10),'bone_block[axis=z]' if (d+y)%3 else mask)
                            put(d,y,row(9),fence)
                        for y in (1,4):put(d,y,row(9),trim)
                if centre<0:
                    # An alabaster recumbent effigy on each dark catafalque.
                    fill(43,1,row(5),48,1,row(7),black)
                    for d in range(43,49):
                        put(d,2,row(6),ivory if d<48 else mask)
                        for off in (5,7):
                            put(d,2,row(off),slab if 43<d<48 else tile)
                    put(47,3,row(6),'smooth_quartz_slab[type=bottom]')
                    put(45,3,row(6),'waxed_cut_copper_slab[type=bottom]')
                    for off in (5,7):
                        put(43,3,row(off),candle)
                        put(48,3,row(off),candle2)
                    for d in (43,48):
                        fill(d,5,row(6),d,11,row(6),chain)
                        put(d,4,row(6),'soul_lantern[hanging=true]')
                elif centre==0:
                    # Pipe organ and two pairs of kneelers under a stopped
                    # escapement. Keep a direct path between the inner piers.
                    for off in range(4,9):
                        h=8-abs(off-6)*2
                        fill(49,1,row(off),49,h,row(off),pipe if off%2 else tile)
                        put(49,h,row(off),glow)
                        put(49,2,row(off),trim)
                    put(48,5,row(6),'create:large_cogwheel[axis=x]')
                    put(49,5,row(6),'create:shaft[axis=x]')
                    put(50,5,row(6),casing)
                    for d in (43,46):
                        fill(d,1,row(4),d,1,row(7),'dark_oak_stairs[facing='+face+']')
                        put(d,1,row(8),cap)
                        put(d,2,row(8),candle)
                else:
                    # Narrow, iron-bound rows of horizontal burial drawers.
                    for d in (42,45,48):
                        for off in range(5,9):
                            put(d,1,row(off),plate)
                            put(d,2,row(off),bricks if off!=5 else mask)
                            put(d,3,row(off),slab if off%2==0 else tile)
                        put(d,4,row(5),candle)
                        put(d,4,row(7),'skeleton_skull[rotation='+str(0 if side<0 else 8)+']')
                    fill(49,1,row(6),49,4,row(6),pipe)
                    put(49,5,row(6),glow)

def state(name):
    short,_,props=name.partition('[')
    out={'Name':short}
    if props:out['Properties']=dict(k.split('=') for k in props.rstrip(']').split(','))
    return out

def validate():
    assert sum(m in sockets for m in blocks.values())==64
    for i in range(8):
        for j in range(8):
            x,z=5*i-18,17-5*j
            assert blocks[x,0,z]==sockets[(i+j)&1],(x,z)
    assert blocks[-1,0,22]==blocks[0,0,22]==heart
    # Flat, three-block clearance throughout both crypts. A complete flood
    # from the southern landing must reach every sentry and offering chest.
    free={(x,z) for x,y,z in blocks if y==0 and all((x,k,z) not in blocks for k in (1,2,3))}
    visited={(0,24)}
    queue=[(0,24)]
    for x,z in queue:
        for q in ((x+1,z),(x-1,z),(x,z+1),(x,z-1)):
            if q in free and q not in visited:
                visited.add(q)
                queue.append(q)
    assert sum(m.startswith('minecraft:chest[') for m in blocks.values())==6
    for s in (-1,1):
        for z in (-22,0,22):
            assert blocks[reflect(48,s),1,z].startswith('minecraft:chest[')
            assert (reflect(48,s),2,z) not in blocks
            for d,off in ((43,-2),(43,2),(47,0)):
                assert (reflect(d,s),z+off) in visited,('crypt',d,s,z,off)
        for z in (-16,15):
            for d in range(25,38):
                for off in (-1,0,1):
                    assert (reflect(d,s),z+off) in visited,('door',d,s,z,off)
    for x in range(-25,25):
        for z in range(-25,25):
            assert (x,0,z) in blocks
            for y in range(1,9):assert (x,y,z) not in blocks,(x,y,z)
    # Both the projection centre and four corners of each square can see the
    # camera from their feet and from the tallest piece's crown.
    for ex,ey,ez in ((0,33,12),(0,34,8),(0,34,1)):
        for i in range(9):
            for j in range(9):
                for py in (1,5):
                    for step in range(101):
                        t=step/100
                        v=tuple(int((a*(1-t)+b*t)//1) for a,b in zip((ex,ey,ez),(i*5-20,py,j*5-20)))
                        assert v not in blocks,('camera',v)
    # 3-wide access route from the door to the white deployment pad.
    for x in range(-1,2):
        for z in range(22,40):
            y=min(5,max(0,(z-26)//2))
            assert (x,y,z) in blocks and all((x,k,z) not in blocks for k in (y+1,y+2,y+3)),('access',x,y,z)
    for (x,y,z),name in blocks.items():
        n=name.split('[')[0]
        if n.startswith('create:large_cogwheel'):
            axis=name.split('=')[1][0]
            for a in [-1,0,1]:
                for b in [-1,0,1]:
                    if not a and not b:continue
                    p=(x+a,y+b,z) if axis=='z' else (x,y+b,z+a)
                    assert not blocks.get(p,'').startswith('create:large_cogwheel'),p
        if n in ('minecraft:lantern','minecraft:soul_lantern'):
            assert (x,y+1 if 'hanging' in name else y-1,z) in blocks,('lantern',x,y,z)
        assert not name.endswith(':air')
    print('Verified board, royal path, cameras, 4 doorways, 6 reachable chests and all 16 possible guard positions.')
def payload(subset):
    palette=sorted(set(subset.values()))
    ids={b:i for i,b in enumerate(palette)}
    low=[min(p[i] for p in subset) for i in range(3)]
    sz=[max(p[i] for p in subset)+1-low[i] for i in range(3)]
    cells=[]
    for p,b in sorted(subset.items(),key=lambda m:(m[0][1],m[0][2],m[0][0])):
        pos=[v-l for v,l in zip(p,low)]
        cells.append(dict(state=ids[b],pos=pos))
    tree={'size':sz,'DataVersion':3465,'palette':[state(b) for b in palette],'blocks':cells,'entities':[]}
    raw=b'\x0a\0\0'+tag(tree)[1]
    return gzip.compress(raw,compresslevel=9,mtime=0),sz
def output():
    (DATA/'structures').mkdir(exist_ok=True,parents=True)
    SC.mkdir(exist_ok=True)
    for key,part in [('sunken_court',blocks),('foundry_board',{p:b for p,b in blocks.items() if p[1]==0 and max(abs(p[0]+.5),abs(p[2]+.5))<25})]:
        bb,sz=payload(part)
        print(key,sz,len(part),'placements',len(bb),'bytes')
        if key=='sunken_court':assert tuple(sz)==SZ
        (DATA/'structures'/(key+'.nbt')).write_bytes(bb)
        (SC/('sg_'+key+'.nbt')).write_bytes(bb)
        count=Counter(b.split('[')[0] for b in part.values())
        csv='block,count\n'+''.join(f'{k},{v}\n' for k,v in sorted(count.items()))
        (SC/('sg_'+key+'.csv')).write_text(csv,'utf8')
    # Manifest shared by the client implementation and the QA rig.
    print(Counter(m.partition(':')[0] for m in blocks.values()))

def seals():
    # Original 16 px inlays for the two centre studs. Keep the studs nearly
    # the colour of the floor. Their shared geometry is readable at grazing angles.
    for t,name in enumerate(sockets):
        short=name.split(':')[-1]
        colors=['11161b 20272a 31393a 434d4c 676658','aa9281 bdaea2 d5c7ba e1d7ca f1e8d8'][t].split()
        c=['#'+v for v in colors]
        im=Image.new('RGBA',(16,16));d=ImageDraw.Draw(im)
        for y in range(16):
            for x in range(16):
                r=max(abs(x-7.5),abs(y-7.5))
                noise=(x*53+y*11+x*y*3)%23
                j=1 if r>7 else 2+(noise in (1,3,11))-(noise in (5,8,14))
                if r==6.5 and x+y<16:j=3
                d.point((x,y),fill=c[j])
        for r,v in [(6,c[1]),(5,c[3]),(4,'#a97a40'),(3,c[0]),(2,c[1])]:
            d.polygon([(7,7-r),(8,7-r),(8+r,7),(8+r,8),(8,8+r),(7,8+r),(7-r,8),(7-r,7)],fill=v)
        for x in (2,13):
            for y in (2,13):d.point((x,y),fill='#b08755')
        d.rectangle((7,7,8,8),fill='#ffe3a1' if t else '#7ae8d2')
        im.save(A/('textures/block/'+short+'.png'))
        def dump(file,tree):
            file.parent.mkdir(exist_ok=True,parents=True)
            file.write_text(json.dumps(tree,indent=2,ensure_ascii=False)+'\n','utf8')
        mat='sinistergears:block/'+short
        dump(A/('models/block/'+short+'.json'),{'parent':'minecraft:block/cube_all','textures':{'all':mat}})
        dump(A/('models/item/'+short+'.json'),{'parent':mat})
        dump(A/('blockstates/'+short+'.json'),{'variants':{'':{'model':mat}}})
        loot=DATA/'loot_tables/blocks'
        (loot/(short+'.json')).write_text((loot/'hexed_casing.json').read_text('utf8').replace('hexed_casing',short),'utf8')
        recipe={'type':'minecraft:crafting_shaped','pattern':[' X ','XOX',' X '],
            'key':{'X':{'item':ivory if t else dark},'O':{'item':'minecraft:glowstone_dust'}},
            'result':{'item':name,'count':4}}
        dump(DATA/('recipes/'+short+'.json'),recipe)
    path=RES/'data/minecraft/tags/blocks/mineable/pickaxe.json'
    data=json.loads(path.read_text('utf8'))
    data['values']=list(dict.fromkeys(data['values']+list(sockets)))
    dump(path,data)

def chased_metal():
    # Keep every position, including the board, sight lines and deployment
    # paths. Only trade full, opaque blocks at the perimeter for other cubes.
    ns='sinistergears:'
    for pos,m in blocks.items():
        x,y,z=pos
        a,c=int(abs(x+.5)),int(abs(z+.5))
        if max(a,c)<25 or y<1:continue
        side='south' if z<-27 and a<24 else 'north' if z>=27 and a<24 else 'west' if x>=0 else 'east'
        if m=='minecraft:'+amber and (y<28 or a==0):
            blocks[pos]=ns+'ember_lamp'
        elif m=='minecraft:'+jade:blocks[pos]=ns+'vigil_lamp'
        elif m==pillar and 6<y<27:blocks[pos]=ns+'fluted_column[axis=y]'
        elif m==rivets and a>=25:blocks[pos]=ns+'riveted_plate'
        elif m==casing and y in (7,14,21):
            blocks[pos]=ns+('pressure_dial' if y==7 else 'gear_relief')+'[facing='+side+']'
        elif m==iron and y in (6,13,20) and a>=30:blocks[pos]=ns+'flanged_pipe[axis=z]'
        elif m==iron and y>=28 and a%7==0:blocks[pos]=ns+'riveted_plate'
        elif m==green and z==-31 and 2<y<34:blocks[pos]=ns+'verdigris_plate'
        elif m==iron and z==-31 and (a%3==0 or y%4==0):blocks[pos]=ns+'riveted_plate'
        elif m==obs and a==35 and 6<y<26:blocks[pos]=ns+'soot_vent'
        elif m==trim and y==6 and 25<=a<=32:blocks[pos]=ns+'gear_relief[facing='+side+']'

def build():
    blocks.clear()
    board(); vault(); rose(); chased_metal(); crypts()
    validate()
    return blocks
if __name__=='__main__':
    build();output();seals()
