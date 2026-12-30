"""Check a built release without opening Minecraft. Python 3.10+."""
from pathlib import Path
import json,zipfile,hashlib,base64,gzip,struct,math,re,sys
from blueprints import encode
from duplex import plan as shop_plan,file as shop_file
from thinking_structures import tag
from swordplay import swordplay
root=Path(__file__).resolve().parent.parent
jar=Path(sys.argv[1]) if len(sys.argv)>1 else root/'build/libs/sinistergears-1.20.1-1.5.0.jar'
res=root/'src/main/resources'
durability=('', '_cracked', '_fractured')
costs={'cursed_soldier':7,'ominous_knight':24,'profane_bishop':22,'soul_chariot':44,'iron_queen':59,'false_king':87}
def connected(positions):
    seen={next(iter(positions))}
    while True:
        more={q for p in seen for q in positions if sum(abs(i-j)for i,j in zip(p,q))==1}-seen
        if not more:return seen==positions
        seen.update(more)
def inspect_patterns(data):
    assert set(data['patterns'])==set(costs)
    assert not any('brick' in b or 'stone' in b for b in data['palette'].values())
    assert data['palette']['W']=='create:cogwheel'
    for i,(role,planes) in enumerate(data['patterns'].items(),1):
        used=set(''.join(row for plane in planes for row in plane))
        assert {'W','C','H'}<=used,role
        places=set()
        hearts=[]
        for depth,plane in enumerate(planes):
            assert len(plane)==len(planes[0]),role
            for y,row in enumerate(plane):
                assert len(row)==len(planes[0][0]),role
                for x,c in enumerate(row):
                    if c=='.':continue
                    assert c in data['palette'],c
                    places.add((x,y,depth))
                    if c=='H':hearts.append((x,y,depth))
        assert len(hearts)==1 and hearts[0][2]==0,role
        assert len(places)==costs[role] and connected(places),role
        assert base+'ponder/'+role+'.nbt' in names
        layout=encode(planes,data['palette'])
        sheet=root/'schematics'/f'sg_{i:02}_{role}.nbt'
        assert gzip.decompress(sheet.read_bytes())==b'\x0a\0\0'+tag(layout)[1],sheet
        assert len(layout['blocks'])==costs[role] and not layout['entities']
        assert not any(c.get('nbt') for c in layout['blocks'])
