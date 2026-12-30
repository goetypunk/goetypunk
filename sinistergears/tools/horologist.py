"""Original clockmaker automaton. Measurements in 1/16 block. No external models."""
from court import Rig,ASSETS,SKINS,MODELS,gear,crest
import json, io, math, sys
import court
from PIL import Image,ImageDraw

ID='last_horologist'
def plate(r,parent,key,x,y,z,width,height,depth,tilt,mat,orn=''):
    r.joint(key,parent,(x,y,z),(0,0,tilt))
    r.box(key,mat,x,y,z,width,height,depth,orn)
    return key

def hoop(r,bone,name,x,y,z,radius,segments,thick,depth,mat):
    w=math.ceil(4*radius*math.tan(math.pi/segments))/2
    for i in range(segments):
        node=r.joint(name+str(i),bone,(x,y,z),(0,0,i*360/segments))
        r.box(node,mat,x,y+radius,z,w,thick,depth)

def build():
    r=Rig(ID)
    b,j=r.box,r.joint
    j('root','body',(0,26,0))
    j('bust','root',(0,33,0))
    # Powered feet, a dark vaulted gown and a stationary chequered orphrey.
    for sign,key in [(-1,'R'),(1,'L')]:
        x=sign*5
        leg=j('thigh'+key,'root',(x,26,0),(0,sign*-7,sign*2))
        shin=j('shin'+key,leg,(x,14,0))
        b(leg,'plate',x,20,0,5,12,6,'flutes')
        b(shin,'pitch',x,8,0,5,12,6)
        b(shin,'worn',x,10,3,4,8,2,'bars')
        b(shin,'brass',x,5,0,6,1,7)
        b(shin,'blue',x,2.4,1,6.5,4,10,'bolts')
        b(shin,'gold',x,.65,1,7,1,10.5)
        b(shin,'steel',x,3,5,5,2.5,4,'flutes')
        gear(r,shin,'knee'+key,x,14,3,3,mat='patina')
        cloak=j('side'+key,'root',(sign*6,33,0),(4,0,sign*14))
        for i in range(3):
            b(cloak,['pitch','blue','pitch'][i],sign*(6+i),18,-5+4*i,5.5,29-i,4.5,'flutes')
            b(cloak,'bronze',sign*(6+i),4+i*.5,-5+4*i,6,1.5,5)
        b(cloak,'wine',sign*7,20,5,6,24,2,'cathedral')
        b(cloak,'gold',sign*9.5,20,6,.5,25,1)
        b(cloak,'brass',sign*7,7,5.25,6,1.5,2)
        hem=j('train'+key,'root',(sign*5,33,-4),(14,0,sign*6))
        b(hem,'velvet',sign*5,18,-6,11,30,4,'flutes')
        b(hem,'bronze',sign*5,3,-6,11,1.5,4.5)
        b(hem,'gold',sign*9,17,-8.25,1,27,1)
        b(hem,'wine',sign*4,20,-8.2,6,24,1,'church')
    j('tabard','root',(0,30,6),(-5,0,0))
    b('tabard','pitch',0,19,6,9,24,2)
    for sign in (-1,1):
        b('tabard','gold',4*sign,19,7,1,24,.5)
    for i in range(8):
        for k in range(3):
            b('tabard','pearl' if (i+k)%2 else 'blue',(k-1)*2.25,12+i*2.35,7.1,2.5,2.5,.5)
    b('tabard','brass',0,9,7,9,1.5,1.5,'bolts')
    for i in range(-2,3):
        b('tabard','patina',i*1.6,6.6+abs(i)*.45,7,1,4-abs(i),1,'braid')
    b('root','plate',0,30,0,15,9,11,'flutes')
    b('root','brass',0,30,0,17,2,12,'bolts')
    b('root','bronze',0,27,0,16,1.5,12)
    b('bust','blue',0,39,0,16,13,11,'bolts')
    b('bust','pitch',0,44,-.6,21,6,12,'flutes')
    b('bust','gold',0,46,-.5,20,1,13)
    b('bust','wine',0,48,0,15,3,12,'braid')
    # A beating verge escapement framed by gilded ribs.
    for sign,key in [(-1,'R'),(1,'L')]:
        for i in range(4):
            x=sign*(6+i*.8)
            plate(r,'bust','rib'+key+str(i),x,35+i*2.5,5.9,6.5,2,2,sign*22,'bone' if i%2 else 'brass')
        plate(r,'bust','sash'+key,sign*7.7,44,6,10,3,2,sign*27,'wine','braid')
        b('root','copper',sign*7.6,32,1,2,7,3,'flutes')
    gear(r,'bust','heart',0,39,6.75,6,mat='gold')
    b('heart','pitch',0,39,8,5,5,1.5)
    crest(r,'bust',39,8.75,1,'gold','soul')
    gear(r,'bust','back',0,39,-7,7.5,mat='brass')
    # The astronomical dial is an openwork nimbus behind the head.
    j('aureole','bust',(0,53,-7))
    hoop(r,'aureole','wheel',0,53,-7,13.75,24,2,2,'bronze')
    hoop(r,'aureole','inside',0,53,-5.7,12.25,24,1,1,'gold')
    j('orbital','aureole',(0,53,-6))
    for k in range(24):
        ray=j('notch'+str(k),'orbital',(0,53,-6),(0,0,k*15))
        b(ray,'gold' if not k%2 else 'patina',0,67.5,-5.75,2 if not k%2 else 1,4 if not k%2 else 2,1.5)
        if not k%2:
            b(ray,'pearl',0,65.35,-5,1,2.5,1)
            b(ray,'soul',0,67.6,-4.75,1,1,1)
    # Opposed organ pipes fan open in the second game. Each ends in a weight.
    for sign,key in [(-1,'R'),(1,'L')]:
        wing=j('pipes'+key,'bust',(sign*9,43,-6),(0,sign*8,-sign*12))
        for i,h in enumerate([20,16,12]):
            x=sign*(13.5+4*i)
            b(wing,'pitch',x,40+h*.5,-7.5,4,h+1,4,'cathedral')
            b(wing,'brass',x,40+h,-7.5,4,1,4)
            b(wing,'steel',x,41+h,-7.5,3,2,3)
            b(wing,'brass',x,43+h,-7.5,2,2,2)
            b(wing,'gold',x,45+h,-7.5,1,3,1)
            b(wing,'bronze',x,39,-7.5,4,2,4.5,'bolts')
            b(wing,'copper',x,36,-7.5,3,4,3,'flutes')
            pend=j('weight'+key+str(i),wing,(x,35,-7.5))
            b(pend,'brass',x,31+i,-7.5,1,9-i*2,1,'braid')
            b(pend,'pitch',x,25+i*2,-7.5,3,5,3)
            b(pend,'gold',x,24.5+i*2,-7.5,3.5,2,3.5)
            b(pend,'soul',x,22.5+i*2,-7.5,1.5,2,1.5)
        gear(r,wing,'spindle'+key,sign*12.5,45,-4.5,4,mat='steel')
    # Hood and a split ceramic clock mask. A single scarlet optical barrel is behind it.
    j('head','bust',(0,49,1))
    b('head','velvet',0,54,-.25,13,12,11,'flutes')
    b('head','blue',0,60,-.1,11,2,11)
    b('head','pitch',0,61.3,0,8,1,9)
    b('head','gold',0,60,5.5,10,1,1)
    b('head','pitch',0,54.8,5.35,10,10,2)
    hoop(r,'head','rim',0,54.8,6.1,5.6,16,1,1.5,'gold')
    for sign,key in [(-1,'R'),(1,'L')]:
        x=sign*5.7
        b('head','brass',x,53,4,2,10,3,'flutes')
        b('head','gold',x,59,3.5,1.5,5,2)
        b('head','gold',x,62.5,3.5,.5,3,1)
        b('head','bronze',sign*6.6,55,1,1.5,5,5,'bars')
        b('head','bone',sign*4.2,51,5,1,4,2)
        half=j('porcelain'+key,'head',(sign*4,54.8,6))
        for i,width in enumerate([1.5,3.5,4.5,5,5,5,5,4.5,3.5,1.5]):
            b(half,'enamel' if sign==1 else 'blue',sign*(width/2+.1),50.3+i,6.6,width,1,1)
        for i in range(1,6):
            tick=j('tick'+key+str(i),half,(0,54.8,6.6),(0,0,sign*30*i))
            b(tick,'bronze' if sign>0 else 'bone',0,59,7.3,.5,1,.5)
        b(half,'pitch',sign*2.6,54.6,7.4,3,1,.5)
        b(half,'soul',sign*2.5,54.6,7.72,1.5,.5,.5)
        b(half,'brass',sign*1.15,51.25,7.5,.5,2,.5)
    b('head','brass',0,60,6.85,1.5,2,1.5)
    crest(r,'head',61.5,6.1,1,'gold','ember')
    b('head','gold',0,64,5.75,1,4,1)
    hoop(r,'head','iris',0,54.8,6.37,2,12,1,1,'copper')
    b('head','ember',0,54.8,6.65,3,3,1)
    b('head','pitch',0,54.8,7.2,1,2,.5)
    for name,length,angle in [('minute',4.5,32),('hour',3,-46)]:
        needle=j(name,'head',(0,54.8,7.9),(0,0,angle))
        b(needle,'gold',0,54.8+length/2,7.9,.5,length,.5)
    b('head','brass',0,54.8,8,1,1,1)
    # Ball-jointed gauntlets and staggered pauldrons.
    for sign,key in [(-1,'R'),(1,'L')]:
        x=sign*13
        arm=j('arm'+key,'bust',(x,44,0),(0,0,sign*8))
        b(arm,'pitch',x,38,0,5,14,6,'flutes')
        b(arm,'brass',x,38.5,0,6,2,6,'bolts')
        b(arm,'plate',x,44,0,9,6,10,'cathedral')
        b(arm,'gold',x,42,0,9.5,1.5,10.5)
        b(arm,'bronze',x,47,0,8,1,9)
        b(arm,'blue',x,48,0,6,1.5,8)
        gear(r,arm,'hinge'+key,x,44,5.5,3,mat='gold')
        fore=j('fore'+key,arm,(x,32,0))
        b(fore,'bronze',x,32,0,5.5,5.5,6,'bolts')
        b(fore,'pitch',x,30.5,4,5.5,6,9,'flutes')
        b(fore,'brass',x,30.5,2,6,6.5,1.5,'bolts')
        b(fore,'silver',x,30.5,7.5,6,6.5,1.5,'flutes')
        b(fore,'copper',x,33,4.5,1,1.5,6)
        gear(r,fore,'elbow'+key,x+sign*3.2,32,0,2.5,'x','steel')
        fist=j('palm'+key,fore,(x,30.5,10))
        b(fist,'steel',x,30.5,10,4,5,4,'bolts')
        for f in range(4):
            b(fist,'brass',x+sign*.25,28.6+f*1.25,12,4,1,2)
            b(fist,'bone',x-sign*1.45,28.6+f*1.25,11,1,1,2.5)
        b(fist,'brass',x-sign*1.6,32.5,10,1.5,2.5,2.5)
    # A two-bulb, working hourglass in a suspended brass cage.
    j('sand','palmL',(13,39,10))
    for sign in (-1,1):
        b('sand','gold',13,39+sign*4.5,10,6,1,6,'bolts')
        b('sand','bronze',13,39+sign*5.25,10,4,1,4)
        for i in range(3):
            b('sand','frost',13,39+sign*(1+i),10,1.5+i,1,1.5+i)
    b('sand','soul',13,39,10,1,1,1)
    for x in [10.5,15.5]:
        for z in [7.5,12.5]: b('sand','brass',x,39,z,.5,9,.5)
    # Crescent-cut pendulum scythe, the brass hand extends into the blade.
    j('scythe','palmR',(-13,30.5,10),(0,0,9))
    b('scythe','hide',-13,30,10,1.5,53,1.5,'braid')
    b('scythe','gold',-13,43,10.68,.5,17,.5)
    for y in [5,13,25,35,46,49,56]:
        b('scythe','gold',-13,y,10,2.5,1,2.5)
    for y in [8,52]:
        b('scythe','steel',-13,y,10,2,5,2,'flutes')
    b('scythe','brass',-13,3,10,3,3,3)
    b('scythe','soul',-13,1.2,10,1.5,1.5,1.5)
    b('scythe','gold',-13,59,10,1.5,8,1.5)
    b('scythe','bone',-13,63.5,10,.5,3,1)
    gear(r,'scythe','bladeGear',-13,54,10,4,mat='gold')
    for i,(x,y,w,angle) in enumerate([(-17,55,7,-9),(-22,53.8,6,-23),(-26.5,51.4,5.5,-38),(-30,47.9,5,-56),(-32,44,5,-69),(-33,40,4,-83)]):
        h=[6,5.5,4.5,3.5,2,1][i]
        k=plate(r,'scythe','blade'+str(i),x,y,10,w,h,1.5,angle,'blue')
        b(k,'steel',x,y-h*.28,10,w,1.5,2)
        b(k,'pearl',x,y-h*.43,10,w,.5,2.5)
        b(k,'brass',x,y+h*.38,10,w,1,2)
        if i<4:b(k,'soul',x,y+.25,10.9,w-.5,.5,.5)
    return r

