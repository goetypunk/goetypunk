"""Original blueprint sprite sheets, exploration loot and the Shift Ledger."""
from pathlib import Path
import json
from PIL import Image,ImageDraw
R=Path(__file__).resolve().parents[1]/'src/main/resources'
A=R/'assets/sinistergears'
D=R/'data/sinistergears'
roles=['cursed_soldier','ominous_knight','profane_bishop','soul_chariot','iron_queen','false_king']
structures=['broken_pump','boiler_yard','loom_tower']
def write(path,d):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(d,ensure_ascii=False,indent=2)+'\n','utf8')
def ticket(role):return 'sinistergears:'+role+'_blueprint'
def icon(i,id):
    art=Image.new('RGBA',(32,32))
    w=ImageDraw.Draw(art)
    def rect(a,b,c,d,col):w.rectangle((a,b,c,d),fill='#'+col)
    def line(x,c,t=1):w.line(x,fill='#'+c,width=t)
    def poly(pts,c):w.polygon(pts,fill='#'+c)
    edge='191424';grid='27506a';sea='18374f';silk='96e0d9';light='fcf0c2'
    gem=['e24e4b','52b0d7','ffbc42','76cda4','ba72c5','ef8944'][i]
    rect(4,3,27,28,edge);rect(6,5,26,26,sea);rect(5,5,5,26,'465776')
    for k in range(7,26,4):line([k,5,k,26],grid);line([5,k,26,k],grid)
    line([7,24,7,7,24,7,24,24,7,24],'528997')
    for x in (4,25):
        for y in (6,23):rect(x,y,x+2,y+2,edge);rect(x+1,y,x+1,y+1,'c7854d')
    for y in (1,25):
        rect(2,y+1,28,y+4,edge);rect(4,y,26,y+5,edge)
        rect(5,y+1,25,y+4,'734134');rect(4,y+2,26,y+3,'cc8547')
        rect(6,y+1,22,y+1,'ffe2a1')
        for x in (4,25):
            rect(x,y+1,x+1,y+4,'99613b');rect(x,y+1,x,y+2,'fbc36f')
    # Six silhouettes echo the mechanical pieces.
    if i==0:
        poly([10,12,16,10,21,12,20,18,16,21,11,18],silk)
        poly([12,13,16,12,19,13,18,17,16,19,13,17],sea)
        line([16,10,16,20],light);line([12,14,19,14],light)
    elif i==1:
        poly([11,21,15,16,11,17,9,15,13,11,13,9,18,11,21,15,21,21],silk)
        rect(13,13,14,13,sea);line([15,10,18,13,19,18],light)
    elif i==2:
        poly([16,9,20,14,17,18,20,21,12,21,15,18,12,14],silk)
        line([16,15,19,12],sea);rect(15,9,16,10,light)
    elif i==3:
        rect(11,11,21,14,silk);rect(13,14,19,20,silk);rect(11,20,21,21,light)
        for x in [13,18]:rect(x,10,x+1,12,sea)
        rect(15,16,17,19,sea)
    elif i==4:
        poly([9,12,13,15,16,10,19,15,23,12,20,19,12,19],silk)
        for x,y in [(9,11),(16,9),(22,11)]:rect(x,y,x+1,y+1,light)
        rect(15,15,17,17,gem)
    else:
        rect(15,9,16,15,light);rect(13,11,18,12,light)
        poly([10,14,13,13,16,15,19,13,21,14,19,20,12,20],silk)
        rect(13,16,18,17,sea);rect(15,17,16,18,gem)
    rect(11,21,20,21,light)
    for k in range(i+1):rect(9+k*2,23,9+k*2,23,silk)
    poly([21,22,25,22,26,30,23,28,21,31], '902c32')
    rect(20,21,26,26,edge);rect(21,20,25,27,edge)
    rect(21,21,25,25,'963a34');rect(22,22,24,24,gem);rect(22,22,23,22,light)
    art.save(A/'textures/item'/(id+'.png'))
    write(A/'models/item'/(id+'.json'),{'parent':'minecraft:item/generated','textures':{'layer0':'sinistergears:item/'+id}})
def entry(name,weight=1,n=1,m=1):
    e={'type':'minecraft:item','name':name,'weight':weight}
    if m>1:e['functions']=[{'function':'minecraft:set_count','count':{'type':'minecraft:uniform','min':n,'max':m}}]
    return e
