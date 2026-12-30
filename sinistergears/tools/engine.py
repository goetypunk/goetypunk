"""Original 16 px engine textures and the Java/Blockbench versions of the same mechanism."""
from machinery import ASSETS, PREFIX, blank, stamp, texture, model, cube, four, patch, metal, write


def window(lit, tick):
    # A lancet arch, a cast iron grille and the ghost in its fire.
    art = blank()
    stamp(art, 0, 0, """
        213de4
        3bdc0e
        adbtue
        dctuv0
        e0uvww
        e0uvyz
        d0uwtt
        c0tvyx
        c0uuvw
        1bbcde
    """, True)
    if lit:
        # Keep the eye sockets fixed long enough to read as a face.
        frame = tick % 8
        crest = [1,1,2,1,0,1,2,2][frame]
        for x,y in [(2,8),(3,7),(8,7),(9,8),(4,5),(7,5)]:
            art[y][x] = 'uvwx'[(x + frame + y) % 4]
        stamp(art, 4, 4, 'vxxv xzzx ytty vyyv wuvw')
        for x,y in [(3,4),(8,4),(4,3),(7,3)]:
            art[y][x]='uvw'[(x+frame)%3]
        art[3][5]=art[3][6]='y'
        art[2][4 + frame%2]='uvx'[crest]
        art[2][7 - frame%2]='xyv'[crest]
        for x in (2,9):
            art[5+(x+frame)%3][x]='w'
        art[5][4 + frame%4]='y'
        if frame==6: art[6][5]=art[6][6]='v'
    else:
        stamp(art, 3, 3, '1uttv1 tuvvut uvwwvu vwttwv tuvvut 1tuut1')
    # Pressure lamps, a two-tone trim strip and the enamelled wheel face.
    stamp(art,12,0,'ceec efde eaac bccb 00aa')
    stamp(art,12,5,'edce cxwc cxwc edce')
    stamp(art,0,10,'0beeeeb0 0acccca0 20011002 13d77d31 33200233 00111100',True)
    stamp(art,12,10,'fddc ewwc bcca 4654 2d32 0010')
    return art


def tooling():
    art=blank()
    stamp(art,0,0,"""
        2cefecb0
        a1cddba2
        5a1001ad
        3acddba2
        2acffda2
        10dffda2
        31cddb03
        0a0000bb
    """,True)
    stamp(art,0,8,'cfeecb0246l56310 bdcdb01235m65211 00a0000123k43211 21cc222101111111 ccefddab1a122eba bdbddca0bb23bcc2 76432101a0321a00 342103230abdb210')
    texture('engine_brass',[art])


