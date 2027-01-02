"""Rebuild recipes, loot, recipe unlocks, progression and item models with Python 3.10+."""
from pathlib import Path
import json
root=Path(__file__).resolve().parents[1]/"src/main/resources"
data=root/"data/sinistergears"
assets=root/"assets/sinistergears"
def write(path, value):
    path.parent.mkdir(exist_ok=True,parents=True)
    path.write_text(json.dumps(value,indent=2,ensure_ascii=False)+'\n','utf8')
def name(s):
    return {'sg':'sinistergears','c':'create','g':'goety','m':'minecraft'}.get(s.split(':')[0],'sinistergears')+':'+s.split(':')[-1]
def item(s,n=1):
    return {'item':name(s),**({'count':n} if n>1 else {})}
def items(line):
    return [item(i) for i in line.split()]
def recipe(s,d):
    write(data/'recipes'/(s+'.json'), d)
def inv(key):
    return {'trigger':'minecraft:inventory_changed','conditions':{'items':[{'items':[name(key)]}]}}
def unlock(out,source):
    write(data/'advancements/recipes'/(out+'.json'),{'criteria':{'has_source':inv(source)},'rewards':{'recipes':[name(out)]}})
def shape(out,source,pattern,key,n=1):
    recipe(out,dict(type='minecraft:crafting_shaped',pattern=pattern.split('/'),key={k:item(v) for k,v in key.items()},result=item(out,n)))
    unlock(out,source)
def shapeless(out,source,line):
    recipe(out,dict(type='minecraft:crafting_shapeless',ingredients=items(line),result=item(out)))
    unlock(out,source)
def create(out,kind,line):
    recipe(out,dict(type='create:'+kind,ingredients=items(line),results=[item(out)]))

shapeless('shift_ledger','m:book','m:book c:cogwheel m:bone_meal')
shape('hexed_casing','c:andesite_casing',' P /CAC/ P ',dict(P='c:brass_sheet',C='g:cursed_ingot',A='c:andesite_casing'),2)
shape('soul_lathe','hexed_casing',' A /GIG/ H ',dict(A='m:amethyst_shard',I='g:cursed_infuser',G='c:cogwheel',H='hexed_casing'))
shape('reliquary','hexed_casing',' B /LSL/ H ',dict(B='m:glass_bottle',L='m:lapis_lazuli',S='m:soul_lantern',H='hexed_casing'))
shapeless('corvid_focus','dusk_escapement','g:empty_focus dusk_escapement m:feather g:animation_core')
shapeless('flywheel_focus','soul_cog','g:empty_focus soul_cog c:propeller mourning_sheet')
shapeless('polarity_focus','soul_cog','g:empty_focus soul_cog c:electron_tube m:redstone')
shapeless('regent_focus','regent_signet','regent_signet g:empty_focus soul_cog c:precision_mechanism')
shapeless('castle_focus','regent_signet','regent_signet g:empty_focus c:brass_hand m:blaze_rod')
shapeless('guard_focus','regent_signet','regent_signet g:empty_focus c:brass_sheet tin_heart')
create('mourning_sheet','pressing','g:cursed_ingot')
create('hollow_cog','deploying','c:cogwheel mourning_sheet')
create('wraith_briquette','mixing','m:rotten_flesh m:rotten_flesh m:bone_meal m:charcoal m:lapis_lazuli')

recipe('dark_fabric',dict(type='create:mixing',ingredients=items('m:string m:string m:lapis_lazuli m:amethyst_shard'),results=[item('g:dark_fabric')]))
recipe('soul_cog',dict(type='goety:cursed_infuser_recipes',ingredient=item('hollow_cog'),result=name('soul_cog'),cookingTime=120))
recipe('absorb_wraith',dict(type='goety:soul_absorber_recipes',ingredient=item('wraith_briquette'),soulIncrease=12,cookingtime=60))
def assembly(start,partial,result,loops,steps):
    seq=[]
    for arm in steps:
        row=dict(type='create:deploying' if arm else 'create:pressing',ingredients=[item(partial)],results=[item(partial)])
        if arm:
            row['ingredients'].append(item(arm.strip('*')))
            if arm.startswith('*'): row['keepHeldItem']=True
        seq.append(row)
    recipe(result.split(':')[-1],dict(type='create:sequenced_assembly',ingredient=item(start),transitionalItem=item(partial),loops=loops,sequence=seq,results=[item(result)]))
