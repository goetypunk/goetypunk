"""Abandoned boiler yard, 25 × 22 × 21 with the loading gate south.

The large flywheel marks the entrance. Follow the cold water main west,
then climb onto the gallery behind the fire drum to reach the parts bin.
Both stacks, the chain hoist and the sheared steam main are passive builds.
"""


def build(s):
    put, box = s.put, s.box
    dark, iron = 'polished_blackstone', 'create:industrial_iron_block'
    soot, slate = 'cobbled_deepslate', 'deepslate_tiles'
    rust, oxide = 'red_terracotta', 'brown_terracotta'
    copper = 'create:waxed_copper_tiles'
    teal = 'create:waxed_weathered_copper_shingles'
    wall, top = 'polished_blackstone_brick_wall', 'deepslate_tile_slab[type=top]'
    rail = 'iron_bars'
    plate, patina = 'sinistergears:riveted_plate', 'sinistergears:verdigris_plate'
    vent, stripe = 'sinistergears:soot_vent', 'sinistergears:warning_plate'
    amber, cold = 'sinistergears:ember_lamp', 'sinistergears:vigil_lamp'
    px, py, pz = ('sinistergears:flanged_pipe[axis='+axis+']' for axis in 'xyz')
    bx, column, bz = ('sinistergears:fluted_column[axis='+axis+']' for axis in 'xyz')

    def dial(face='south'):
        return 'sinistergears:pressure_dial[facing='+face+']'

    def gear(face='south'):
        return 'sinistergears:gear_relief[facing='+face+']'

    masonry = ('bricks', 'bricks', 'packed_mud', 'red_terracotta', 'bricks', 'mud_bricks',
               'bricks', 'brown_terracotta', 'bricks', 'granite', 'bricks')
    ashlar = ('deepslate_bricks', 'cracked_deepslate_bricks', soot, 'deepslate_bricks',
              'tuff', 'andesite', 'deepslate_bricks')

    def stain(x,y,z):
        return x*41 + y*79 + z*53 + x*z*7 + y*y*13 + (x+y+2*z)%5*19

    def brick(x,y,z):
        palette = ashlar if y < 2 else masonry
        return palette[stain(x,y,z) % len(palette)]

    def course(cx,cz,y,r,block=None):
        """One octagonal stack course, with the flue left hollow."""
        for dx in range(-r,r+1):
            for dz in range(-r,r+1):
                if max(abs(dx),abs(dz)) != r or (r>1 and abs(dx)==abs(dz)):
                    continue
                x,z=cx+dx,cz+dz
                put(x,y,z,block or brick(x,y,z))

    # Ground slab, pitted traffic lanes and a strip drain under the eastern seam.
    for x in range(25):
        for z in range(21):
            edge=min(x,24-x,z,20-z)
            n=stain(x,0,z)
            if edge<=1 and n%5<3:
                block=('coarse_dirt','rooted_dirt','tuff','mossy_cobblestone')[n%4]
            elif x in (3,8,16,21) or z in (4,12,18):
                block=dark if n%4 else 'cracked_polished_blackstone_bricks'
            elif z>=12 and 9<=x<=15:
                block=('andesite','tuff','polished_andesite','stone_bricks')[n%4]
            else:
                block=ashlar[n%len(ashlar)]
            put(x,0,z,block)
    for x in (9,15):
        for z in range(13,20):
            put(x,0,z,stripe if z in (14,18) else plate if z%2 else dark)
    box(22,0,9,22,0,16,vent)
    box(11,0,18,13,0,18,vent)

    # Recessed north wall and eroded side bays. Daylight enters through
    # a blown-out central window and the shells of three furnace bays.
    for x in range(3,22):
        for y in range(1,9):
            if (9<=x<=14 and 3<=y<=5) or (11<=x<=13 and y>=7):
                continue
            put(x,y,4,brick(x,y,4))
    for x in (3,21):
        for z in range(5,18):
            h=(7,8,7,5,4,3,2,2,6,8,8,8,7)[z-5] if x==3 else (7,6,3,1,1,0,1,2,5,4,2,1,3)[z-5]
            for y in range(1,h+1):
                if z%6 in (1,2,3) and 3<=y<=6:
                    if stain(x,y,z)%7<4:
                        put(x,y,z,'gray_stained_glass' if y>3 else rail)
                    continue
                put(x,y,z,brick(x,y,z))

    # Four portal frames. The snapped eastern tie over bay three still
    # carries the hoist. The master chain and a broken chain hang separately.
    for z in (5,9,13,18):
        for x,d in ((3,1),(21,-1)):
            height=4 if x==21 and z==13 else 9
            box(x,1,z,x,height,z,column)
            put(x,1,z,'goety:crypt_plinth')
            for y in (2,6,9):
                if y<=height:
                    put(x,y,z,plate if y==6 else dark)
            if height>=9:
                for i in range(1,4):
                    put(x+d*i,5+i,z,dark if i==1 else wall)
                    put(x+d*i,6+i,z,wall if i<3 else plate)
        box(3,9,z,13 if z==13 else 21,9,z,bx)
        if z==13:
            box(10,9,z,12,9,z,plate)
            put(13,9,z,stripe)
            put(12,9,z,gear())
            box(12,7,z,12,8,z,'chain')
            put(11,7,z,'chain[axis=x]')
        else:
            for x in (7,12,17):
                put(x,9,z,iron)
                put(x,10,z,wall)
            box(12,11,z,12,13,z,'chain')
            for dx in (1,2,3):
                for sign in (-1,1):
                    put(12+sign*dx,13-dx,z,wall)
                    put(12+sign*dx,14-dx,z,wall)
    for x in (3,21):
        box(x,9,4,x,9,18,bz)
    box(12,14,4,12,14,18,bz)
    put(13,14,13,iron)  # Fishplate between the ridge and the broken rafter.

    # Split standing-seam roof, peeled down to the iron ribs on the east.
    # An offset bank of four clerestory vents survives on the western pitch.
    for z in range(4,19):
        for x in range(2,23):
            dx=abs(x-12)
            y=15-(dx+1)//2
            n=stain(x,y,z)
            if z in (5,9,13,18) and (z!=13 or x<15):
                put(x,y-1,z,bx if dx else plate)
            breach=(x-(14 if z<13 else 16))**2+(z-12)**2
            if (z not in (4,18) and (breach<22+n%10 or
                    (x>=19 and 7<=z<=15) or (x<8 and z in (10,11) and x+z<17))):
                continue
            if x in (2,22,12):
                roof=slate if n%3 else 'cracked_deepslate_tiles'
            elif x in (5,6,18,19) or z in (6,15,16):
                roof=teal if n%5 else patina
            elif z in (5,9,13,18):
                roof=dark
            else:
                roof=slate if n%4 else 'cracked_deepslate_tiles'
            put(x,y,z,roof)
    for z in (4,18):
        for x in range(4,21):
            for y in range(10,15-(abs(x-12)+1)//2):
                if z==4 and (x+y)%5==0:
                    continue
                if x in (6,7,17,18) and y in (10,11):
                    put(x,y,z,vent)
                else:
                    put(x,y,z,brick(x,y,z))
    for z in range(6,12):
        put(8,14,z,vent if z in (7,8,9,10) else plate)
        put(8,15,z,'deepslate_tile_slab' if z<11 else patina)
        put(9,14,z,teal)
    box(8,13,6,8,13,11,slate)

    # Front elevation. Deep piers and a recessed iron arch frame the
    # loading gate. The small east door has lost half its lintel.
    for x in range(3,22):
        d=abs(x-12)
        for y in range(1,9):
            if d<=3 and y<=(6 if d<2 else 5 if d==2 else 4):
                continue
            if x>=18 and y<=min(6,23-x):
                continue
            if 5<=x<=7 and 3<=y<=6:
                if x==6 or y==6:
                    put(x,y,18,rail)
                elif (y+x)%3:
                    put(x,y,18,'gray_stained_glass')
                continue
            put(x,y,18,brick(x,y,18))
    for x in (4,8,16,20):
        h=4 if x==20 else 9
        box(x,1,19,x,h,19,column)
        put(x,1,19,dark)
        put(x,h,19,plate)
        put(x,2,19,stripe if x in (8,16) else iron)
    for x in range(8,17):
        d=abs(x-12)
        y=7 if d<=1 else 6 if d==2 else 5 if d==3 else 4
        put(x,y,18,dark)
        put(x,y,19,iron if d in (0,4) else dark)
        if d<4:
            put(x,y+1,19,'polished_blackstone_bricks')
    box(4,8,19,18,8,19,bx)
    box(4,7,19,8,7,19,px)
    box(16,7,19,18,7,19,px)
    for x in (8,16):
        put(x,7,19,plate)
        put(x,7,20,bz)
        put(x,6,20,'chain')
        put(x,5,20,amber)
    box(5,2,19,7,2,19,vent)
    box(5,2,20,7,2,20,top)
    put(12,7,19,dial())
    for x in (9,15):
        put(x,6,19,plate)
        put(x,5,19,vent)

    # Seven-block flywheel, recessed black annulus, copper rim and raised
    # bosses. The lower-right quadrant has sheared away with part of a spoke.
    for u in range(-3,4):
        for v in range(-3,4):
            x,y=12+u,11+v
            a,b=abs(u),abs(v)
            if a+b>4:
                continue
            rim=max(a,b)==3 or a+b==4
            if rim and (u,v) in ((3,-1),(2,-2),(1,-3)):
                put(x,y,19,soot)
                continue
            put(x,y,19,(patina if u<0 and v<=0 else copper) if rim else dark)
            if a+b==0:
                put(x,y,20,gear())
            elif not a or not b:
                put(x,y,20,iron if rim else px if u else py)
            elif a+b==4 and a==b:
                put(x,y,20,plate)
    for x in (8,16):
        box(x,9,19,x,11,19,py)
        put(x,11,19,patina)
        put(x,9,19,gear())
    for x in (6,18):
        put(x,9,19,vent)

    # Round fire tube drum. A two-layer hatch (iron grille / smoky glass)
    # protects the amber inspection lights. The pressure drum is cold.
    for z in range(7,12):
        for dx in range(-3,4):
            for dy in range(-3,4):
                if abs(dx)+abs(dy)>4:
                    continue
                edge=max(abs(dx),abs(dy))==3 or abs(dx)+abs(dy)==4
                if edge:
                    m=(dark if z in (7,10) else
                       plate if z==11 and abs(dx)==2 else
                       patina if z in (8,9) and dx<0 else
                       oxide if dy<0 else rust)
                elif z in (7,11):
                    m='polished_blackstone_bricks'
                else:
                    continue
                put(12+dx,4+dy,z,m)
    for x in (10,14):
        box(x,1,7,x,2,11,slate)
        put(x,1,12,'polished_blackstone_brick_stairs[facing=north]')
        box(x,2,12,x,5,12,column)
        put(x,4,12,gear() if x==10 else dial())
        put(x,5,12,plate)
    for x in (11,12,13):
        put(x,2,10,dark)
        put(x,3,10,amber if x!=12 else rust)
        put(x,3,11,'orange_stained_glass')
        put(x,4,11,'orange_stained_glass' if x==12 else 'brown_stained_glass')
        put(x,2,12,vent)
        put(x,3,12,rail)
        put(x,4,12,rail)
        put(x,5,12,top)
    put(12,6,12,'sinistergears:hexed_casing')
    put(12,7,9,plate)
    box(12,8,9,12,10,9,py)
    put(12,11,9,patina)
    box(12,11,6,12,11,8,pz)
    put(12,11,5,vent)
    for x in (8,16):
        # Paired boiler risers. The feed line has fractured on the east.
        box(x,1,11,x,5,11,py)
        put(x,1,11,iron)
        put(x,2,11,patina)
        put(x,3,11,dial())
        if x==8:
            put(8,5,11,plate)
            put(9,5,11,px)
        else:
            put(x,5,11,vent)
    box(8,4,8,9,4,8,px)
    box(7,1,8,7,4,8,py)
    put(7,4,8,patina)
    box(15,4,9,19,4,9,px)
    put(16,4,9,copper)
    box(19,1,9,19,4,9,py)
    put(19,4,9,patina)
    for x in (9,15):
        put(x,5,10,plate)

    # Northbound two-block staircase, cast-iron landings and an inspection
    # gallery. The intact route stays open beneath all tie-bars and braces.
    for x in (4,5):
        for step in range(1,7):
            z=16-step
            if step>1:
                put(x,step-1,z,dark)
            put(x,step,z,'polished_blackstone_brick_stairs[facing=north]')
        for y in (7,8):
            put(x,y,9,None)
    for x in range(4,21):
        for z in range(5,16):
            if not (z<=6 or (x<=6 and z<=9) or (x>=17 and z<16)):
                continue
            put(x,6,z,plate if z in (6,9,15) else 'dark_oak_planks')
            if z in (6,9,15):
                put(x,5,z,bx)
    for x,z in ((6,9),(8,6),(16,6),(17,11),(20,15)):
        box(x,1,z,x,5,z,column)
        put(x,5,z,plate)
    for x,z1,z2 in ((6,7,9),(17,8,11),(17,13,15)):
        box(x,7,z1,x,7,z2,rail)
    for x in (8,15):
        box(x,7,7,x+1,7,7,rail)
        box(x,6,7,x+1,6,7,bx)
    box(18,7,9,19,8,9,None)
    for x,z in ((6,10),(6,12),(6,14)):
        y=16-z
        box(x,1,z,x,y,z,column)
        put(x,y+1,z,wall)
    for x,z in ((6,6),(16,6),(17,15),(18,15)):
        put(x,6,z,stripe)
    put(6,7,9,cold)
    put(17,7,15,stripe)
    put(20,7,14,cold)
    # Lamps hang directly below solid trusses or a chain on their centreline.
    put(10,8,13,'chain')
    put(10,7,13,amber)
    put(17,8,9,amber)
    put(8,5,6,amber)
    put(16,5,6,amber)

    # Ruptured receiver under the eastern mezzanine. The gauge reads
    # through a missing section of its forward shell.
    for x in range(17,20):
        for z in range(12,15):
            if x==18 and z==13:
                continue
            for y in range(1,6):
                put(x,y,z,dark if y in (1,5) else (patina if x==17 else rust))
    box(17,2,14,18,3,14,None)
    put(18,4,14,dial())
    put(18,3,13,'cobweb')
    put(17,3,13,gear('west'))
    put(19,2,14,plate)

    # Sheared eastern steam main. The flanged mouths are hollow for
    # several blocks. A snapped hanger dangles above the break.
    for a,b,y in ((1,10,5),(14,18,3)):
        for z in range(a,b+1):
            end=z in (a,b)
            for dx in (-1,0,1):
                for dy in (-1,0,1):
                    if dx==0 and dy==0:
                        continue
                    m=(plate if abs(dx)==abs(dy) else (patina if dy else copper)) if end else (
                       dark if z in (5,8,16) else
                       pz if dx and not dy and z<10 else
                       'cyan_terracotta' if dy>=0 else oxide)
                    put(23+dx,y+dy,z,m)
        put(23,y,a+1,vent)
        put(23,y,b-2,vent)
    for z in (3,8):
        for x in (22,24):
            box(x,1,z,x,3,z,column)
            put(x,3,z,plate)
    for x in (22,23,24):
        for z in (14,16,18):
            put(x,1,z,soot)
    box(19,4,2,22,6,2,bx)
    put(24,5,5,dial('east'))
    put(24,3,16,gear('east'))
    box(21,9,12,23,9,12,bx)
    put(23,9,12,stripe)
    box(23,7,12,23,8,12,'chain')
    put(23,6,12,'chain[axis=x]')

    # Two kiln stacks. The taller stack lost its crown and part of the
    # pale refractory course. The shorter one retains its cast smoke hood.
    for y in range(1,21):
        course(5,2,y,2,dark if y in (1,7,12,18,20) else
               'light_gray_terracotta' if y in (15,16) else None)
        for dx in (-1,1):
            for dz in (-1,1):
                put(5+dx,y,2+dz,brick(5+dx,y,2+dz))
        if y in (2,7,12,18,20):
            for dx in (-2,2):
                for dz in (-2,2):
                    put(5+dx,y,2+dz,plate if y in (7,18) else dark)
        if y in (6,11,17,19):
            for x,z in ((3,2),(5,0),(7,2),(5,4)):
                put(x,y,z,vent if y==19 else oxide)
    for x,z in ((7,2),(7,3),(7,4),(6,4),(6,3)):
        put(x,20,z,None)
    put(7,19,3,None)
    for x,z in ((3,1),(3,2),(3,3),(4,0),(4,1),(5,0)):
        put(x,21,z,brick(x,21,z))
    for y in range(1,17):
        if y in (1,6,13,15):
            course(17,2,y,2,dark)
        course(17,2,y,1,dark if y in (5,10,15) else vent if y==14 else None)
        if y in (4,10,16):
            put(18,y,2,plate)
            put(16,y,2,plate)
    # Horizontal breeching and its receiver along the back of the yard.
    box(8,2,2,15,2,2,px)
    box(11,1,2,11,3,2,column)
    put(11,2,2,gear('north'))
    put(11,3,2,patina)
    box(11,3,3,11,3,4,pz)
    put(8,2,2,plate)
    put(14,2,2,plate)

    # West-side condenser, bypass loop, and two broken pressure outlets.
    for z in (6,13):
        box(1,1,z,1,5,z,py)
        box(1,1,z,2,1,z,dark)
        put(1,3,z,dial('west') if z==6 else gear('west'))
        put(1,5,z,patina)
        box(2,5,z,3,5,z,px)
    box(1,2,7,1,2,12,pz)
    put(1,2,7,plate)
    put(1,2,12,copper)
    box(2,3,7,2,5,8,vent)
    box(2,2,7,2,2,8,plate)
    box(2,6,7,2,6,8,patina)
    box(1,5,7,1,5,9,pz)
    put(1,5,12,pz)
    put(1,5,10,vent)
    put(2,7,16,gear('west'))
    put(2,6,16,plate)
    box(2,2,16,2,5,16,py)
    put(2,1,16,dark)

    # Clinker, roof fragments and abandoned loading skids. Keep the centre
    # aisle and stair landings clear for both players and the sentries.
    for x,z in ((7,16),(15,17),(15,16),(19,17),(21,13),(2,8),(2,7),(1,8),
                (2,17),(1,16),(2,15),(16,4),(7,14),(20,20),(6,20),(24,13)):
        put(x,1,z,soot if (x+z)%2 else 'deepslate_tile_slab')
    for x,z in ((10,17),(16,12),(13,15),(4,16),(20,7),(1,7),(2,18),(18,19),(24,11)):
        if (x,1,z) not in s.blocks:
            put(x,1,z,'moss_carpet')
    for x,y,z in ((3,5,10),(5,6,18),(20,7,5),(20,7,15),(16,8,18),(9,2,7)):
        put(x,y,z,'cobweb')
    s.loot(19,7,14)
    for x,z in ((8,13),(12,16),(16,10),(18,5)):
        s.guard(x,1,z)
