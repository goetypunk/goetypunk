"""Trial appendix for the Shift Ledger. Run after the book and both rigs are exported."""
from pathlib import Path
import json
from PIL import Image
from court import ASSETS
import ledger_art as ledger
from audition import B,C,opened,released
from court_preview import render

def portrait(role,angle,pose):
    ledger.panel()
    v=render(role,angle,4,pose=pose,damage=int(bool(pose)),S=4,ao=True)
    v.thumbnail((180,179),Image.Resampling.LANCZOS)
    ledger.im.alpha_composite(v,(100-v.width//2,100-v.height//2))
    ledger.finish(role)

def crests():
    from gambit_art import gem,GUI
    from PIL import ImageDraw
    import math
    for b in [True,False]:
        im=Image.new('RGBA',(128,128))
        d=ImageDraw.Draw(im)
        gold='#edb961';dim='#985a37';light='#fff2bc';dark='#170f1b'
        ruby='#ff541d' if b else '#d076ed'
        def pt(i,r):return (64+round(math.cos(i*math.pi/12)*r),64+round(math.sin(i*math.pi/12)*r))
        for i in range(24):
            d.polygon([pt(i-.28,46),pt(i-.27,58),pt(i+.27,58),pt(i+.28,46)],dim,outline=gold)
        for r,c in [(54,dark),(51,gold),(48,dim),(44,dark),(41,'#511e23' if b else '#33204b')]:
            d.ellipse((64-r,64-r,64+r,64+r),fill=c)
        for i in range(0,24,6):gem(d,*pt(i,52),8,ruby)
        if b:
            d.polygon([(32,42),(44,42),(44,53),(57,53),(57,38),(71,38),(71,53),(84,53),(84,42),(96,42),(89,67),
                (87,85),(91,89),(91,94),(37,94),(37,89),(41,85),(39,67)],gold,outline=light,width=2)
            d.line((40,65,88,65),dark,5)
            d.ellipse((46,54,82,90),fill=dark,outline=dim,width=4)
            for i in range(8):
                r=i*math.pi/4
                d.line((64,72,64+13*math.cos(r),72+13*math.sin(r)),ruby,5)
            gem(d,64,72,9,'#ffb028')
        else:
            for x in (31,64,97):
                d.line((64,29,x,55),gold,4)
                d.line((x,55,x,70),light,2)
                gem(d,x,72,5,'#56e7ff')
            for x in (-1,1):
                d.line((64-23*x,40,64+15*x,81),light,6)
                d.ellipse((64+16*x-9,77,64+16*x+9,95),fill=dark,outline=gold,width=5)
            gem(d,64,64,8,ruby)
        im.save(GUI/('bastion.png' if b else 'strings.png'))

def write_ledger():
    crests()
    portrait(B,18,opened())
    portrait(C,-9,{})
    for lang in ['zh_cn','en_us']:
        path=ASSETS/'patchouli_books'/'shift_ledger'/lang/'entries'/'gambit'
        def tr(zh,en):return zh if lang=='zh_cn' else en
        def read(id):return json.loads((path/(id+'.json')).read_text('utf8'))
        def save(id,data):(path/(id+'.json')).write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n','utf8')
        def art(role,text):
            return dict(type='patchouli:image',images=['sinistergears:textures/gui/ledger/'+role+'.png'],text=text,border=False)
        def page(title,text):return dict(type='patchouli:text',title=title,text=text)
        d=read('chime')
        d['name']=tr('双响棋钟 · 三位对手','Three rivals')
        pages=d['pages'][:4]
        pages[0]['text']=tr('潜行右击切换 A、B、C。站直后右击平地敲钟。留出十五格见方，头顶净空六格。','Sneak-use to cycle A, B and C. Stand to ring on open ground. Allow 15 by 15 by 6 blocks.')
        pages[1]['text']=tr('A · 终局司钟人$(br)第一响在拔剑前，第二响在半血时。','A · Last Horologist$(br)Play before battle and at half health.')
        pages[3]['text']=pages[3]['text'].replace('躲避与战利品','司钟人与战利品').replace('Dodging and spoils','A and spoils')
        pages.extend([
            art(B,tr('B · 铸垒公爵$(br)抓住过热的两秒。公爵受到的伤害提高一半。','B · Bastion Duke$(br)Overheat lasts 2s. Deal 50% more damage.')),
            page(tr('城门之下','Beneath the gate'),tr(
                '双槌落城时绕后。垛口齐射时站在两条炮线之间。围城迫击有五个落点。王车易位时让开冲道和终点，公爵会尝试移到终点。$(br2)半血后还有一轮。双槌补打中线，齐射封住空隙，迫击改落斜角，易位后圆心安全。等过热提示再反击。',
                'Get behind the hammers. Slip between volleys. Mortars mark five spots. Clear the castling path and its landing.$(br2)At half health, dodge again. The middle, gaps, diagonals and an outer ring are hit in turn. Then punish.')),
            art(C,tr('C · 牵丝圣母$(br)左手执王，右手执兵。瓷面一开，留心回针。','C · Our Lady of Strings$(br)When the face opens, watch for a second stitch.')),
            page(tr('剪断丝线','Sever the thread'),tr(
                '双刃剪在身前交叉，操偶线会把你拖向圣母。悬丝落子时避开五个圆点。蛛网大幕落下时站在空格里。$(br2)半血后，首击会将旧落点与此时你的脚下连成红线。它不会再跟着你。横向躲开，两端也会引爆。',
                'Avoid crossed shears, three pulling strings and five puppet drops. Stand in an empty square in the net.$(br2)After half health, the first hit joins its mark to your feet. Sidestep the fixed thread and both ends.'))
        ])
        d['pages']=pages
        save('chime',d)
        tb=read('table')
        for p in tb['pages']:
            p['text']=p.get('text','').replace('司钟人','对手').replace('初响约','首局约').replace('丧钟约','次局约').replace('serve the clock','serve your rival')
        save('table',tb)
        rq=read('requiem')
        rq['pages'][3]['text']=rq['pages'][3]['text'].replace('击败终局司钟人','击败任一对手').replace('The Horologist drops','Every rival drops')
        save('requiem',rq)

if __name__=='__main__':write_ledger()
