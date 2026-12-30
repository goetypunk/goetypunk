"""Typeset model plates from the project's original voxel rig renders."""
from pathlib import Path
import math
from PIL import Image,ImageDraw,ImageFilter
import numpy as np
from casting_plate import label,corners,gem,stroke,mix,col,ink,brass,gold,pale,ivory
from nautilus import OUT
docs={
'D':('衔日螺祖','THE SUN-EATER','一枚被重新上紧的化石，仍然记得沉没前的太阳。',[
    ('旧潮','化石隔舱沿螺线生长，双钳从两侧合拢。','#78e4c4','#103839'),
    ('蚀日','外壳剥开，背颚反咬。日蚀的两拍相隔 1.6 秒。','#ff925f','#552021')],
    [('合颚','20','让开正面，再躲回扫'),('折光棘轨','16','光线会折返分叉'),('化石涡','18','逆卷时回到涡心'),('黑白日蚀','22','首击后换到另一色')]),
'E':('逆刻先王','THE COUNTERKING','先王死后，铸工在他的背上又葬了一位王。',[
    ('白骨王朝','六足承托断裂的脊柱，黑车悬在左掌。','#79dcff','#142e58'),
    ('倒悬王朝','胸腔翻转，金面朝前。主教从垛口中升起。','#ffa065','#531c35')],
    [('断代斩','21','回斩时贴近躲进内圈'),('残晷','17','指针转过三十度'),('六足朝仪','18','足印内收，让出圆心'),('王令','24','战车封直线，主教封斜线')])}
def arch(letter,phase):
    w,h=1024,1110
    _,_,t,ground=docs[letter][3][phase]
    y,x=np.ogrid[:h,:w]
    u=x-w/2;v=y-h*.54
    r=(u/(w*.51))**2+(v/(h*.55))**2
    lum=np.maximum(.0,1.08-r)**1.5
    strength=1+.101*np.maximum(0,np.cos(np.arctan2(v,u)*40))
    a=col(ink)+(col(ground)-col(ink))*lum[:,:,None]*strength[:,:,None]
    a+=np.random.default_rng(4332+phase).normal(0,1.,r.shape)[:,:,None]
    im=Image.fromarray(np.uint8(np.clip(a,0,255)))
    d=ImageDraw.Draw(im)
    weak=mix('#2a2221',t,.16);mid=mix('#2b2729',t,.33);bright=mix('#594336',t,.46)
    cx=w//2;cy=545
    for radius in (376,394,399,460,465,470):
        d.ellipse((cx-radius,cy-radius,cx+radius,cy+radius),outline=weak if radius%2 else mid,width=1)
    for k in range(120):
        def pt(r):return(cx+round(r*math.sin(math.pi*k/60)),cy-round(r*math.cos(math.pi*k/60)))
        d.line((pt(453-(8 if k%5==0 else 0)),pt(464)),mid,2 if k%5==0 else 1)
        if k%15==0:gem(d,*pt(440),9,bright)
    for direction in [-1,1]:
        for layer in [0,1,2]:
            lines=[]
            for n in range(101):
                f=n/100
                lines.append((cx+direction*(w*.48-12*layer)*(1-(1-f)**2.11),18+12*layer+440*f))
            lines+=[(lines[-1][0],h-47)]
            d.line(lines,bright if layer==0 else mid,width=2 if layer==0 else 1)
        for y in [691,796,899,1001]:
            gem(d,cx+direction*477,y,6,mid)
    # Forty alternating inlays recede beneath a one-block reference scale.
    for n in range(5):
        def point(i,f):return (cx+(i-4)*(72+10*f),h-169+138*(f/5)**1.4)
        for i in range(8):
            color=mix(ink,t,.112) if (n+i)%2 else mix(ink,ground,.41)
            d.polygon([point(i,n),point(i+1,n),point(i+1,n+1),point(i,n+1)],fill=color)
    stroke(d,32,h-28,w-32,bright)
    model=Image.open(OUT/(letter+str(phase)+'q.png')).convert('RGBA')
    if model.height<950:
        model=model.resize((int(model.width*970/model.height),970),Image.Resampling.NEAREST)
    model.thumbnail((948,974),Image.Resampling.LANCZOS)
    x=cx-model.width//2;y=h-79-model.height
    shadow=Image.new('L',im.size)
    sd=ImageDraw.Draw(shadow)
    sd.ellipse((x+44,h-125,x+model.width-44,h-48),fill=209)
    shadow.paste(model.getchannel('A'),(x+10,y+13),model.getchannel('A'))
    im.paste('#09080e',(0,0,w,h),shadow.filter(ImageFilter.GaussianBlur(12)))
    im.paste(model,(x,y),model)
    return im

def page(letter):
    title,en,quote,variants,moves=docs[letter]
    w,h=2280,1780
    paper=Image.new('RGB',(w,h),ink)
    d=ImageDraw.Draw(paper)
    d.rectangle((24,24,w-24,h-24),outline='#634e38',width=2)
    d.rectangle((34,34,w-34,h-34),outline='#412e27',width=1)
    corners(d,23,23,w-23,h-23,brass)
    label(d,(105,86),'诡厄动力',43,gold,'cnBold','lm',6)
    label(d,(106,140),'SINISTER GEARS',22,brass,'l','lm',3)
    label(d,(w-107,84),'双响棋钟',40,gold,'cnBold','rm',4)
    label(d,(w-107,137),'F O U N D R Y    /    '+letter,22,brass,'l','rm')
    stroke(d,460,102,798);stroke(d,w-798,102,w-460)
    label(d,(w/2,80),title,78,ivory,'cnBold','mm',11)
    label(d,(w/2,147),en,24,gold,'l','mm',4)
    label(d,(w/2,204),quote,29,pale,'cn','mm',3)
    d.line((86,242,w-86,242),fill='#684e34',width=2)
    d.line((w//2,283,w//2,1514),fill='#51413a',width=1)
    for n,(name,desc,accent,ground) in enumerate(variants):
        x=594+1092*n
        paper.paste(arch(letter,n),(x-512,274))
        label(d,(x,1416),('Ⅰ   ' if not n else 'Ⅱ   ')+name,43,accent,'cnBold','mm',4)
        label(d,(x,1487),desc,29,pale)
        gem(d,x-430,1416,11,accent);gem(d,x+430,1416,11,accent)
    d.line((86,1541,w-86,1541),fill='#78583a',width=2)
    for i,(skill,damage,hint) in enumerate(moves):
        x=352+525*i
        if i:d.line((x-262,1578,x-262,1698),fill='#51413a',width=1)
        label(d,(x,1605),skill+'   ·   '+damage,36,gold,'cnBold')
        label(d,(x,1672),hint,28,pale)
    file=OUT/(letter+'-'+title+'.png')
    paper.save(file);print(file.name,file.stat().st_size)
if __name__=='__main__':
    import sys
    for letter in sys.argv[1:] or ['D','E']:page(letter)