def inspect_rig(role):
    rig=js[base+'rigs/'+role+'.json']
    size=rig['size']
    bones=set()
    counts=[0,0,0]
    for part in rig['parts']:
        assert part['parent'] is None or part['parent'] in bones,(role,part['parent'])
        assert part['name'] not in bones,part['name']
        bones.add(part['name'])
        for x,y,z0,w,h,d,u,v,b in part['boxes']:
            assert min(w,h,d)>0 and min(u,v)>=0
            assert u+2*(w+d)<=size and v+h+d<=size,(role,part['name'],u,v,w,h,d)
            assert 0<=part['damage']<=part.get('until',2)<=2
            for stage in range(part['damage'],part.get('until',2)+1):counts[stage]+=1
    assert len(set(counts))==3,role
    joints={part['name']:part for part in rig['parts']}
    clips=rig['clips']
    assert {'idle','death'}<=set(clips)
    assert clips['death']['times'][-1]==20 and clips['death']['hold']
    for action,clip in clips.items():
        times=clip['times']
        assert times[0]==0 and all(a<b for a,b in zip(times,times[1:]))
        for key,track in clip['joints'].items():
            part,channel=key.split('.')
            assert part in joints and channel in ('x','y','z','rx','ry','rz'),(role,action,key)
            assert len(track)==len(times) and all(math.isfinite(x) for x in track)
            if not clip.get('hold') and action!='release':assert track[0]==track[-1]==0
    if role!='soul_chariot':
        for side in 'LR':
            assert all(p+side in bones for p in ('arm','forearm','fist')),role
    if role in ('iron_queen','false_king'):
        assert joints['masque']['until']==1 and joints['underface']['damage']==joints['relic']['damage']==2
        assert all('relicArc'+str(i) in joints and 'masqueArc'+str(i) in joints for i in range(5))
    if role=='iron_queen':
        for side in 'LR':
            assert joints['cuirass'+side]['parent']=='chest' and joints['gate'+side]['parent']=='body'
            for name in ('cast','imprison','release'):
                tracks=clips[name]['joints']
                assert tracks['cuirass'+side+'.ry']==tracks['gate'+side+'.ry']
        assert clips['sweep']['sampled'] and clips['sweep']['times'][-1]==28
        assert {'body.ry','chest.ry','legL.z','head.ry','greatsword.rx','forearmR.rx'}<=set(clips['sweep']['joints'])
        assert {'imprison','release','sweep','cast','ready'}<=set(clips) and 'greatsword' in bones
        ready=clips['ready']['joints']
        assert clips['ready']['times'][-1]==8 and clips['ready']['hold']
        assert all(v[0]==0 for v in ready.values()) and max(ready['fingersR.ry'])>40
        for cue,i in [('sweep',0),('sweep',-1),('cast',0),('cast',-1),('imprison',0),('release',-1)]:
            assert clips[cue]['hold'] and clips[cue]['sampled']
            tracks=clips[cue]['joints']
            for key in tracks.keys()|ready.keys():
                assert tracks.get(key,[0])[i]==ready.get(key,[0])[-1],(cue,i,key)
        for key,values in clips['imprison']['joints'].items():
            assert values[-1]==clips['release']['joints'].get(key,[0])[0],key
    if role=='profane_bishop':
        assert joints['missal']['parent']=='fistL' and joints['cover']['parent']=='missal'
        assert any(k.startswith('cover.') for k in clips['cast']['joints'])
        assert joints['skirtL']['until']==0 and joints['skirtR']['until']==1
    if role in ('cursed_soldier','ominous_knight'):
        assert [joints[n]['parent'] for n in ('armR','forearmR','fistR','blade')]==['chest','armR','forearmR','fistR']
        assert joints['blade']['rotation']==[0,90,0]
        for action,ref in swordplay(role).items():
            clip=clips[action]
            assert clip['times']==ref['times'] and not any(k.startswith('blade.') for k in clip['joints'])
            for key,track in ref['joints'].items():
                if key!='armL.rx':assert clip['joints'][key]==track,(role,key)
    if role=='cursed_soldier':
        assert joints['shield']['parent']=='fistL'
        assert all(joints['guard'+str(i)]['parent']=='shield' for i in [2,3])
        assert all(joints[k]['parent']=='shield' and len(joints[k]['boxes'])>=12 for k in ('split1','split2'))
    if role=='ominous_knight':
        assert 'dev/sinistergears/KnightGait.class' in names
        assert joints['mount']['pivot']==[0,-37.9,2]
        for side in 'LR':
            assert joints['shoe'+side]['parent']=='knee'+side
            assert joints['rearShoe'+side]['parent']=='hock'+side
            for k,y in [('knee',18),('hock',18),('shoe',14.22),('rearShoe',14.68)]:
                assert joints[k+side]['pivot'][1]==y
            assert all(joints['flank'+side+'t'+str(n)]['parent']=='flank'+side for n in range(8))
        assert joints['tailTip']['parent']=='tailMid' and joints['tailMid']['parent']=='tail'
    skins=set()
    for index,suffix in enumerate((*durability,'_glow')):
        filename=role+suffix
        texture=z.read(base+'textures/entity/'+filename+'.png')
        assert struct.unpack('>II',texture[16:24])==(size,size)
        skins.add(texture)
        if index<3:
            path=root/'artwork'/('battle_wear' if index else '')/(filename+'.bbmodel')
            model=json.loads(path.read_text('utf8'))
            assert len(model['elements'])==counts[index],path
            assert base64.b64decode(model['textures'][0]['source'].split(',')[1])==texture,path
    assert len(skins)==4,role
    print(role,'blocks',costs[role],'boxes',counts)