def pool(entries,rolls=1,chance=1):
    d=dict(rolls=rolls,entries=entries)
    if chance<1:d['conditions']=[dict(condition='minecraft:random_chance',chance=chance)]
    return d
def loot():
    for i,name in enumerate(structures):
        stock=[entry('minecraft:iron_nugget',6,3,8),entry('create:andesite_alloy',5,1,3),
            entry('create:copper_sheet',4,1,3),entry('create:cogwheel',4,1,2),entry('create:shaft',5,1,4),
            entry('sinistergears:hollow_cog',2),entry('sinistergears:mourning_sheet',1)]
        stock+=([entry('create:zinc_ingot',4,1,2),entry('minecraft:chain',6,1,3)],
                [entry('minecraft:coal',6,2,6),entry('sinistergears:wraith_briquette',3,1,2)],
                [entry('minecraft:string',6,3,7),entry('create:electron_tube',2),entry('minecraft:leather',4,1,3)])[i]
        pools=[pool(stock,3+i),pool([entry(ticket(roles[i+1]))]),
               pool([entry(ticket('cursed_soldier'))],chance=0.10)]
        write(D/'loot_tables/chests'/(name+'.json'),dict(type='minecraft:chest',pools=pools))
def items():
    for i,role in enumerate(roles):
        id=role+'_blueprint'
        icon(i,id)
        write(D/'advancements/blueprints'/(role+'.json'),dict(parent='sinistergears:workshop/tin_heart',
            display=dict(icon=dict(item=ticket(role)),title=dict(translate='item.sinistergears.'+id),
            description=dict(translate='adv.sinistergears.read_design'),frame='task',show_toast=False,announce_to_chat=False,hidden=True),
            criteria=dict(read=dict(trigger='minecraft:impossible'))))