assembly('g:dark_wand','incomplete_wand','escapement_wand',1,
         ['c:precision_mechanism','soul_cog','soul_cog','c:brass_sheet','c:brass_sheet','dusk_escapement'])
assembly('soul_cog','incomplete_escapement','dusk_escapement',2,['c:electron_tube','c:brass_sheet',None])
assembly('g:empty_focus','incomplete_core','g:animation_core',1,['*g:animation_core','soul_cog','c:brass_sheet',None])
assembly('c:precision_mechanism','incomplete_heart','tin_heart',1,['soul_cog','m:redstone','mourning_sheet',None])
shape('soulbound_deployer','c:deployer',' P /GDG/ X ',dict(P='g:animation_core',G='soul_cog',D='c:deployer',X='hexed_casing'))
shape('soul_engine','soul_cog',' S /GLG/MHM',
      dict(S='c:shaft',G='soul_cog',L='m:soul_lantern',M='mourning_sheet',H='hexed_casing'))
blocks=['hexed_casing','soul_lathe','reliquary','tin_heart','soulbound_deployer','soul_engine']
for s in blocks:
    entry={'type':'minecraft:item','name':name(s)}
    if s=='reliquary':
        entry['functions']=[dict(function='minecraft:copy_nbt',source='block_entity',ops=[dict(source='Souls',target='BlockEntityTag.Souls',op='replace')])]
    write(data/'loot_tables/blocks'/(s+'.json'),dict(type='minecraft:block',pools=[dict(rolls=1,entries=[entry],conditions=[dict(condition='minecraft:survives_explosion')])]))
for tag in ['mineable/pickaxe','needs_stone_tool']:
    write(root/'data/minecraft/tags/blocks'/(tag+'.json'),dict(replace=False,values=list(map(name,blocks))))
focus=['corvid_focus','flywheel_focus','polarity_focus','regent_focus','castle_focus','guard_focus']
write(root/'data/goety/tags/items/focuses.json',dict(replace=False,values=list(map(name,focus))))
write(root/'data/goety/tags/items/wands.json',dict(replace=False,values=[name('escapement_wand')]))
write(root/'data/goety/tags/items/staffs.json',dict(replace=False,values=[name('escapement_wand')]))
formation_ids=json.loads((data/'court/formations.json').read_text('utf8'))['patterns']
write(root/'data/goety/tags/entity_types/no_heal_servants.json',
      dict(replace=False,values=list(map(name,formation_ids))))
for i in ['shift_ledger','mourning_sheet','hollow_cog','soul_cog','wraith_briquette','incomplete_core','incomplete_escapement','incomplete_heart','dusk_escapement']+focus:
    write(assets/'models/item'/(i+'.json'),{'parent':'minecraft:item/generated','textures':{'layer0':'sinistergears:item/'+i}})
for s,parent in [('hexed_casing',None),('soul_lathe','hexed_casing'),('reliquary','hexed_casing'),('soul_cog','soul_lathe'),('dusk_escapement','soul_cog'),('corvid_focus','dusk_escapement'),('flywheel_focus','soul_cog'),('polarity_focus','soul_cog'),('tin_heart','soul_cog'),('soulbound_deployer','tin_heart'),('soul_engine','soul_cog')]:
    key='adv.sinistergears.'+s
    display=dict(icon=item(s),title={'translate':key},description={'translate':key+'.desc'},frame='challenge' if s=='corvid_focus' else 'task',show_toast=True,announce_to_chat=False,hidden=False)
    if not parent:display['background']='minecraft:textures/block/deepslate_tiles.png'
    entry=dict(display=display,criteria={'get':inv(s)})
    if parent:entry['parent']='sinistergears:workshop/'+parent
    write(data/'advancements/workshop'/(s+'.json'),entry)
