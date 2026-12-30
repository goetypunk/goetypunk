"""Rasterize the actual rig and UV data in software for design review or documentation."""
import json,sys,math
from pathlib import Path
import numpy as np
from PIL import Image,ImageFilter,ImageDraw
from court import ASSETS,SKINS,names,rects

def rot(angles):
    x,y,z=np.deg2rad(angles)
    a,b,c=np.cos((x,y,z))
    d,e,f=np.sin((x,y,z))
    return np.array([[c,-f,0],[f,c,0],[0,0,1]])@np.array([[b,0,e],[0,1,0],[-e,0,b]])@np.array([[1,0,0],[0,a,-d],[0,d,a]])

def keypose(id, clip, tick):
    anim=json.loads((ASSETS/'rigs'/(id+'.json')).read_text('utf8'))['clips'][clip]
    times=anim['times']
    if tick<0:return {}
    tick=min(tick,times[-1]-.00001)
    j=next(j for j,t in enumerate(times) if t>tick)
    step=(tick-times[j-1])/(times[j]-times[j-1])
    if not anim.get('sampled'):step=step*step*(3-2*step)
    pose={}
    for key,track in anim['joints'].items():
        name,channel=key.split('.')
        v=track[j-1]+(track[j]-track[j-1])*step
        pose.setdefault(name,[0]*6)[('rx','ry','rz','x','y','z').index(channel)]=v
    return pose

def mesh(id,pose,view,damage=0):
    data=json.loads((ASSETS/'rigs'/(id+'.json')).read_text('utf8'))
    mats={}
    for part in data['parts']:
        n=part['name']
        studs=pose.get('studs',3)
        if n in ('split1','split2') and studs>int(n[-1]):continue
        if n in ('guard2','guard3') and studs<int(n[-1]):continue
        if n=='shield' and not studs:continue
        if pose.get('unmasked') and n in ('masque','relic','underface'):
            if n!='underface':continue
        elif part.get('damage',0)>damage or part.get('until',2)<damage:continue
        if part['parent'] and part['parent'] not in mats or n in pose.get('hidden',()):continue
        p,m=mats.get(part['parent'],(np.zeros(3),view))
        p=p+m@part['pivot']
        x,y,z,*move=pose.get(n,[0,0,0])
        if move:p=p+m@move
        m=m@rot(np.array(part['rotation'])+[x,y,z])
        mats[n]=p,m
        for x,y,z,w,h,d,u,v,expand in part['boxes']:
            base=p+m@[x-expand,y-expand,z-expand]
            rect=list(rects(u,v,w,h,d))
            w,h,d=w+expand*2,h+expand*2,d+expand*2
            faces={'top':((0,0,d),(w,0,0),(0,0,-d),(0,-1,0)),
                   'bottom':((0,h,d),(w,0,0),(0,0,-d),(0,1,0)),
                   'front':((0,0,0),(w,0,0),(0,h,0),(0,0,-1)),
                   'back':((w,0,d),(-w,0,0),(0,h,0),(0,0,1)),
                   'left':((0,0,d),(0,0,-d),(0,h,0),(-1,0,0)),
                   'right':((w,0,0),(0,0,d),(0,h,0),(1,0,0))}
            for face,tx,ty,tw,th in rect:
                origin,s,t,k=faces[face]
                norm=m@k
                if norm[2]>-.0001:continue
                yield n,base+m@origin,m@s,m@t,norm,(tx,ty,tw,th)

def render(id,az=-25,el=11,roll=0,pose=None,S=8,outline=False,ao=False,damage=0,with_origin=False,skin=None):
    tris=list(mesh(id,pose or {},rot((0,0,roll))@rot((el,0,0))@rot((0,az,0)),damage))
    vertices=np.array([p+e for n,p,u,v,*_ in tris for e in [0,u,v,u+v]])
    mn=vertices.min(0)
    W,H,_=np.ceil((vertices.max(0)-mn)*S).astype(int)+12
    data=np.zeros((H,W,4),np.uint8)
    depth=np.full((H,W),1e4)
    lit=np.zeros((H,W),bool)
    if skin: id=skin
    tex=np.asarray(Image.open(SKINS/(id+['','_cracked','_fractured'][damage]+'.png')))
    glow=np.asarray(Image.open(SKINS/(id+'_glow.png')))
    for name,p,u,v,norm,(tx,ty,tw,th) in tris:
        o=(p-mn)*S+6
        dx,dy=u*S,v*S
        corners=np.array([o,o+dx,o+dy,o+dx+dy])
        lo,top=np.maximum(0,np.floor(corners.min(0)[:2]).astype(int))
        hi,bot=np.minimum([W,H],np.ceil(corners.max(0)[:2]).astype(int))
        gy,gx=np.mgrid[top:bot,lo:hi]
        gx=gx.ravel();gy=gy.ravel()
        det=dx[0]*dy[1]-dx[1]*dy[0]
        if abs(det)<.00001:continue
        X=gx+.5-o[0];Y=gy+.5-o[1]
        a=(X*dy[1]-Y*dy[0])/det
        b=(Y*dx[0]-X*dx[1])/det
        z=o[2]+dx[2]*a+dy[2]*b
        valid=(a>=0)&(b>=0)&(a<1)&(b<1)&(z<depth[gy,gx])
        px,py=gx[valid],gy[valid]
        depth[py,px]=z[valid]
        ix,iy=tx+(a[valid]*tw).astype(int),ty+(b[valid]*th).astype(int)
        col=tex[iy,ix,:3]
        islit=glow[iy,ix,3]!=0
        bright=.76+.40*(norm@[-.48,-.77,-.53])
        tint=np.array([1.04,1.01,1.])+np.array([-.09,.02,.20])*max(norm[0],0)
        data[py,px,:3]=np.clip(col*np.where(islit[:,None],1.22,bright*tint),0,255)
        data[py,px,3]=255
        lit[py,px]=islit
    if ao:
        occlusion=np.zeros_like(depth,dtype=np.float32)
        for k in range(18):
            r=S*(.6+(k%5)*1.13)
            angle=k*2.39
            dd=depth-np.roll(depth,(int(math.cos(angle)*r),int(math.sin(angle)*r)),axis=(0,1))
            occlusion+=((dd>.52*r)&(dd<r*6+5))*.027
        occlusion[lit]=0
        data[:,:,:3]=(data[:,:,:3]*(1-occlusion[:,:,None])).astype(np.uint8)
    im=Image.fromarray(data)
    if outline:
        layer=Image.new('RGBA',im.size,(26,12,25,0))
        layer.putalpha(im.getchannel('A').filter(ImageFilter.MaxFilter(5)))
        layer.alpha_composite(im)
        im=layer
    bounds=im.getbbox()
    cropped=im.crop(bounds)
    if with_origin:
        return cropped,6-mn[:2]*S-np.array(bounds[:2])
    return cropped

def proof(path,az,el):
    board=Image.new('RGB',(1740,1250),'#333342')
    for i,name in enumerate(names):
        im=render(name,az,el,S=7)
        im.thumbnail((570,608),Image.Resampling.LANCZOS)
        x=i%3*580+(580-im.width)//2
        y=i//3*625+616-im.height
        board.paste(im,(x,y),im)
    board.save(path)
if __name__=='__main__':
    dst=Path(sys.argv[1]) if len(sys.argv)>1 else Path.cwd()
    dst.mkdir(exist_ok=True,parents=True)
    proof(dst/'front.png',0,1)
    proof(dst/'view.png',-29,13)