def clips(role,parts):
    poses={
        'court':dict(times=[0,5,9,16,24,32],joints={
            'head.rx':[0,9,9,14,9,0],'foreL.rx':[0,-12,-12,-18,-12,0],
            'armL.rz':[0,7,7,12,7,0],'sand.ry':[0,34,34,115,157,180],
            'armR.rx':[0,-4,-4,-5,-3,0],'scythe.rx':[0,4,4,5,3,0]}),
        'reap':dict(times=[0,6,12,15,19,21,24,29,33],joints={
            'bust.ry':[0,17,35,35,-19,-43,-47,-16,0],
            'head.ry':[0,-11,-27,-27,14,26,32,12,0],
            'armR.rx':[0,-7,-24,-24,-41,-30,-24,-15,0],
            'foreR.ry':[0,2,18,18,-28,-36,-29,-16,0],
            'foreR.rx':[0,7,15,15,24,19,11,7,0],
            'palmR.rz':[0,28,63,63,78,82,74,25,0],
            'scythe.ry':[0,13,39,39,76,80,68,31,0],
            'armL.rz':[0,15,22,22,9,4,4,2,0],
            'root.y':[0,1.5,3,3,0,2,2,1,0]}),
        'sentence':dict(times=[0,6,12,20,24,28,31,38,44],joints={
            'armL.rx':[0,-18,-34,-34,-36,-15,-11,-4,0],
            'foreL.rx':[0,10,19,19,18,16,12,4,0],
            'foreL.ry':[0,13,18,18,30,17,12,5,0],
            'sand.rx':[0,12,29,29,155,177,180,180,180],
            'bust.ry':[0,-6,-12,-12,-13,4,5,3,0],
            'head.rx':[0,-5,-9,-9,-9,12,12,6,0]}),
        'toll':dict(times=[0,6,20,29,36,40,44,54],joints={
            'root.y':[0,1,-3,-3,-5,1.4,1.4,0],
            'head.rx':[0,-5,-14,-14,-15,10,10,0],
            'armR.rx':[0,-6,-22,-22,-31,0,0,0],
            'palmR.rx':[0,6,22,22,31,0,0,0],
            'armL.rx':[0,-7,-20,-20,-30,3,3,0],
            'pipesL.rz':[0,-2,-13,-13,-19,-9,-5,0],
            'pipesR.rz':[0,2,13,13,19,9,5,0]}),
        'fall':dict(times=[0,4,8,13,19,21],hold=True,joints={
            'root.y':[0,5,17,33,45,46],'root.rx':[0,-4,4,11,10,10],
            'bust.rx':[0,8,22,35,64,69],'head.rx':[0,17,21,36,42,45],
            'pipesL.rz':[0,-15,-36,-64,-81,-90],'pipesR.rz':[0,18,39,71,91,99],
            'aureole.y':[0,-5,-13,-4,8,9],'aureole.rx':[0,-22,-52,-103,-145,-156],
            'armL.rz':[0,23,48,59,61,62],'armR.rz':[0,-25,-43,-56,-65,-68],
            'scythe.rz':[0,26,41,52,80,91],'scythe.x':[0,-1,-5,-14,-26,-30],
            'sand.y':[0,-3,-7,4,17,18],'sand.rz':[0,-33,-88,-172,-266,-291]})}

    poses['reap']=reap(poses['reap'])
    return poses

