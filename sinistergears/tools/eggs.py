"""Original 16 px heraldic spawn eggs. The Goety item leaves the two tints neutral."""
import json
from PIL import Image,ImageDraw
from court import ROOT, ASSETS, names

shell=[
'......####......',
'.....#5!43#.....',
'....#54g323#....',
'...#45g33221#...',
'...#g#2211#B#...',
'..#B53432211B#..',
'..#4543322211#..',
'.#454433222110#.',
'.#g4333322111B#.',
'.#344332211100#.',
'.#B3322221100d#.',
'..#3222111000#..',
'..#gB111000dB#..',
'...#1ggBBBBd#...',
'....##1d00##....',
'......####......']
# # contour, 0..5 armour, ! pale glint, g/B/d brass, a..c accent.
sigils=[
('222636 363a4a 535969 727a84 a8b0af ddd8bc','8f1b34 e74243 ffb059',[
'...gg...',
'.g!BBBg.',
'g!3333BG',
'g5#ab#BG',
'B4#bc#BG',
'.B3aa1G.',
'..g21G..',
'...BG...']),
('161730 212744 313c5d 506482 789bc0 bde6eb','286dc7 59ceff efffff',[
'...!B...',
'a..cb..a',
'ba.bc.ab',
'ab.cb.ba',
'.a.cb.a.',
'.g!gggB.',
'...ga...',
'...B!...']),
('301729 552032 862337 a93d45 d56a53 ffb679','941531 fe543c ffc64e',[
'...g!...',
'...!g...',
'.ggbcgg.',
'g!!cbggB',
'...!g...',
'...!B...',
'...gB...',
'...Bd...']),
('241625 482831 703839 a1533a d8814a ffc875','c02d1b ff781e ffe572',[
'.g....g.',
'.g#BB#B.',
'##gaag##',
'g#accb#g',
'b#abcb#b',
'.#gaag#.',
'##1##1##',
'.g#BB#g.']),
('333144 61586a 8b8295 b8afba ddd5d3 fff6dc','9a1748 f53555 ffba7a',[
'g..aa..g',
'.gaccag.',
'.!5BB4B.',
'.!#44#3.',
'.54##43.',
'..5433..',
'..3BB2..',
'...aG...']),
('4f2524 7d4227 af6d31 d09a44 f4c96b fff1a6','11576d 18ccce b9fff3',[
'..G!!G..',
'!GGggGG!',
'gg!bc!gg',
'GggabggG',
'G##BB##G',
'G!G##GgG',
'.Gg##BG.',
'..GggG..']),
('111322 1b2334 254459 33667b 60a2af b0efed','77301c fa9526 fff896',[
'..####..',
'.#3321#.',
'##b!21#.',
'bbcc##1#',
'aab#112#',
'..#1221#',
'.#1211#.',
'.#0#1#..'])]
def sprite(index):
    scale,accent,badge=sigils[index]
    palette=dict(zip('012345',(scale.split())))
    palette.update(zip('abc',accent.split()))
    palette.update({'#':'0b0913','g':'e8ae55','B':'a06437','d':'502931','!':'fff5c3','G':'341627'})
    result=Image.new('RGBA',(16,16))
    def row(x,y,line):
        for i,k in enumerate(line):
            if k!='.':result.putpixel((x+i,y),tuple(bytes.fromhex(palette[k]))+(255,))
    for y,line in enumerate(shell):
        assert len(line)==16
        row(0,y,line)
    for y,line in enumerate(badge):
        assert len(line)==8
        row(4,4+y,line)
    return result

def proof(icons):
    from ceremony import panel,backdrop
    from gallery import NAMES,text,GOLD,IVORY,AQUA,diamond
    board=panel(1356,484,'铁皮王庭 · 刷怪蛋','THE CLOCKWORK COURT   /   SPAWN EGGS')
    d=ImageDraw.Draw(board)
    for i,(icon,name) in enumerate(zip(icons,NAMES+['铜羽报丧鸦'])):
        x=678+(i-3)*178
        backdrop(board,x,110,80,252,i in [0,2,3,5])
        icon=icon.resize((144,144),Image.Resampling.NEAREST)
        board.paste(icon,(x-72,166),icon)
        text(d,x,335,name,20,IVORY,'title',1)
        diamond(d,x,363,4,7,GOLD)
    for x,label,desc in [(413,'普通右击','无主中立，不占名额'),(939,'潜行右击','成为你的仆从')]:
        text(d,x-109,418,label,20,AQUA,'cn',1)
        diamond(d,x-39,419,3,5,GOLD)
        text(d,x+77,418,desc,20,IVORY,'cn')
    board.save(ROOT/'gallery/王庭刷怪蛋.png')

if __name__=='__main__':
    icons=[]
    for i,role in enumerate([*names,'brass_corvid']):
        k=role+'_spawn_egg'
        icons.append(sprite(i))
        icons[-1].save(ASSETS/('textures/item/'+k+'.png'))
        model=dict(parent='minecraft:item/generated',textures=dict(layer0='sinistergears:item/'+k))
        (ASSETS/('models/item/'+k+'.json')).write_text(json.dumps(model,indent=2)+'\n','utf8')
    proof(icons)
