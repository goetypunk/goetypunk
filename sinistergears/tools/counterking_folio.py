"""Original print plate of the two reigns, all poses from the runtime rig."""
from PIL import Image,ImageDraw
from casting_plate import label,gem,corners,stroke,gold,ink,pale,ivory,brass,mix
from casting_studio import OUT,LABELS,RIG
from court_preview import render,keypose
import foundry_folio as folio
from regent import reversed_pose
from audition import combine
from math import cos,sin,pi

FORMS=('白骨王朝','倒悬王朝')
NOTES=('俯身受礼，六足震庭。王印落下，黑车封住纵横。','两斩一劈，断冠齐发。主教先封斜线，黑车再落。')
INKS=('#83d8ff','#ff9974')
CUTS=[
 [('strike1',29,-39,6),('strike2',33,-16,10),('strike3',21,25,11),('strike4',39,-17,4),('strike5',34,11,9)],
 [('rage1',31,-24,14),('rage2',24,23,4),('rage3',34,-31,10),('rage4',21,-24,3),('rage5',19,-32,7)]]
DAMAGE=(('24','18','19 + 16','24','22'),('14 + 14 + 24','12 + 12 + 14','14 + 14 + 20','20 + 24','20 + 18'))
def draw():
    w=2280;h=1936
    paper=Image.new('RGB',(w,h),ink)
    d=ImageDraw.Draw(paper)
    d.rectangle((24,24,w-24,h-24),outline='#634e38',width=2)
    d.rectangle((34,34,w-34,h-34),outline='#412e27',width=1)
    corners(d,23,23,w-23,h-23,brass)
    label(d,(105,86),'诡厄动力',43,gold,'cnBold','lm',6)
    label(d,(106,140),'SINISTER GEARS',22,brass,'l','lm',3)
    label(d,(w-107,84),'双响棋钟',40,gold,'cnBold','rm',4)
    label(d,(w-107,137),'F O R G E    /    1.6.0',22,brass,'l','rm')
    stroke(d,460,102,798);stroke(d,w-798,102,w-460)
    label(d,(w/2,80),'逆刻先王',78,ivory,'cnBold','mm',11)
    label(d,(w/2,147),'THE COUNTERKING',24,gold,'l','mm',4)
    label(d,(w/2,204),'先王死后，铸工在他的背上又葬了一位王。',29,pale,'cn','mm',3)
    d.line((86,242,w-86,242),fill='#684e34',width=2)
    d.line((w//2,283,w//2,h-80),fill='#51413a',width=2)
    for n,name in enumerate(FORMS):
        x=594+1092*n
        paper.paste(folio.arch('E',n),(x-512,263))
        accent=INKS[n]
        label(d,(x,1406),('Ⅰ   ' if not n else 'Ⅱ   ')+name,43,accent,'cnBold','mm',5)
        label(d,(x,1471),NOTES[n],27,pale)
        gem(d,x-430,1406,11,accent);gem(d,x+430,1406,11,accent)
        stroke(d,x-469,1511,x+469,mix(brass,accent,.25))
        for i,(act,t,az,el) in enumerate(CUTS[n]):
            xx=x+(i-2)*206
            d.ellipse((xx-89,1545,xx+89,1723),fill=mix(ink,accent,.053),outline=mix(ink,accent,.33),width=2)
            for k in range(24):
                a=k*pi/12
                d.line([(xx+r*cos(a),1634+r*sin(a)) for r in (83,90)],fill=mix(ink,accent,.4),width=2)
            pose=keypose(RIG,act,t)
            if n:pose=combine(reversed_pose(),pose)
            im=render(RIG,az,el,pose=pose,damage=n,S=1.35,ao=True)
            im.thumbnail((202,204),Image.Resampling.LANCZOS)
            paper.paste(im,(xx-im.width//2,1635-im.height//2),im)
            label(d,(xx,1770),LABELS[n][i],30,ivory,'cnBold')
            label(d,(xx,1820),DAMAGE[n][i],24,accent,'b')
        label(d,(x,1868),'单次基础伤害   /   按命中先后排列',20,brass,'m','mm',2)
    paper.save(OUT/'逆刻先王-两代王朝.png')
    paper.thumbnail((1024,900));paper.save(OUT/'逆刻先王-速览.jpg',quality=94)
if __name__=='__main__':draw()