def inspect_shop():
    factory=shop_plan()
    assert factory['size']==[7,5,3] and not factory['entities']
    assert len(factory['blocks'])==51
    belts=0
    for cell in factory['blocks']:
        x,y,z0=cell['pos']
        assert 0<=x<7 and 0<=y<5 and 0<=z0<3
        block=factory['palette'][cell['state']]['Name']
        assert 'brick' not in block
        if block=='create:belt':
            belts+=1
            nbt=cell['nbt']
            assert set(nbt)=={'id','Length','Index','Controller','IsController','Casing'}
            assert nbt['Length']==6 and nbt['Index']==x and nbt['Controller']==dict(X=0,Y=0,Z=z0)
        else:
            assert 'nbt' not in cell
    assert belts==12 and gzip.decompress(shop_file.read_bytes())==b'\x0a\0\0'+tag(factory)[1]
    pages=(root/'铁皮王庭搭建手册.html').read_text('utf8')
    docs=sorted((root/'schematics').glob('sg_*.nbt'))
    assert len(docs)==7
    for p in docs:
        assert p.name in pages and 'data:application/octet-stream;base64,'+base64.b64encode(p.read_bytes()).decode('ascii') in pages,p
    print('Verified 7 embedded schematics, including a 51-block workshop')
def inspect_ledger():
    book=js['data/sinistergears/patchouli_books/shift_ledger/book.json']
    assert book['custom_book_item']=='sinistergears:shift_ledger' and book['dont_generate_book']
    assert not any('/patchouli_books/black_book/' in n for n in names)
    prefixes=[base+'patchouli_books/shift_ledger/'+lang+'/' for lang in ('zh_cn','en_us')]
    patterns=js['data/sinistergears/court/formations.json']
    for folder in prefixes:
        def ids(section):
            p=folder+section+'/'
            return {k[len(p):-5]:v for k,v in js.items() if k.startswith(p)}
        entries,categories=ids('entries'),ids('categories')
        assert len(categories)==6 and len(entries)==27 and sum(len(e['pages']) for e in entries.values())==126
        engine=entries['foundry/engine']['pages']
        assert len(engine)==6 and engine[0]['recipe']=='sinistergears:soul_engine'
        assert engine[4]['multiblock']=={'pattern':[['  ','LR','  '],['  ','0R','  ']], 'mapping':{
            'L':'sinistergears:soul_lathe','R':'sinistergears:reliquary','0':'sinistergears:soul_engine'}}
        booktext=json.dumps([v for k,v in js.items() if k.startswith(folder)],ensure_ascii=False)
        assert all(t not in booktext for t in ('_spawn_egg',':creative_','刷怪蛋','Spawn Egg'))
        for key,e in entries.items():
            assert e['category']=='sinistergears:'+key.split('/')[0] and e['category'].removeprefix('sinistergears:') in categories
            for dest in re.findall(r'\$\(l:([^)]+)',json.dumps(e)):
                assert dest.removeprefix('sinistergears:').split('#')[0] in entries,(key,dest)
            for p in e['pages']:
                if p['type']=='patchouli:image':
                    for tex in p['images']:
                        image='assets/'+tex.replace(':','/')
                        assert image in names,tex
                        # Patchouli PageImage samples UV [0,200/256] on both axes.
                        assert struct.unpack('>II',z.read(image)[16:24])==(256,256),tex
        for role,planes in patterns['patterns'].items():
            pages=entries['court/'+role]['pages']
            assert pages[0]['entity']=='sinistergears:'+role
            block=pages[1]['multiblock']
            convert=lambda row:row.replace('.',' ').replace('H','0')
            expected=[[convert(row) for row in reversed(rows)] for rows in zip(*planes)]
            assert block['pattern'][1:-1]==expected,role
            mapping={c:patterns['palette']['H' if c=='0' else c]+('[axis=z]' if c=='W' else '')
                     for layer in expected for row in layer for c in row if c!=' '}
            assert block['mapping']==mapping,role
        print('Verified ledger',folder.split('/')[-2],len(entries),'entries, 126 pages and 7 exact structures')