def construct(lit):
    light=15 if lit else 0
    side=patch('fire',0,0,12,10,light)
    trim=patch('fire',0,12,12,4)
    band=patch('gear',0,8,6,3)
    dark=patch('gear',7,8,9,3)
    gold=patch('gear',0,12,7,2)
    steel=metal(10,10,6,6)
    stud=patch('fire',12,0,4,4)
    lamp=patch('fire',12,5,4,4,light)
    axle=patch('gear',8,8,6,3)
    firebox=[
        cube('Frame/Footing',(1,.25,1),(15,2.7,15),trim,steel,steel),
        *four('Frame/Anchors',(0,0,0),(4,3.125,4),patch('gear',8,12,4,4),gold,steel),
        cube('Frame/Lower rail',(1.5,2.7,1.5),(14.5,3.45,14.5),band,gold,steel),
        cube('Furnace/Soul windows',(3,3.45,3),(13,10.05,13),side,steel,steel),
        *four('Furnace/Window sill',(4.5,3.3,1.8),(11.5,4,3),gold,band,steel),
        *four('Furnace/Grate left',(4.25,3.9,2.23),(5,8.35,3.1),dark,gold,steel),
        *four('Furnace/Grate right',(11,3.9,2.23),(11.75,8.35,3.1),dark,gold,steel),
        *four('Furnace/Arch left',(4.75,8.25,2.06),(6.25,9.12,3.15),band,gold,dark),
        *four('Furnace/Arch right',(9.75,8.25,2.06),(11.25,9.12,3.15),band,gold,dark),
        *four('Furnace/Arch stone',(5.9,9,2.12),(10.1,10.1,3.1),gold,band,steel),
        *four('Furnace/Lock',(7.1,8.63,1.65),(8.9,10.3,2.45),stud,gold,steel),
        *four('Frame/Lower gland',(.44,2.95,.44),(3.56,4.52,3.56),band,gold,dark),
        *four('Frame/Upper gland',(.44,8.92,.44),(3.56,10.67,3.56),band,gold,dark),
        cube('Frame/Bearing plate',(.5,10.05,.5),(15.5,11.38,15.5),patch('fire',0,10,12,2),steel,dark),
        *four('Frame/Pin',(.95,11.38,.95),(3.05,11.86,3.05),band,stud,steel),
        cube('Frame/Axle seat',(5.15,11.38,5.15),(10.85,11.83,10.85),band,gold,dark,angle=45)
    ]
    rotor=[
        cube('Flywheel/Hub',(5.86,11.78,5.86),(10.14,14.2,10.14),gold,band,dark,angle=45),
        cube('Flywheel/Collar',(5.42,13.66,5.42),(10.58,14.48,10.58),dark,stud,steel),
        *four('Flywheel/Spoke',(7.2,12.05,1.93),(8.8,13.25,6.16),dark,band,steel),
        *four('Flywheel/Oblique spoke',(7.45,12.08,1.93),(8.55,13.20,6.22),band,dark,steel,angle=45),
        *four('Flywheel/Rim',(5.42,11.82,1.68),(10.58,13.43,2.92),band,gold,dark),
        *four('Flywheel/Oblique rim',(5.42,11.84,1.68),(10.58,13.41,2.92),dark,band,dark,angle=45),
        *four('Flywheel/Enamel tooth',(7,11.75,1.06),(9,13.64,2.65),lamp,stud,dark),
        *four('Flywheel/Tooth',(7.1,11.79,1.15),(8.9,13.52,2.7),gold,steel,dark,angle=45)
    ]
    output=cube('Flywheel/Shaft',(6,14.48,6),(10,16,10),axle,patch('gear',8,12,4,4),steel)
    pistons=[[],[]]
    for label,a,b,material,up,down in [
            ('Rod',(1.3,3.52,1.3),(2.7,9.91,2.7),axle,steel,steel),
            ('Sleeve',(.82,5.58,.82),(3.18,7.88,3.18),patch('gear',1,1,6,6),gold,dark),
            ('Brace',(.63,6.19,.63),(3.37,7.25,3.37),band,gold,steel)]:
        for i,element in enumerate(four(label,a,b,material,up,down)):
            element['name']=('Pistons A/' if i%2==0 else 'Pistons B/')+element['name']
            pistons[i%2].append(element)
    return firebox,rotor,output,pistons


def build():
    tooling()
    texture('engine_window',[window(False,0)])
    texture('engine_window_lit',[window(True,i) for i in range(8)],True,3)
    for lit in (False,True):
        suffix='_lit' if lit else ''
        tex={'metal':'foundry_hardware','gear':'engine_brass','fire':'engine_window'+suffix}
        case,rotor,shaft,pistons=construct(lit)
        model('soul_engine'+suffix,case,tex,'fire')
        # Bake the shaft into the rotating part, so the in-world coupling
        # matches the item and Blockbench model even on instanced renderers.
        model('engine_flywheel'+suffix,rotor+[shaft],tex,'gear')
        if not lit:model('engine_pistons',pistons[0],tex,'gear')
        whole=case+rotor+[shaft]+pistons[0]+pistons[1]
        assert len({e['name'] for e in whole})==len(whole)
        model('soul_engine_whole'+suffix,whole,tex,'fire',True)
        print('Soul Engine',suffix or 'idle',len(whole),'cuboids')
    write(ASSETS/'blockstates/soul_engine.json',{'variants':{
        'lit=false':{'model':PREFIX+'soul_engine'},'lit=true':{'model':PREFIX+'soul_engine_lit'}}})
    write(ASSETS/'models/item/soul_engine.json',{'parent':PREFIX+'soul_engine_whole_lit'})


if __name__=='__main__':build()
