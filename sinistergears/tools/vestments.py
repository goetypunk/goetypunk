"""Layered brocade, hidden machinery and a hinged illuminated missal."""

def sleeve(r,chest,s):
    import math
    side='R' if s<0 else 'L'
    x,y,z=(-8.15 if s<0 else 8.1),25,.1
    tilt,roll=(-12,15) if s<0 else (-22,4)
    dy,dz=(11,6.5) if s<0 else (9,7.2)
    upper,lower=6.1,(8.6 if s<0 else 7.5)
    beta=math.acos((dy*dy+dz*dz-upper**2-lower**2)/(2*upper*lower))
    alpha=math.degrees(math.atan2(-dz,dy)+math.atan2(lower*math.sin(beta),upper+lower*math.cos(beta)))
    beta=math.degrees(beta)
    base=r.joint('arm'+side,chest,(x,y,z),(tilt+alpha,0,roll))
    arm=r.joint('forearm'+side,base,(x,y-upper,z),(-beta,0,0))
    wrist=r.joint('fist'+side,arm,(x,y-upper-lower,z),(beta-alpha,0,0))
    def layer(id,parent,torn=False):
        name=r.joint(id+side,parent,r.nodes[parent]['org'])
        if torn:r.nodes[name]['damage']=1 if s<0 else 2
        else:r.nodes[name]['until']=0 if s<0 else 1
        return name
    b=r.box
    b(base,'plate',x,y-2.9,z,4,7,4.5,'flutes')
    b(base,'steel',x,y-.8,z+2.35,1.5,4,.5)
    b(base,'wine',x,y+1.8,z,5,2.5,6,'braid')
    b(base,'brass',x,y+2.88,z,5.5,.5,6.5)
    shoulder=layer('chasuble',base)
    b(shoulder,'wine',x,y-.6,z,6,5.5,7,'church')
    b(shoulder,'velvet',x,y-3.98,z,6,3,6.5,'braid')
    b(shoulder,'gold',x,y-3.18,z,6.5,1,7.5)
    fray=layer('tornSleeve',base,True)
    b(fray,'wine',x,y+.37,z-1,5.5,4.5,5,'braid')
    b(fray,'velvet',x+s*2.38,y-1.94,z-2,1.5,6,2)
    y-=upper
    b(arm,'steel',x,y-2.7,z,3.5,6.5,3.5,'flutes')
    b(arm,'plate',x,y,z,4.5,4,4.5,'bolts')
    b(arm,'bronze',x+s*2.19,y,z,1.5,3,3)
    b(arm,'worn',x+s*3.,y,z,.5,1.5,1.5)
    b(arm,'brass',x,y-lower+3.1,z,4.5,1.5,4.5)
    b(arm,'pitch',x,y-lower+2.18,z,3,2.5,3)
    bell=layer('chasubleCuff',arm)
    b(bell,'wine',x,y-.5,z,6.5,4.5,6,'braid')
    b(bell,'velvet',x,y-2.95,z,6,3.5,6.5,'braid')
    b(bell,'wine',x,y-lower+4.31,z,6.5,3,7.5,'braid')
    b(bell,'gold',x,y-lower+3.31,z,7,.5,8)
    hem=layer('tornSleeveCuff',arm,True)
    b(hem,'wine',x,y-lower+4.08,z,5.5,2.5,5.5,'braid')
    b(hem,'brass',x,y-lower+3.05,z,6,.5,6)
    y-=lower
    if s<0:
        z+=1.46
        b(wrist,'velvet',x,y-.2,z-2.63,3,3,4,'braid')
        b(wrist,'bronze',x-1.25,y,z-.43,1.5,3,3.5)
        for h in (-1.02,0,1.02):
            b(wrist,'worn',x-.21,y+h,z+.93,3.5,1,1.5)
        b(wrist,'gold',x,y,z+1.66,1,1,.5)
        b(wrist,'bronze',x+1.43,y+.50,z-.1,1.5,2,2)
    else:
        b(wrist,'velvet',x,y-.5,z-2.17,4,2.5,3.5,'braid')
        b(wrist,'bronze',x,y-.67,z-1.43,4,2,2)
        for i in range(-1,2):b(wrist,'worn',x+1.15*i,y-1.38,z-.45,1,1.5,2.5)
    return wrist,(x,y,z)

