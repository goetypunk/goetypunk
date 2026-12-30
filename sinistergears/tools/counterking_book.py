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
    # The two current Patchouli translations live in resources.
if __name__=='__main__':
    card(E,-14,{},0)
    card('counterking_inverted',14,reversed_pose(),1)
    for i,lang in enumerate(('zh_cn','en_us')):book(i,lang)
