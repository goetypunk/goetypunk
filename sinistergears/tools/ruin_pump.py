"""Abandoned beam pump, 17 × 15 × 15. The horsehead hangs at the
western end, a broken crank and flywheel at the eastern end. The bracket
under the pivot frames a walkable route into the roofless pump house.
All geometry is passive; no kinetic contraption or moving block required.
"""

def build(s):
    put,box=s.put,s.box
    dark='polished_blackstone'
    black='polished_blackstone_bricks'
    iron='create:industrial_iron_block'
    rivet='create:weathered_iron_block'
    rust='red_terracotta'
    oxide='create:waxed_oxidized_copper_tiles'
    teal='create:waxed_weathered_copper_shingles'
    brass='yellow_terracotta'
    basalt='polished_basalt'
    xbeam=basalt+'[axis=x]'
    zbeam=basalt+'[axis=z]'
    bars='iron_bars'
    top='polished_blackstone_brick_slab[type=top]'
    slab='polished_blackstone_brick_slab'
    plate='sinistergears:riveted_plate'
    patina='sinistergears:verdigris_plate'
    vent='sinistergears:soot_vent'
    stripe='sinistergears:warning_plate'
    amber='sinistergears:ember_lamp'
    cyan='sinistergears:vigil_lamp'
    column='sinistergears:fluted_column[axis=y]'
    pipe=lambda axis:f'sinistergears:flanged_pipe[axis={axis}]'
    gauge=lambda side:f'sinistergears:pressure_dial[facing={side}]'
    gear=lambda side:f'sinistergears:gear_relief[facing={side}]'
    brick=('bricks','bricks','granite','bricks','red_terracotta','mud_bricks','bricks','brown_terracotta')
    pavement=('tuff','cobbled_deepslate','deepslate_bricks','cracked_deepslate_bricks',
              'deepslate_bricks','deepslate_tiles','cobbled_deepslate')
    def weather(x,y,z):
        return 37*x+19*y+73*z+5*x*z+y*x*3+13*((z+x*y)%3)
    def brick_at(x,y,z):
        return brick[weather(x,y,z)%len(brick)]

    # A broken entry road leads between the two casting shoes. The perimeter
    # returns to gravel-coloured stone and coarse dirt under the vegetation.
    for x in range(17):
        for z in range(15):
            n=weather(x,0,z)
            if min(x,16-x,z,14-z)==0 or z>11 and abs(x-8)>2 and n%3:
                b=('coarse_dirt','tuff','rooted_dirt','mossy_cobblestone','coarse_dirt')[n%5]
            elif 7<=x<=9 and z>=4:
                b=('andesite','polished_andesite','stone_bricks','cracked_stone_bricks')[n%4]
            elif z in (6,10) or x in (4,12):
                b='cracked_polished_blackstone_bricks' if n%4==0 else dark
            else:b=pavement[n%len(pavement)]
            put(x,0,z,b)

    # Pump house, cracked brick panels and two iron pipe stacks. The gable at
    # the west has failed; exposed ridge and purlins remain over the doorway.
    for z in (1,5):
        for x in range(6,16):
            for y in range(1,6):
                if z==5 and 7<=x<=9 and y<=3:continue
                if x in (6,10,15):
                    b=plate if y in (1,5) else column
                elif 11<=x<=13 and y in (2,3):
                    if (x+y+z)%4==0:continue
                    b=bars if y==2 else 'gray_stained_glass'
                elif z==1 and x in (7,8,9) and y>=2:
                    continue
                else:b=brick_at(x,y,z) if y>1 else black
                put(x,y,z,b)
    for x in (6,15):
        for z in range(2,5):
            for y in range(1,6):
                if x==6 and z==4 and y>2:continue
                if x==15 and y in (2,3):
                    put(x,y,z,bars)
                else:put(x,y,z,black if y==1 else brick_at(x,y,z))
    for z in (1,5):
        box(6,5,z,15,5,z,xbeam)
    for x in (6,10,15):
        box(x,5,1,x,5,5,zbeam)
        for z in (2,3,4):
            put(x,6,z,rivet if z==3 else basalt)
    for z in range(6):
        h=8-abs(3-z)
        for x in range(6,17):
            if (x<=9 and (z==0 or z==1 and x<9 or z in (2,3) and x<8)) or (x>=15 and z==0):
                continue
            if (x,z) in ((9,4),(12,1),(16,4),(11,5),(11,2),(12,2),(13,1),(12,0),(13,0)):continue
            put(x,h,z,patina if x in (10,15) else teal if (x+z)%5 else oxide)
            if z in (2,3,4) and x in (6,10,15):put(x,h-1,z,dark)
            elif z==3:put(x,h-1,z,xbeam)
    for x in range(7,10):put(x,4,5,dark)
    put(8,4,5,amber)
    # The loading door and matching grills on the north wall. A cracked
    # pressure gauge opposite the barrel can be read from the yard.
    for z in (1,5):
        for x in (11,13):put(x,4,z,vent)
        put(12,4,z,gauge('south' if z==5 else 'north'))
    put(10,2,5,stripe)
    put(6,2,5,plate)
    box(11,1,3,12,1,3,plate)
    put(11,2,3,vent)
    put(12,2,3,gauge('south'))
    box(12,2,2,12,3,2,pipe('y'))
    put(12,4,2,patina)
    # The lamp in the rear lights the cache through the missing gable.
    put(10,4,3,'lantern[hanging=true]')
    s.loot(9,1,2)
    for x,h in ((14,11),(13,9)):
        for y in range(1,h+1):
            b=pipe('y') if y<h-2 else brick_at(x,y,2)
            if y in (1,5,h-2,h):b=plate if y==5 else dark
            put(x,y,2,b)
        put(x,h+1,2,slab)
    put(13,10,2,None)
    put(14,9,3,patina)
    put(14,10,2,vent)
    put(13,8,2,vent)

    # Twin iron trestles. Four feet converge at the journal, with staggered
    # horizontal returns so the diagonal silhouette is supported face to face.
    for side in (-1,1):
        foot=8+side*3
        box(foot-1,1,7,foot+1,1,9,black)
        box(foot,2,7,foot,2,9,plate)
        for z in (7,9):
            old=foot
            for y,dist in enumerate((3,3,2,2,1,1,0,0),2):
                x=8+side*dist
                box(old,y,z,x,y,z,plate if y in (2,8) else column)
                old=x
        box(foot,3,7,foot,3,9,zbeam)
        put(foot,2,9,stripe if side<0 else plate)
        put(foot,4,7,rivet)
    for z in (7,9):
        box(6,6,z,10,6,z,xbeam)
        put(8,6,z,amber if z==9 else plate)
        box(8,7,z,8,9,z,dark)
    box(8,9,6,8,9,10,zbeam)
    put(8,8,10,'lantern[hanging=true]')

    # A two-colour, offset flange gives the long walking beam a 1:2 fall.
    # Broken lower rivets expose the basalt web along both faces.
    for x in range(2,15):
        y=13-(x-2)//2
        box(x,y-1,8,x,y,8,xbeam)
        for z in (7,9):
            put(x,y,z,plate if x in (4,7,10,13) else dark)
            if (x,z) not in ((5,9),(11,7),(12,7)):
                put(x,y-1,z,top if x%2 else rust)
        put(x,y+1,8,teal if x in (2,3,6,7,11,13) else slab)
    box(8,10,6,8,10,10,pipe('z'))
    for z in (6,10):
        put(8,10,z,gear('south' if z==10 else 'north'))
        put(8,9,z,dark)
        put(8,11,z,slab)

    # The pronounced downturned horsehead has a sun-faded hazard stripe.
    # Its two chains end at a common crosshead on the piston rod.
    for y,lo,hi in ((14,2,3),(13,1,3),(12,1,2),(11,1,2),(10,1,1)):
        for x in range(lo,hi+1):
            box(x,y,7,x,y,9,rivet if y in (10,14) else rust)
            for z in (7,9):
                if y==12:put(x,y,z,stripe if x==1 else dark)
                elif y==11 and x==2:put(x,y,z,patina)
    box(1,11,8,1,13,8,dark)
    for z in (7,9):box(1,5,z,1,9,z,'chain')
    box(1,4,7,1,4,9,zbeam)
    box(0,1,7,2,1,9,black)
    box(1,2,7,1,2,9,rivet)
    put(1,3,8,pipe('y'))
    put(1,4,8,plate)
    put(1,2,10,gauge('south'))
    put(1,1,10,dark)

    # Ring-shaped cast flywheel. One missing tooth and the off-centre pin
    # expose its red spokes, with a second smaller balance weight behind.
    box(11,1,7,15,1,9,black)
    box(12,2,7,14,3,9,basalt)
    box(13,4,5,13,4,10,pipe('z'))
    box(14,4,8,14,6,8,rivet)
    box(15,4,7,15,6,8,dark)
    put(15,6,7,rust)
    for dx in range(-3,4):
        for dy in range(-3,4):
            d2=dx*dx+dy*dy
            x,y=13+dx,4+dy
            if 5<=d2<=11:
                if (dx,dy)==(3,-1):continue
                put(x,y,10,iron if d2==8 else rivet if d2==9 else dark)
            elif abs(dx)+abs(dy)<=2 and (dx==0 or dy==0):
                put(x,y,10,rust)
    put(13,4,10,plate)
    put(13,4,11,gear('south'))
    put(14,5,10,brass)
    box(14,5,9,14,7,9,dark)
    put(14,7,10,rivet)
    put(13,2,11,patina)

    # The line from the sleeved wellhead climbs into an oxidised manifold
    # at the back. A severed stub and a spill of loose masonry mark the south.
    for z in range(3,8):
        put(1,2,z,pipe('z') if z%3 else patina)
        if z in (3,6):put(1,1,z,black)
    box(2,2,3,6,2,3,pipe('x'))
    for x in (3,5):put(x,2,3,plate)
    box(3,1,1,4,1,3,black)
    for y in range(2,6):
        box(3,y,1,4,y,2,rivet if y in (2,5) else patina)
    put(3,6,1,slab)
    put(4,6,2,oxide)
    put(3,4,3,gauge('south'))
    put(3,5,3,rivet)
    put(3,3,3,pipe('y'))
    put(3,3,1,gauge('north'))
    put(4,4,1,vent)
    # Corroded discharge pipe, open at both ends.
    box(16,1,4,16,1,8,dark)
    box(16,2,4,16,2,8,pipe('z'))
    for z in (4,8):put(16,2,z,patina)
    put(16,2,6,gauge('east'))
    # Broken service mezzanine. Climb through the A-frame's west bay
    # to the isolated pressure riser. One hoist chain still holds it up.
    box(2,4,5,6,4,6,top)
    box(2,4,7,4,4,7,plate)
    put(6,4,5,column)
    put(5,4,6,rivet)
    put(4,4,7,stripe)
    box(2,1,5,2,4,5,column)
    put(2,4,5,plate)
    box(5,3,4,5,4,4,pipe('y'))
    put(5,3,3,patina)
    put(5,5,4,pipe('z'))
    put(5,5,5,gauge('south'))
    put(5,6,5,cyan)
    for z in (5,6,7):put(2,5,z,'polished_blackstone_brick_wall')
    put(2,6,5,'soul_lantern')
    for z in (8,9,10,11):
        y=12-z
        if y>1:put(3,y-1,z,dark)
        if y>2:put(3,y-2,z,basalt)
        put(3,y,z,'deepslate_brick_stairs[facing=north,half=bottom,shape=straight]')
    box(4,5,7,4,10,7,'chain')
    put(4,11,7,plate)
    put(3,1,8,black)
    put(4,2,8,vent)
    put(4,3,8,rivet)
    put(4,4,8,patina)
    put(3,0,12,stripe)
    # Spilled roof panels and an old cable duct beyond the wheel.
    put(13,0,12,vent)
    put(14,0,12,vent)
    put(5,0,4,patina)
    put(7,0,11,plate)
    put(9,0,11,plate)
    put(8,0,11,stripe)
    put(0,0,9,patina)
    put(10,0,4,oxide)
    for x,z,b in ((1,12,slab),(2,12,'mossy_cobblestone_slab'),(6,11,slab),
                  (11,12,'cobbled_deepslate_slab'),(15,11,rivet),
                  (10,3,'brick_slab'),(7,3,'mossy_cobblestone_slab')):
        put(x,1,z,b)
    for x,z,h in ((2,13,2),(5,13,1),(11,13,1),(15,13,2)):
        box(x,1,z,x,h,z,'polished_blackstone_brick_wall')
    put(2,3,13,'soul_lantern')
    put(15,3,13,'lantern')
    put(14,1,12,patina)
    put(15,1,12,top)
    put(12,1,13,slab)
    put(12,1,12,vent)
    put(11,1,11,slab)
    s.guard(4,1,12)
    s.guard(10,1,12)