def reap(clip):
    # The fist steers a single rigid scythe. Slide the grip down the shaft as
    # the arm extends, clear the heels on release, then return edge first.
    import numpy as np
    from clockwork import relative_angles,interpolate
    from court_preview import rot
    channels=clip['joints']
    del channels['palmR.rz'],channels['scythe.ry']
    control=[(0,-180,90,0),(4,-155,70,7),(9,-126,39,16),(13,-102,20,20),(15,-102,20,20),
             (17,-72,9,21),(19,-7,-13,22),(21,42,-20,22),(23,52,-19,21),
             (26,36,23,20),(28,15,66,14),(30,-60,83,7),(33,-180,90,0)]
    keys=[t/4 for t in range(133)]
    pose={k:[] for k in list(channels)+['palmR.rx','palmR.ry','palmR.rz','scythe.x','scythe.y']}
    prev=np.zeros(3)
    for t in keys:
        at={k:float(interpolate(list(zip(clip['times'],v)),t)) for k,v in channels.items()}
        for name,value in at.items():pose[name].append(round(value,4))
        yaw,slope,slide=interpolate(control,t)
        # Rigid blade follows the hand. Its cutting plane is level at midstroke.
        def angles(name):return np.array([at.get(name+'.r'+a,0) for a in 'xyz'])
        shoulder=rot(angles('bust'))@rot(angles('armR')+[0,0,-8])@rot(angles('foreR'))
        sy,cy=np.sin(np.deg2rad(yaw)),np.cos(np.deg2rad(yaw))
        sp,cp=np.sin(np.deg2rad(slope)),np.cos(np.deg2rad(slope))
        tangent=np.array([cy,0,sy]); reach=np.array([sy*cp,-sp,-cy*cp])
        weapon=np.array([-tangent,-reach,np.cross(tangent,reach)]).T
        steel=rot([0,0,9])
        target=shoulder.T@weapon@steel.T
        prev=relative_angles(target,prev)
        for i,k in enumerate(['rx','ry','rz']):pose['palmR.'+k].append(round(float(prev[i]),4))
        slip=steel@[0,-2*slide,0]
        for i,k in enumerate(['x','y']):pose['scythe.'+k].append(round(float(slip[i]),4))
    return dict(times=keys,joints=pose,sampled=True)

