from pathlib import Path
import json
a=Path(__file__).resolve().parents[1]/'src/main/resources/assets/sinistergears'
tr={
"join":("点击入局","Enter board"),
"host4":("逆刻先王","The Counterking"),
"bar4_1":("逆刻先王  ·  白骨王朝","The Counterking  ·  The Ivory Reign"),
"bar4_2":("逆刻先王  ·  倒悬王朝","The Counterking  ·  The Inverted Reign"),
"early4":("白骨  ·  约 700","Ivory  ·  ~700"),
"late4":("倒悬  ·  约 1500","Inverted  ·  ~1500"),
"bishop":("王令已改  ·  让开王印的两条斜线","The Edict turns  ·  Clear both diagonals"),
"decree1":("断代斩  ·  躲到持剑臂后方","Dynasty Cleaver  ·  Get behind the sword arm"),
"decree1b":("断代斩  ·  让开首击，回斩时贴近","Dynasty Cleaver  ·  Step in for the return cut"),
"decree2":("残晷  ·  躲到两根指针之间","Sundial  ·  Slip between the hands"),
"decree2b":("残晷  ·  指针转动后回到轴心","Sundial  ·  Return to the pivot after it turns"),
"decree3":("六足朝仪  ·  避开足印与圆心","Procession  ·  Avoid the footprints and the heart"),
"decree3b":("六足朝仪  ·  足印内收，回到原点","Procession  ·  Return to the centre as the prints close in"),
"decree4":("王令  ·  战车封锁王印所在的行与列","Royal Edict  ·  Clear the rook's rank and file"),
"decree4b":("王令  ·  战车封直线，主教封斜线","Royal Edict  ·  Rook first, bishop next"),
"block.sinistergears.ivory_seal":("昼印棋砖","Ivory Board Seal"),
"block.sinistergears.jet_seal":("夜印棋砖","Jet Board Seal"),
"item.sinistergears.duel_clock.tip1":("潜行右击换对手。在铸庭的铁皮心脏或平地上敲钟。","Sneak-use to choose a rival. Ring on a Foundry heart or clear ground."),
"item.sinistergears.duel_clock.tip2":("开战前、半血时各下一盘。吃到的子为你而战。","Play before battle and at half health. Captures fight for you."),
"host3":("衔日螺祖","The Sun-Eater"),
"bar3_1":("衔日螺祖  ·  旧潮","The Sun-Eater  ·  Elder Tide"),
"bar3_2":("衔日螺祖  ·  蚀日","The Sun-Eater  ·  Eclipse"),
"early3":("旧潮  ·  约 700","Tide  ·  ~700"),
"late3":("蚀日  ·  约 1500","Eclipse  ·  ~1500"),
"floorName":("沉 日 铸 庭","THE SUNKEN FOUNDRY"),
"paperView":("棋谱视角   V","Folio   V"),
"worldView":("俯瞰  V","Field  V"),
"raising":("升起观棋台……","Raising the viewing platform…"),
"invalid_site":("铸庭模板异常或无法安全落脚。请先下坐骑，退出旁观模式。","Check the template, dismount and leave spectator mode."),
"limits":("铸庭超出建造高度或世界边界，请换一片开阔地。","Court outside world limits. Choose a lower, open site."),
"occupied":("铸庭范围内有生物，未放置。","A living being occupies this site. No blocks placed."),
"obstruction":("铸庭在 %s %s %s 处受阻，未放置。请在上空开阔处重试。","Site obstructed at %s %s %s. Nothing placed. Try clear air."),
"raised":("沉日铸庭中心位于 %s %s %s。手持双响棋钟，右击脚前的铁皮心脏。","Foundry centre at %s %s %s. Use a Duel Clock on either Tin Heart in front of you."),
"chipped":("铸庭缺损。检查白方双心、64 枚昼夜棋砖和 40×40 棋面上方五格净空。","Check both white-side hearts, 64 seals and five clear blocks above the 40 × 40 floor."),
"spiral1":("合颚  ·  绕到螺壳背后","Vice Maw  ·  Get behind the shell"),
"spiral1b":("合颚  ·  先绕后，再折返至面前","Vice Maw  ·  Dodge behind, then return to the front"),
"spiral2":("折光棘轨  ·  让开折线和亮斑","Refracted Spine  ·  Avoid the bends and bright spot"),
"spiral2b":("折光棘轨  ·  注意镜像岔口","Refracted Spine  ·  Watch the mirrored fork"),
"spiral3":("化石涡  ·  从螺旋的缝隙穿出","Fossil Gyre  ·  Leave through a gap"),
"spiral3b":("化石涡  ·  逆向回卷，回到涡心","Fossil Gyre  ·  Return to the eye on the second pulse"),
"spiral4":("黑白日蚀  ·  踏进未点亮的格子","Eclipse  ·  Stand on unlit tiles"),
"spiral4b":("黑白日蚀  ·  首击后黑白互换","Eclipse  ·  Change colours after the first beat"),
"invert":("逆转  ·  跨过格线","Inversion  ·  Cross the seam"),
}
def apply():
    for i,lang in enumerate(['zh_cn','en_us']):
        f=a/'lang'/(lang+'.json')
        d=json.loads(f.read_text('utf8'))
        for k,v in tr.items():d[k if '.' in k else 'gambit.sinistergears.'+k]=v[i]
        title='E · '+tr['host4'][i]
        d['gambit.sinistergears.clock4']=d['item.sinistergears.duel_clock']+'  /  '+title
        d['gambit.sinistergears.selected4']=['下一战  /  ','Next duel  /  '][i]+title
        title='D · '+tr['host3'][i]
        d['gambit.sinistergears.clock3']=d['item.sinistergears.duel_clock']+'  /  '+title
        d['gambit.sinistergears.selected3']=['下一战  /  ','Next duel  /  '][i]+title
        f.write_text(json.dumps(d,ensure_ascii=False,indent=2)+'\n','utf8')
if __name__=='__main__':apply()