def inspect_engine():
    machine='sinistergears:soul_engine'
    recipe=recipes['data/sinistergears/recipes/soul_engine.json']
    assert recipe['type']=='minecraft:crafting_shaped' and recipe['result']=={'item':machine}
    assert recipe['pattern']==[' S ','GLG','MHM']
    assert {k:v['item'] for k,v in recipe['key'].items()}==dict(
        S='create:shaft',G='sinistergears:soul_cog',L='minecraft:soul_lantern',
        M='sinistergears:mourning_sheet',H='sinistergears:hexed_casing')
    for path in ('mineable/pickaxe','needs_stone_tool'):
        assert machine in js['data/minecraft/tags/blocks/'+path+'.json']['values']
    assert machine in json.dumps(js['data/sinistergears/loot_tables/blocks/soul_engine.json'])
    assert machine in json.dumps(js['data/sinistergears/advancements/workshop/soul_engine.json'])
    assert base+'ponder/soul_engine.nbt' in names
    for cl in ('SoulEngineBlock','SoulEngineEntity','ClientEvents$EngineRenderer'):
        assert 'dev/sinistergears/'+cl+'.class' in names
    for lang in ('zh_cn','en_us'):
        locale=js[base+'lang/'+lang+'.json']
        assert locale['book.sinistergears.subtitle'].endswith('1.5.0')
        assert locale['hint.sinistergears.engine.reserve'].count('%s')==2
        assert all('sinistergears.ponder.soul_engine.text_'+str(i) in locale for i in range(1,5))
        for mode in ('low','high','disconnected','missing','paused','empty','running','overloaded','reverse'):
            assert locale['hint.sinistergears.engine.'+mode].count('%s')==(2 if mode in ('low','high') else 0)
    modes=js[base+'blockstates/soul_engine.json']['variants']
    for lit in (False,True):
        suffix='_lit' if lit else ''
        assert modes['lit='+str(lit).lower()]['model']=='sinistergears:block/soul_engine'+suffix
        def cubes(k):return js[base+'models/block/'+k+'.json']['elements']
        body=cubes('soul_engine'+suffix)
        rotor=cubes('engine_flywheel'+suffix)
        pistons=cubes('engine_pistons')
        assembly=cubes('soul_engine_whole'+suffix)
        assert assembly[:len(body)+len(rotor)]==body+rotor
        assert rotor[-1]['name']=='Flywheel/Shaft' and rotor[-1]['to'][1]==16
        assert len(assembly)==len(body)+len(rotor)+2*len(pistons)
        assert len({c['name'] for c in assembly})==len(assembly)
        model=json.loads((root/'artwork'/('soul_engine'+suffix+'.bbmodel')).read_text('utf8'))
        assert len(model['elements'])==len(assembly)
        assert {k['name'] for k in model['outliner']}=={'Frame','Furnace','Flywheel','Pistons A','Pistons B'}
        links=[c for k in model['outliner'] for c in k['children']]
        assert len(set(links))==len(links) and set(links)=={e['uuid'] for e in model['elements']}
    print('Verified Soulfire Engine, recipe, operating states, moving parts, bilingual instructions and Blockbench groups')
    from engine_manual import article
    portable=(root/'魂焰引擎.html').read_text('utf8')
    assert portable==article() and '2,048' in portable and '32 RPM' in portable and '64 RPM' in portable
    assert portable.count('data:image/png;base64,')==3 and portable.count('data:image/gif;base64,')==1
    assert all(t not in portable for t in ('http://','https://','file://','@@'))
    print('Verified portable guide against all four gameplay assets')
def inspect_sequence(name,start,end,materials):
    recipe=recipes['data/sinistergears/recipes/'+name+'.json']
    assert recipe['type']=='create:sequenced_assembly' and recipe['ingredient']['item']==start
    assert recipe['loops']==1 and recipe['results']==[{'item':end}]
    seq=recipe['sequence']
    assert len(seq)==4 and seq[-1]['type']=='create:pressing'
    assert all(step['ingredients'][0]==recipe['transitionalItem'] and step['results']==[recipe['transitionalItem']] for step in seq)
    for step,material in zip(seq,materials):
        assert step['type']=='create:deploying' and step['ingredients'][1]['item']==material
        assert step.get('keepHeldItem',False)==(material=='goety:animation_core')