def latepose():
    return {'porcelainL':[0,-47,0,5,0,-1.7],'porcelainR':[0,47,0,-5,0,-1.7],
            'pipesL':[0,0,-17],'pipesR':[0,0,17]}

def skins():
    r=build()
    before=court.motions
    court.motions=clips
    try: data=r.build()
    finally: court.motions=before
    (ASSETS/'rigs'/f'{ID}.json').write_text(json.dumps(data,separators=(',',':'))+'\n','utf8')
    for stage in range(2):
        def phase(image):
            if not stage:return image
            out=image.copy()
            transform={c:court.ramps['ember'][i] for tone in ['frost','soul'] for i,c in enumerate(court.ramps[tone])}
            transform.update({c:court.ramps['wine'][i] for i,c in enumerate(court.ramps['velvet'])})
            out.putdata([transform.get(px,px) for px in image.get_flattened_data()])
            return out
        skin=phase(r.image)
        suffix='_cracked' if stage else ''
        skin.save(SKINS/(ID+suffix+'.png'))
        phase(r.emit).save(SKINS/(ID+('_red' if stage else '')+'_glow.png'))
        src=io.BytesIO()
        skin.save(src,format='PNG')
        bb=r.bbmodel(data,src.getvalue(),0,suffix)
        if stage:
            def move(n,delta):
                if isinstance(n,str):
                    el=els[n]
                    for key in ['from','to','origin']:el[key]=[a+b for a,b in zip(el[key],delta)]
                    return
                pose=latepose().get(n['name'],[0]*6)
                d=(pose+[0]*3)[3:6]
                delta=[a+b*c for a,b,c in zip(delta,d,[-1,-1,1])]
                n['origin']=[a+b for a,b in zip(n['origin'],delta)]
                n['rotation']=[a+b*c for a,b,c in zip(n['rotation'],pose,[-1,-1,1])]
                for child in n['children']:move(child,delta)
            els={e['uuid']:e for e in bb['elements']}
            for top in bb['outliner']:move(top,[0,0,0])
        (MODELS/'endgame').mkdir(exist_ok=True)
        (MODELS/'endgame'/(ID+suffix+'.bbmodel')).write_text(json.dumps(bb,separators=(',',':'))+'\n','utf8')
    print(ID,len(bb['elements']),'cuboids',len(data['parts']),'joints, sheet',r.sz)

if __name__=='__main__': skins()
