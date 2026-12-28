"""Append bilingual in-game instructions and court names, preserving the original workshop."""
from pathlib import Path
import json
folder=Path(__file__).resolve().parents[1]/'src/main/resources/assets/sinistergears/lang'
pairs={}
def add(k,zh,en):
    pairs[k]=(zh,en)
add('book.sinistergears.name','夜班簿','Shift Ledger')
add('book.sinistergears.subtitle','诡厄动力 · 1.2.1','Sinister Gears · 1.2.1')
add('book.sinistergears.landing',
    '若你在掌灯后接班，先听车床。$(br2)一声是齿轮，第二声是铁皮心脏。第三声若从背后传来，记得把冉冉冒烟的经书交还主教。$(br2)从「开炉」起步，或翻开右页查找图纸。',
    'Take the late shift. Listen. The first click is a cog, the second is a Tin Heart. At the third, give the Bishop back his smoking book.$(br2)Start at First shift or browse the plans on the right.')
add('item.sinistergears.shift_ledger.tip1','右击翻开帕秋莉手册。持书点心脏查缺口，点机兵查维修。','Read with Patchouli. Use on a heart or servant to inspect it.')
add('court.sinistergears.repaired','%s已修复 · 生命 %s/%s','Repaired %s · HP %s/%s')
add('court.sinistergears.inspect','%s · 生命 %s/%s · 使用%s维修','%s · HP %s/%s · repair with %s')
add('court.sinistergears.shield',' · 盾牌 %s/%s',' · Shield %s/%s')
for key,zh,en in [
    ('cursed_soldier','诅咒机兵','Cursed Soldier'),('ominous_knight','不祥黑骑','Ominous Knight'),
    ('profane_bishop','亵渎主教','Profane Bishop'),('soul_chariot','灵魂战车','Soul Chariot'),
    ('iron_queen','铁面皇后','Iron Queen'),('false_king','虚伪国王','False King'),
    ('vesper_bolt','晚祷之矢','Vesper Bolt')]:
    add('entity.sinistergears.'+key,zh,en)
add('item.sinistergears.incomplete_heart','未完成的铁皮心脏','Incomplete Tin Heart')
for key,zh,en,z1,e1,z2,e2 in [
    ('tin_heart','铁皮心脏','Tin Heart','空手右击转向，潜行空手右击换图。','Use empty-handed to turn. Sneak to change plans.',
     '持夜班簿查缺口，持活力核心唤醒。','Check with a Shift Ledger. Awaken with an Animation Core.'),
    ('soulbound_deployer','缠魂机械手','Soulbound Deployer','认放置者为主人，可代为唤醒机兵。','Bound on placement. Can awaken clockwork servants.',
     '攻击模式的击杀为主人收取灵魂。','Kills in punch mode collect souls for its master.')]:
    for suf,a,b in [('',zh,en),('.tip1',z1,e1),('.tip2',z2,e2)]:add('block.sinistergears.'+key+suf,a,b)
for key,zh,en in [
    ('bound','  缠魂契约 · %s','  Bound to %s'),('unbound','  未缔约 · 请亲手重新放置','  Unbound · place by hand to bind'),
    ('off','投影关闭 · 自动识别六种结构','Projection off · all six formations enabled'),
    ('guide','%s · 已放置 %s/%s · 潜行换图，空手转向','%s · %s/%s · sneak to cycle, use to turn'),
    ('missing','%s · %s/%s · 缺少%s，距心脏 X %s  Y %s  Z %s','%s · %s/%s · missing %s at offset X %s  Y %s  Z %s'),
    ('limit','%s已达上限，每人最多 %s 名。','%s limit reached · %s per master.'),
    ('ready','%s结构完整 · 用活力核心右击心脏','%s complete · use an Animation Core on the heart'),
    ('space','让开机兵落脚的位置，移开多余的方块。','Clear the space at the base of the formation.'),
    ('blocked','唤醒中止，材料已保留。','Awakening interrupted. Materials preserved.'),
    ('protected','无法拆解这座结构，请检查领地权限。','Cannot consume this formation. Check permissions.'),
    ('awakened','%s已听命。','%s answers the call.')]:
    add('court.sinistergears.'+key,zh,en)