def book(cn):
    locale='zh_cn' if cn else 'en_us'
    lf=A/'lang'/(locale+'.json')
    lang=json.loads(lf.read_text('utf8'))
    folder=A/'patchouli_books/shift_ledger'/locale/'entries/court'
    def tr(z,e):return z if cn else e
    hints=[
        tr('废厂物资桶，每桶有 10% 概率额外获得','10% chance per supply barrel in ruined works'),
        tr('废弃抽水站的物资桶','Inside a broken pump house'),
        tr('废弃锅炉厂的物资桶','Upstairs in a boiler yard'),
        tr('断梭纺机塔的物资桶','Upper gallery of a derelict loom tower'),
        tr('仅由逆刻先王掉落，每次一张','Only the Counterking drops this blueprint, one per defeat.'),
        tr('仅由逆刻先王掉落，每次一张','Only the Counterking drops this blueprint, one per defeat.')]
    lang['entity.sinistergears.ruin_sentry']=tr('废墟诅咒机兵','Derelict Cursed Soldier')
    for k,z,e in [
        ('no_plans','尚未读过机兵制作蓝图。到地表工业遗迹寻找。','Seek blueprints in abandoned surface works first.'),
        ('unread','请先阅读%s。材料和活力核心均已保留。','Read %s first. No parts or core spent.'),
        ('learned','已解锁%s的制作方法。空手右击铁皮心脏查看。','%s learned. Use an empty hand on a Tin Heart to view the plan.'),
        ('known','已经学过%s，蓝图已保留。','You already know %s. Blueprint retained.'),
        ('read','右击阅读，永久解锁%s的唤醒结构。','Read to unlock the %s assembly in this world.')]:
        lang['court.sinistergears.'+k]=tr(z,e)
    lang['adv.sinistergears.read_design']=tr('读懂这张蓝图，在铁皮心脏上解锁对应结构。','Read this drawing to unlock its formation at the Tin Heart.')
    for i,role in enumerate(roles):
        title=lang['entity.sinistergears.'+role]
        lang['item.sinistergears.'+role+'_blueprint']=title+tr('制作蓝图',' Blueprint')
        lang['court.sinistergears.find.'+role]=hints[i]
        path=folder/(role+'.json')
        row=json.loads(path.read_text('utf8'))
        row['icon']=ticket(role)
        if any(page.get('item')==ticket(role) for page in row['pages']):
            continue  # Preserve authored copy and page gates in both languages.
        for page in row['pages'][1:4]:
            page['advancement']='sinistergears:blueprints/'+role
        row['pages']=[page for page in row['pages'] if page.get('item')!=ticket(role)]
        source=tr('$(l:sinistergears:gambit/divination)寻找落日铸庭$()','$(l:sinistergears:gambit/divination)Find the court$()') if i>=4 else tr('$(l:sinistergears:court/ruins)工业遗迹与蓝图$()','$(l:sinistergears:court/ruins)Abandoned works$()')
        where=tr('废厂的每个物资桶都有 10% 的概率多出一张诅咒机兵蓝图','Each supply barrel at a ruined works has a 10% chance to hold an extra Cursed Soldier Blueprint.') if i==0 else hints[i]
        row['pages'].insert(1,dict(type='patchouli:spotlight',item=ticket(role),text=where+tr('。$(br2)右击阅读，解锁这份结构图和唤醒方法。$(br2)',' Read to unlock the formation and its materials.$(br2)')+source))
        write(path,row)
    for k,z,e in zip(structures,['废弃抽水站','废弃锅炉厂','断梭纺机塔'],['Broken Pump','Boiler Yard','Loom Tower']):
        lang['structure.sinistergears.'+k]=tr(z,e)
    write(lf,lang)
    if (folder/'ruins.json').exists():return
    path=folder/'plans.json'
    row=json.loads(path.read_text('utf8'))
    row['pages'][0]['text']=tr('右击阅读蓝图。四种来自$(l:sinistergears:court/ruins)工业遗迹$()，另两种由$(l:sinistergears:gambit/requiem)逆刻先王$()掉落。空手右击心脏转向，潜行空手右击切换已学结构。悬影标缺料，红框标错放。持夜班簿右击核对。','Read a blueprint from $(l:sinistergears:court/ruins)abandoned works$() or the $(l:sinistergears:gambit/requiem)Counterking$(). Use the heart empty-handed to turn it. Sneak-use to cycle known plans. Ghosts mark gaps and red shows errors.')
    write(path,row)
    parts=[('工业遗迹','守卫只出现一次，满血 44。初始血量随机，介于上限的 1/3 与 2/3 之间。盾能挡三次攻击。击败守卫可得 1 至 3 枚诅咒金属锭。$(br2)三种废厂的物资桶里，每桶都有 10% 的概率多出一张诅咒机兵蓝图。','Abandoned works','The Overworld has three kinds of ruined works. Sentries spawn once with 1/3 to 2/3 of their 44 health and drop 1 to 3 cursed ingots each. Each supply barrel has a 10% chance to hold an extra Cursed Soldier Blueprint.'),
        ('废弃抽水站','两名机兵看守停转的游梁。进泵房搜索物资桶，里面收着不祥黑骑的图纸。','Broken pump','Two sentries guard the leaning walking beam. Find the supply barrel in the pump house to recover the Ominous Knight drawing.'),
        ('废弃锅炉厂','四名机兵看守残破的双烟囱。走上钢梁旁的楼梯，在高处找桶。每桶一张亵渎主教蓝图。','Boiler yard','Four sentries guard the broken smokestacks. Climb the stairs to find the barrel. It contains the Profane Bishop plan.'),
        ('断梭纺机塔','六名机兵分守底层与回廊。循两层木梯上行，在大轮后的高台搜寻。灵魂战车图纸必定出现。铁面皇后与虚伪国王的图纸只有逆刻先王会掉落。','Loom tower','Six guards hold the floor and gallery. Take both ladders to the barrel behind the wheel. The Soul Chariot plan is guaranteed. Only the Counterking drops the Iron Queen and False King blueprints.'),
        ('归档','手持图纸右击，首次阅读消耗一张，在本世界永久学会对应结构。重复阅读会保留图纸。可送给同伴。$(br2)缠魂机械手按绑定主人的记录唤醒。未学会时不会消耗核心或拆除结构。','Filing a drawing','Use a plan to learn it permanently in this world. Only first readings consume a sheet. Pass spare copies to friends. A Soulbound Deployer uses its owner’s knowledge. A locked design spends neither materials nor core.')]
    write(folder/'ruins.json',dict(name=tr('工业遗迹与蓝图','Abandoned works'),category='sinistergears:court',icon=ticket(roles[0]),sortnum=-1,pages=[dict(type='patchouli:text',title=tr(z,e),text=tr(zd,ed)) for z,zd,e,ed in parts]))
if __name__=='__main__':
    items();loot();book(True);book(False)
