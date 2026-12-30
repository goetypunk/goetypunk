"""Two individual model sheets. No screenshots or third-party assets needed."""
from casting_plate import *
from casting_art import frame
stage=[None,[('strike1',17),('strike2',20),('strike4',24)],[('strike1',17),('strike3',9),('needle',23)]]
angle=[None,[-20,18,-26],[19,-22,-9]]
brief=[None,[
    '一座靠四条活塞腿行军的城堡。双拳砸向地面，抬起时露出炮口。',
    '炉门开启，塔顶烧红。每轮最后一击过后，有两秒可以趁热反击。'],
    ['两只傀儡是白兵与黑王。三对手臂分别控制提线、拨动战场和开合剪刃。',
    '拱冠向两侧散开，瓷面下露出机芯。第一击落下时，红线会记住你的位置。']]
skills=[None,["蓄力  /  双槌落城","抬炮  /  垛口齐射","落位  /  王车易位"],
            ["开剪  /  双刃剪","提线  /  悬丝落子","收线  /  回针"]]
tags=[None,["护城闸门","炮塔与烟道","熔炉常开"],["闭目瓷面","拱冠与长幔","瓷面分离"]]
def study(i):
    code='ABC'[i]
    color=tone[i][0]
    hot=late[i][0]
    for j in range(3):
        src=cache/(code+'act'+str(j)+'.png')
        if not src.is_file():frame(i,int(j==2),angle[i][j],6,src.stem,S=5,gesture=stage[i][j])
    W,H=2400,1880
    im=Image.new("RGB",(W,H),ink)
    d=ImageDraw.Draw(im)
    d.rectangle((20,20,W-21,H-21),outline=brass,width=2)
    d.rectangle((31,31,W-32,H-32),outline=dark,width=1)
    corners(d,20,20,W-21,H-21)
    label(d,(108,102),code,85,color,"b","lm")
    d.line((216,65,216,141),fill=dark,width=3)
    label(d,(258,102),trio[i],75,ivory,'cnBold','lm',6)
    label(d,(2291,97),latin[i],28,gold,'l','rm',8)
    d.line((94,180,W-95,180),fill=dark,width=2)
    for n,x in enumerate((460,1200,1940)):
        if n>0:
            d.line((x-370,219,x-370,965),fill=dark,width=1)
            d.line((x-370,1196,x-370,1776),fill=dark,width=1)
        poster=Image.open(cache/(code+['f','r','1'][n]+'.png'))
        accent=hot if n==2 else color
        for radius in [270,289,295]:
            d.ellipse((x-radius,548-radius,x+radius,548+radius),outline=mix(ink,accent,.19),width=2)
        for k in range(36):
            z=k*math.pi/18
            pt=lambda r:(x+r*math.cos(z),548+r*math.sin(z))
            d.line((pt(274),pt(296)),fill=mix(ink,accent,.3),width=2)
        poster.thumbnail((658,640),Image.Resampling.LANCZOS)
        im.paste(poster,(x-poster.width//2,880-poster.height),poster)
        label(d,(x,930),['常态','背面','半血'][n]+'   ·   '+tags[i][n],40,accent,'cnBold',spacing=3)
        action=Image.open(cache/(code+'act'+str(n)+'.png'))
        action.thumbnail((613,493),Image.Resampling.LANCZOS)
        im.paste(action,(x-action.width//2,1688-action.height),action)
        label(d,(x,1756),skills[i][n],36,pale,'cn',spacing=3)
    for y in (1000,1156):
        stroke(d,115,y,2285,dark);gem(d,1200,y,12,gold)
    for n,msg in enumerate(brief[i]):
        label(d,(1200,1044+n*61),msg,35,ivory if not n else color,'cn',spacing=3)
    label(d,(1200,1824),'诡厄动力    /    双响棋钟    /    角色与动作',24,brass,'cn',spacing=3)
    im.save(here/(code+'-'+trio[i]+'.png'),optimize=True)
if __name__=='__main__':
    study(1);study(2)
