"""The Clockwork Court. Author coordinates are pixels, +Y up, +Z toward the viewer.
Each articulated part has a neutral, absolute origin. Bake at 2 texels/pixel into
the in-game Java rig, painted skin, luminous mask and editable Blockbench project.
Requires Pillow. No external assets or downloads.
"""
from pathlib import Path
import math, json, base64, uuid, io, random
from PIL import Image,ImageDraw
from corvid import rects
from clockwork import motions
import royal,vestments

ROOT=Path(__file__).resolve().parents[1]
ASSETS=ROOT/'src/main/resources/assets/sinistergears'
MODELS=ROOT/'artwork'
SKINS=ASSETS/'textures/entity'
names=['cursed_soldier','ominous_knight','profane_bishop','soul_chariot','iron_queen','false_king']
ramps={
'pitch':'090913 10101b 181925 222333 323347 48485f 67667b',
'plate':'0c101c 1a1b29 272a3b 363a4d 4b5164 6a7382 9a9fab',
'blue':'0b0b17 151523 1c2031 292d44 3c465f 555f79 858ba2',
'worn':'17151e 312c37 454452 595868 797886 9d9ba4 cdc7bd',
'bone':'281a24 584146 7b5d59 a58571 cba88d ead1ad f9e5be',
'steel':'0d1021 24263c 3c455f 5c6e80 8497a4 b7c3c4 f7efda',
'silver':'171422 393440 5b5864 827f89 abb0b6 e5ded3 fff6dc',
'brass':'301821 552929 7c412c a96132 d89140 f4ba62 ffdf94',
'bronze':'21131b 442125 633431 874b34 b26942 d7945a f4bb7c',
'gold':'412029 763626 995125 c67b28 eca143 ffd576 fff3b8',
'copper':'301425 532231 853733 af513a dc7951 f6a36a ffd28d',
'hide':'170e1a 251623 3d242d 603436 81483a a06542 d8965f',
'wine':'160c1b 281120 431628 621c2c 902236 bb3545 ef5d50',
'royal':'120d1b 23132e 341c3d 522551 733464 9f477a ca7896',
'velvet':'0e0b16 17101f 23162d 37213c 522e50 794569 b37787',
'soul':'08202e 0b404e 0a6d74 12a6a7 27d2c1 77ffe2 d9ffef',
'frost':'0e1b31 152a49 23446e 3476a0 68bdd7 ade9f6 ecffff',
'pewter':'100f1a 23222b 32333c 424653 5d626c 84868c c9c5bb',
'patina':'16131c 2f2328 463132 644738 876449 b18a60 d0b07c',
'enamel':'191826 373440 655c63 93858a bbb1ac e5d4c3 fff1dc',
'ember':'290d22 5c112a 901c35 c52539 ef4a38 ff9154 fff0a3',
'pearl':'1a1928 373543 655964 8f7877 bca097 edd2b2 fff5d3',
}
ramps={k:[tuple(bytes.fromhex(c))+(255,) for c in colors.split()] for k,colors in ramps.items()}

class Rig:
    def __init__(self,id):
        self.id=id
        self.nodes={}
        self.uv={}
        self.joint('body',None,(0,0,0))
    def joint(self,name,parent='body',org=(0,0,0),rot=(0,0,0)):
        assert name not in self.nodes
        self.nodes[name]=dict(parent=parent,org=org,rot=rot,boxes=[])
        return name
    def box(self,bone,m,x,y,z,w,h,d,orn=''):
        dims=tuple(round(q*2) for q in (w,h,d))
        assert all(q>0 and abs(q/2-r)<1e-4 for q,r in zip(dims,(w,h,d))), (m,w,h,d)
        key=(m,dims,orn)
        self.uv.setdefault(key,None)
        self.nodes[bone]['boxes'].append((key,(x,y,z)))
    def uv_pack(self):
        for size in (128,256,512,1024):
            rows=[]
            for key in sorted(self.uv,key=lambda t:-(t[1][1]+t[1][2])):
                m,(w,h,d),orn=key
                sw,sh=2*(w+d)+1,h+d+1
                if sw>size or sh>size:break
                row=next((r for r in rows if r[0]+sw<=size and r[2]>=sh),None)
                if row is None:
                    y=sum(r[2] for r in rows)
                    if y+sh>size:break
                    row=[0,y,sh]
                    rows.append(row)
                self.uv[key]=row[:2]
                row[0]+=sw
            else:
                self.sz=size
                break
        else:raise ValueError('skin overflow')
        self.image=Image.new('RGBA',(size,size))
        self.emit=Image.new('RGBA',(size,size))
        for key,(u,v) in self.uv.items():
            m,(w,h,d),orn=key
            for face,x,y,a,b in rects(u,v,w,h,d):
                im,em=paint(m,a,b,orn,face)
                self.image.paste(im,(x,y))
                self.emit.paste(em,(x,y))
    def build(self):
        self.uv_pack()
        parts=[]
        for name,node in self.nodes.items():
            parent=node['parent']
            org=node['org']
            def delta(a,b):
                return [round((i-j)*s,4) for i,j,s in zip(a,b,[2,-2,-2])]
            p=dict(name=name,parent=parent,pivot=delta(org,self.nodes[parent]['org'] if parent else [0]*3),rotation=list(node['rot']),boxes=[],damage=node.get('damage',0))
            if 'until' in node:p['until']=node['until']
            for idx,(key,center) in enumerate(node['boxes']):
                dims=key[1]
                pos=[round(a-d/2,4) for a,d in zip(delta(center,org),dims)]
                # Separate flush rivets / overlapping plate seams by a few hundredths of a texel.
                layer={'pitch':0,'blue':1,'plate':2,'wine':3,'bronze':4,'worn':5,'steel':6,
                       'brass':7,'silver':8,'gold':9,'soul':10,'ember':10}.get(key[0],3)
                expand=round(layer*.008+((len(parts)*23+idx*11)%19)*.0004,5)
                p['boxes'].append(pos+list(dims)+self.uv[key]+[expand])
            parts.append(p)
        clips=motions(self.id,parts)
        assert all(k.split('.')[0] in self.nodes for c in clips.values() for k in c['joints'])
        return dict(size=self.sz,parts=parts,clips=clips)
    def save(self):
        data=self.build()
        (ASSETS/'rigs').mkdir(exist_ok=True,parents=True)
        SKINS.mkdir(exist_ok=True,parents=True)
        MODELS.mkdir(exist_ok=True,parents=True)
        (ASSETS/'rigs'/(self.id+'.json')).write_text(json.dumps(data,separators=(',',':'))+'\n','utf8')
        self.emit.save(SKINS/(self.id+'_glow.png'))
        (MODELS/'battle_wear').mkdir(exist_ok=True)
        for stage,ending in enumerate(['','_cracked','_fractured']):
            image=damage_skin(self,stage) if stage else self.image
            image.save(SKINS/(self.id+ending+'.png'))
            src=io.BytesIO()
            image.save(src,format='PNG')
            bb=self.bbmodel(data,src.getvalue(),stage,ending)
            out=MODELS/'battle_wear' if stage else MODELS
            (out/(self.id+ending+'.bbmodel')).write_text(json.dumps(bb,ensure_ascii=False,separators=(',',':'))+'\n','utf8')
        print(self.id,len(data['parts']),'joints',len(bb['elements']),'cuboids',self.sz,'px')
    def bbmodel(self,data,raw,stage,ending):
        def uid(n):return str(uuid.uuid5(uuid.NAMESPACE_DNS,'sinistergears.'+self.id+'.'+n))
        arrays,groups,tree=[],{},[]
        for n in data['parts']:
            if n['damage']>stage or n.get('until',2)<stage:continue
            name=n['name']
            parent=groups.get(n['parent'],dict(origin=[0,0,0],children=tree))
            origin=[round(a+b*s,4) for a,b,s in zip(parent['origin'],n['pivot'],(-1,-1,1))]
            # Shield wear follows guard charges, independently of the HP skin.
            visible=name not in ('split1','split2')
            group=dict(name=name,origin=origin,rotation=[v*s for v,s in zip(n['rotation'],[-1,-1,1])],uuid=uid(name),
                       export=True,visibility=visible,isOpen=False,children=[])
            groups[name]=group
            parent['children'].append(group)
            for i,(x,y,z,w,h,d,u,v,expand) in enumerate(n['boxes']):
                key=self.nodes[name]['boxes'][i][0]
                a=[round(origin[0]-x-w,4),round(origin[1]-y-h,4),round(origin[2]+z,4)]
                id=uid(name+'.'+str(i))
                group['children'].append(id)
                arrays.append(dict(name=key[2] or key[0],type='cube',uuid=id,box_uv=True,autouv=0,origin=origin,uv_offset=[u,v],inflate=expand,visibility=visible,
                    **{'from':a},to=[round(z+q,4) for z,q in zip(a,(w,h,d))],faces={face:dict(texture=0) for face in ['north','east','south','west','up','down']}))
        png='data:image/png;base64,'+base64.b64encode(raw).decode('ascii')
        return dict(meta=dict(format_version='4.10',model_format='modded_entity',box_uv=True),name=self.id+ending,
            model_identifier=self.id,resolution=dict(width=self.sz,height=self.sz),elements=arrays,outliner=tree,
            textures=[dict(name=self.id+ending+'.png',id='0',uuid=uid('texture'),width=self.sz,height=self.sz,
                           uv_width=self.sz,uv_height=self.sz,source=png,mode='bitmap',internal=True)])

