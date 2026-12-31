"""Game data, localisation and survival progression for the Last Horologist."""
from pathlib import Path
import json
from court import ROOT,ASSETS
DATA=ROOT/'src/main/resources/data'
def save(path,data):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n','utf8')

names={
'entity.sinistergears.last_horologist':('终局司钟人','The Last Horologist'),
'item.sinistergears.duel_clock':('双响棋钟','Clock of Two Gambits'),
'item.sinistergears.duel_clock.tip1':('在开阔平地上右击，召来终局司钟人。','Use on open ground to summon the Last Horologist.'),
'item.sinistergears.duel_clock.tip2':('开战前与半血时各下一盘棋。吃到的子为你而战。','Play at the opening and at half health. Captures fight for you.'),
'item.sinistergears.borrowed_second':('借秒怀表','The Borrowed Second'),
'item.sinistergears.borrowed_second.tip1':('右击记住脚下位置，5 秒内再次使用可返回。','Use to mark your square. Use again within 5 seconds to return.'),
'item.sinistergears.borrowed_second.tip2':('最远 24 格，回溯后冷却 25 秒。','Up to 24 blocks. Returning starts a 25-second cooldown.'),
'key.sinistergears.board':('重返终局棋盘','Reopen the chessboard'),
'key.categories.sinistergears':('诡厄动力','Sinister Gears'),
'adv.sinistergears.duel_clock':('王座有客','Wind the wager'),
'adv.sinistergears.duel_clock.desc':('坐到逆刻先王对面，执白开局。','Take the white pieces against the Counterking.'),
'adv.sinistergears.borrowed_second':('逆刻王印','The Counterking’s Signet'),
'adv.sinistergears.borrowed_second.desc':('取得逆刻先王掉落的王印','Claim the signet dropped by the Counterking.')
}
strings={
'title':('终局棋庭','The Last Game'),
'opening':('白方先行','White moves first'),
'peace':('和平难度下，棋钟不会响。','The clock is silent on Peaceful.'),
'floor':('请选择坚实平坦的地面。','Choose a solid floor.'),
'busy':('一局未完，不能再启新钟。','Another duel is still in progress.'),
'space':('四周容不下司钟人。请在更空旷的地面敲钟。','The Horologist needs more space. Find an open clearing.'),
'return':('请回到棋庭，%s 秒后战斗将结束。','Return to the board within %s s or the duel ends.'),
'bar1':('终局司钟人  ·  初响','The Last Horologist  ·  First Chime'),
'bar2':('终局司钟人  ·  丧钟','The Last Horologist  ·  Death Knell'),
'start':('第 %s 盘  ·  你执白先行，对手约 %s 分。','Game %s  ·  You play White against an opponent near %s.'),
'reopen':('按 %s 重返棋盘，或右击司钟人。','Press %s or use the Horologist to reopen the board.'),
'early':('初响  ·  约 700','First chime  ·  ~700'),
'late':('丧钟  ·  约 1500','Death knell  ·  ~1500'),
'turn':('执白  ·  轮到你','White to move'),
'check':('被将军  ·  请应将','Check! Save the king'),
'thinking':('黑方思考中…','Black is thinking…'),
'taking':('落刃','Capture'),
'moving':('移子','In motion'),
'player':('白方援军  %s','Your army  %s'),
'boss':('黑方援军  %s','Their army  %s'),
'flip':('掀桌','Overturn'),
'ending':('钟声已响','Game over'),
'flat':('切换棋符   Tab','Symbols   Tab'),
'sculpt':('切换机兵   Tab','Models   Tab'),
'select':('选子后点击落点','Select a piece'),
'promote':('选择升变棋子','Choose promotion'),
'cost1':('掀桌代价  ·  灵魂饥饿 30 秒','Soul Hunger  30 s'),
'cost2':('缓慢 I  60 秒','Slowness I  60 s'),
'held':('方格已记下。五秒之内可以回到这里。','Square marked. You have five seconds to return.'),
'lost':('落点被挡住或超出 24 格。','Square blocked or outside the 24-block limit.'),
'on':('%s  ·  %s','%s  ·  %s'),
'summary':('%s。白方增援 %s，黑方增援 %s。','%s. White gains %s troops, Black gains %s.'),
'result1':('将死黑王，司钟人停摆六秒','Checkmate! Six seconds of respite'),
'result2':('白王被将死','Black wins by checkmate'),
'result3':('和棋 · 逼和','Draw by stalemate'),
'result4':('和棋 · 子力不足','Draw by insufficient material'),
'result5':('和棋 · 三次重复','Draw by repetition'),
'result6':('和棋 · 五十回合','Draw by the fifty-move rule'),
'result7':('你掀翻了棋盘','You overturned the table'),
'warning1':('摆镰  ·  退后或绕到背面','Pendulum  ·  Step back or circle behind'),
'warning1b':('摆镰  ·  留意更宽的刃弧','Pendulum  ·  A wider arc'),
'warning2':('车阵  ·  斜向离开十字','Rook file  ·  Dodge diagonally'),
'warning2b':('车象易位  ·  十字之后是斜线','Rook and bishop  ·  Cross, then diagonals'),
'warning3':('马踏  ·  离开蹄印','Fork  ·  Leave the hoof marks'),
'warning3b':('双马踏  ·  留意第二组落点','Double fork  ·  Watch the second landing'),
'warning4':('空心丧钟  ·  贴身或远离','Hollow toll  ·  Enter the eye or run clear'),
'warning4b':('回响  ·  钟心随后引爆','Resonance  ·  The center strikes next')
}
for role,zh,en in [('pawn','兵','Pawn'),('knight','马','Knight'),('bishop','象','Bishop'),
                   ('rook','车','Rook'),('queen','后','Queen'),('king','王','King')]:
    names['entity.sinistergears.chess_'+role]=('棋庭之'+zh,'Table '+en)
    strings[role]=(zh,en)
names.update({'gambit.sinistergears.'+k:v for k,v in strings.items()})

def generate():
    for index,key in enumerate(['zh_cn','en_us']):
        file=ASSETS/f'lang/{key}.json'
        data=json.loads(file.read_text('utf8'))
        data.update({k:v[index] for k,v in names.items()})
        data['book.sinistergears.subtitle']=['诡厄动力 · 1.5.0','Sinister Gears · 1.5.0'][index]
        save(file,data)
    def sg(key):return 'sinistergears:'+key
    mod=DATA/'sinistergears'
    boss=sg('last_horologist')
    save(DATA/'forge/tags/entity_types/bosses.json',dict(replace=False,values=[boss]))
    for key in ['duel_clock','borrowed_second']:
        save(ASSETS/'models/item'/(key+'.json'),dict(parent='minecraft:item/generated',textures={'layer0':sg('item/'+key)}))
    # Retain this advancement ID and criterion for existing worlds and FTB Quests.
    key='borrowed_second'
    signet=sg('regent_signet')
    save(mod/'advancements/workshop'/(key+'.json'),dict(parent=sg('workshop/defeat_counterking'),
        display=dict(icon=dict(item=signet),title=dict(translate='adv.sinistergears.'+key),
            description=dict(translate='adv.sinistergears.'+key+'.desc'),frame='challenge',
            show_toast=True,announce_to_chat=True,hidden=True),
        criteria=dict(get=dict(trigger='minecraft:inventory_changed',conditions=dict(items=[dict(items=[signet])])))))
    from empty_crown import drops
    drops()
if __name__=='__main__':generate()
