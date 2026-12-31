"""One Patchouli reference for the shipped mod and its recipe replacements in GoetyPunk.

Regenerate both locales with python tools/ledger.py, then run pack_addon.py for
the pack-only pages. Ingredient counts and model slices come from formations.json.
"""
from pathlib import Path
from collections import Counter
import json
from blueprints import labels

root=Path(__file__).resolve().parents[1]
src=root/'src/main/resources'
assets=src/'assets/sinistergears'
formations=json.loads((src/'data/sinistergears/court/formations.json').read_text('utf8'))
english=dict(H='Tin Heart',X='Hexed Casing',W='Cogwheel',B='Block of Brass',I='Block of Iron',C='Cut Copper',
             G='Block of Gold',A='Amethyst Block',T='Iron Bars',M='Cursed Metal Block',D='Dark Alloy Block',
             E='Diamond Block',N='Netherite Block')
assert labels.keys()==english.keys()==formations['palette'].keys()
book_id='sinistergears:shift_ledger'
def write(path,d):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(d,ensure_ascii=False,indent=2)+'\n','utf8')

def id_of(name):return name if ':' in name else 'sinistergears:'+name
def txt(s,title=None):return dict(type='patchouli:text',text=s,**(dict(title=title) if title else {}))
def spot(k,s):return dict(type='patchouli:spotlight',item=id_of(k),text=s)
def recipe(k,s):return dict(type='patchouli:crafting',recipe=id_of(k),text=s)
def ritual(k):return dict(type='sinistergears:altar',recipe=id_of(k))
def altar():
    # Patchouli templates are scoped to one book. Feed a new eight-place
    # design with Goety's recipe processor, including ingredient/tag rotation.
    board=dict(type='patchouli:image',image='sinistergears:textures/gui/ledger/altar.png',
               u=0,v=0,width=114,height=80,x=0,y=12)
    def label(key,y):return dict(type='patchouli:text',text='#'+key,x=1,y=y)
    def token(key,x,y):return dict(type='patchouli:item',item='#'+key,x=x-8,y=y-8)
    tiles=[board,label('craftType',0),token('activation_item',40,52),token('output',102,52)]
    for i,(x,y) in enumerate([(40,22),(70,52),(40,82),(10,52),(19,31),(61,31),(61,73),(19,73)],1):
        tiles.append(token('ingredient'+str(i),x,y))
    tiles.extend([label('soulCost',96),label('duration',110)])
    return dict(processor='com.Polarice3.Goety.compat.patchouli.RitualRecipeProcessor',components=tiles)
def picture(k,s):return dict(type='patchouli:image',images=['sinistergears:textures/gui/ledger/'+k+'.png'],text=s,border=False)
def mob(k,scale,s):return dict(type='patchouli:entity',entity=id_of(k),scale=scale,text=s)
def see(path,name):return '$(l:sinistergears:'+path+')'+name+'$()'
def write_book():
    write(src/'data/sinistergears/patchouli_books/shift_ledger/book.json',dict(
        name='book.sinistergears.name',landing_text='book.sinistergears.landing',
        subtitle='book.sinistergears.subtitle',version=0,
        dont_generate_book=True,custom_book_item=book_id,
        text_color='38221F',header_color='6E2C2F',nameplate_color='EEC781',
        link_color='086365',link_hover_color='A04528',show_progress=False,
        show_toasts=False,pause_game=False,show_advancements=False,
        open_sound='minecraft:item.book.page_turn',flip_sound='minecraft:item.book.page_turn',
        use_resource_pack=True,i18n=False,text_overflow_mode='resize'))
    for lang in ['zh_cn','en_us']:generate(assets,lang,False)

def write_overrides(output):
    for lang in ['zh_cn','en_us']:generate(output/'kubejs/assets/sinistergears',lang,True)