def dress(r):
    b=r.box
    for name,p in r.nodes.items():
        if name=='body' or name.startswith('leg'):continue
        def up(v):return (v[0],v[1]+2.5,v[2])
        p['org']=up(p['org'])
        p['boxes']=[(k,up(pos)) for k,pos in p['boxes']]
    def drape(name,parent,until=2,damage=0):
        q=r.joint(name,parent,r.nodes[parent]['org'])
        r.nodes[q]['until']=until
        r.nodes[q]['damage']=damage
        return q
    # The legs, tensioners and chest piston continue uninterrupted under the cloth.
    for s,side in [(-1,'R'),(1,'L')]:
        leg='leg'+side
        b(leg,'plate',2.4*s,12.7,0,3.5,6.5,3.5,'flutes')
        b(leg,'steel',2.4*s,13,1.48,2,6,1)
        b(leg,'brass',2.4*s,10.8,1.6,2.5,1.5,1)
        b(leg,'steel',2.4*s,7.23,2.27,3,2,1.5)
        b(leg,'ember',2.4*s,7.23,3.11,1,1,.5)
        b('chest','bronze',s*3.47,20.36,3.93,2,6,1.5,'flutes')
        b('chest','steel',s*3.47,17.4,4.24,2.5,1.5,1.5)
        b('chest','steel',s*4.52,25.25,-3.96,2,8,2,'flutes')
        # The uninterrupted lower hem covers the boots. Panels split on
        # alternate sides, exposing brass, pistons and one torn gold tassel.
        whole=drape('skirt'+side,'robe',0 if s==1 else 1)
        b(whole,'velvet',s*3.05,10.8,-.25,6,20.5,10.5,'braid')
        b(whole,'wine',s*3.48,7.16,-.32,7,13.5,11,'braid')
        b(whole,'wine',s*3.83,3.04,-.32,7.5,5.5,12,'braid')
        b(whole,'gold',s*3.91,.73,-.32,8,1,12.5)
        b(whole,'brass',s*3.75,4.27,-.32,7.5,.5,12)
        b(whole,'wine',s*2.68,13.43,5.68,4,22,1,'church')
        b(whole,'gold',s*2.68,2.59,5.8,4,1,1)
        ripped=drape('remnant'+side,'robe',damage=1 if s==1 else 2)
        b(ripped,'velvet',s*3.6,11.3,-4.32,7,18.5,3,'braid')
        b(ripped,'wine',s*6.02,13.1,-.28,1.5,16.5,9.5,'braid')
        b(ripped,'brass',s*6.05,4.91,-.6,2,1,8.5)
        for k in range(3):
            h=(5,7.5,11)[k]+(1.5 if s<0 else 0)
            b(ripped,'wine' if k!=1 else 'velvet',s*(1.56+k*1.41),21-h/2,5.21,1.5,h,1,'braid')
            b(ripped,'brass',s*(1.56+k*1.41),21-h,5.23,1,.5,1)
    # Back cape stops around the working brass wheel, leaving only it exposed.
    b('robe','velvet',0,13.48,-5.27,11,19.5,1.5,'church')
    b('robe','gold',0,3.95,-5.48,11.5,1,1.5)
    b('robe','velvet',0,11.59,5.21,2.5,22,1,'scroll')
    b('robe','brass',0,1.1,5.35,2.5,1,1)
    b('chest','plate',0,21,0,10,9,7,'flutes')
    b('chest','pitch',0,27,0,9,6.5,7)
    b('chest','blue',0,23.5,3,5,6,1.5,'vents')
    cloak=drape('cope','chest',1)
    b(cloak,'wine',0,23.64,-.33,12,11,10.5,'braid')
    b(cloak,'gold',0,18.25,-.33,12.5,1,11)
    b(cloak,'velvet',0,26.24,-5.08,11,8,2.5,'church')
    for s in (-1,1):
        b(cloak,'wine',s*3.49,25.3,5.01,4.5,9,1.5,'braid')
        b(cloak,'bone',s*3.39,25.44,5.91,1,9,.5)
        b(cloak,'gold',s*4.25,25.43,5.91,.5,9,.5)
    # Keep the coif behind the jaw. Even reading the missal at maximum
    # forward tilt leaves the entire painted face above the front collar.
    b('chest','wine',0,28.36,-.3,12.5,2,10,'braid')
    b('chest','gold',0,29.18,-.34,11,.5,9)
    b('chest','velvet',0,29.6,-1.56,9,1,6,'braid')
    b('head','velvet',0,31.84,-2.81,9,4,3.5,'braid')
    taper(r)

def taper(r):
    # Take the seams in along X. Preserve the face, mitre, book, staff and
    # grip dimensions. Translate each entire hand with the shoulder bearing.
    offsets={}
    for key,p in r.nodes.items():
        parent=p['parent']
        offset=offsets.get(parent,0.)
        if key in ('armL','armR'):offset=.72 if key=='armR' else -.72
        offsets[key]=offset
        if key.startswith(('head','clock')) or parent=='head':continue
        def place(pos):
            x,y,z=pos
            return (x+offset if offset else x*.895,y,z)
        p['org']=place(p['org'])
        boxes=p['boxes']
        p['boxes']=[]
        for (mat,dims,dec),pos in boxes:
            w,h,d=dims
            if not offset or key.startswith(('chasuble','tornSleeve')) or key.startswith('arm') and pos[1]>20:
                w=max(1,round(w*.895))
            r.box(key,mat,*place(pos),w/2,h/2,d/2,dec)

def missal(r,a,x,y,z):
    b=r.box
    y-=1
    p=r.joint('missal',a,(x,y+1,z),(-83,143.8,-21.5))
    b(p,'velvet',x,y+1,z-.98,6,8.5,1,'church')
    b(p,'bone',x,y+1,z-.1,5.5,7.5,1,'vellum')
    b(p,'brass',x+2.95,y+1,z+.02,1,8.5,2,'flutes')
    for d in (-2.23,1,4.24):
        b(p,'gold',x+2.95,y+d,z,1.5,.5,2.5)
    f=r.joint('cover',p,(x+2.83,y+1,z+.67))
    b(f,'velvet',x,y+1,z+1.26,6,8.5,1,'church')
    b(f,'bone',x,y+1,z+.54,5.5,7.5,.5,'vellum')
    for s in (-1,1):
        b(f,'gold',x-2.55,y+1+s*3.55,z+1.72,1.5,1.5,.5)
    leaf=r.joint('leaf',p,(x+2.65,y+1,z+.18))
    b(leaf,'bone',x,y+1,z+.2,5.5,7.5,.5,'vellum')
    b(leaf,'ember',x+1.69,y-2.54,z+.21,.5,2,.5)
