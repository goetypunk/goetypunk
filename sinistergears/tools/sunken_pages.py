"""Patchouli appendix for the playable giant board. Run after casting_pages."""
from pathlib import Path
import json
from casting_pages import portrait
from court import ASSETS
import ledger_art as ledger

def diagram():
    ledger.panel()
    d=ledger.d
    # True 50 by 50 plan in the book's 200px window. Each block is 3px.
    d.rectangle((25,25,174,174),'#39303a',outline=ledger.gold,width=2)
    d.rectangle((29,29,170,170),outline='#86613f')
    for rank in range(8):
        for file in range(8):
            light=(rank+file)%2==0
            x,y=40+15*file,40+15*rank
            d.rectangle((x,y,x+14,y+14),'#d8bc8e' if light else '#202332',outline='#695440')
            d.rectangle((x+5,y+5,x+9,y+9),'#fffae8' if light else ledger.cyan,outline='#43382f')
    # Two Tin Hearts sit in the middle files of the third row of the apron.
    for x in (94,106):
        d.polygon([(x-6,165),(x,159),(x+6,165),(x,171)],fill='#ff5036',outline='#ffe193')
        d.rectangle((x-1,164,x+1,166),ledger.pale)
    for x in (76,124):
        d.line((x,179,93 if x<100 else 107,168),ledger.pale,2)
    for y in (17,182):
        d.polygon([(93,y+3),(100,y-3),(106,y+3)],fill=ledger.cyan if y==17 else ledger.pale)
    ledger.finish('foundry_board')

def run():
    if not (ASSETS/'textures/gui/ledger/eclipse_nautilus.png').exists():portrait('eclipse_nautilus',-14,{})
    portrait('counterking',-13,{})
    diagram()
    for lang in ('zh_cn','en_us'):
        base=ASSETS/'patchouli_books'/'shift_ledger'/lang
        where=base/'entries'/'gambit'
        def tr(zh,en):return zh if lang=='zh_cn' else en
        def read(k):return json.loads((where/(k+'.json')).read_text('utf8'))
        def save(k,d):(where/(k+'.json')).write_text(json.dumps(d,ensure_ascii=False,indent=2)+'\n','utf8')
        def page(title,body):return {'type':'patchouli:text','title':title,'text':body}
        def art(name,text):return dict(type='patchouli:image',images=['sinistergears:textures/gui/ledger/'+name+'.png'],text=text,border=False)
        ch=read('chime')
        ch['name']=tr('双响棋钟 · 五位对手','Five rivals')
        pages=ch['pages'][:8]
        pages[0]['text']=tr(
            '潜行右击轮换 A 至 E。右击平地，留 15×15×6 格，先王建议净高九格。大棋盘见$(l:sinistergears:gambit/foundry)沉日铸庭$()。',
            'Cycle A to E by sneak-use. Ring on clear ground, 15 × 15 × 6 (9 high for E). See $(l:sinistergears:gambit/foundry)the Foundry$().')
        pages.extend([
            art('eclipse_nautilus',tr(
                'D · 衔日螺祖$(br)铸工给化石上了发条。螺壳裂开时，里头的太阳还在转。',
                'D · The Sun-Eater$(br)They wound the fossil. A sun still turns inside.')),
            page(tr('逆行的太阳','A sun in reverse'),tr(
                '合颚时绕后。折光棘轨会拐弯，避开亮线与光斑。化石涡有缝隙可钻。黑白日蚀时，离开亮起的格子。$(br2)半血后还有第二击。钳颚向后合拢，棘轨反折分叉，化石涡向反方向卷，涡心安全。日蚀首击后有 1.6 秒换到另一色。',
                'Get behind the jaws. Step off bent rays and glowing spots. Slip between fossil rings. Stand on unlit tiles.$(br2)After half, dodge again. The jaws snap behind, the ray forks, the gyre unwinds. Its eye is safe. Switch colours in 1.6s.'))
        ])
        pages.extend([
            art('counterking',tr('E · 逆刻先王$(br)那张金面原本朝后。黑车沉下去，主教就升起来了。','E · The Counterking$(br)A buried face turns forward. The rook yields to a bishop.')),
            page(tr('倒悬王令','Royal Edict'),tr(
                '断代斩先绕后，再贴近躲回斩。残晷的六根指针之间有空隙。六足朝仪会踏向六处和正中。后两招在半血后都可回到圆心躲第二击。$(br2)王令先封王印所在的整行和整列。半血后，隔 1.5 秒再封两条斜线。离开直线后，走到斜线之间。王印本身两次都挨打。',
                'Get behind the cut, then close in. Dodge six hands or six feet. The centre is safe on the second pulse.$(br2)The rook hits its rank and file. After half, the bishop takes both diagonals 1.5s later. The seal is hit twice.'))
        ])
        ch['pages']=pages
        save('chime',ch)
        save('foundry',dict(name=tr('沉日铸庭 · 大棋盘','The Sunken Foundry'),
             category='sinistergears:gambit',icon='sinistergears:ivory_seal',sortnum=3,pages=[
                art('foundry_board',tr('白方朝前，右下是白格。每个小点都是棋砖，红色是两颗铁皮心脏。','White looks up. White on the right. Dots mark seals, red marks both hearts.')),
                page(tr('铺设棋面','Lay the board'),tr(
                    '铺一层 50×50 的平地，外圈留五格走道。中央 40×40 分成八行八列，每格 5×5，黑白交错。棋面上方留五格净空。$(br2)每个白格正中嵌一枚昼印棋砖，黑格正中嵌一枚夜印棋砖。其余铺设材料任选，上表面要坚实。',
                    'Lay a 50 × 50 floor. Leave a five-block border. Divide the middle 40 × 40 into 8 × 8 squares of 5 × 5. Leave five clear blocks above.$(br2)Set one ivory seal in each white centre, jet in each black centre. Use a firm floor.')),
                dict(type='patchouli:crafting',recipe='sinistergears:ivory_seal',recipe2='sinistergears:jet_seal'),
                page(tr('双心开庭','Twin hearts'),tr(
                    '两色棋砖各需 32 枚。站在白方，从外沿起数第三排，在正中第 25、26 列嵌两颗铁皮心脏，与地面齐平。黑方走道中间留出对手的位置。$(br2)用双响棋钟右击任一颗心。俯瞰时点选棋子和落点。V 切换棋谱，Tab 切换棋符。Esc 暂离，默认按 G 返回。',
                    'Use 32 seals of each kind. From the white edge, set two Tin Hearts flush in row 3, columns 25 and 26. Clear the opposite rim.$(br2)Ring either heart. Click a piece and a square. V switches views. Tab shows symbols. Esc leaves, G returns.'))
        ]))
        cat=base/'categories'/'gambit.json'
        obj=json.loads(cat.read_text('utf8'))
        obj['description']=tr('每次钟响，都有一支军队在等着醒来。','At each chime an army waits to wake.')
        cat.write_text(json.dumps(obj,ensure_ascii=False,indent=2)+'\n','utf8')

if __name__=='__main__':run()