def generate(dest,lang,pack):
    loc=json.loads((assets/'lang'/(lang+'.json')).read_text('utf8'))
    def t(zh,en):return zh if lang=='zh_cn' else en
    def l(path,z,e):return see(path,t(z,e))
    def item(k):
        return loc.get('block.sinistergears.'+k) or loc.get('item.sinistergears.'+k) or loc.get('entity.sinistergears.'+k)
    out=dest/'patchouli_books/shift_ledger'/lang
    categories={}
    entries={}
    def chapter(key,title,icon,desc):
        categories[key]=dict(name=title,icon=id_of(icon),description=desc,sortnum=len(categories))
    def entry(key,name,icon,*pages,**kwargs):
        assert len(pages)%2==0,key
        group=key.split('/')[0]
        for p in pages:
            if 'text' in p:
                p['text']=p['text'].replace('\n\n','$(br2)').replace('\n','$(br)')
                assert not any(c in p['text'] for c in '%\r\n'),key
        order=sum(k.startswith(group+'/') for k in entries)
        entries[key]=dict(name=name,category=id_of(group),icon=id_of(icon),sortnum=order,pages=pages,**kwargs)
    chapter('foundry',t('一 · 开炉','I · First shift'),'soul_lathe',
        t('先办齐一套车床和缄魂匣，再试做一枚缚魂齿轮。','Set up the two machines and make a Soulbound Cog.'))
    chapter('assembly',t('二 · 装配线','II · Assembly'),'tin_heart',
        t('擒纵器节省灵魂。两条传送带共用一根轴，一条造心，一条复制活力核心。','Save souls with an escapement. Drive both production lines from one shaft.'))
    chapter('magic',t('三 · 聚晶与报丧鸦','III · Foci'),'corvid_focus',
        t('三种聚晶各有一份差事。收货、护厂、搬运。','A courier, a moving blade and a way to sort dropped goods.'))
    chapter('court',t('四 · 铁皮王庭','IV · The Court'),'minecraft:golden_helmet',
        t('先看唤醒，再挑选机兵。每份图纸都列出用量、心脏位置、战斗方式与维修材料。','Start with Awakening. Every plan lists the bill, heart position, attacks and repairs.'))
    chapter('service',t('五 · 维修与排障','V · Service'),'create:wrench',
        t('当工坊比平时安静，先检查停机信号，再听齿轮。','When the hall falls silent, check redstone first.'))
    entry('foundry/start',t('第一夜','The first night'),'shift_ledger',
        recipe('shift_ledger',t('把书、齿轮和骨粉放进工作台。对空右击翻阅，拿着它点心脏查缺口，点机兵查维修。','Combine a book, cogwheel and bone meal. Use in air to read, on a heart to inspect, or on a courtier to check repairs.')),
        recipe('hexed_casing',t('一份配料恰好做出两个机壳。一个留给摄魂车床，另一个留给缄魂匣。','This makes two casings. Save one for the Soul Lathe and the other for the Reliquary.')),
        txt(t('夜里收工前，让铁在车床上走一遍。若它带着诅咒出炉，就可以把后半夜交给机器。','Run one iron ingot before you leave. If it comes back cursed, the machines can finish the shift.')+'$(br2)'
            +l('foundry/machines','① 安装两台机器','1. Install both machines')+'$(br)'
            +l('foundry/reserve','② 存入灵魂','2. Store Soul Energy')+'$(br)'
            +l('foundry/cogs','③ 做出第一枚缚魂齿轮','3. Make the first cog')+'$(br)'
            +l('assembly/heart','④ 装配铁皮心脏','4. Build a Tin Heart')+'$(br)'
            +l('court/plans','⑤ 唤醒一名诅咒机兵','5. Awaken a Soldier'),t('值班次序','First orders')),
        txt(t('每个章节都能从目录打开。点青色字可直接跳转。长按 W 查看车床、缄魂匣、铁皮心脏或缠魂机械手的思索演示。','Follow the teal links between entries. Hold W over a Lathe, Reliquary, Heart or Deployer to open Ponder.')+'$(br2)'
            +l('foundry/engine','用灵魂驱动工坊','Power from souls')+'$(br)'
            +l('assembly/duplex','双线工坊与蓝图炮','Twin belts and printing')+'$(br)'
            +l('magic/corvid_focus','铜羽报丧鸦的收货站','Corvid delivery station')+'$(br)'
            +l('service/repair','喂食与裂纹','Metal and cracks')+'$(br)'
            +l('service/help','工坊排障','Fault finding'),t('常用页','Shortcuts')))
    entry('foundry/machines',t('两台机器','Two machines'),'soul_lathe',
        ritual('soul_lathe') if pack else recipe('soul_lathe',t('把诅咒注入器改造成有转轴的车床。紫水晶朝上，动力从下方接入。','Convert a Cursed Infuser. The crystal sits on top. Connect the shaft below.')),
        ritual('reliquary') if pack else recipe('reliquary',t('匣子为贴在侧面的车床供魂。两个方块都可以用镐拆下。','The Reliquary feeds adjacent lathes. A pickaxe recovers either machine.')),
        spot('create:shaft',t('在车床底部接竖直轴，转速至少 16 RPM，正反转均可。每 RPM 占 4 SU。把匣贴在车床任意水平侧面。','Connect a vertical shaft underneath. Use at least 16 RPM in either direction at 4 SU per RPM. Place a Reliquary against any horizontal side.')),
        spot('create:goggles',t('戴上工程师护目镜，确认车床已收到转速和灵魂。先拿铁锭右击试车，水晶亮起后空手取走成品。','Wear goggles to check speed and souls. Use an iron ingot on the Lathe. When it finishes, use an empty hand to collect the output.')))
    entry('foundry/reserve',item('reliquary'),'reliquary',
        spot('reliquary',t('容量 1000 SE。投入灵魂吸收器接受的燃料，每 5 刻尝试吸收一份。余量装不下整份时会等候。','Capacity 1000 SE. Feed Soul Absorber fuels. Every 5 ticks the box tries to consume one. It waits until the whole charge fits.')),
        spot('wraith_briquette',t('动力搅拌器中放腐肉两份、骨粉、木炭、青金石各一份。无需加热。每块可在匣或灵魂吸收器中换 12 SE。','Mix 2 rotten flesh, bone meal, charcoal and lapis in an unheated basin. Each briquette yields 12 SE here or in a Soul Absorber.')),
        spot('minecraft:soul_sand',t('灵魂沙一份值 25 SE。图腾有魂时右击存入，用空图腾右击取出。拆下缄魂匣时，余量保留在方块物品内。','Soul sand yields 25 SE. Use a charged totem to deposit or an empty one to withdraw. The block keeps its reserve when mined.')),
        spot('minecraft:comparator',t('比较器从匣子读取储量，从车床读取出料槽。两种读数都是 0 到 15。让比较器控制进料，别把红石接回正在工作的车床。','Comparators read stored energy on the box and output quantity on the Lathe. Signals run from 0 to 15. Redstone pauses the Lathe.')))
    entry('foundry/lathe',item('soul_lathe'),'soul_lathe',
        spot('goety:cursed_ingot',t('用铁锭试制诅咒金属锭。车床读取当前诅咒注入器的普通配方。带装备数据变化的加工仍交给原机器。','Try an iron ingot for a cursed ingot. The Lathe reads ordinary Cursed Infuser recipes. Use the original machine for equipment data changes.')),
        spot('goety:empty_focus',t('第二份原料换成紫水晶碎片，制出空法术聚晶。将它留给活力核心装配线，或与零件合成三种新聚晶。','Feed an amethyst shard to produce an Empty Focus. Save it for the Animation Core line or craft one of the three foci.')),
        spot('minecraft:hopper',t('用漏斗、溜槽进料。输出槽可从侧面接漏斗或机械臂。出料被堵时清空成品槽。红石信号能暂停，断电后继续。','Use hoppers or chutes for input. Extract with a side funnel or arm. Clear the output if it backs up. A redstone signal pauses work.')),
        txt(t('车床每 4 刻推进一次，速度收益到 256 RPM 为止。整件加工成功后才扣魂。启动前要有一个相邻匣能独自付清费用。','The Lathe advances every 4 ticks up to 256 RPM. One adjacent box must cover the whole cost. Payment occurs on completion.')+'$(br2)'
            +l('assembly/escapement','安装暮钟擒纵器以节省灵魂。','Fit an escapement to save SE.'),t('转速和耗魂','Power and cost')))
    entry('foundry/cogs',t('薄板、齿轮与织物','Sheets and cogs'),'soul_cog',
        spot('mourning_sheet',t('用动力冲压机把一锭诅咒金属压成丧钟薄板。给每枚空腔齿轮留一张，给每颗铁皮心脏再留一张。','Press one cursed ingot into a Mourning Sheet. Set aside one per Hollow Cog and one more per Tin Heart.')),
        spot('hollow_cog',t('将机械动力的小齿轮放上传送带或置物台，用机械手把一张薄板压在上面，得到空腔齿轮。','Put a small cogwheel on a depot or belt. Have a Deployer fit a Mourning Sheet to it.')),
        spot('soul_cog',t('空腔齿轮经摄魂车床或诅咒注入器转成缚魂齿轮。基础车床耗 12 SE，装上擒纵器后耗 8 SE。','Infuse a Hollow Cog to get a Soulbound Cog. The Lathe costs 12 SE or 8 SE with an escapement. The Cursed Infuser works too.')),
        spot('goety:dark_fabric',t('两根线、一份青金石和一块紫水晶碎片送入动力搅拌器。无需加热，得到一份黑暗织物。','Mix two string, one lapis and one amethyst shard in a basin. No heat required. Collect one Dark Fabric.')))
    entry('foundry/engine',item('soul_engine'),'soul_engine',
        recipe('soul_engine',t('给两枚缚魂齿轮装上灵魂灯笼。成品顶部的飞轮朝上，侧面留给缄魂匣。',
            'Set a soul lantern between two Soulbound Cogs. Leave space above the flywheel and beside the engine.')),
        spot('reliquary',t('把缄魂匣贴在引擎的任一水平侧面，放入怨烬煤饼。给引擎顶部接一根竖直传动轴，魂火便会点燃。$(br2)一块煤饼值 12 SE。单独供给一台引擎，常速能转 60 秒，增压能转 30 秒。',
            'Set a Reliquary beside the engine. Feed it a Wraith Briquette and fit a vertical shaft on top. The flame will catch.$(br2)One briquette gives 12 SE. A single engine runs for 60 s in low gear or 30 s in high gear.')),
        txt(t('空手右击引擎换挡。两挡每消耗 1 SE 都能让轴转过相同的圈数。$(br2)$(l)常速$()　32 RPM$(br)提供 2,048 SU$(br)每 5 秒消耗 1 SE$(br2)$(l)增压$()　64 RPM$(br)提供 4,096 SU$(br)每 2.5 秒消耗 1 SE',
            'Right-click with an empty hand to shift. Both gears turn the shaft the same number of times per SE.$(br2)$(l)Low$() · 32 RPM$(br)2,048 SU$(br)1 SE every 5 s$(br2)$(l)High$() · 64 RPM$(br)4,096 SU$(br)1 SE every 2.5 s'),t('换挡','Shifting gears')),
        spot('minecraft:lever',t('只要接着轴，空转也会耗魂。收工时用红石信号制动，或断开顶端的轴。$(br2)引擎一次取 1 SE。制动、断轴或过载时，余焰会留在引擎里。匣子耗尽后，最后一份余焰烧完才停机。',
            'Even an idle shaft burns souls. Brake with redstone or disconnect the shaft.$(br2)The engine draws 1 SE at a time. It keeps unused charge while braked, disconnected or overstressed. An empty box stops it once the last charge burns out.')),
        dict(type='patchouli:multiblock',name=t('双匣试车','Twin reservoirs'),
             # Leave room for the corners as Patchouli rotates the model above the caption.
             multiblock=dict(pattern=[['  ','LR','  '],['  ','0R','  ']],mapping={k:id_of(v) for k,v in
                 [('L','soul_lathe'),('R','reliquary'),('0','soul_engine')]}),
             enable_visualize=False,text=t('车床直接坐在引擎上。上匣付加工费，下匣供动力。','Lathe on top. The upper box pays for recipes, the lower one for power.')),
        spot('create:goggles',t('上下两只匣子都存好魂，再将铁锭交给车床试车。常速下，车床占用 128 SU，余下 1,920 SU。$(br2)戴上工程师护目镜检查转速和停机原因。长按 W 可看引擎的思索演示。',
            'Charge both boxes and feed iron to the Lathe. At 32 RPM the Lathe uses 128 SU, leaving 1,920 SU.$(br2)Goggles show the gear and any cause of a stall. Hold W over the engine to watch the Ponder scene.')))
    if pack:
        entry('foundry/crank',t('缠魂曲柄','Haunted Crank'),'goetypunk_servants:haunted_crank',
            ritual('goetypunk_servants:haunted_crank'),
            spot('goetypunk_servants:haunted_crank',t('这是诡厄朋克中的动力来源。给它供应灵魂就能输出转速。长按 W 查看思索。给缠魂机械手的活力仪式另留一只曲柄。','This pack adds a crank that supplies rotation when fed souls. Hold W for Ponder. Keep another crank for the Deployer ritual.')))
    entry('assembly/escapement',item('dusk_escapement'),'dusk_escapement',
        spot('incomplete_escapement',t('从缚魂齿轮起步。用机械手装电子管，再装黄铜板，最后冲压。把半成品送回第一站，原样再做一轮。','Start with a Soulbound Cog. Deploy an Electron Tube, then a brass sheet. Press and repeat all three steps once.')),
        spot('dusk_escapement',t('两轮共用两个电子管、两张黄铜板。右击车床安装，解锁阴咒配方。每满 3 SE 省 1 SE。拆掉车床可以回收。','Two tubes and two sheets in total. Use on a Lathe to unlock grim recipes and save 1 in every 3 SE. Mine the Lathe to recover it.')))
    entry('assembly/cores',t('活力核心的母模','The master core'),'goety:animation_core',
        ritual('goety:animation_core'),
        spot('goety:animation_core',t('用活力仪式取得第一颗核心，把它留在生产线上。母模也是核心，能唤醒机兵。请单独存放，避免误用。','Make your first Animation Core by ritual. Set it aside as a reusable master. It can still awaken a servant, so store it separately.')),
        spot('incomplete_core',t('空法术聚晶先经过手持母模的普通机械手。母模保留，聚晶变为待铆合的活力核心。','Pass an Empty Focus under a Deployer holding the master. The master stays in its hand. The blank becomes an incomplete core.')),
        txt(t('接下来依次装缚魂齿轮和黄铜板，最后冲压一次。每轮得到一颗新的活力核心。只在第一台手里放一颗母模。','Next fit a Soulbound Cog and a brass sheet, then press once. Each pass makes one new Animation Core. Leave one master in the first hand.')+'$(br2)'
            +l('assembly/duplex','灵魂灯笼下收核心。','Collect under the soul lantern.'),t('一轮一颗','One per pass')))
    entry('assembly/heart',item('tin_heart'),'tin_heart',
        spot('create:precision_mechanism',t('铁皮心脏从精密构件起步。先让机械手装入缚魂齿轮，得到未完成的心脏。','Start with a Precision Mechanism. A Deployer installs a Soulbound Cog to make an incomplete heart.')),
        spot('incomplete_heart',t('第二台手装红石粉，第三台手装丧钟薄板。最后经过动力冲压机，一轮得到一颗会跳动的心脏。','The second hand adds redstone dust. The third fits a Mourning Sheet. Finish with one press to start the heartbeat.')),
        spot('tin_heart',t('所有机兵共用这颗心。放下后空手右击转向，潜行空手右击切换六张蓝图。夜班簿可核对材料。','All six plans start here. Use empty-handed to rotate. Sneak-use to switch plans. Check materials with the ledger.')),
        txt(t('心脏和活力核心分开生产。前者是结构中的方块，后者拿在手里，最后一步才使用。','Hearts and cores run on separate lines. The heart goes in the frame. Use a core to awaken the finished frame.')+'$(br2)'
            +l('assembly/cores','造出第一颗活力核心','Make an Animation Core')+'$(br)'
            +l('assembly/duplex','用蓝图炮搭建双线工坊','Print the twin belts')+'$(br)'
            +l('court/plans','核对图纸与朝向','Align the frame'),t('两件事','Heart and core')))
    entry('assembly/duplex',t('双线工坊','The twin belts'),'create:schematicannon',
        spot('create:schematicannon',t('蓝图桌选择 sg_07_duplex_foundry。预留宽 7、深 3、高 5 格，给蓝图加农炮准备火药和下一页的建材。','Print sg_07_duplex_foundry with a Schematicannon. Clear a 7 by 3 area, 5 blocks tall. Supply gunpowder and the parts opposite.')),
        txt(t('6 机械手，2 动力冲压机$(br)7 小齿轮，4 传动杆$(br)2 机械动力传送带$(br)2 安山漏斗，8 漏斗$(br)10 木桶，2 黄铜块$(br)灯笼和灵魂灯笼各 1 盏$(br2)另备动力源和接入用轴。','6 Deployers, 2 Presses$(br)7 Cogwheels, 4 Shafts$(br)2 Mechanical Belts$(br)2 Andesite Funnels$(br)8 Hoppers, 10 Barrels$(br)2 Brass Blocks$(br)1 Lantern, 1 Soul Lantern$(br2)Bring an external drive.'),t('备料 · 共 45 件','Bill · 45 parts')),
        picture('hearts',t('普通灯笼这条线。','Tin Hearts · Lantern')),
        txt(t('$(bold)低处进料桶$()$(br)精密构件$(br2)$(bold)顶部三只木桶$()$(br)从进料端起依次装入缚魂齿轮、红石粉和丧钟薄板。$(br2)在普通灯笼下收铁皮心脏。','$(bold)Low input barrel$()$(br)Precision Mechanisms$(br2)$(bold)Upper barrels$()$(br)Load Soulbound Cogs, redstone dust and Mourning Sheets in belt order.$(br2)Collect Tin Hearts under the lantern.'),t('铁皮心脏线','Tin Hearts')),
        picture('cores',t('灵魂灯笼这条线。','Cores · Soul Lantern')),
        txt(t('低处放空法术聚晶。顶部依次放一颗母模、缚魂齿轮和黄铜板。$(br2)给进料端传动杆接入动力，确认两条带子都向灯笼转动。在灵魂灯笼下收活力核心。','Feed Empty Foci below. Above, load one master, Soulbound Cogs and brass sheets.$(br2)Power an input shaft. Both belts should move toward the lamps. Collect Animation Cores under the soul lantern.'),t('活力核心线','Animation Cores')))
    entry('assembly/hand',item('soulbound_deployer'),'soulbound_deployer',
        ritual('soulbound_deployer') if pack else recipe('soulbound_deployer',t('原机械手配活力核心、两枚缚魂齿轮与咒纹机壳。','Upgrade a Deployer with an Animation Core, two Soulbound Cogs and a Hexed Casing.')),
        spot('soulbound_deployer',t('亲手放下完成绑定。戴工程师护目镜查看主人。它保留机械手的使用、攻击和装配功能。','Place the hand yourself to bind it. Read its owner with goggles. It retains the usual Use, Punch and assembly functions.')),
        txt(t('让手掌正对第 2 格的铁皮心脏，中间留空一格。保持使用模式，给它接动力并送入活力核心。$(br2)唤醒的机兵归放置者所有，共享名额。普通机械手能参与零件装配，唤醒要用已绑定的手。','Point at a heart two blocks away with one clear space. Supply power and a core in Use mode.$(br2)Servants count toward the placer’s limit. Ordinary Deployers assemble parts. Only the bound hand can awaken them.'),t('自动唤醒','Awakening')),
        txt(t('拿扳手点掌切换到攻击模式。由它击杀的生物会按诡厄巫法的规则为主人结算灵魂能量。记得随身带上储魂容器。$(br2)主人离线时应得的灵魂会记账，等下次登录结算。','Wrench the palm to switch to Punch. Kills credit the owner according to Goety’s soul rules. Carry a soul vessel.$(br2)If the owner is offline, the credit is held until login.'),t('代收灵魂','Soul collection')))
    entry('magic/corvid_focus',item('corvid_focus'),'corvid_focus',
        recipe('corvid_focus',t('把聚晶装进魔杖。默认耗 16 SE，施法 1 秒，冷却 3 秒。','Fit to a wand. Base cost 16 SE. Cast 1 s, cooldown 3 s.')),
        mob('brass_corvid',1.45,t('生命 20，护甲 4，攻击 5。','20 HP, 4 armor, 5 damage.')),
        txt(t('瞄准 8 格内能从上方接收物品的容器施法。鸦会收集容器周围 8 格的掉落物，衔回并放入容器。$(br2)对空施法让它跟随。空手右击取回喙里的货。','Cast at a container within 8 blocks that accepts items from above. The bird brings drops from an 8-block radius back to it.$(br2)Cast into air for Follow. Use an empty hand to take its cargo.'),t('设定收货站','Delivery station')),
        txt(t('若附近已有你的报丧鸦，聚晶会优先指挥 32 格内最近的一只。否则它会尝试在你身边召来新鸦。$(br2)让肩膀两侧留空，给收货站留一条飞行通道。','The focus commands your nearest bird within 32 blocks. Otherwise it tries to summon one beside you.$(br2)Leave space beside your shoulders and keep a clear flight path to the station.'),t('召回与改派','New orders')))
    entry('magic/flywheel_focus',item('flywheel_focus'),'flywheel_focus',
        recipe('flywheel_focus',t('风系。默认耗 12 SE，施法 0.5 秒，冷却 2 秒。','Wind. Base cost 12 SE. Cast 0.5 s, cooldown 2 s.')),
        txt(t('默认以自身为中心，半径 4 格，基础伤害 6，击退可见的敌怪。瞄准 8 格内旋转中的机器，把旋刃移到所指表面。$(br2)转速收益到 128 RPM 封顶，最多增加 1 格半径和 6 点伤害。','Sweep visible enemies around you for 6 base damage in a radius of 4. Aim at a running machine within 8 blocks to center the sweep on its face.$(br2)At 128 RPM the bonus caps at +1 radius and +6 damage.'),t('借轴挥刃','Remote sweep')))
    entry('magic/polarity_focus',item('polarity_focus'),'polarity_focus',
        recipe('polarity_focus',t('风暴系。默认耗 3 SE，施法 0.3 秒，冷却 0.8 秒。','Storm. Base cost 3 SE. Cast 0.3 s, cooldown 0.8 s.')),
        txt(t('站立施法，吸回 8 格内能看见的掉落物。潜行施法，改为抛向准星所指处。$(br2)它会放过还不能拾取的物品、受他人保护的物品和隔墙的掉落物。','Cast to draw visible drops within 8 blocks toward you. Sneak-cast to throw them at the crosshair.$(br2)Pickup delays, other owners’ claims and walls still protect items.'),t('吸引与投送','Draw and throw')))
    entry('court/plans',t('搭建与唤醒','Awakening'),'tin_heart',
        spot('tin_heart',t('放下心脏，空手右击转向，潜行空手右击换图。悬浮方块表示缺料，红框标出错放之处。持夜班簿右击核对。','Place the heart. Use empty-handed to turn it, sneak-use to cycle plans. Ghost blocks show gaps. Red means a mismatch. Inspect with this book.')),
        spot('goety:animation_core',t('结构备齐后让开落脚点，持活力核心右击心脏。成功后消耗结构和一颗核心。达到该种上限时会保留材料。','Stand clear. Use an Animation Core on the heart. Success consumes the frame and one core. Full rosters keep the materials intact.')),
        txt(t('每座结构都从正面读图。心脏放第一排，深度朝后。小齿轮用机械动力的普通齿轮。切制铜块允许任意氧化或涂蜡阶段。$(br2)请用完整切制铜块，台阶、楼梯和普通铜块都不匹配。','Read from the front. The heart goes in the first row. Build deeper rows behind it. Use small Create Cogwheels and full Cut Copper of any wax or oxidation state.$(br2)Slabs, stairs and uncut copper do not fit.'),t('读图','Orientation')),
        txt(t('蓝图桌选择 sg_01 至 sg_06，与本章顺序相同。长按铁皮心脏的 W 思索键，逐幕看搭法。','Schematics sg_01 through sg_06 follow the entries below. Hold W over the Tin Heart for Ponder.')+'$(br2)'
            +'$(br)'.join(l('court/'+k,str(i+1)+' · '+item(k),str(i+1)+' · '+item(k)) for i,k in enumerate(formations['patterns'])),t('六座结构','Six plans')))
    for i,(k,slices) in enumerate(formations['patterns'].items()):
        bill=Counter(''.join(''.join(plane) for plane in slices).replace('.',''))
        count=sum(bill.values())
        assert count==[7,24,22,44,59,87][i] and bill['H']==1
        w,h,d=len(slices[0][0]),len(slices[0]),len(slices)
        y=next(n for n,r in enumerate(reversed(slices[0]),1) if 'H' in r)
        x=slices[0][h-y].index('H')+1
        pattern=[[plane[row].replace('.',' ').replace('H','0') for plane in reversed(slices)] for row in range(h)]
        mapping={('0' if c=='H' else c):block+('[axis=z]' if c=='W' else '') for c,block in formations['palette'].items() if c in bill}
        margin=[' '*w for _ in slices]
        model=dict(type='patchouli:multiblock',name=t('唤醒结构','Awakening'),
                   multiblock=dict(pattern=[margin,*pattern,margin],mapping=mapping),
                   enable_visualize=False,text=t(f'含心脏共 {count} 块。思索第 {i+1} 幕。',f'{count} blocks. Ponder scene {i+1}.'))
        hp=[44,100,76,180,260,60][i]
        ac=[8,16,11,20,24,10][i]
        stat=t(f'生命 {hp}  护甲 {ac}',f'{hp} HP   Armor {ac}')+'$(br)'+t(
            ['近战 9。数量不限。','跃击 25，挥砍 20。限 6。','移速 0.20  远攻 13  限 6','冲撞 28。限 6。','远射 20，横扫 40。限 3。','无攻击。限 3。'][i],
            ['Melee 9. No limit.','Dive 25, slash 20. Limit 6.','Speed 0.20   Bolt 13   Limit 6','Ram 28. Limit 6.','Bolt 20, sweep 40. Limit 3.','No attack. Limit 3.'][i])
        rows=[f'{bill[c]} × {t(labels,english)[c]}' for c in labels if c in bill]
        size=t(f'宽 {w} × 高 {h} × 深 {d}',f'{w} wide, {h} high, {d} deep')
        pos=t(f'面向正面，心脏在第一排，左起第 {x} 列，地面往上数第 {y} 层。',f'Face the front. Heart in the first row, {x} from the left and {y} from the ground.')
        use=t('另备一颗活力核心，右击心脏。','Use one Animation Core on the heart.')
        bill1=txt(size+'$(br2)'+'$(br)'.join(rows[:7]),t('备料清单','Materials'))
        bill2=txt(('$(br)'.join(rows[7:])+'$(br2)' if rows[7:] else '')+pos+'$(br2)'+use,t('定位与唤醒','Heart position'))
        metal=['goety:cursed_ingot','goety:cursed_ingot','minecraft:gold_ingot','goety:dark_ingot','goety:dark_ingot','goety:dark_ingot'][i]
        repair=t(f'主人持此锭右击，每锭回复 {hp//4} 点生命。灵魂能量无法修补。',f'Feed one ingot to restore {hp//4} HP. Soul Energy cannot mend these machines.')
        repair+='$(br2)'+t(['每锭还补回一次格挡。满血或盾碎时也能修。','骑乘时仍可挥剑护主。','袍子受损时，袖内关节和胸前活塞会逐步露出。','可用夜班簿查询当前生命。','重伤时银面会从眉角裂向下颌。','重伤时笑面会露出一只镜眼。'][i],
            ['Also restores one block, even at full HP or after the shield breaks.','Still guards its rider with the sword.','Torn sleeves reveal the wrist. The chest opens up next.','Inspect its health with this book.','At one third HP, the silver mask breaks from brow to jaw.','At one third HP, a lens shows through a broken eye socket.'][i])
        skill=[
            t('持剑近战，单次 9 点。盾上每枚亮铆钉代表一次格挡。第一击崩掉侧沿，第二击裂纹贯穿盾面，第三击碎盾。$(br2)一锭诅咒金属补回一次格挡，满血或盾碎时也能修。','Melee hits deal 9. Count the lit rivets. The first block chips the rim, the second splits the plate, the third shatters it.$(br2)A cursed ingot restores one block even on a broken shield or at full HP.'),
            t('首次锁敌，水平相距至少 5 格时起跳。过远则先接近。跃高 5 格，跳程随目标距离变化，最长 10 格。$(br2)落地时由上向下劈斩，以剑锋落点为中心，半径 2.5 格内的敌人各受 25 点伤害。','On first contact, leap at 5 blocks or farther. Close in first if too far. Rise 5 blocks and travel up to 10 to place the blade on the target.$(br2)The falling edge deals 25 to each enemy within 2.5 blocks of impact.'),
            t('主教翻开经书，举起十字权杖。晚祷之矢每发 13 点，射程 24 格。$(br2)他会边施法边横移，见到来箭会尝试闪避。敌人逼近时，他会后撤。记得给两侧留出空地。','The Bishop opens his missal and lifts his crozier. A Vesper Bolt deals 13 at up to 24 blocks.$(br2)He sidesteps while casting, dodges incoming shots and backs away at close range. Leave room on both sides.'),
            t('战车对准目标起冲，力争冲到目标身后 4 格。可跨一格宽的裂隙，登上一格高的台阶。高墙、宽沟会截停它。$(br2)沿途非友方各受 28 点，包括村民和牲畜。正撞抛高，擦撞向外甩，击退抗性会减弱冲力。','Charge 4 blocks past the mark. Cross a 1-block gap or step. Walls and wide pits stop the run.$(br2)Hit each non-ally once for 28, including villagers and livestock. Launch up on centre hits and out on grazes. Knockback resistance helps.'),
            t('静立垂剑，接敌换正握。皇后边远射边逼近，每发 20 点。6 格内优先近战，3 格内向前斜斩 150 度，每个敌人各受 40 点。$(br2)遇到高低差、剑路受阻或挥空时，她会寻找射角。','Blade down at rest. The Queen draws into a forward grip and advances while firing for 20. She favours melee within 6 blocks. At 3 she cuts a 150-degree arc for 40 per foe.$(br2)A missed or obstructed swing prompts a shot.'),
            t('每 10 秒抽取一次赐福，范围 200 格。同一主人在范围内的其他机兵获得相同效果，持续 15 秒。施令者自己除外。$(br2)力量 III、抗性提升 II、生命回复 III 三选一。','Every 10 seconds, roll one blessing for all other courtiers of this owner within 200 blocks. The King excludes himself.$(br2)Strength III, Resistance II or Regeneration III for 15 seconds.')][i]
        extra=[]
        if i==1:
            extra=[picture('dive',t('起跳时确定剑锋落点。','Aim locks at takeoff.')),
                txt(t('贴身、顶太低或落地不安全时改用 20 点挥砍。脱战 2 秒后可再次跃击。$(br2)主人主手空着右击即可骑乘，无需马鞍。用移动键操控，按住跳跃蓄力，松开起跳，潜行下马。','Slash for 20 up close or under low ceilings. Reset after 2 seconds out of combat.$(br2)Mount empty-handed. No saddle. Steer, hold jump and release. Sneak to dismount. The rider controls jumps.'),t('骑乘与护主','Riding'))]
            extra += [picture('gallop',t('自上而下为左后、右后、左前、右前。青条表示着地。','Left hind, right hind, left fore, right fore. Teal shows contact.')),
                txt(t('常步时，左后、左前、右后、右前依次落地。提速到快步，对角的两蹄成对落地。$(br2)跑步时，左后蹄先落地，右后和左前同时接地，右前蹄最后落下。疾驰时中间一拍分开，前蹄离地后四蹄腾空。转向起步时左右可对调。','Walk in four beats. Trot in diagonal pairs.$(br2)At a right-lead canter the left hind lands first, then the diagonal pair, then the right fore. At a gallop the pair splits. All four leave the ground before the next stride.'),t('发条与蹄声','Hoofbeats'))]
        if i==4:
            extra=[picture('vault',t('开胸，合拢，封锁。','Open, draw in, seal.')),
                txt(t('孤立敌人靠近到 1.75 格，或在剑击后幸存，再次近身时可被收入胸腔。首领免疫。$(br2)持续 5 秒，每秒伤害 10。期间双方不能移动或行动。分开后冷却 10 秒。','Catch an isolated foe at 1.75 blocks or a survivor of the last cut. Bosses are immune.$(br2)Both units are locked for 5 seconds. Deal 10 every second. Cooldown after release is 10 seconds.'),t('胸腔禁锢','Iron prison'))]
        if i==5:
            extra=[picture('king',t('王令不会因撤退中断。','Blessings continue in flight.')),
                txt(t('国王不攻击。见到 8 格内的敌人会撤到 12 格外。受伤远离伤害源，着火寻找浅水，窒息时尝试挤出。$(br2)出口至少留 2 格宽、4 格高。','No attacks. Flee from 8 to 12 blocks. He runs from harm, seeks shallow water when burning and tries to escape suffocation.$(br2)Keep exits 2 wide and 4 high.'),t('国王的退路','Escape route'))]
        if i in (4,5):
            repair+='$(br2)'+t('主手空着，右击摘戴面具。','Right-click empty-handed to toggle the mask.')
        entry('court/'+k,item(k),['minecraft:shield','minecraft:iron_sword','minecraft:book','create:cogwheel','minecraft:iron_bars','minecraft:gold_block'][i],
            mob(k,[1.15,.72,.84,.68,.65,.74][i],stat),model,bill1,bill2,txt(skill,t('战斗方式','In battle')),spot(metal,repair),*extra)
    entry('service/repair',t('铆补与裂纹','Metal and cracks'),'goety:cursed_ingot',
        txt(t('持夜班簿右击机兵，核对生命、维修锭和盾牌耐久。主人喂食一锭可补四分之一最大生命。$(br2)诅咒金属锭供机兵、黑骑。金锭供主教。黑暗金属锭供战车、皇后、国王。','Inspect a courtier with the ledger. An ingot restores a quarter of its max HP.$(br2)Cursed ingots for Soldiers and Knights, gold for Bishops, dark metal for Chariots and both royals.'),t('维修清单','Repair bill')),
        txt(t('六种机兵免疫中毒，火焰伤害减半。灵魂能量无法修补，国王的生命回复仍然有效。$(br2)生命降至三分之二时，甲面开裂。降至三分之一时，甲片和面具崩开。修至阈值以上即可复原。','All six resist poison completely and take half fire damage. The King’s Regeneration works. Soul Energy cannot mend them.$(br2)Cracks appear at two thirds HP. Plates and masks split at one third. Repair to reverse the wear.'),t('防护与破损','Defence and wear')),
        picture('masks',t('空手右击国王或皇后，摘戴面具。','Empty hand toggles royal masks.')),
        picture('bishop',t('长袍破损，机件露出。','Brocade tears away.')))
    entry('service/help',t('停机与未响应','Fault finding'),'create:goggles',
        txt(t('车床没亮，依次检查底部轴、16 RPM、应力、红石、出料槽和相邻匣。阴咒配方要装擒纵器。$(br2)装配停滞，检查手中材料与传送带方向。一般机械手用使用模式，冲压排在最后。','Lathe dark? Check the shaft, 16 RPM, stress, redstone, output and reserve. Grim recipes need an escapement.$(br2)For a stalled belt check direction and hand contents. Use mode. Press last.'),t('机器','Machines')),
        txt(t('无法唤醒时，先用夜班簿查缺口。看投影是否对齐，再核对完整切制铜块、权限、落脚空间、绑定主人和名额。$(br2)同一名玩家的名额跨维度共用，离开区块不会释放名额。','Inspect the frame. Check orientation, full Cut Copper, permissions, a clear base, ownership and limits.$(br2)A master’s limits span all dimensions. Unloading a chunk never frees a seat.'),t('铁皮心脏','Tin Hearts')))
    entry('service/records',t('工坊记录','Workshop records'),'dusk_escapement',
        txt(t('每取得一件关键零件，翻看进度中的工坊分支。咒纹机壳之后，先取得两台机器，再做缚魂齿轮。$(br2)向左可做擒纵器和铜羽聚晶，向右可造心脏和缠魂机械手。','Check the workshop advancements as you collect key parts. From the casing, make the two machines and a Soulbound Cog.$(br2)Go on to an escapement and Corvid Focus, or a Tin Heart and bound hand.'),t('进度','Advancements')),
        txt(t('待铆合的活力核心、未完成的心脏和未完成的擒纵器都要继续加工。让分拣器把它们送回对应工序。','Unfinished cores, hearts and escapements still need work. Route each back to its next station.')+'$(br2)'
            +l('assembly/cores','活力核心工序','Animation Cores')+'$(br)'
            +l('assembly/heart','铁皮心脏工序','Tin Hearts')+'$(br)'
            +l('assembly/escapement','擒纵器工序','Escapements'),t('半成品','Work in progress')))
    # Both languages of the chess chapter are handwritten, including the
    # crypt entrance and the single-use socket. Never recreate the retired recipe.
    manual=assets/'patchouli_books/shift_ledger'/lang
    categories['gambit']=json.loads((manual/'categories/gambit.json').read_text('utf8'))
    for page in (manual/'entries/gambit').glob('*.json'):
        entries['gambit/'+page.stem]=json.loads(page.read_text('utf8'))
    # Keep both the base book and KubeJS patches limited to survival equipment.
    content=json.dumps([entries,categories],ensure_ascii=False)
    assert '_spawn_egg' not in content and ':creative_' not in content
    if not pack:
        write(out/'templates/altar.json',altar())
        for key,d in categories.items():write(out/'categories'/(key+'.json'),d)
    for key,d in entries.items():
        if not pack or key in ('foundry/machines','foundry/crank','assembly/hand'):
            write(out/'entries'/(key+'.json'),d)
    print(lang,'pack' if pack else 'standalone',len(categories),'categories',len(entries),'entries',
          sum(len(d['pages']) for d in entries.values()),'pages')

if __name__=='__main__':write_book()
