"""Original pixelwork and block geometry for the court. Reuses the workshop UV utilities."""
from machinery import *
from PIL import Image

colors = ramp('ABCDEFGH','2b0d27 4b112b 77162c a3203a d73646 ff6358 ffa16c ffe3b3')
METAL.update(colors)
def frame(grid):
    rows = grid.strip().split()
    assert len(rows)==16 and all(len(row)==16 for row in rows),rows
    return rows

def paint_court():
    texture('crown_casting',[frame("""
    3334443232344433
    4fedcbdeddccdef4
    4d972130032179d4
    3cb0345345430bc3
    4b032342232230b4
    3a240211112042a3
    4302103443012034
    2e31034bb43013e2
    2d31034bb43013d2
    4302103443012034
    3a240211112042a3
    4b032342232230b4
    3cb0345345430bc3
    4d972130032179d4
    3dcbbacbdbcabdc3
    1111001001001111
    """.replace('9','f'))])
    texture('crown_metals',[frame("""
    4545665432456bce
    3434554322365acd
    2334343222355abc
    1233332112244abb
    2233223122233abc
    3343243211343abd
    2233332211233abc
    1122221111222aab
    0000110000111000
    ddddeeeecbddbcbc
    efgfefdedcdefede
    ddeeeddcccdeeddd
    ccddcdccbbccbbcc
    bccbccccabbbbaab
    0011221000122210
    1123321001233211
    """)])
    pulse=[]
    for i,fl in enumerate('BCCFECDHGEDCBBBB'):
        shell = frame("""
        ABBBBBBBBBBBBBBA
        BDEEFEDDDEFEFECB
        CEFGFFECDFGHGECB
        BEGFEEECEEFFEEDB
        BEEFDEDCCDEFEDCB
        BDCECDDBBCDEDCCB
        BDCCDBtuvtBDCCCB
        BDCDBtwxwwtBDDCB
        BDCDBtxyywtBDCCB
        BDCCDBtuvtBDCCCB
        BDECDCCBBCDEDCBB
        BDDECCCBCDDECCCB
        BCDEDDCBCEEDCCBB
        BBCCDEDDDCCCBBBB
        ABBBBCCCCCBBBBBA
        AAAAAAAAAAAAAAAA
        """)
        pulse.append([row.translate(str.maketrans({'D':fl,'G':('H' if fl in 'GHF' else 'G'),'C':('D' if fl in 'FGH' else 'C')})) for row in shell])
    texture('blood_bell',pulse,True,1)
    eye = []
    for i in range(16):
        plate=frame("""
        1233443333433211
        2eddcbceecbcddd2
        3df2213bb3122ed3
        4c02cdb00bdc20c4
        3b1b10tuvt01b1b3
        210c0tvxxvt0c012
        413b0wzyyzw0b314
        2e20vxy00yxv02e2
        2d20vxy00yxv02d2
        413b0wzxxyw0b314
        210c0tvwwvt0c012
        3b1b10tuvt01b1b3
        4c02cdb00bdc20c4
        3cd1213bb3121dc3
        2baaababbaababb2
        1001000110001101
        """)
        eye.append([row if (i<12 or abs(y-7.5)<[2.2,0,1.4,3][i-12]) else row.translate(str.maketrans('tuvwxyz','1233421')) for y,row in enumerate(plate)])
    texture('captive_eye',eye,True,4)
    blank=frame("""
    ....0...0.......
    ...0d000d0..00..
    ..0eECADed00gf0.
    .0eFEDECFedegc0.
    0bGFFCEFDEedc0..
    0cEFDEDEDEdb0...
    .0dC0cuuc0edc0..
    ..00euzyuceed0..
    .0adduyxc0ed0...
    0bddc0uc0cdde0..
    0edb0cddc0ccb0..
    .00..0ed0.000...
    .....0d0........
    ......0.........
    ................
    ................
    """)
    img=Image.new('RGBA',(16,16))
    for y,row in enumerate(blank):
        for x,c in enumerate(row):
            if c!='.':img.putpixel((x,y),tuple(bytes.fromhex({**METAL,**FIRE}[c]))+(255,))
    img.save(ASSETS/'textures/item/incomplete_heart.png')

