"""The Bellwether Mill. A split spindle inside a roofless clock tower."""
import math,random
def build(s):
    put,box=s.put,s.box
    rng=random.Random(1376)
    pick=rng.choice
    rock=['deepslate_bricks']*6+['cracked_deepslate_bricks']*2+['cobbled_deepslate']
    wall=['bricks']*6+['terracotta','granite','polished_granite','packed_mud']
    rib='polished_blackstone_bricks'
    fitting='sinistergears:'
    iron=fitting+'riveted_plate'
    column=fitting+'fluted_column[axis=y]'
    vent=fitting+'soot_vent'
    amber=fitting+'ember_lamp'
    crystal=fitting+'vigil_lamp'
    pipe=fitting+'flanged_pipe'
    gear=fitting+'gear_relief'
    enamel=fitting+'verdigris_plate'
    hazard=fitting+'warning_plate'
    dial=fitting+'pressure_dial'
    def front(side):
        return '[facing='+['south','west','north','east'][side]+']'
    rivet='create:weathered_iron_block'
    roof='create:waxed_weathered_copper_shingles'
    copper='create:waxed_copper_tiles'
    green='create:waxed_oxidized_copper_tiles'
    trim='create:andesite_casing'
    shaft='stripped_dark_oak_log'
    def post(x,z,a,b,m):box(x,a,z,x,b,z,m)
    def thread(x,y,z,axis='y'):put(x,y,z,'chain[axis='+axis+']')
    # Irregular brick apron, four-foot entrance and drainage channels.
    for x in range(17):
        for z in range(17):
            d=max(abs(x-8),abs(z-8))
            if d>=7 and not (z>=14 and 5<=x<=11):
                if rng.random()<(d-6)*.41:continue
            put(x,0,z,pick(rock+['mud_bricks','polished_andesite','mossy_stone_bricks']))
            if d<6 and (x in (5,11) or z==9):put(x,0,z,'polished_basalt[axis=y]')
    for n in range(4):
        def wallput(u,y,r,b):
            x,z=((u,r),(16-r,u),(16-u,16-r),(r,16-u))[n]
            put(x,y,z,b)
        # North-west lightning scar cuts through both eaves.
        for u in range(2,15):
            height=21
            if n==1:height=min(21,8+u+pick([-2,0,1]))
            if n==2:height=min(21,23-(u-3)+pick([-1,1,2]))
            if n==3:height=min(21,19+u+pick([-1,1]))
            for y in range(1,height+1):
                m=pick(rock) if y<3 else pick(wall)
                if y in (7,14,21):m=rib
                if u in (2,14):m=iron if y%7 in (0,1) else 'polished_basalt'
                if u in (6,10) and y>2:m=shaft
                if n==0 and 6<=u<=10 and y<=6-(abs(u-8)==2):continue
                if n==1 and 6<=u<=10 and y<=4-abs(u-8)//2:continue
                window=u in (4,8,12) and (y-1)%7 in (2,3,4)
                if window:
                    if rng.random()<.30:continue
                    m=pick(['create:industrial_iron_window','orange_stained_glass','brown_stained_glass'])
                if y in (5,6,9,10,11,12,16,17) and u in (3,5,7,9,11,13) and rng.random()<.12:continue
                wallput(u,y,14,m)
                if y in (1,7,14,21) and not (n==0 and y==1 and 5<=u<=11):
                    wallput(u,y,15,trim if u%4==0 else rib)
                if u in (2,14):wallput(u,y,15,iron if y%7==0 else 'polished_deepslate')
                if u in (4,8,12) and (y-1)%7 in (1,5):wallput(u,y,15,'polished_blackstone_brick_slab[type=top]')
        # Pointed traceries of the counting house. Inside the masonry the
        # pipe manifold doubles as a lintel. Broken arches stop at the scar.
        def exists(u,y,r=14):
            x,z=((u,r),(16-r,u),(16-u,16-r),(r,16-u))[n]
            return (x,y,z) in s.blocks
        for u in (2,14):
            for y in range(1,22):
                if exists(u,y,15):
                    wallput(u,y,15,gear+front(n) if y in (7,14) else enamel if y%7 in (1,6) else column)
        for u in (4,8,12):
            for base in (1,8,15):
                if (n==0 and base>=8) or (n==0 and u==8) or (n==1 and u==8 and base==1):continue
                if not exists(u,base+5):continue
                if u==8 and base==8 and n==2:continue
                wallput(u,base+1,14,vent)
                for x in (u-1,u+1):
                    for y in range(base+2,base+5):
                        if exists(x,y):wallput(x,y,15,'polished_blackstone_brick_wall')
                    wallput(x,base+5,15,green)
                wallput(u,base+6,15,amber if (u+base+n)%2 else enamel)
                if (u+n+base)%3:wallput(u,base+2,14,crystal if base>=8 else amber)
        for u in range(2,15):
            if (n==1 and u<=10) or (n==2 and u>=6):continue
            wallput(u,22,15,roof)
            wallput(u,23,14,roof)
            if u%4==2:wallput(u,21,16,copper)
    # Twin hoisting bays. Leave the sides of each loom open for the crew.
    for x in (4,12):
        post(x,4,1,17,column)
        post(x,11,1,14,column)
        for y in (1,7,14):
            put(x,y,4,trim);put(x,y,11,rivet)
    for y in (7,14):
        for x in range(3,14):
            for z in range(3,14):
                if 6<=x<=10 and 6<=z<=10:continue
                if y==14 and z<6 and 7<=x<=12:continue
                put(x,y,z,pick(['spruce_planks']*5+['dark_oak_planks']))
        for x in (5,11):
            for z in range(6,11):
                if (y+x+z)%4:put(x,y+1,z,'dark_oak_fence')
        for z in (4,11):box(4,y,z,12,y,z,'stripped_spruce_log[axis=x]')
        for x in (4,12):box(x,y,4,x,y,11,'stripped_spruce_log[axis=z]')
    box(12,1,5,12,8,5,'ladder[facing=south]')
    box(4,8,5,4,15,5,'ladder[facing=south]')
    # An abandoned shuttle, visible through the south arch.
    for y in (3,6,10,13,16,19):
        box(5,y,6,11,y,6,'stripped_birch_log[axis=x]')
        for x in (5,11):
            put(x,y,6,trim)
            post(x,6,y+1,min(y+2,20),'dark_oak_fence')
    for x in range(6,11):
        for y in (4,5,11,12,17,18):
            if y>10 and x in (6,7):continue
            put(x,y,6,'red_wool' if x in (6,8,10) else 'white_wool')
    for x in (6,8,10):
        for y in range(7,10):thread(x,y,6)
    for y in (2,9):
        for x in (6,10):put(x,y,6,'soul_lantern[hanging=true]')
    for x,z in [(4,9),(12,9),(9,4),(8,12)]:
        put(x,7,z,iron)
        thread(x,6,z);put(x,5,z,'lantern[hanging=true]')
    # Two treadles, a horizontal bobbin and the cam which stopped the loom.
    for y in (1,8):
        for x in (5,11):
            put(x,y,6,gear+front(0));put(x,y+1,6,dial+front(0))
    for x in (4,12):
        put(x,4,11,dial+front(0));put(x,11,11,gear+front(0))
    box(5,14,11,11,14,11,pipe+'[axis=x]')
    box(7,6,4,11,6,4,pipe+'[axis=x]')
    for x in (6,10):put(x,7,11,amber)
    # Large broken tension wheel, amber spokes and oxidised hub.
    for dx in range(-5,6):
        for dy in range(-5,6):
            r=math.hypot(dx,dy)
            if r>5.28 or (dx<-2 and dy>0 and r>3):continue
            x,y=8+dx,16+dy
            if r>4.22:m=iron if (abs(dx)+abs(dy))%2 else rivet
            elif r>3.32:m=copper if dx<2 else green
            elif r<1.6:m=amber if not dx and not dy else enamel
            elif dx==0 or dy==0 or abs(dx)==abs(dy):m='stripped_oak_log[axis=z]'
            else:m='black_terracotta'
            put(x,y,15,m)
            if r>4.8 and min(abs(dx),abs(dy))==0:put(x,y,16,amber)
            if r<1.1:put(x,y,16,gear+front(0) if r<1 else copper)
            elif r<3.2 and abs(dx)==abs(dy):put(x,y,16,trim)
    # The compressed steam drum above the entrance is pulled apart on
    # the west side. One enamel segment is missing, exposing the vent.
    for x in range(5,12):
        put(x,7,15,hazard if x in (5,6,10,11) else iron)
        put(x,8,15,pipe+'[axis=x]')
        put(x,9,15,vent if x in (6,7,9,10) else iron)
    put(8,8,16,dial+front(0));put(8,7,16,amber)
    for x in (4,12):
        post(x,15,7,11,pipe+'[axis=y]');put(x,8,15,gear+front(0))
        put(x,11,15,enamel)
    for x in (6,10):
        put(x,6,15,trim);put(x,5,15,iron)
    for x in (3,13):
        for y in range(17,21):put(x,y,14,green)
    # Salvage crane, open cog bearings and a snapped chain above the yard.
    for x,z,h in [(2,12,10),(2,9,13),(2,6,7),(14,9,14)]:
        side=1 if x==2 else 3
        post(x,z,1,h,pipe+'[axis=y]')
        put(x,h,z,gear+front(side))
        put(x,1,z,iron)
    for y in range(4,9):put(1,y,8,pipe+'[axis=y]')
    box(1,3,7,1,3,9,vent)
    put(1,9,8,dial+front(1));put(1,9,7,iron);put(1,9,9,iron)
    for x in (5,11):
        post(x,15,2,6,column)
        put(x,1,15,iron)
        put(x,6,16,copper);thread(x,5,16);put(x,4,16,'lantern[hanging=true]')
    # Ragged hanging belts and roof skeleton, a half-fallen timber jib.
    box(3,22,5,12,22,5,'dark_oak_log[axis=x]')
    box(4,22,5,4,22,13,'dark_oak_log[axis=z]')
    post(4,7,22,29,'dark_oak_log')
    box(4,27,7,13,27,7,'dark_oak_log[axis=x]')
    for i in range(4):put(5+i,23+i,7,trim if i==0 else 'spruce_planks')
    box(4,27,7,13,27,7,fitting+'fluted_column[axis=x]')
    post(4,7,21,29,column)
    box(4,21,4,4,21,11,'stripped_spruce_log[axis=z]')
    put(4,29,7,amber)
    for x in (4,9,13):put(x,27,7,gear+front(0))
    for y in range(22,27):thread(13,y,7)
    put(13,21,7,'grindstone[face=ceiling,facing=south]')
    for x in (3,12,13):
        for y in range({3:11,12:10,13:15}[x],21):
            put(x,y,16,('red_wool' if y%5 else 'orange_wool') if x!=12 else 'brown_wool')
    for x,y,z in [(3,6,8),(10,6,11),(10,9,13),(13,8,9),(5,5,3),(7,13,5),(11,12,8),(4,16,5),(11,18,3),(3,2,12),(3,12,13),(2,8,1)]:
        put(x,y,z,'cobweb')
    # Tie the two surviving fragments of the north eaves back to the
    # bearing wall. A doubled diagonal links the crane to its sliding jib.
    box(8,14,2,8,18,2,column)
    box(14,21,14,16,21,14,copper)
    for i in range(3):put(6+i,23+i,7,'spruce_planks')
    put(11,12,8,None);put(11,12,11,'cobweb')
    put(4,16,5,None)
    # Six posts: four at street level, two on the gallery.
    for spot in [(6,1,12),(10,1,12),(4,1,7),(12,1,7),(6,8,12),(10,8,12)]:s.guard(*spot)
    put(10,14,12,hazard);put(10,15,13,crystal)
    s.loot(10,15,12)