def paint(mat,w,h,orn,face):
    im=Image.new('RGBA',(w,h))
    glow=Image.new('RGBA',(w,h))
    pen=ImageDraw.Draw(im)
    def dot(x,y,m,c):
        if 0<=x<w and 0<=y<h:
            color=ramps[m][max(0,min(6,c))]
            im.putpixel((x,y),color)
            if m in ('soul','ember','frost') and c>=2: glow.putpixel((x,y),color)
            else:glow.putpixel((x,y),(0,0,0,0))
    def line(x,y,x1,y1,m,c):
        n=max(abs(x1-x),abs(y1-y),1)
        for i in range(n+1):dot(round(x+(x1-x)*i/n),round(y+(y1-y)*i/n),m,c)
    front=face=='front'
    upright=face not in ('top','bottom')
    metal=mat not in ('velvet','wine','royal','hide','soul','ember','frost')
    for y in range(h):
        for x in range(w):
            p=(x*259+y*487+w*29+h*53+x*y*11)%101
            shade=3+int(p<8)-int(p>93)
            if metal:
                if x+y//3 in [w//4,w//4+1] and w>6:shade+=1
                if (y==h-1 and h>3) or (x==w-1 and w>4):shade-=2
                elif y==0 or x==0:shade+=1
                elif (y==h-2 and h>6) or (x==w-2 and w>6):shade-=1
                if y==0 and x<w*.4:shade+=1
                if mat=='pitch':shade-=1
                if mat in ('gold','brass','steel','silver') and x%7==1:shade+=1
            elif mat in ('soul','ember','frost'):
                shade=3+int(0<x<w-1)+int(0<y<h-1)+int(x==w//2 or y==h//2)
            else:
                shade+=(0,1,1,0,-1,-1,0)[(x+y//9)%7]-int(y>h*.87)
            if face=='top':shade+=1
            if face=='bottom':shade-=1
            if orn=='fissure':shade=0
            dot(x,y,mat,shade)
    if orn in ('bolts','coat','church','bars','banner','gate','shield','cathedral','pad','scroll','vents') and min(w,h)>=5 and upright:
        trim='brass' if orn not in ('bolts','vents') else 'worn'
        for y in [0,h-2]:line(0,y,w-1,y,trim,4 if y==0 else 2)
        for x in [1,w-2]:
            for y in [1,h-3]:
                dot(x,y+1,'pitch',0)
                dot(x,y,trim,5)
    if orn=='bars' and upright and w>5:
        for x in range(2,w-2,3):
            line(x,2,x,h-3,'pitch',0)
            line(x+1,2,x+1,h-3,'brass',4)
    if orn=='vents' and w>=6 and h>=6 and upright:
        for i in range(2,h-2,3):
            line(2,i,w-3,i,'pitch',0)
            line(3,i+1,w-4,i+1,'soul',2+i%3)
    if orn=='flutes' and upright:
        for x in range(1,w,4):
            line(x,1,x,h-2,mat,1)
            line(x+1,1,x+1,h-2,mat,5)
    if orn in ('coat','banner','church','cathedral','pad','scroll','gate','shield') and min(w,h)>=6 and upright:
        for x in [1,w-2]:line(x,1,x,h-2,'brass',3)
        if orn=='cathedral':
            for c in range(4,w-2,6):
                for i in range(-2,3):
                    line(c+i,2+abs(i),c+i,h-4,'brass' if abs(i)==2 else 'pitch',3 if abs(i)==2 else 1)
                    if abs(i)<2:line(c+i,4+abs(i),c+i,h-6,'soul',2+(i==0))
        elif orn in ('coat','banner','shield','pad','church','gate'):
            cx=w//2
            cy=round(h*(.5 if orn=='shield' else .4))
            r=min(cx-2,cy-1,(h-cy-1)//2,5)
            if r>=1:
                for i in range(-r,r+1):
                    spread=r-abs(i)
                    line(cx-spread,cy+i,cx+spread,cy+i,'pitch',1)
                    for x in [cx-spread,cx+spread]:dot(x,cy+i,'brass',4)
                for i in range(0,2):
                    line(cx+i-1,2,cx+i-1,h-3,'gold',3+i)
                line(cx-r,cy,cx+r,cy,'gold',4)
                if orn!='church':
                    for x in range(-1,2):
                        for y in range(abs(x)-2,3-abs(x)):dot(cx+x,cy+y,'soul' if orn!='banner' else 'ember',5-abs(x)-abs(y))
                for x in range(2,cx-1):
                    y=h-3-round((cx-x)*.55)
                    dot(x,y,'brass',4)
                    dot(w-1-x,y,'brass',4)
        elif orn=='scroll':
            for y in range(2,h-2,4):
                line(2,y+2,4,y,'gold',4)
                line(w-3,y+2,w-5,y,'gold',4)
    if orn=='braid' and upright and min(w,h)>=5:
        for x in range(w):
            shade=[1,2,3,4,3,2][(x+2)%6]
            for y in range(h):
                dot(x,y,mat,shade-int(y>h*.87)+int(y<2))
                if y in (h-3,h-2) and (x+y)%3:dot(x,y,'brass',3)
    if orn=='sword' and upright and w>=4:
        for y in range(h):
            for x in range(w):dot(x,y,'steel',max(1,6-min(x,w-1-x)-int(x>=w//2)))
            if w>=6:
                dot(w//2,y,'pitch',3)
                if y%7 in (2,3,4):dot(w//2,y,'soul',3)
    if orn.startswith('shard') and front:
        code,x,y=orn.split('_')
        x,y=int(x),int(y)
        original='king' if code=='shardK' else 'maiden'
        whole,_=paint(mat,20 if code=='shardK' else 16,18,original,face)
        cols,rows=royal.plate_grid(code=='shardK')
        for i in range(w):
            for j in range(h):im.putpixel((i,j),whole.getpixel((cols[x+i],rows[y+j])))
    if orn=='vellum' and face in ('front','back') and w>6:
        for yy in range(2,h-1,2):
            for xx in range(1,w-1):
                if (yy*3+xx*5)%11<9:dot(xx,yy,'wine' if yy==2 else 'bronze',1)
        dot(1,1,'ember',4)
        dot(2,1,'brass',4)
    if orn in ('king','maiden','bishop','visor','knight','furnace') and front:
        mask(w,h,orn,dot,line)
    return im,glow

def mask(w,h,orn,dot,line):
    if orn=='king':
        assert (w,h)==(20,18)
        for y in range(h):
            for x in range(w):
                edge=min(x,19-x)
                shade=([1,2,3,3,4,4,5,4,4,5][edge]+int(y<5)-int(y>14)-int(y>16))
                if x>10:shade-=int(edge>4)
                if (y,x) in ((8,4),(9,5),(8,15),(9,14)):shade=6
                dot(x,y,'gold',shade)
        for s in (-1,1):
            p=lambda k: 9-k if s==-1 else 10+k
            for i,y in enumerate([3,2,2,2,2,3]):
                dot(p(2+i),y,'brass',3)
            for i,y in enumerate([7,6,5,5,5,6,7]):
                dot(p(2+i),y,'pitch',0)
                if i in (1,5):dot(p(2+i),y-1,'pitch',1)
                dot(p(2+i),y+1,'gold',5 if i<4 else 4)
            for i,y in enumerate([14,14,14,14,13,13,12,11,10,9]):
                dot(p(i),y,'pitch',0)
                dot(p(i),y+1,'brass',2)
                if i>=6:dot(p(i),y-1,'gold',5)
            dot(p(1),10,'brass',2)
        line(9,6,9,10,'gold',6)
        line(10,7,10,10,'brass',3)
        line(8,11,11,11,'brass',2)
        line(7,15,12,15,'gold',4)
        line(8,16,11,16,'gold',5)
    elif orn=='maiden':
        assert (w,h)==(16,18)
        for y in range(h):
            for x in range(w):
                edge=min(x,15-x)
                shade=([1,3,4,4,5,5,5,5][edge]+int(y<4)-int(y>14)-int(x>10))
                dot(x,y,'enamel',shade)
        for s in (-1,1):
            p=lambda k:7-k if s==-1 else 8+k
            for i,y in enumerate([5,4,4,4,5]):
                dot(p(i+2),y,'enamel',3)
            for i,y in enumerate([7,8,8,8,7]):
                dot(p(i+2),y,'pitch',1)
                dot(p(i+2),y+1,'enamel',4)
            dot(p(4),10,'enamel',6)
            dot(p(1),11,'enamel',3)
            for y in [2,10,15]:dot(p(7),y,'worn',6)
        line(7,6,7,10,'enamel',6)
        line(8,6,8,10,'enamel',4)
        line(5,14,10,14,'velvet',1)
        line(6,13,9,13,'enamel',3)
        line(6,15,9,15,'enamel',5)
        for x in [4,11]:line(x,15,x,17,'worn',2)
    else:
        mid=w//2
        y=h//2-1
        for x in range(w):
            off=abs(x-mid)
            t=y-(off//3 if orn=='knight' else 0)
            for j in range(3):dot(x,t+j,'pitch',0)
            if orn=='bishop':
                if off in [2,3,4]:
                    dot(x,t+1,'ember',5)
                    dot(x,t+2,'ember',3)
            elif orn=='furnace':
                if off>1 and off<mid-2:dot(x,t+1,'ember',4)
            elif off<mid-2 and off>0:
                dot(x,t+1,'frost' if orn=='knight' else 'soul',6 if off in (2,3) else 3)
            if orn in ('visor','knight','furnace'):
                if x%3==1:
                    line(x,t+3,x,h-2,'pitch',0)
                    dot(x,t+3,'brass',3)
                dot(x,t-1,'steel' if orn=='knight' else 'pewter',3 if x%4!=0 else 4)
            else:
                dot(x,h-2,'brass',3)
        for x in (mid-1,mid):
            line(x,0,x,h-1,'gold' if orn=='bishop' else 'worn',5 if x==mid else 2)

def crest(r,node,y,z,scale=1,mat='brass',gem='soul',x=0):
    b=r.box
    gemnode=r.joint(node+'Seal'+str(len(r.nodes)),node,(x,y,z),(0,0,45))
    b(gemnode,mat,x,y,z,4*scale,4*scale,1)
    b(gemnode,'pitch',x,y,z+.48,3*scale,3*scale,1)
    b(gemnode,gem,x,y,z+.93,2*scale,2*scale,.5)
    return gemnode

def gear(r,node,name,x,y,z,radius,axis='z',mat='brass'):
    g=r.joint(name,node,(x,y,z),(0,90 if axis=='x' else 0,0))
    n=8 if radius<=4 else 12
    b=r.box
    for i in range(n):
        rot=r.joint(name+'t'+str(i),g,(x,y,z),(0,0,i*360/n))
        b(rot,mat,x,y+radius-.65,z,2 if n==8 else 2.5,1.5,1)
        if i%2==0:b(rot,mat,x,y+radius-1.6,z,3 if n==8 else 4,1.5,1)
    b(g,'pitch',x,y,z,radius+1,radius+1,1.5,'bolts')
    b(g,'bronze',x,y,z,radius-.5,radius-.5,2)
    b(g,'soul',x,y,z,1.5,1.5,2.5)

def sword_arm(r,chest,x,y,z,large=False):
    """The hand and blade share a single wrist. The cutting plane is the elbow's swing plane."""
    b=r.box
    shoulder=r.joint('armR',chest,(x,y,z),(-7,0,-6 if large else -4))
    w=6 if large else 5
    b(shoulder,'pitch',x,y-2.6,z,3.5,6.5,3.5,'flutes')
    b(shoulder,'blue',x,y,z,w,4.5,w+1,'pad')
    b(shoulder,'brass',x,y-1.8,z,w+.5,1,w+1.5)
    b(shoulder,'blue',x-.35,y-2.95,z,w-.5,1.5,w+.5,'bolts')
    b(shoulder,'blue',x,y+1.94,z,w-1.5,2,w-.5)
    b(shoulder,'brass',x,y+2.83,z,w-2,1,w-1)
    if large:
        b(shoulder,'steel',x-.5,y+4.35,z,1.5,3,1.5)
        b(shoulder,'brass',x-.5,y+5.9,z,1,1,1)
    y-=5.8 if large else 5.2
    lower=r.joint('forearmR',shoulder,(x,y,z),(-53 if large else -59,0,0))
    b(lower,'pitch',x,y,z,4.5,4,4)
    b(lower,'bronze',x-2.26,y,z,1,3,3)
    b(lower,'steel',x-2.81,y,z,.5,1.5,1.5)
    b(lower,'plate',x,y-3.1,z,4.5,5,4.5)
    b(lower,'blue',x,y-3.55,z+1.8,4,4.5,1.5)
    b(lower,'brass',x,y-5.05,z,5,1,5)
    b(lower,'pitch',x,y-5.95,z,3,2.5,3)
    y-=7.65 if large else 7.25
    # The curled fingers wrap right around the grip. The knuckles point away
    # from the arm, while the thumb is immediately under the crossguard.
    fist=r.joint('fistR',lower,(x,y,z),(93,0,0))
    b(fist,'pitch',x,y,z,3.5,4,3.5)
    b(fist,'blue',x-1.68,y,z,1,4,4)
    b(fist,'worn',x-2.1,y,z,.5,3.5,3)
    for i in range(4):
        b(fist,'plate' if i%2 else 'worn',x-.32,y+1.5-i,z+1.7,3.5,1,1)
        b(fist,'plate',x+1.52,y+1.5-i,z+.61,1,1,2.5)
    b(fist,'steel',x+1.38,y+1.44,z-.36,1.5,1.5,2.5)
    # Quarter turn about the hilt (local Y), not the tilt of the wrist. The
    # flat is sideways, both sharpened edges and the guard run fore and aft.
    sword=r.joint('blade',fist,(x,y,z),(0,90,0))
    length=25 if large else 12
    b(sword,'hide',x,y+.25,z,1.5,8,1.5,'flutes')
    b(sword,'brass',x,y-3.85,z,2.5,2,2.5)
    b(sword,'soul',x,y-5.1,z,1.5,1,1.5)
    b(sword,'brass',x,y+3.45,z,10 if large else 8,1.5,2)
    for i in (-1,1):
        wing=r.joint('quillon'+str(i),sword,(x+i*3,y+3.4,z),(0,0,-i*24))
        b(wing,'gold',x+i*4.4,y+3.4,z,3.5,1,1.5)
    b(sword,'blue',x,y+4.4,z,4.5,3,1.5,'bolts')
    crest(r,sword,y+3.5,z+.75,.5)
    width=3.5 if large else 2.5
    b(sword,'steel',x,y+4+length/2,z,width,length,1,'sword')
    for i in (-1,1):
        b(sword,'silver',x+i*(width/2+.18),y+4.5+length/2,z,.5,length-1,.5,'edge')
    b(sword,'silver',x,y+4+length+1,z,2,2,1,'sword')
    b(sword,'silver',x,y+4+length+2.9,z,1,2,.5)

def stack(r,node,x,y,z,h=7,bore=2):
    b=r.box
    b(node,'plate',x,y+h/2,z,bore,h,bore,'flutes')
    for ay in (y+1,y+h-1):
        b(node,'brass',x,ay,z,bore+1,1,bore+1)
    b(node,'pitch',x,y+h+.1,z,bore-.5,.5,bore-.5)
    b(node,'ember',x,y+h+.3,z,bore-1,.5,bore-1)

def legs(r,x,h,z=0,trim='brass'):
    for s,side in [(-1,'R'),(1,'L')]:
        xx=x*s
        leg=r.joint('leg'+side,'body',(xx,h,z))
        b=r.box
        b(leg,'pitch',xx,h*.65,z,3,h*.5 if h%1==0 else 5,3)
        b(leg,'bronze',xx,5.9,z-.6,4,4,3)
        b(leg,'plate',xx,4.65,z+.1,4,6,4,'bolts')
        b(leg,'blue',xx,7.15,z+1.5,4.5,3,2,'pad')
        b(leg,'steel',xx,6.8,z+2.5,2,1.5,.5)
        b(leg,'pitch',xx,1.55,z+.9,4.5,3,6,'bolts')
        b(leg,'plate',xx,1.98,z+2.38,4.5,2,3.5,'flutes')
        b(leg,trim,xx,3.1,z-.14,4.5,1.5,4.5)
        b(leg,'worn',xx,1.35,z+3.96,4.5,1.5,.5)

def free_arm(r,chest,s,x,y,z,role):
    """Three real pivots with an exposed elbow axle and independent gauntlet."""
    side='L' if s>0 else 'R'
    royal=role=='king'
    mounted=role=='knight'
    sleeve='royal' if royal else 'blue'
    trim='gold' if royal else 'steel'
    scale=6 if mounted or royal else 5
    x*=s
    b=r.box
    lift=-12 if royal else -5
    upper=r.joint('arm'+side,chest,(x,y,z),(lift,0,-s*(4 if mounted else 3)))
    b(upper,sleeve,x,y,z,scale,4.5,scale+1,'pad')
    b(upper,trim,x,y-1.95,z,scale+.5,1,scale+1.5)
    b(upper,sleeve,x+s*.35,y-2.85,z,scale-.5,1.5,scale+.5)
    b(upper,sleeve,x,y+1.9,z,scale-1.5,2,scale-.5)
    b(upper,trim,x,y+2.85,z,scale-2,.5,scale-1)
    if mounted:
        b(upper,'steel',x+.5,y+4.35,z,1.5,3,1.5)
        b(upper,'pewter',x+.5,y+5.9,z,1,1,1)
    b(upper,'pitch',x,y-4.1,z,3.5,6,3.5,'flutes')
    b(upper,'worn',x+s*1.67,y-4.26,z,1,3.5,2.5)
    y-=6.4 if royal else 5.85
    bend=(-72 if s>0 else -46) if royal else (-46 if mounted else -50)
    arm=r.joint('forearm'+side,upper,(x,y,z),(bend,0,0))
    b(arm,'pitch',x,y,z,4.5,4,4)
    b(arm,trim,x+s*2.18,y,z,1,3.5,3.5)
    b(arm,'plate',x+s*2.81,y,z,.5,2,2)
    b(arm,'brass' if royal else 'steel',x+s*3.1,y,z,.5,1,1)
    b(arm,'wine' if royal else 'plate',x,y-3.1,z,4.5,4.5,4.5,'church' if royal else '')
    b(arm,'bone' if royal else 'blue',x,y-4.1,z,5,2,5,'bolts')
    b(arm,trim,x,y-5.22,z,5,1,5)
    b(arm,'pitch',x,y-5.93,z,3,2,3)
    y-=7.4 if royal or mounted else 6.95
    palm=r.joint('fist'+side,arm,(x,y,z),(-bend-lift+(0 if royal else -7),0,s*2))
    b(palm,'pitch',x,y,z,3.5,3,3.5)
    b(palm,'brass' if royal else 'plate',x,y-.85,z,4.5,2,4.5)
    for k in (-1,0,1):
        finger=r.joint('digit'+side+str(k),palm,(x+k*1.17,y,z+1.4),(0,0,0))
        b(finger,trim,x+k*1.17,y+.02,z+1.96,1,2.5,1.5)
        b(finger,'brass' if royal else 'worn',x+k*1.17,y+1.18,z+1.43,1,1,1.5)
    b(palm,trim,x-s*1.97,y+.65,z+.47,1.5,2.5,2)
    return palm,(x,y,z)

def soldier():
    r=Rig(names[0]); b=r.box
    legs(r,2.7,13)
    root=r.joint('chest','body',(0,14,0))
    b(root,'pitch',0,14.4,0,8,7.5,6,'bolts')
    b(root,'plate',0,18,0,9,10,6,'vents')
    b(root,'blue',0,21,0,10,5,7,'bolts')
    b(root,'bronze',0,16.35,.2,9.5,1.5,6.5)
    b(root,'brass',0,13.3,0,10,2,7,'bolts')
    b(root,'wine',0,11.3,3.98,5,6,1,'banner')
    for s in (-1,1):
        p=r.joint('skirt'+str(s),root,(s*4,14,0),(0,0,-s*16))
        b(p,'plate',s*4.4,12.25,0,2.5,5,6,'flutes')
        b(p,'bronze',s*4.4,9.85,0,2.5,1,6)
        b(root,'brass',s*2.35,20,3.56,1,6,1,'flutes')
        b(root,'worn',s*3.1,22.55,3.53,2,1.5,1)
    crest(r,root,20.5,3.9)
    b(root,'wine',0,24,0,9,2,7)
    b(root,'plate',0,20,-4.5,7,8,3,'vents')
    stack(r,root,2.25,21,-4.8)
    gear(r,root,'clock',0,19,-6.8,3)
    head=r.joint('head',root,(0,24,0))
    b(head,'pitch',0,27,0,7,6,7)
    b(head,'plate',0,28.3,.28,8,7,8,'visor')
    b(head,'worn',0,31.35,.08,7,1.5,7.5)
    b(head,'blue',0,32,.08,5,1,6)
    b(head,'steel',0,29.3,4.38,1,5,1)
    b(head,'brass',0,31.6,.39,1.5,1.5,8)
    for s in (-1,1):
        b(head,'bronze',s*4,27,-.54,1.5,4,4,'bolts')
        b(head,'brass',s*4.78,27,-.54,.5,2,2)
    sword_arm(r,root,-7,21,-.4)
    a,(x,y,z)=free_arm(r,root,1,7,21,-.4,'soldier')
    z+=2.54
    shield=r.joint('shield',a,(x,y,z),(3,-14,0))
    # Two sacrificial flanges flank the central boss. Their cyan pins are
    # part of the corresponding flange so losing a charge reads at a distance.
    b(shield,'brass',x,y+.45,z+1,5.5,12,1.5)
    b(shield,'blue',x,y+.88,z+1.68,4.5,10,1,'shield')
    b(shield,'plate',x,y-5.38,z+1,4,2.5,1.5)
    b(shield,'brass',x,y-7,z+1,2,1.5,1.5)
    b(shield,'pitch',x,y+3.63,z+2.14,2,2,.5)
    b(shield,'soul',x,y+3.63,z+2.45,1,1,.5)
    for s,k in ((-1,2),(1,3)):
        rim=r.joint('guard'+str(k),shield,(x+s*2.65,y+1,z+1),(0,s*7,0))
        b(rim,'brass',x+s*3.48,y+1.12,z+1,2,11,1.5)
        b(rim,'plate',x+s*3.03,y+.98,z+1.68,2,10,1)
        b(rim,'worn',x+s*2.56,y-4.92,z+1,1.5,2,1.5)
        b(rim,'pitch',x+s*2.53,y+3.63,z+2.14,2,2,.5)
        b(rim,'soul',x+s*2.53,y+3.63,z+2.45,1,1,.5)
    # As a pin shears, leave a jagged tongue of metal and a split down
    # the face. The second impact forks the first split down to the toe.
    torn=r.joint('split2',shield,(x,y,z))
    for dx,dy,w,h in [(2.95,4.2,1,3.5),(3.36,5.14,1,1),(2.93,2.1,.5,1.5),
                      (3,-2.62,1,2.5),(3.56,-3.15,.5,1.5)]:
        b(torn,'worn',x+dx,y+dy,z+.98,w,h,1)
    def fissure(node,line,depth):
        for dx,dy,w,h in line:
            b(node,'pitch',x+dx,y+dy,z+depth,w,h,.5,'fissure')
    fissure(torn,[(2,1.65,1.5,.5),(1.36,1.16,.5,1),(.89,.7,1,.5),
                 (.55,.14,.5,1),(.03,-.39,1,.5),(.47,-.82,.5,.5),
                 (.97,-1.23,1,.5),(1.36,-1.87,.5,1)],2.03)
    b(torn,'steel',x+1.94,y+1.19,z+2.06,1,.5,.5)
    b(torn,'silver',x+1.06,y+.17,z+2.05,.5,.5,.5)
    b(torn,'worn',x+.94,y+1.18,z+2.05,.5,.5,.5)
    b(torn,'pewter',x+.09,y+.09,z+2.07,.5,.5,.5)
    b(torn,'worn',x+.89,y-.78,z+2.05,.5,.5,.5)
    b(torn,'steel',x+1.84,y-1.55,z+2.06,.5,.5,.5)
    broken=r.joint('split1',shield,(x,y,z))
    for dx,dy,w,h in [(-2.87,1.92,1,3),(-3.29,1.55,1,1.5),(-2.87,-1.4,.5,1.5),
                      (-3.03,-3.23,1,2),(-3.64,-2.78,.5,1)]:
        b(broken,'plate',x+dx,y+dy,z+1,w,h,1)
    fissure(broken,[(-2.05,3,1,.5),(-1.72,2.32,.5,1),(-1.16,1.83,1,.5),
                    (-.91,1.22,.5,1),(-1.37,.78,1,.5),(-1.66,.08,.5,1),
                    (-1.02,-.35,1.5,.5),(-.38,-1.05,1,1),(-.85,-1.85,.5,1),
                    (-1.57,-2.29,1.5,.5),(-.4,-2.55,.5,1),(.14,-3.26,1,1),
                    (.45,-4.06,.5,1)],2.07)
    fissure(broken,[(.42,-4.92,.5,1.5),(-.04,-5.43,1,.5),(-.43,-6.2,.5,1.5)],1.59)
    b(broken,'silver',x-1.89,y+1.23,z+2.04,.5,.5,.5)
    b(broken,'worn',x+.31,y-1.88,z+2.05,1,.5,.5)
    b(broken,'steel',x-.61,y-3.52,z+2.08,.5,1,.5)
    b(broken,'worn',x-1.19,y+2.34,z+2.08,.5,.5,.5)
    b(broken,'steel',x-1.12,y+.17,z+2.09,.5,.5,.5)
    b(broken,'silver',x-1.34,y-1.77,z+2.08,.5,.5,.5)
    b(broken,'pewter',x-.45,y-2.98,z+2.1,.5,.5,.5)
    b(broken,'steel',x+.94,y-3.58,z+2.08,.5,.5,.5)
    return r

def knight():
    r=Rig(names[1]); b=r.box
    horse=r.joint('mount','body',(0,14,-1))
    # A deep girth, articulated crupper and stepped peytral carry the
    # rider's weight. Keep the centre of the saddle and both hand grips fixed.
    b(horse,'pitch',0,14.55,-2.5,12,9,26,'flutes')
    b(horse,'plate',0,17,-2.5,13,7.5,26,'bolts')
    b(horse,'blue',0,17.3,-11.05,14.5,8.5,12,'coat')
    b(horse,'plate',0,16.5,6.9,14,9.5,10,'pad')
    b(horse,'wine',0,20.5,-3.15,12.5,2,21,'scroll')
    b(horse,'blue',0,19.55,11.86,13,3,2)
    b(horse,'worn',0,20.68,12.23,12,.5,2)
    b(horse,'plate',0,16.63,12.11,11.5,3,2.5)
    b(horse,'steel',0,17.86,12.54,10,.5,2)
    b(horse,'blue',0,13.69,11.96,9,3,2)
    b(horse,'worn',0,12.34,12.02,8,.5,2.5)
    b(horse,'pitch',0,16.52,13.32,2.5,7.5,.5)
    b(horse,'pewter',0,16.63,13.63,1,7,.5)
    b(horse,'steel',0,18.75,13.74,2,1.5,.5)
    # The rear armour is the rider's seat. Keep the exhausts clear of the legs.
    b(horse,'pitch',0,21.57,-8.35,9,1,10)
    b(horse,'hide',0,22.07,-8.35,8,1,9)
    b(horse,'worn',0,22.52,-13.21,8,2,1.5)
    b(horse,'brass',0,16,.4,13.5,9.5,2,'flutes')
    for s,side in [(-1,'R'),(1,'L')]:
        # Three overlapping lames, with a weight-bearing strap below each.
        for j in range(3):
            z=3.19-7.65*j
            p=r.joint('barding'+side+str(j),horse,(s*6.79,18.5,z),(0,-s*8,-s*9))
            b(p,'blue',s*6.94,15.31,z,1.5,8.5,8.5,'pad')
            b(p,'worn',s*6.99,11.42,z,1.5,1,8.5)
            b(p,'plate',s*7.62,14.8,z+3.46,.5,6,1)
            b(p,'steel',s*7.84,16.94,z+3.46,.5,1,1)
        cham=r.joint('peytral'+side,horse,(s*6.22,17.88,10.08),(0,-s*18,s*9))
        b(cham,'blue',s*6.25,16.58,10.24,2.5,7.5,5.5)
        b(cham,'worn',s*6.23,13.17,10.24,2.5,1,6)
        b(cham,'steel',s*6.28,17.64,13.08,1.5,1.5,.5)
        b(horse,'hide',s*4.74,19.91,-16.02,2,3,2.5)
        b(horse,'worn',s*4.73,18.29,-16.8,2.5,1,1)
        stack(r,horse,s*6.04,19,-15.1,6.5,2)
        b(horse,'bronze',s*3.2,21.8,-5.7,2,2,6,'flutes')
        gear(r,horse,'flank'+side,s*8.34,16.85,-10,3.5,'x')
        for j,z in enumerate([7.65,-11.41]):
            back=j==1
            x=s*4.38
            leg=r.joint(('hind' if back else 'fore')+side,horse,(x,14,z),(12 if back else 3,0,0))
            b(leg,'pitch',x,10.95,z,4,11,4.5,'flutes')
            b(leg,'plate',x,12.60,z,5.5,8.5,6,'bolts')
            b(leg,'pewter',x,9.1,z,5.5,1,6)
            b(leg,'worn',x,7.5,z+.14,4,3,4,'bolts')
            # A horse's hock points aft, opposite to the front carpal plate.
            face=-1 if back else 1
            b(leg,'blue',x,7.88,z+face*2.15,3.5,3,1.5)
            b(leg,'steel',x,8.88,z+face*2.91,2.5,.5,.5)
            # Axle caps and a short return piston on the outside of each knee.
            b(leg,'pitch',x+s*2,7.5,z,1.5,3.5,3.5)
            b(leg,'pewter',x+s*2.78,7.5,z,.5,2.5,2.5)
            b(leg,'steel',x+s*3.06,7.5,z,.5,1,1)
            shin=r.joint(('hock' if back else 'knee')+side,leg,(x,7.5,z),(-19 if back else -6,0,0))
            b(shin,'blue',x,6.29,z,3,7,3,'flutes')
            b(shin,'pitch',x+s*1.24,6.18,z-.96,1,5.5,1.5)
            b(shin,'steel',x+s*1.76,6.33,z-.96,.5,4.5,1)
            b(shin,'plate',x,6.38,z+1.39,2.5,4.5,1)
            b(shin,'worn',x,5.81,z+2,1,3,.5)
            b(shin,'pewter',x,3.42,z,3.5,1.5,4)
            hoof=r.joint(('rearShoe' if back else 'shoe')+side,shin,(x,2.86,z),(7 if back else 3,0,0))
            b(hoof,'pitch',x,1.74,z+.34,4,2.5,4.5,'bolts')
            b(hoof,'plate',x,1.44,z+1.37,4.5,2,3.5)
            b(hoof,'worn',x,.54,z+.71,4.5,1,5.5)
            b(hoof,'steel',x,1.07,z+3.08,3.5,.5,.5)
    # A sheathed tail root followed by a fan of dark cable bundles of
    # unequal length. Two lighter sections lag behind the dock in motion.
    tail=r.joint('tail',horse,(0,19,-16.28),(42,0,0))
    b(tail,'plate',0,17.95,-16.4,4,3,3.5)
    b(tail,'pewter',0,16.65,-16.4,4.5,1,4)
    b(tail,'wine',0,15.25,-16.48,3.5,2.5,3,'flutes')
    mid=r.joint('tailMid',tail,(0,14.4,-16.48),(-24,0,0))
    b(mid,'pitch',0,11.42,-16.52,4,6.5,3,'flutes')
    b(mid,'wine',0,11.5,-17.35,3.5,6,2.5,'flutes')
    b(mid,'pewter',0,14,-16.8,4.5,.5,4)
    tip=r.joint('tailTip',mid,(0,8.76,-16.7),(-14,0,0))
    for k in (-2,-1,0,1,2):
        length=[4.5,7,8,6,5][k+2]
        b(tip,'pitch' if k%2==0 else 'wine',k*.89,9.25-length/2,-16.92-.28*(2-abs(k)),1,length,2,'flutes')
        if abs(k)<2:b(tip,'wine',k*.9,8.6-length*.31,-18.48,.5,length-2,.5)
    rider=r.joint('chest',horse,(0,19,5.25),(4,0,0))
    b(rider,'plate',0,23,5.25,8,8,7,'bars')
    b(rider,'blue',0,28.25,5.25,11,8.5,8,'pad')
    b(rider,'bronze',0,23.75,5.25,9.5,1.5,8,'flutes')
    b(rider,'wine',0,32.5,5,10.5,3,8.5)
    b(rider,'steel',0,29,9.22,7,1,1)
    crest(r,rider,28.8,9.5)
    cape=r.joint('cape',rider,(0,32,1),(41,0,0))
    b(cape,'wine',0,26,0,10,13,1,'banner')
    head=r.joint('head',rider,(0,33,5.6))
    b(head,'pitch',0,36,5.6,8,8,7.5)
    b(head,'blue',0,37.28,5.96,9.5,8.5,8.5,'knight')
    b(head,'plate',0,41.45,5.65,8.5,2,8)
    b(head,'pitch',0,34.1,9.79,5,3.5,2)
    for k in [-2,-1,0,1,2]:
        b(head,'pewter',k*1.04,33.85,10.84,.5,3.5-abs(k)*.5,.5)
    b(head,'steel',0,38.66,10.17,1.5,5,1)
    b(head,'pewter',0,41.84,10.03,3.5,4,2)
    spike=r.joint('spire',head,(0,41.25,9.62),(14,0,0))
    for i,(w,h,y) in enumerate([(3.5,4,43),(2.5,4,46),(1.5,3.5,49),(.5,2.5,51.25)]):
        b(spike,'blue',0,y,9.62,w,h,w)
        b(spike,'steel',0,y,9.61+w/2,.5,h,.5)
    b(spike,'frost',0,42.22,11.44,1,1.5,.5)
    for s in (-1,1):
        # Split cheek lames and two swept, buttressed fins on each temple.
        cheek=r.joint('jaw'+str(s),head,(s*3.6,36,9),(-4,-s*12,s*11))
        b(cheek,'plate',s*3.68,34.72,8.85,2.5,5.5,3.5)
        b(cheek,'steel',s*3.78,34.25,10.49,.5,5,1)
        brow=r.joint('brow'+str(s),head,(s*.75,38.68,10.2),(0,s*7,-s*23))
        b(brow,'pewter',s*2.9,38.62,10.32,5,1.5,1.5)
        b(brow,'steel',s*2.9,38.49,11.02,4.5,.5,.5)
        b(brow,'pitch',s*2.63,37.28,10.16,3.5,1.5,1)
        b(brow,'frost',s*2.31,37.25,10.68,2.5,.5,.5)
        wing=r.joint('helmFin'+str(s),head,(s*4.12,38,6.35),(26,-s*8,s*17))
        b(wing,'plate',s*4.45,40.5,6.3,2.5,7,4.5)
        b(wing,'blue',s*4.45,44.5,6.3,2,5,3)
        b(wing,'steel',s*4.45,47.79,6.3,1,3,1.5)
        b(wing,'worn',s*4.65,41.34,8.49,.5,5,.5)
        rear=r.joint('rearFin'+str(s),head,(s*3.5,40,3),(39,-s*9,s*27))
        b(rear,'plate',s*3.5,42.35,3,2,6,2)
        b(rear,'steel',s*3.5,46,3,1,2.5,1.5)
    sword_arm(r,rider,-8.45,29.2,5.3,True)
    a,(x,y,z)=free_arm(r,rider,1,8.45,29.2,5.3,'knight')
    b(a,'brass',x,y,z+.45,5,1,2)
    b(a,'blue',x,y+1.15,z+1.3,4.5,5,1,'pad')
    # Taper the helm around the neck socket. Scale the hinge positions with
    # the plates, preserving the narrow eye slit and the raised central ridge.
    helmet={head}
    fit=(.866,.919,.89)
    def helm_fit(p):
        return tuple(round(a+(v-a)*q,4) for a,v,q in zip((0,33,5.6),p,fit))
    for name,node in r.nodes.items():
        if node['parent'] in helmet:helmet.add(name)
        if name not in helmet:continue
        node['org']=helm_fit(node['org'])
        stock=node['boxes']
        node['boxes']=[]
        for (mat,dims,orn),pos in stock:
            sizes=[max(1,round(n*f))/2 for n,f in zip(dims,fit)]
            b(name,mat,*helm_fit(pos),*sizes,orn)
    # Lengthen the two load-bearing sections separately. Move seat, hips and rider
    # together, leaving each heel exactly on its original ground plane.
    for name,node in r.nodes.items():
        if name=='body':continue
        upper=name in {'foreL','foreR','hindL','hindR'}
        lower=name in {'kneeL','kneeR','hockL','hockR'}
        x,y,z=node['org']
        shoe=name.startswith(('shoe','rearShoe'))
        # 18 rig units to the carpus or hock, then 14.22/14.68 to the
        # fetlock. Keep the shoes level despite the different resting angles.
        rear=name.startswith(('hind','hock','rearShoe'))
        raise_at=4.95 if not (lower or shoe) else 2.45 if lower else (-.25 if rear else -.02)
        node['org']=(x,y+raise_at,z)
        offset=2.45 if upper else 0 if lower else raise_at
        node['boxes']=[(key,(x,y+offset,z)) for key,(x,y,z) in node['boxes']]
    return r


def bishop():
    r=Rig(names[2]); b=r.box
    legs(r,2.4,12,trim='bronze')
    robe=r.joint('robe','body',(0,18,0))
    chest=r.joint('chest','body',(0,17,0))
    crest(r,chest,24,5.51,1,'gold','ember')
    b(chest,'blue',0,23.5,-5.65,5,8,2,'cathedral')
    gear(r,chest,'clock',0,24,-6.9,3)
    head=r.joint('head',chest,(0,28,0))
    b(head,'pitch',0,31.35,.35,8,7.5,7,'bishop')
    b(head,'plate',0,29.3,3.48,5,3,1.5,'bars')
    for s in (-1,1):
        b(head,'bronze',s*3.85,30,-.45,1.5,5,6,'bolts')
        b(head,'gold',s*3.85,30,2.6,.5,5,.5)
    # A two-leaved mitre, a dark opening between the gold-edged peaks.
    b(head,'gold',0,34.4,0,9,2,8.5,'flutes')
    for s in (-1,1):
        for i,w in enumerate([8.5,7,5,3,1.5]):
            y=35.55+i*1.52
            b(head,'wine',0,y,2.65*s,w,2,2)
            for sign in (-1,1):b(head,'brass',sign*(w/2-.16),y,2.64*s,.5,2,2)
        b(head,'gold',0,38.44,3.67*s,1,7.5,.5)
        b(head,'gold',0,39.07,3.71*s,4.5,1,.5)
        b(head,'soul',0,39,4.01*s,1,1,.5)
    a,(x,y,z)=vestments.sleeve(r,chest,-1)
    cross=r.joint('cross',a,(x,y,z),(8.2,4.3,-20.6))
    b(cross,'brass',x,y+4.4,z,1.5,37,1.5,'flutes')
    for yy in (y-13,y-4,y+3,y+11,y+20):
        b(cross,'gold',x,yy,z,2.5,1.5,2.5)
    b(cross,'blue',x,y+14.38,z,3,4,3,'cathedral')
    b(cross,'gold',x,y+20.1,z,2,11,2)
    b(cross,'gold',x,y+21.05,z,10,2,2)
    b(cross,'wine',x,y+20.18,z+1,.5,9,.5)
    b(cross,'wine',x,y+21.08,z+1,8,.5,.5)
    for sx,sy in ((-5,21),(5,21),(0,25.6)):
        b(cross,'brass',x+sx,y+sy,z,3,3,2.5,'bolts')
        b(cross,'gold',x+sx,y+sy,z+1.4,1.5,1.5,.5)
    crest(r,cross,y+21,z+1,.5,'gold','soul',x)
    a,(x,y,z)=vestments.sleeve(r,chest,1)
    vestments.missal(r,a,x,y,z)
    vestments.dress(r)
    return r

def chariot():
    r=Rig(names[3]); b=r.box
    bed=r.joint('chest','body',(0,11,0))
    b(bed,'pitch',0,8,-.25,17.5,7,24,'vents')
    b(bed,'plate',0,11,0,20,5,26,'bars')
    b(bed,'bronze',0,13.43,0,20.5,1,26.5)
    for s,side in [(-1,'R'),(1,'L')]:
        for j,z in enumerate([8,-9]):
            x=11.15*s
            wheel=r.joint('wheel'+side+str(j),'body',(x,7.35,z))
            b(wheel,'pitch',x,7.35,z,5,11,11,'flutes')
            b(wheel,'bronze',x+s*.21,7.35,z,5,9,9,'bolts')
            for k in range(12):
                rib=r.joint(wheel+'r'+str(k),wheel,(x,7.35,z),(k*30,0,0))
                b(rib,'plate',x,13.51,z,5.5,2.5,3.5,'bolts')
                b(rib,'worn',x,14.4,z,5,1,1.5)
                if k%2==0:
                    b(rib,'brass',x+s*2.78,10.45,z,.5,5,1.5)
            b(wheel,'blue',x+s*3,7.35,z,1,5,5,'bolts')
            b(wheel,'gold',x+s*3.8,7.35,z,1.5,3,3,'flutes')
            b(wheel,'soul',x+s*4.65,7.35,z,.5,1.5,1.5)
        b(bed,'blue',9.15*s,15,0,5,3,24,'bolts')
        b(bed,'brass',9.15*s,16.4,.15,5,1,24)
        for z in [8,-9]:
            b(bed,'plate',10.2*s,16.1,z,6,2,9,'bolts')
            b(bed,'bronze',10.2*s,17.24,z,6,1,7)
        b(bed,'bronze',7.4*s,19.5,-4,3,5,14,'flutes')
        stack(r,bed,s*7.38,21,-8.6,9,3)
        stack(r,bed,s*10.45,18,-6.8,7,2)
    b(bed,'blue',0,18.55,-4,14,10,17,'cathedral')
    b(bed,'bronze',0,23.51,-4,14.5,1.5,17.5,'flutes')
    b(bed,'plate',0,24.51,-6,12.5,2,11,'bolts')
    b(bed,'wine',0,26,-6,9,1,8,'banner')
    b(bed,'brass',0,26.85,-6,7,1,7,'bolts')
    b(bed,'soul',0,27.7,-6,5,1,5)
    gear(r,bed,'clock',0,18,-13.1,4.5)
    furnace=r.joint('head',bed,(0,18,6))
    b(furnace,'plate',0,18,7.7,12,11,9,'furnace')
    b(furnace,'bronze',0,23.3,7.3,13,2,10,'bolts')
    b(furnace,'blue',0,25,7,10,2,8,'flutes')
    b(furnace,'steel',0,20.5,12.16,1.5,8,2)
    b(furnace,'brass',0,26.55,7,1.5,2,9)
    for s in (-1,1):
        wing=r.joint('horn'+str(s),furnace,(s*5,21,9),(-27,0,s*32))
        b(wing,'bronze',s*5,23,9,2.5,6,3)
        b(wing,'steel',s*5,26.4,9,1.5,3,2)
    ram=r.joint('ram',bed,(0,10,12))
    b(ram,'pitch',0,9.95,13.1,25,8,4,'bolts')
    b(ram,'blue',0,10.55,15,20,8.5,2,'vents')
    b(ram,'brass',0,13.94,15.17,24,1,2.5)
    b(ram,'steel',0,6.54,15.07,24,1,2.5)
    for i in range(-3,4):
        x=3.63*i
        tooth=r.joint('tusk'+str(i),ram,(x,9.8,15.1),(8,-i*3,0))
        b(tooth,'bronze',x,9.8,15.92,3,4,3,'bolts')
        b(tooth,'steel',x,9.8,17.62,2,2.5,4)
        b(tooth,'silver',x,9.8,20.18,1,1.5,2)
    return r


def queen():
    r=Rig(names[4]); b=r.box
    legs(r,3.55,14,trim='steel')
    bell=r.joint('robe','body',(0,22,0))
    b(bell,'pitch',0,13,0,12,22,9,'bars')
    b(bell,'wine',0,12,3,11,20,3,'cathedral')
    for i in range(3):
        y=5.1+6*i
        w=18-i*2
        b(bell,'blue',0,y,-.6,w,7,10-i,'bolts')
        b(bell,'worn',0,y-3.1,-.6,w+.5,1.5,10.5-i,'flutes')
    chest=r.joint('chest','body',(0,19,0))
    b(chest,'pitch',0,26,0,12,16,9,'bars')
    b(chest,'bronze',0,31.5,-.35,15,7,9,'bolts')
    b(chest,'plate',0,28,-5,12,16,3,'cathedral')
    gear(r,chest,'clock',0,28,-7,4.5)
    b(chest,'wine',0,26,4.5,10,14,1,'cathedral')
    crest(r,chest,27,5,1.5,'silver','soul')
    b(chest,'steel',0,34.35,0,13.5,2,9.5,'flutes')
    b(chest,'pitch',0,35.6,0,11,2,8)
    for s,side in [(-1,'R'),(1,'L')]:
        stack(r,chest,s*5.4,32,-4.95,8,2)
        b(bell,'worn',s*6.28,12,4.28,2,18,3,'flutes')
        # A coffin-shaped front that opens on long iron pintles.
        door=r.joint('gate'+side,'body',(s*7.9,22,5.25),(0,-s*4,0))
        b(door,'blue',s*4.86,17.4,5.56,6.5,29,2.5,'gate')
        b(door,'worn',s*7.86,17.8,5.75,1.5,31,2.5,'flutes')
        b(door,'silver',s*1.72,17.65,6.7,1,29,1)
        for k,y in enumerate([4.3,12,21,30.5]):
            b(door,'bronze',s*7.85,y,6.02,2.5,3.5,3,'bolts')
            b(door,'brass',s*4.5,y,6.88,7,1,1,'bolts')
            b(door,'silver',s*4.5,y,7.44,1,.5,.5)
            b(door,'pitch',s*4.25,y+3.1,6.97,3,4,1,'bolts')
            b(door,'worn',s*4.25,y+3.1,7.7,2,2,2)
            b(door,'silver',s*4.25,y+3.1,9.05,1,1,1.5)
            b(door,'steel',s*3.47,y+1.24,4.04,1.5,1.5,2)
        b(door,'blue',s*5.4,4.3,5.72,8,6.5,2,'bars')
        b(door,'gold',s*5.22,1.15,5.72,8.5,1,2.5)
        b(door,'brass',s*2.35,18.3,7.2,2,2,1.5)
        b(door,'soul',s*2.35,18.3,8.02,1,1,.5)
    head=r.joint('head',chest,(0,35,0))
    b(head,'pitch',0,39.75,-.24,11.5,10.5,8,'bolts')
    b(head,'worn',0,40,.5,10,10,8,'flutes')
    b(head,'silver',0,40,4.7,8,9,1.5,'maiden')
    b(head,'steel',0,35.78,4.07,5,1.5,2)
    b(head,'enamel',0,39.52,5.29,1,2.5,1)
    b(head,'enamel',0,38.52,5.44,1.5,1,1)
    b(head,'blue',0,45,-.04,11,2.5,9.5,'bolts')
    b(head,'brass',0,45.9,-.04,11.5,1,10,'flutes')
    for s in (-1,1):
        for k in range(2):
            wing=r.joint('veil'+str(s)+str(k),head,(s*(4.6+k),43,2-3*k),(0,0,-s*(4+9*k)))
            xx=s*(4.64+k)
            b(wing,'blue',xx,39.35,2.42-3*k,1.5,12,4.5,'flutes')
            b(wing,'brass',xx,39.35,4.55-3*k,.5,12,1)
        b(head,'bronze',s*4.76,39.95,5.01,1.5,3,1.5,'bolts')
        b(head,'soul',s*4.76,39.95,5.81,.5,1,.5)
    for i in range(-2,3):
        ray=r.joint('ray'+str(i),head,(i*2.48,46,3.8),(0,0,i*13))
        h=5-abs(i)
        b(ray,'worn',i*2.48,46+h*.32,3.8,1.5,h,1.5)
        b(ray,'silver',i*2.48,46+h*.79,3.8,.5,2,1)
        b(ray,'brass',i*2.48,46.6,3.84,2,1,2)
    crest(r,head,45.46,4.94,.5,'gold','ember')
    return r

def king():
    r=Rig(names[5]); b=r.box
    legs(r,2.75,13,trim='gold')
    robe=r.joint('robe','body',(0,18,0))
    b(robe,'pitch',0,12,0,10,14,7,'bars')
    b(robe,'royal',0,11.32,0,12,15,8.5,'banner')
    b(robe,'gold',0,4.37,0,12.5,1.5,9,'bolts')
    b(robe,'velvet',0,10,4.72,5,15,1,'church')
    for s in (-1,1):
        cloak=r.joint('mantle'+str(s),robe,(s*4.99,19,-1),(7,0,-s*8))
        b(cloak,'wine',s*5.99,10,-1,4,18,11,'scroll')
        b(cloak,'brass',s*5.99,1.6,-1,4.5,1.5,11.5)
        b(cloak,'gold',s*4.41,10,4.49,1,18,1,'flutes')
        b(cloak,'wine',s*2.39,10,-5.7,6,18,1,'flutes')
    chest=r.joint('chest','body',(0,16,0))
    b(chest,'velvet',0,21,0,11,10,7,'coat')
    b(chest,'brass',0,17,0,11.5,2,8,'flutes')
    b(chest,'wine',0,24,0,14,7,8,'bolts')
    b(chest,'royal',0,22,3.85,9,9,1,'banner')
    b(chest,'bone',0,27,-.95,16,4.5,10,'bolts')
    b(chest,'pitch',0,28.5,-.33,10.5,2.5,9,'flutes')
    b(chest,'blue',0,22,-5.35,11,10,3,'cathedral')
    gear(r,chest,'clock',0,22,-7.3,4)
    for s in (-1,1):
        stack(r,chest,s*5.52,24,-5.32,8)
        b(chest,'brass',s*4.1,23.5,4.35,1.5,7,1)
        b(chest,'gold',s*3.89,26,4.38,4,2,1,'flutes')
        for j in range(3):
            b(chest,'gold',s*(4-1.22*j),25-j,5.1,1.5,1.5,1)
        for j in range(3):
            b(chest,'pitch',s*(6.85-1.9*j),27.2+(.53 if j!=1 else -.5),4.09,.5,1.5,.5)
    crest(r,chest,22,5,1,'gold','ember')
    for s,side in [(-1,'R'),(1,'L')]:
        a,(x,y,z)=free_arm(r,chest,s,9.18,25,.1,'king')
        if s>0:
            orb=r.joint('orb',a,(x,y,z))
            b(orb,'gold',x,y+1.5,z+1.5,4.5,1,4.5)
            b(orb,'soul',x,y+3.8,z+1.5,4,4,4)
            b(orb,'brass',x,y+3.8,z+1.5,4.5,1,4.5)
            b(orb,'brass',x,y+3.8,z+1.5,1,4.5,4.5)
            b(orb,'gold',x,y+7,z+1.5,1,3,1)
            b(orb,'gold',x,y+7.5,z+1.5,2.5,1,1)
    head=r.joint('head',chest,(0,28,0))
    b(head,'pitch',0,33.1,-.45,10.5,10,9,'flutes')
    b(head,'bronze',0,33.28,2.73,11,9.5,3,'bolts')
    b(head,'gold',0,33.62,4.21,10,9,1.5,'king')
    b(head,'brass',0,29.03,4,6,1,1.5)
    for s in (-1,1):
        b(head,'brass',s*5.78,33.21,2.57,1.5,4,3,'bolts')
        b(head,'gold',s*5.78,33.21,4.11,1,1.5,1)
        b(head,'blue',s*5.56,33.11,-1.06,2,8,5,'bars')
        b(head,'brass',s*5.64,29.23,-.33,2,1.5,5.5)
    b(head,'royal',0,38.41,0,11,4,9,'flutes')
    b(head,'brass',0,38,.22,12,2,10.5,'bolts')
    b(head,'gold',0,39.22,.22,12.5,1,11)
    b(head,'wine',0,40.5,-.65,8,3,7,'flutes')
    for i in range(-2,3):
        k=abs(i)
        ray=r.joint('crown'+str(i),head,(i*2.77,39.2,4.85),(0,0,i*10))
        h=5.5 if k==0 else 3.5 if k==1 else 4.5
        b(ray,'gold',i*2.77,39.05+h/2,4.9,1.5,h,1.5,'flutes')
        b(ray,'brass',i*2.77,39.05+h,4.9,2,1.5,2)
        b(ray,'ember',i*2.77,39.05+h,5.72,1,1,.5)
    for s in (-1,1):
        for z in (-4,.5):
            b(head,'gold',s*5.6,41.05,z,1.5,4,2)
            b(head,'gold',s*5.6,43.18,z,2,1,2.5)
    crest(r,head,38.65,5.58,.5,'gold','soul')
    return r

def battle_wear(r):
    # Local delamination follows the relevant joint including the Queen's two doors.
    anchors=[
        [('armL',7,21,2.65),('chest',-3.68,19.5,3.55),('shield',6.5,12.8,4.36)],
        [('mount',-3.1,20.3,13.4),('armL',8.55,32.6,8.85),('chest',3.65,31.3,9.3)],
        [('armR',-7.33,25.12,2.4),('chest',-4.36,23.1,4.04),('head',-2.37,38.53,3.7)],
        [('head',3.87,20.75,12.28),('ram',-5.3,12.5,16.02),('ram',6.5,11.86,16.05)],
        [('cuirassL',4.4,32.4,7.23),('armR',-9.56,37.45,2.65),('gateR',-3.16,12.0,6.9)],
        [('armR',-9.17,25.14,3.15),('armL',9.38,24.88,3.18),('chest',2.45,22.2,4.47)]
    ][names.index(r.id)]
    for i,(parent,x,y,z) in enumerate(anchors):
        angle=-31 if i%2 else 36
        if i==0:
            initial=r.joint('split'+str(i),parent,(x,y,z),(0,0,angle))
            r.nodes[initial]['damage']=1
            r.box(initial,'pitch',x,y,z+.04,.5,3.5,.5)
            r.box(initial,'worn',x+.37,y+.45,z+.09,.5,2.5,.5)
            r.box(initial,'pitch',x-.53,y-1.42,z+.05,1.5,.5,.5)
        scar=r.joint('break'+str(i),parent,(x,y,z),(-4,7,angle))
        r.nodes[scar]['damage']=2
        r.box(scar,'pitch',x,y,z+.18,2,3.5,.5)
        r.box(scar,'bronze',x-.4,y+.4,z+.33,.5,2.5,.5)
        r.box(scar,'copper',x+.31,y+.3,z+.36,.5,1.5,.5)
        r.box(scar,'pitch',x-.88,y-1.72,z+.22,2,.5,.5)
        r.box(scar,'worn',x-1.1,y-2.13,z+.16,1.5,.5,.5)
        lip=r.joint('lip'+str(i),parent,(x+.93,y,z+.42),(14,-25,angle-10))
        r.nodes[lip]['damage']=2
        r.box(lip,'plate',x+.88,y+.14,z+.38,1.5,3.5,.5)
        r.box(lip,'steel',x+.34,y-.28,z+.58,.5,2.5,.5)
    return r

def damage_skin(r,stage):
    out=r.image.copy()
    # Deterministic paths keep existing cracks in place between the two health thresholds.
    for (mat,(w,h,d),orn),(u,v) in r.uv.items():
        if mat in ('soul','ember','frost','hide','velvet','wine','royal') or orn=='sword' or orn.startswith('shard'):continue
        for face,x,y,a,b in rects(u,v,w,h,d):
            face_art=face=='front' and orn in ('king','maiden','bishop','visor','knight','furnace')
            if min(a,b)<6 or max(a,b)<8 or face=='bottom':continue
            rng=random.Random(x*503+y*1499+17*a+b+names.index(r.id)*3989)
            if not face_art and rng.random() > (.92 if a*b>=145 else .64):continue
            def fract(points,size,side):
                if not points:return
                def mark(i,j,metal,value):
                    if i<0 or j<0 or i>=a or j>=b:return
                    if face_art and a*.25<=i<=a*.76 and b*.18<=j<=b*.86:return
                    if r.emit.getpixel((x+i,y+j))[3]:return
                    out.putpixel((x+i,y+j),ramps[metal][value])
                for n,(i,j) in enumerate(points):
                    offset=side if size==1 or n>len(points)*.55 else 2*side
                    mark(i+offset,j,'worn',5 if n%6<3 else 3)
                    mark(i-side,j,'pitch',1)
                for n,(i,j) in enumerate(points):
                    mark(i,j,'pitch',0)
                    if size>1 and n<len(points)*.55:
                        mark(i+side,j,'pitch',0)
                        if n%7 in (2,3):mark(i,j,'copper',3)
            for k in range(stage):
                side=rng.choice([-1,1])
                xx=rng.randrange(1,max(2,a//3)) if face_art else rng.randrange(a//4,max(a//4+1,3*a//4))
                if side<0:xx=a-xx-1
                yy=0 if k==0 else b-1
                sy=1 if k==0 else -1
                n=rng.randrange(max(4,b//3),max(6,4*b//5))
                path=[]
                for j in range(n):
                    if j%3==0:side=rng.choice([-1,1])
                    if j%3==1:path.append((xx+side,yy))
                    path.append((xx,yy))
                    xx+=rng.choice([0,side,side])
                    yy+=sy
                for pos in [len(path)//3,len(path)*2//3]:
                    x0,y0=path[pos]
                    direction=rng.choice([-1,1])
                    branch=[(x0+l*direction,y0+(l//2)*sy) for l in range(1,max(3,a//4))]
                    if stage==2 or pos==len(path)//3:fract(branch,1,direction)
                fract(path,stage,side)
    return out

def finish(r):
    """Reserve gilded brocade for clergy and king. The other four wear service plate."""
    i=names.index(r.id)
    if i==2:return battle_wear(r)
    if i in (3,5):
        # Transform the actual cubes, UVs and joints, including damaged pieces.
        # The king gains a longer robe, keeping his mask and crown undistorted.
        battle_wear(r)
        r.uv={}
        for n,node in r.nodes.items():
            def adjust(v):
                x,y,z=v
                if i==3:return tuple(round(a*1.28,5) for a in v)
                if n=='body' or n.startswith('leg'):return v
                if n=='robe' or n.startswith('mantle'):return x,y*1.24,z
                return x,y+4.5,z
            node['org']=adjust(node['org'])
            boxes=node['boxes']
            node['boxes']=[]
            for (mat,dims,orn),pos in boxes:
                w,h,d=[a/2 for a in dims]
                if i==3:
                    w,h,d=[round(a*1.28)/2 for a in dims]
                    if mat=='soul' and n.startswith('wheel'):mat='worn'
                    mat={'brass':'patina','gold':'pewter','bronze':'patina'}.get(mat,mat)
                    if orn in ('bolts','coat','church','bars','banner','gate','shield','cathedral','pad','scroll','vents','flutes'):orn=''
                elif n=='robe' or n.startswith('mantle'):
                    h=round(h*2.48)/2
                r.box(n,mat,*adjust(pos),w,h,d,orn)
        if i==5:royal.reveal(r,True)
        return r
    r.uv={}
    maps=[
        {'brass':'patina','gold':'patina','bronze':'pewter','steel':'steel'},
        {'brass':'pewter','gold':'steel','bronze':'pewter','steel':'steel','soul':'frost'},
        {},
        {},
        {'brass':'pewter','gold':'patina','bronze':'pewter'}
    ][i]
    def tailored(org):
        x,y,z=org
        if i!=4:return org
        return (round(x*.841,4),round(y+min(10.5,y*.30),4),z)
    for n,node in r.nodes.items():
        node['org']=tailored(node['org'])
        boxes=node['boxes']
        node['boxes']=[]
        for (mat,dims,orn),pos in boxes:
            w,h,d=[a/2 for a in dims]
            x,y,z=pos
            if orn in ('bolts','coat','church','bars','banner','gate','shield','cathedral','pad','scroll','vents','flutes'):
                orn='flutes' if orn=='bars' and i!=3 else ''
            if i==0 and ('shieldSeal' in n or 'bladeSeal' in n):continue
            if i==1 and ('mountSeal' in n or 'bladeSeal' in n or n.startswith('fore') and mat=='soul' or n.startswith('hind') and mat=='soul'):continue
            if i==4 and ('headSeal' in n or (n=='head' and mat=='soul')):continue
            if i in (0,1) and mat=='brass' and n=='chest' and w==1:continue
            if i==4:
                if y<35:
                    w=max(.5,round(w*1.7)/2)
                    h=max(.5,round(h*2.60)/2)
                elif n=='head' and w>9:
                    w=max(9,round(w*1.85)/2)
                if n.startswith('gate') and mat=='soul':mat='silver'
                if n=='head' and w==1 and d==1 and mat=='brass':mat='pewter'
            r.box(n,maps.get(mat,mat),*tailored(pos),w,h,d,orn)
    if i==4:
        royal.reveal(r,False)
        royal.sword(r)
    return battle_wear(r)

creators=[soldier,knight,bishop,chariot,queen,king]
if __name__=='__main__':
    for create in creators:finish(create()).save()