tex={'plate':'crown_casting','alloy':'crown_metals','pulse':'blood_bell','eye':'captive_eye'}
iron=patch('alloy',0,0,8,8)
steel=patch('alloy',9,0,4,8)
dark=patch('alloy',0,14,8,2)
brass=patch('alloy',0,9,8,5)
gold=patch('alloy',1,10,3,2)
copper=patch('alloy',13,0,3,8)
plate=patch('plate',0,0,16,16)
iris=patch('eye',0,0,16,16,8)
cold=patch('eye',5,5,2,2,13)
blood=patch('pulse',0,0,16,16,12)
blood_l=patch('pulse',0,0,8,7,10)
blood_r=patch('pulse',8,0,8,7,10)

def solid(name,a,b,color,**kw):
    return cube(name,a,b,color,color,color,**kw)
def ring(name,y,thick,edge,color):
    return list(four(name,(edge,y,edge),(14-edge,y+thick,edge+2),color,color,color))

def heart():
    cage=[cube('Iron base',(1,0,1),(15,2,15),iron,plate,plate),
          cube('Crown',(1,14,1),(15,16,15),iron,plate,plate),
          solid('Aorta',(6,11,6),(10,14.4,10),brass),
          solid('Piston',(7,1.8,7),(9,6,9),steel)]
    cage+=ring('Heel',1.65,.85,.85,brass)+ring('Gable',13.5,.85,.85,brass)
    for name,y,h,uv in [('Flying buttress',2.4,11.2,iron),('Socket',2.48,1.8,copper),('Cap',11.7,1.8,brass),('Enamel',4.4,6.8,steel)]:
        pad=1.2 if name=='Flying buttress' else (1.3 if name=='Enamel' else .94)
        cage+=list(four(name,(pad,y,pad),(4.1-pad*.35,y+h,4.1-pad*.35),uv,uv,uv))
    cage+=list(four('Conduit',(1,4.8,1.8),(2,11.3,2.8),brass,brass,brass))
    cage+=list(four('Glass',(1.2,6,.86),(2.8,9,1.75),cold,gold,gold))
    cage+=list(four('Lancet',(3.5,12,1.6),(5,13.55,3.8),brass,brass,brass))
    cage+=list(four('Arc',(10.98,12,1.6),(12.48,13.55,3.8),brass,brass,brass))
    cage+=list(four('Claw',(6.5,2.4,1.18),(9.5,3.6,3.06),brass,brass,brass))
    cage+=list(four('Tooth',(7.5,3.52,1.46),(8.5,4.8,2.65),gold,gold,gold))
    pump=[
        solid('Ventricle',(4,6,4.7),(12,10.5,11.3),blood),
        solid('Left atrium',(3.6,9.15,4.98),(7.7,11.7,11.02),blood_l),
        solid('Right atrium',(8.3,9.15,4.98),(12.4,11.7,11.02),blood_r),
        solid('Lobe',(5.02,4.7,5.1),(10.98,6.1,10.9),blood_l),
        solid('Apex',(6.5,3.68,6.3),(9.5,4.85,9.7),blood_r),
        solid('Artery',(5,11,6.6),(6.9,13.2,8.4),copper),
        solid('Vein',(9.1,11,6.6),(11,12.9,8.4),brass)]
    for z,label in [(4.35,'Front'),(10.82,'Back')]:
        pump.append(solid(label+' seal',(6.45,6.78,z),(9.55,9.88,z+.83),brass))
        pump.append(solid(label+' gem',(7.07,7.36,z-.22),(8.93,9.29,z+1.05),cold))
    model('tin_heart',cage,tex,'plate')
    model('heart_pump',pump,tex,'pulse')
    model('tin_heart_whole',cage+pump,tex,'plate',True)
    base=PREFIX+'tin_heart'
    write(ASSETS/'blockstates/tin_heart.json',{'variants':{'facing='+d:{'model':base,'y':a} for d,a in [('south',0),('west',90),('north',180),('east',270)]}})
    write(ASSETS/'models/item/tin_heart.json',{'parent':base+'_whole'})