with zipfile.ZipFile(jar) as z:
    assert z.testzip() is None
    names=set(z.namelist())
    assert all(not n.endswith('.class') or n.startswith('dev/sinistergears/') for n in names)
    assert 'dev/sinistergears/SinisterGears.class' in names
    for path in res.rglob('*'):
        if not path.is_file():continue
        name=path.relative_to(res).as_posix()
        assert z.read(name)==path.read_bytes(),name
    js={n:json.loads(z.read(n)) for n in names if n.endswith(('.json','.mcmeta'))}
    recipes={key:v for key,v in js.items() if key.startswith('data/sinistergears/recipes/')}
    assert len(recipes)==19
    base='assets/sinistergears/'
    assert b'version="1.5.0"' in z.read('META-INF/mods.toml')
    assert b'Implementation-Version: 1.5.0' in z.read('META-INF/MANIFEST.MF')
    inspect_engine()
    for cl in ('CourtPiece','CourtFormation','CourtRoll','CourtServant','KnightServant','QueenServant','ChestLockEvents','KingRetreatGoal','KingEscapeGoal','ChariotFactions','RamCourse','BishopFootwork','CourtMotion','CourtBolt','TinHeartBlock','HauntedDeployer','CourtRenderer','CourtBlocksRenderer'):
        assert 'dev/sinistergears/'+cl+'.class' in names
    inspect_patterns(js['data/sinistergears/court/formations.json'])
    inspect_ledger()
    blocked=js['data/goety/tags/entity_types/no_heal_servants.json']
    assert not blocked['replace'] and set(blocked['values'])=={'sinistergears:'+name for name in costs}
    for role in costs:inspect_rig(role)
    inspect_sequence('tin_heart','create:precision_mechanism','sinistergears:tin_heart',
                     ['sinistergears:soul_cog','minecraft:redstone','sinistergears:mourning_sheet'])
    inspect_sequence('animation_core','goety:empty_focus','goety:animation_core',
                     ['goety:animation_core','sinistergears:soul_cog','create:brass_sheet'])
    strings=js[base+'lang/zh_cn.json']
    assert set(strings)==set(js[base+'lang/en_us.json'])
    for n,v in js.items():
        if not n.startswith(base+'models/'):continue
        parent=v.get('parent','')
        if parent.startswith('sinistergears:'):
            assert base+'models/'+parent.split(':')[1]+'.json' in names,parent
        for t in v.get('textures',{}).values():
            if t.startswith('sinistergears:'):
                assert base+'textures/'+t.split(':')[1]+'.png' in names,t
        for e in v.get('elements',[]):
            for face in e.get('faces',{}).values():
                t=face['texture']
                if t.startswith('#'):assert t[1:] in v['textures'], (n,t)
    for n in names:
        if n.endswith('.png'):
            b=z.read(n)
            assert b.startswith(b'\x89PNG')
            w,h=struct.unpack('>II',b[16:24])
            if n+'.mcmeta' in js: assert h%w==0
        if n.endswith('.nbt'):assert gzip.decompress(z.read(n))[0]==10
    assert 'dev/sinistergears/ServantEgg.class' in names
    eggs={k+'_spawn_egg' for k in (*costs,'brass_corvid')}
    models={n.rsplit('/',1)[1][:-5] for n in names if n.startswith(base+'models/item/') and n.endswith('.json')}
    assert len(models-eggs)==20 and eggs<=models
    assert '_spawn_egg' not in json.dumps(recipes)
    icons=set()
    for k in eggs:
        assert 'item.sinistergears.'+k in strings
        model=js[base+'models/item/'+k+'.json']
        assert model['textures']['layer0']=='sinistergears:item/'+k
        icon=z.read(base+'textures/item/'+k+'.png')
        assert struct.unpack('>II',icon[16:24])==(16,16)
        icons.add(icon)
    assert len(icons)==len(eggs)==7
    print('Verified 7 distinct spawn eggs. No creative items in the ledger or egg recipes.')
    assert sum(n.startswith(base+'ponder/') and n.endswith('.nbt') for n in names)==10
    print('Passed resource parity, jar layout, textures, models, scenes, recipes, translations.')
inspect_shop()
models=sorted((root/'artwork').rglob('*.bbmodel'))
assert len(models)==42
for p in models:
    model=json.loads(p.read_text('utf8'))
    assert model['elements'] and model['textures'],p
    for texture in model['textures']:
        assert base64.b64decode(texture['source'].split(',')[1]).startswith(b'\x89PNG')
print('Checked',len(models),'Blockbench models')
print('SHA-256',hashlib.sha256(jar.read_bytes()).hexdigest())