for key,zh,en,z,e in [
    ('tin_heart','第二声心跳','The Second Beat','用精密构件装配铁皮心脏，打开第一张蓝图。','Assemble a Tin Heart from a Precision Mechanism.'),
    ('soulbound_deployer','替我按下去','By Proxy','取得一只缠魂机械手。它会记住放下它的人。','Obtain a Soulbound Deployer. It remembers its maker.')]:
    add('adv.sinistergears.'+key,zh,en)
    add('adv.sinistergears.'+key+'.desc',z,e)
for k,zh,en in [
    ('cursed_soldier','近战 9 点，盾挡三次。数量不限。','9 melee damage. Blocks three hits. No limit.'),
    ('ominous_knight','5 格外起跳，范围纵劈 25，挥砍 20。可骑乘，限六名。','Leap from 5 blocks for 25 area damage. Slash 20. Rideable. Limit 6.'),
    ('profane_bishop','晚祷之矢造成 13 点远程伤害。每人最多六名。','13 ranged damage per bolt. Limit 6.'),
    ('soul_chariot','冲过目标约 2 格。沿途非友方生物各受 28 点，正撞抛高，擦撞向外甩。限六辆。','Hits each non-ally for 28. Direct hits lift, glancing hits fling outward. Runs 2 blocks past the mark. Limit 6.'),
    ('iron_queen','远射 20，横扫 40。胸腔可禁锢非首领 5 秒。每人最多两名。','Bolt 20, sweep 40. Can imprison non-boss foes for 5s. Limit 2.'),
    ('false_king','遇敌撤退，每 10 秒为 200 格内同主的其他机兵赐福。每人最多两名。','Flees danger. Blesses this master’s other courtiers within 200 blocks every 10s. Limit 2.')]:
    pre='sinistergears.ponder.'+k+'.'
    title=pairs['entity.sinistergears.'+k]
    add(pre+'header','铁皮心脏 · '+title[0],'Tin Heart · '+title[1])
    add(pre+'text_1','潜行空手右击心脏切换投影，空手右击可旋转。','Sneak-use the heart empty-handed to choose a plan. Use again to rotate.')
    add(pre+'text_2','拿夜班簿右击心脏，核对材料和位置。','Use the ledger on the heart to check for missing materials.')
    add(pre+'text_3','让开落脚点，手持活力核心右击心脏。整座结构会被消耗。','Stand clear and use an Animation Core. The entire formation is consumed.')
    add(pre+'text_4',zh,en)
pre='sinistergears.ponder.soulbound_deployer.'
add(pre+'header','替主人唤醒机兵',"Awakening by Proxy")
add(pre+'text_1','亲手放下缠魂机械手，它会记住主人。手掌与心脏之间留一格空隙。','Place it yourself to bind the machine. Leave a one-block gap to the heart.')
add(pre+'text_2','接入动力，保持使用模式，送入一颗活力核心。','Supply rotation and an Animation Core in Use mode.')
add(pre+'text_3','唤醒的机兵归放置者所有，共用同一组数量上限。','The servant belongs to the master, sharing the same limits.')
add(pre+'text_4','用扳手点掌切换攻击模式。击杀后，灵魂能量归入主人的储魂容器。','Wrench the palm to punch. Kills collect soul energy for the master.')
add('egg.sinistergears.limit','绑定后计入每人 %s 名的上限。','Bound units count toward the limit of %s per player.')
for idx,lang in enumerate(['zh_cn','en_us']):
    path=folder/(lang+'.json')
    existing={k:v for k,v in json.loads(path.read_text('utf8')).items() if not k.startswith(('ledger.sinistergears.','egg.sinistergears.'))}
    existing.update({k:v[idx].replace('\\n','\n') for k,v in pairs.items()})
    for k in ('cursed_soldier','ominous_knight','profane_bishop','soul_chariot','iron_queen','false_king','brass_corvid'):
        existing['item.sinistergears.'+k+'_spawn_egg']=existing['entity.sinistergears.'+k]+('刷怪蛋' if idx==0 else ' Spawn Egg')
    path.write_text(json.dumps(existing,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