def hand():
    shell=[cube('Housing',(.45,.45,.5),(15.55,15.55,11.5),plate,plate,plate,north=iris,south=plate),
           solid('Shoulder',(2.4,2.4,11.4),(13.6,13.6,12.3),dark),
           solid('Cylinder',(3.55,3.55,12.24),(12.45,12.45,13.16),brass),
           solid('Oil seal',(4.42,4.42,13.1),(11.58,11.58,13.56),iron),
           solid('Pupil',(6,6,.15),(10,10,.62),iris)]
    for i,(x,y) in enumerate([(0,0),(13,0),(13,13),(0,13)]):
        for key,z,h,c in [('Rail',.12,12,steel),('Clip',1.2,1.8,brass),('Guard',9.8,2.48,copper)]:
            p=-.12 if key=='Rail' else 0
            shell.append(solid(key+str(i),(x-p,y-p,z),(x+3+p,y+3+p,z+h),c))
        shell.append(solid('Stud'+str(i),(x+.79,y+.79,12.2),(x+2.21,y+2.21,12.92),gold))
        shell.append(solid('Vein'+str(i),(x+.8,y+.8,7.4),(x+2.2,y+2.2,12.75),cold))
    for i,x in enumerate([2.68,12.04]):
        shell.append(solid('Tube'+str(i),(x,.16,2),(x+1.28,1.6,11.96),brass))
        shell.append(solid('Return'+str(i),(x,14.4,2),(x+1.28,15.84,11.96),brass))
    for axis in ['horizontal','vertical']:
        holes=[]
        for i,k in enumerate([0,15]):
            if axis=='horizontal':
                holes.append(solid('Axle'+str(i),(k,4,4),(k+1,12,12),iris))
            else:
                holes.append(solid('Axle'+str(i),(4,k,4),(12,k+1,12),iris))
        model('soulbound_deployer_'+axis,shell+holes,tex,'plate')
    palm=[solid('Wrist',(5.2,5.2,13.42),(10.8,10.8,14.25),dark),
          solid('Palm',(4.4,4.4,14.14),(11.6,11.6,15.36),brass,south=iris),
          solid('Thumb',(10.9,6.6,14.64),(12.9,9,15.87),gold)]
    for i in range(4):
        x=3.96+i*2.08
        palm.append(solid('Digit'+str(i),(x,10.1,14.64),(x+1.72,13.6-i*.12,16),brass))
        palm.append(solid('Finger cap'+str(i),(x+.06,12.96-i*.12,14.42),(x+1.67,14.2-i*.12,15.96),gold))
    model('soulbound_deployer_whole',shell+holes+palm,tex,'plate',True)
    variants={}
    for d,angle in [('north',180),('south',0),('east',270),('west',90),('up',0),('down',0)]:
        for toggle in (True,False):
            vertical=d in ['up','down']
            axle='horizontal' if vertical or (toggle==(d in ['north','south'])) else 'vertical'
            key='axis_along_first='+str(toggle).lower()+',facing='+d
            variants[key]={'model':PREFIX+'soulbound_deployer_'+axle,'x':(90 if d=='up' else 270) if vertical else 0,'y':90 if vertical and not toggle else angle}
    write(ASSETS/'blockstates/soulbound_deployer.json',{'variants':variants})
    write(ASSETS/'models/item/soulbound_deployer.json',{'parent':PREFIX+'soulbound_deployer_whole'})

if __name__=='__main__':
    paint_court()
    heart()
    hand()
