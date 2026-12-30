"""Bilingual release text. Can be run over the preview or final resources."""
from pathlib import Path
import json
from court import ASSETS
from casting_pages import portrait
from regent import E,reversed_pose
from court_preview import render
import ledger_art as ledger
from PIL import Image

def card(name,angle,pose,late):
    ledger.panel()
    v=render(E,angle,4,pose=pose,damage=late,S=4,ao=True)
    v.thumbnail((180,179),Image.Resampling.LANCZOS)
    ledger.im.alpha_composite(v,(100-v.width//2,99-v.height//2))
    ledger.finish(name)

def read(path):return json.loads(path.read_text('utf-8-sig'))
def save(path,data):path.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n','utf8')

attacks=[
('垂剑裁决　·　横移离开剑锋','Verdict of Steel  ·  Sidestep the blade'),
('金阶敕令　·　站进三道光带之间','Processional Aisles  ·  Slip between the beams'),
('御座震庭　·　先退后进','Sovereign Tremor  ·  Step out, then in'),
('王车封疆　·　离开王印的行与列','Rook Edict  ·  Leave the sealed rank and file'),
('朝圣钟摆　·　绕到先王背后','Pendulum  ·  Get behind the king'),
('弑君连斩　·　两次横斩，最后一刀侧闪','Regicide  ·  Two cuts, then sidestep'),
('碎冠乱射　·　三轮扫射，别沿光线后退','Shattered Crown  ·  Three fans, move across the rays'),
('百足暴动　·　避开足印，末击撤远','Stampede  ·  Dodge footprints, then retreat'),
('倒悬敕杀　·　主教先封斜线','Inverted Edict  ·  Bishop strikes diagonals first'),
('断头轮舞　·　先撤出内圈，再回到圆心','Guillotine Waltz  ·  Leave the circle, then return')]

def book(i,lang):
    def tr(a,b):return (a,b)[i]
    def page(title,body):return {'type':'patchouli:text','title':title,'text':body}
    def art(k,txt):return {'type':'patchouli:image','images':['sinistergears:textures/gui/ledger/'+k+'.png'],'border':False,'text':txt}
    file=ASSETS/'lang'/(lang+'.json')
    strings=read(file)
    h='gambit.sinistergears.'
    strings['entity.sinistergears.last_horologist']=tr('逆刻先王','The Counterking')
    strings['item.sinistergears.duel_clock.tip1']=tr('右击铁皮心脏或开阔平地，迎战逆刻先王。','Ring on a board heart or open ground to challenge the Counterking.')
    strings[h+'entrance']=tr('逆刻先王　·　登临','The Counterking  ·  Ascension')
    strings[h+'bishop']=tr('黑车落定　·　让开王印的行与列','The rook falls  ·  Clear the rank and file')
    for j,pair in enumerate(attacks):strings[h+'decree'+str(1+j%5)+('b' if j>=5 else '')]=pair[i]
    for j in range(5):
        for k in ('clock','selected'):strings.pop(h+k+str(j),None)
    save(file,strings)
    folder=ASSETS/'patchouli_books/shift_ledger'/lang/'entries/gambit'
    # Chinese pages are authored in the book resources. Keep their narrative and links intact.
    if lang=='zh_cn':return
    ch=read(folder/'chime.json')
    ch['name']=tr('双响棋钟 · 逆刻先王','The Counterking')
    pages=ch['pages'][:4]
    pages[0]['text']=tr('用棋钟右击$(l:sinistergears:gambit/foundry)沉日铸庭$()白方的铁皮心脏。也可在平地敲钟。建议预留 15×15 格，净高九格。',
    'Ring on a white-side Tin Heart in the $(l:sinistergears:gambit/foundry)Foundry$(), or use open ground. Allow 15 × 15 × 9 blocks.')
    pages[1]=art(E,tr('六足登临，冠片逐一归位。$(br)点按跳过近景，亦可直接掀桌。','Six feet rise, twenty vanes lock. Click to skip the close-up or overturn immediately.'))
    pages[3]=page(tr('两次钟响','Two chimes'),tr(
        '先王的基础生命为 400，护甲为 15。初响时先王执黑，半血时棋钟再次敲响。再重的一击也会在这里停下。$(br2)$(l:sinistergears:gambit/table)执棋与掀桌$()$(br)$(l:sinistergears:gambit/requiem)两代王朝与战利品$()',
        '400 base health and 15 armour. The king plays Black. At half health even a killing blow stops for the second game.$(br2)$(l:sinistergears:gambit/table)Chess and overturning$()$(br)$(l:sinistergears:gambit/requiem)Both reigns and loot$()'))
    ch['pages']=pages
    save(folder/'chime.json',ch)
    re=read(folder/'requiem.json')
    re['name']=tr('两代王朝','The two reigns')
    reward=next(k for k in re['pages'] if k['type']=='patchouli:spotlight')
    reward['text']=tr('击败先王可拾取借秒怀表与缚魂齿轮。援军的死亡不会掉落装备。','The king drops a Borrowed Second and soul-bound gears. Temporary armies drop no equipment.')
    re['pages']=[
      art(E,tr('白骨王朝$(br)蓝光锁定方位后，剑锋才会落下。','The Ivory Reign$(br)Blue light marks the ground before the blade falls.')),
      page(tr('剑与王座','Blade and throne'),tr(
      '垂剑裁决沿正面直线劈下，横移躲避。朝圣钟摆横扫前方大半圈，要从侧面绕后。$(br2)御座震庭先击近身，再击外环。等内圈震完，立刻向先王身边靠。金阶敕令的三道长廊之间也留有空隙。',
      'Sidestep the straight Verdict. Circle behind the Pendulum. Tremor hits close, then far. Move in after the first pulse. Stand in the gaps between the three lit Aisles.')),
      page(tr('留意左手','Read the left hand'),tr(
      '王车封疆亮起时，站在王印上的人要斜走，离开整行和整列。$(br2)半血后，主教从黑车中升起。倒悬敕杀先击两条斜线。一秒后黑车再封行列。王印本身两次都挨打。',
      'The rook hits its rank and file. Leave the seal diagonally.$(br2)At half health the bishop rises from the rook. The Inverted Edict hits both diagonals first. One second later the rook strikes. The seal is hit twice.')),
      art('counterking_inverted',tr('倒悬王朝$(br)铸工在先王背上，又葬了一位王。','The Inverted Reign$(br)The smiths buried a second king upon the back of the first.')),
      page(tr('金面的三拍','Three beats'),tr(
      '弑君连斩先后从两侧挥来，绕背或拉开，等最后一刀落下再还击。碎冠乱射从左至右扫过三轮，横穿亮线。$(br2)百足暴动左右换脚，最后六足齐踏。断头轮舞先扫内圈，外圈剑风到来前向里冲。',
      'Regicide cuts twice, then cleaves down. Wait for the third blow. Cross the three fans of Shattered Crown.$(br2)Stampede changes feet before a final stomp. For the Waltz, move out first and rush back in to avoid the outer ring.')),
      reward,re['pages'][-2],
      page(tr('夜班簿夹页','A note in the margin'),tr(
      '怀表只记得你站过的位置。已经失去的生命和身上的诅咒都会留下。$(br2)先把记号留在内圈外沿。剑风卷起时回拨怀表，刚好落在扫过的地方。',
      'The watch remembers a place, not lost health or curses. Mark the inside edge of the inner ring. Once the first sweep passes, wind back to the space the blade has left.'))]
    save(folder/'requiem.json',re)
if __name__=='__main__':
    card(E,-14,{},0)
    card('counterking_inverted',14,reversed_pose(),1)
    for i,lang in enumerate(('zh_cn','en_us')):book(i,lang)
