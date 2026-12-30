from pathlib import Path
import json
a=Path(__file__).resolve().parents[1]/'src/main/resources/assets/sinistergears'
tr={
"item.sinistergears.duel_clock.tip1":["潜行右击切换对手。站直后右击开阔平地敲钟。","Sneak-use to switch rivals. Stand and use on clear, level ground."],
"item.sinistergears.duel_clock.tip2":["开战前与半血时各下一盘棋。吃到的子为你而战。","Play before battle and at half health. Captures fight for you."],
"adv.sinistergears.duel_clock.desc":["制成双响棋钟，准备对弈。","Craft a Duel Clock and take your seat."],
"adv.sinistergears.borrowed_second.desc":["击败棋庭之主，取得借秒怀表。","Defeat the lord of the board and take the Borrowed Second."],
"space":["棋庭太窄。请在更空旷的地面敲钟。","The court needs more room. Find clear ground."],
"reopen":["按 %s 重返棋盘，或右击对手。","Press %s to return, or use your opponent."],
"result1":["将死黑王，对手停摆六秒","Black checkmated. Your opponent stalls for six seconds"],
"host1":["铸垒公爵","The Bastion Duke"],
"host2":["牵丝圣母","Our Lady of Strings"],
"bar1_1":["铸垒公爵  ·  封城","The Bastion Duke  ·  Lockdown"],
"bar1_2":["铸垒公爵  ·  开炉","The Bastion Duke  ·  Open Furnace"],
"bar2_1":["牵丝圣母  ·  起幕","Our Lady of Strings  ·  Overture"],
"bar2_2":["牵丝圣母  ·  断面","Our Lady of Strings  ·  Unveiling"],
"early1":["封城  ·  约 700","Siege  ·  ~700"],
"late1":["开炉  ·  约 1500","Furnace  ·  ~1500"],
"early2":["起幕  ·  约 700","Overture  ·  ~700"],
"late2":["断面  ·  约 1500","Unveiled  ·  ~1500"],
"hot":["铸垒公爵  ·  过热  ·  受伤 ×1.5","Bastion Duke  ·  Overheated  ·  Damage taken ×1.5"],
"needle":["回针  ·  横穿丝线，离开两端","Backstitch  ·  Sidestep the thread and both pins"],
"bastion1":["双槌落城  ·  绕到背后","Falling Keep  ·  Get behind him"],
"bastion1b":["双槌落城  ·  躲开双槌，再避开中线","Falling Keep  ·  Dodge the fists, then the centre"],
"bastion2":["垛口齐射  ·  站在炮线之间","Salvo  ·  Stand between the lanes"],
"bastion2b":["垛口齐射  ·  第二轮会封住空隙","Salvo  ·  The second wave fills the gaps"],
"bastion3":["围城迫击  ·  离开五处落点","Mortars  ·  Leave all five marks"],
"bastion3b":["围城迫击  ·  第二轮斜落，中心安全","Mortars  ·  Return to the centre after impact"],
"bastion4":["王车易位  ·  让开冲道和落点","Castling  ·  Clear the line and landing"],
"bastion4b":["王车易位  ·  落地后贴近圆心","Castling  ·  Step into the ring after impact"],
"strings1":["双刃剪  ·  离开交叉的剪刃","Shears  ·  Escape the crossing blades"],
"strings2":["操偶线  ·  躲开三根牵引线","Puppet Strings  ·  Dodge the three tethers"],
"strings3":["悬丝落子  ·  离开傀儡的落点","Hanging Court  ·  Clear the puppet marks"],
"strings4":["蛛网大幕  ·  站进空格","Lace Curtain  ·  Stand inside an empty square"],
"strings1b":["双刃剪  ·  避开剪刃，提防回针","Shears  ·  Dodge, then watch for backstitch"],
"strings2b":["操偶线  ·  先躲牵引，再躲回针","Puppet Strings  ·  Dodge the pull, then the stitch"],
"strings3b":["悬丝落子  ·  离开落点，再躲回针","Hanging Court  ·  Dodge the drops, then the stitch"],
"strings4b":["蛛网大幕  ·  站进空格，再躲回针","Lace Curtain  ·  Take a square, then sidestep"]
}
for i,lang in enumerate(['zh_cn','en_us']):
    f=a/'lang'/(lang+'.json')
    d=json.loads(f.read_text('utf8'))
    for k,v in tr.items():d[k if '.' in k else 'gambit.sinistergears.'+k]=v[i]
    for j,c in enumerate('ABC'):
        key='entity.sinistergears.last_horologist' if j==0 else 'gambit.sinistergears.host'+str(j)
        title=c+' · '+d[key]
        d['gambit.sinistergears.clock'+str(j)]=d['item.sinistergears.duel_clock']+'  /  '+title
        d['gambit.sinistergears.selected'+str(j)]=['下一战  /  ','Next duel  /  '][i]+title
    f.write_text(json.dumps(d,ensure_ascii=False,indent=2)+'\n','utf8')
    print(lang,len(d))
