"""Verify the shipped quest tree, optionally checking public domain USFM and the staged release."""
from collections import Counter
import argparse, filecmp, hashlib, json, re, tomllib
from pathlib import Path
from zipfile import ZipFile

PACK = Path(__file__).resolve().parents[1]
ROOT = PACK.parent
OVERRIDES = PACK/'src/overrides'
QUESTS = OVERRIDES/'config/ftbquests/quests'

def read(p):
    return json.loads(p.read_text('utf-8-sig'))

def verses(path):
    """Index the simplified CUV by the printed book name and actual chapter/verse."""
    result={}
    with ZipFile(path) as archive:
        for name in archive.namelist():
            if not name.endswith('.usfm'):continue
            text=archive.read(name).decode('utf-8-sig')
            book=re.search(r'^\\h (.+)',text,re.M)[1].strip()
            for block in re.split(r'(?m)^\\c +',text)[1:]:
                chapter=int(block.split(None,1)[0])
                for verse in re.split(r'(?m)^\\v +',block)[1:]:
                    number,body=verse.split(' ',1)
                    # Strip notes, headings and markup only from the source.
                    # An ideographic space before 神 is part of the printed text.
                    body=re.sub(r'\\f .*?\\f\*|\\x .*?\\x\*','',body,flags=re.S)
                    body=re.sub(r'^\\(?:d|ms\d?|s\d?|r)\b.*$','',body,flags=re.M)
                    ref=f'{book} {chapter}:{number}'
                    assert ref not in result,ref
                    result[ref]=re.sub(r'\\[a-z0-9]+\*? *|[\n\r\t ]','',body)
    assert sum(ref.startswith('启示录 ') for ref in result)==405
    return result

def check_ledger():
    """Resolve the JAR and pack-level pages in their in-game override order."""
    assets = OVERRIDES / 'kubejs'
    prefix = 'assets/sinistergears/patchouli_books/shift_ledger/zh_cn/'
    jars = list((OVERRIDES/'mods').glob('sinistergears-*.jar'))
    assert len(jars) == 1, jars
    with ZipFile(jars[0]) as jar:
        records = tomllib.loads(jar.read('META-INF/mods.toml').decode('utf-8-sig'))['mods']
        versions = [r['version'] for r in records if r['modId']=='sinistergears']
        assert len(versions) == 1 and re.fullmatch(r'\d+\.\d+\.\d+', versions[0]), versions
        assert jars[0].name == f'sinistergears-1.20.1-{versions[0]}.jar', jars[0]
        sound_path = 'assets/sinistergears/sounds.json'
        if sound_path in jar.namelist():
            lang_path = 'assets/sinistergears/lang/zh_cn.json'
            lang = json.loads(jar.read(lang_path))
            if (assets / lang_path).is_file():
                lang.update(read(assets / lang_path))
            for entry in json.loads(jar.read(sound_path)).values():
                if 'subtitle' in entry:
                    key = entry['subtitle']
                    if key.startswith('subtitles.sinistergears.'):
                        assert lang.get(key, '').strip(), key
        pages = {n[len(prefix):]: json.loads(jar.read(n)) for n in jar.namelist()
                 if n.startswith(prefix) and n.endswith('.json')}
        assert 'data/sinistergears/recipes/duel_clock.json' not in jar.namelist()
        wand='sinistergears:escapement_wand'
        wand_tags=json.loads(jar.read('data/goety/tags/items/wands.json'))
        assert not wand_tags.get('replace') and wand in wand_tags['values']
        wand_path='data/sinistergears/recipes/escapement_wand.json'
        recipe=read(assets/wand_path) if (assets/wand_path).is_file() else json.loads(jar.read(wand_path))
        assert recipe['type']=='create:sequenced_assembly' and recipe['loops']==1
        assert recipe['ingredient']['item']=='goety:dark_wand'
        interim=recipe['transitionalItem']['item']
        assert interim=='sinistergears:incomplete_wand'
        expected=['create:precision_mechanism', 'sinistergears:soul_cog', 'sinistergears:soul_cog',
                  'create:brass_sheet', 'create:brass_sheet', 'sinistergears:dusk_escapement']
        assert [s['ingredients'][1]['item'] for s in recipe['sequence']]==expected
        assert all(s['type']=='create:deploying' and s['ingredients'][0]['item']==interim
                   and s['results'][0]['item']==interim for s in recipe['sequence'])
        result,=recipe['results']
        assert result['item']==wand and result.get('chance',1)==1 and result.get('count',1)==1
    overrides = assets / prefix
    pages.update({p.relative_to(overrides).as_posix(): read(p) for p in overrides.rglob('*.json')})
    counts = Counter(n.split('/')[0] for n in pages)
    assert counts['categories'] == 6 and counts['entries'] == 36
    assert sum(len(v.get('pages', [])) for v in pages.values()) == 169
    staff=pages['entries/magic/escapement_wand.json']
    assert staff['name']==lang['item.sinistergears.escapement_wand']=='特斯拉法杖'
    assert '齿轮系仆从' in pages['categories/court.json']['description']
    for focus in ('corvid_focus','flywheel_focus','polarity_focus','regent_focus','castle_focus','guard_focus'):
        spell=pages[f'entries/magic/{focus}.json']['pages']
        assert '齿轮系' in spell[0]['text']
        assert any('$(l:sinistergears:magic/escapement_wand)' in page.get('text','') for page in spell)
        assert f'$(l:sinistergears:magic/{focus})' in staff['pages'][1]['text']
    edict=pages['entries/magic/regent_focus.json']['pages']
    assert '45 格' in edict[0]['text'] and '24 格' in pages['entries/magic/castle_focus.json']['pages'][0]['text']
    assert edict[1]['text'].index('战车')<edict[1]['text'].index('主教')
    wand_page=staff['pages'][0]
    assert wand_page['type']=='patchouli:spotlight' and wand_page['item']==wand and 'recipe' not in wand_page
    assert '黑暗魔杖' in wand_page['text'] and '机械手' in wand_page['text']
    blob = json.dumps(pages, ensure_ascii=False)
    for link in re.findall(r'\$\(l:sinistergears:([^)]+)\)', blob):
        assert f'entries/{link}.json' in pages, link
    for slug,kind,cost in [('reliquary','forge',40),('soul_lathe','forge',60),('soulbound_deployer','animation',120)]:
        recipe = read(assets / f'data/sinistergears/recipes/{slug}.json')
        assert (recipe['type'],recipe['craftType'],recipe['soulCost']) == ('goety:ritual',kind,cost)
        assert recipe['result']['item'] == 'sinistergears:' + slug
    for ref in ['sinistergears:reliquary','sinistergears:soul_lathe','sinistergears:soulbound_deployer','goetypunk_servants:haunted_crank']:
        assert any(p.get('recipe') == ref and p['type'] == 'sinistergears:altar'
                   for doc in pages.values() for p in doc.get('pages', [])), ref
    return blob

def verify(scripture=None,release=False):
    idx=read(PACK/'src/modrinth.index.json')
    names=' '.join(s['path'] for s in idx['files']).lower()
    assert not re.search('biomes-weve-gone|trees-youll-grow|corgilib|terrablender|badoptimizations|bclib|forgeconfigapiport',names)
    assert 'ftb-quests-forge-2001.' in names and 'geckolib' in names
    assert b'soundCategory_master:1.0' in (OVERRIDES/'options.txt').read_bytes().splitlines()
    raw=read(QUESTS/'data.snbt')
    assert raw['version']==13 and raw['default_consume_items'] is False
    groups=[g['id'] for g in read(QUESTS/'chapter_groups.snbt')['chapter_groups']]
    ids=groups.copy()
    allq={}; chapters={}; links=[]; words=[check_ledger()]; sizes=[]; refs=[]
    local_usfm=ROOT/'.plain-work/cmn-cu89s_usfm.zip'
    if scripture is None and local_usfm.is_file():scripture=local_usfm
    bible=verses(scripture) if scripture else None
    for ordinal,p in enumerate(sorted((QUESTS/'chapters').glob('*.snbt'))):
        data=read(p)
        assert data['order_index']==ordinal and p.stem==data['filename']
        if ordinal == 2:
            scripture_heading = ' '.join(data['subtitle'])
        assert data['group'] in groups
        ids.append(data['id'])
        coords=set()
        sizes.append(len(data['quests']))
        for link in data.get('quest_links',[]):
            ids.append(link['id'])
            links.append(link['linked_quest'])
        for q in data['quests']:
            key=q['id']
            ids.append(key)
            chapters[key]=ordinal
            allq[key]=q
            xy=(q['x'],q['y'])
            assert xy not in coords,(p,xy)
            coords.add(xy)
            assert q['description'] and len(q['tasks'])==1 and len(q['rewards'])==1
            for entry in q['tasks']+q['rewards']:
                ids.append(entry['id'])
            t=q['tasks'][0]
            keyname={'advancement':'advancement','item':'item','kill':'entity'}[t['type']]
            assert re.fullmatch('[a-z0-9_.-]+:[a-z0-9_/.-]+',t[keyname])
            assert not t.get('consume_items',False)
            if ordinal==2:
                matched=re.fullmatch(r'《([\u3400-\u9fff]+ [1-9][0-9]*:[1-9][0-9]*)》',q['subtitle'])
                assert matched,(q['title'],q['subtitle'])
                ref=matched[1]
                assert len(q['description'])==1
                excerpt=q['description'][0]
                assert isinstance(excerpt,str) and excerpt.strip(),(q['title'],ref)
                if bible is not None:
                    assert ref in bible and excerpt in bible[ref],(q['title'],ref,excerpt)
                refs.append(ref)
            else:words.extend(q['description'])
    assert len(ids)==len(set(ids)) and all(re.fullmatch('[1-7][A-F0-9]{15}',i) for i in ids)
    assert all(t in allq for t in links)
    assert sizes[:3]==[22,24,24] and len(sizes)==12 and sum(sizes)==157
    assert len(refs)==len(set(refs))==24
    cited_books = {ref.split()[0] for ref in refs}
    if '《圣经·启示录》' in scripture_heading:
        assert cited_books == {'启示录'}
    else:
        assert len(cited_books) == 13
    seen=set()
    def visit(k,path):
        if k in seen:return
        assert k not in path,('loop',path)
        q=allq[k]
        deps=q.get('dependencies',[])
        assert len(set(deps))==len(deps)
        for parent in deps:
            assert parent in allq and (chapters[k]==chapters[parent] or (chapters[k] in (1,2) and chapters[parent]==chapters[k]-1))
            visit(parent,path+[k])
        seen.add(k)
    for k in allq:visit(k,[])
    for ch in [1,2]:
        gates=[q for key,q in allq.items() if chapters[key]==ch and any(chapters[dep]!=ch for dep in q.get('dependencies',[]))]
        assert len(gates)==1
        if ch==2:assert gates[0]['min_required_dependencies']==1
        assert len(gates[0]['dependencies'])==ch
    for f in (OVERRIDES/'kubejs/assets').rglob('*.json'):
        if 'zh_cn' in f.as_posix():
            words.append(json.dumps(read(f),ensure_ascii=False))
    for banned in ('首先','其次','最后','总之','综上所述'):
        assert all(banned not in text for text in words),banned
    print('quest checks',sizes,'nodes',len(seen),'references',len(refs),'checked USFM',bool(bible))
    if release:
        ver=idx['versionId']
        assert ver==idx['versionNumber'] and idx['summary'].startswith(idx['name']+' '+ver+' ')
        pack=ROOT/'dist/goetypunk'/f'诡厄朋克-{ver}-goetypunk.mrpack'
        assert filecmp.cmp(pack,pack.with_suffix('.zip'),shallow=False), 'ZIP 与 MRPACK 必须内容一致'
        with ZipFile(pack) as z:
            assert not z.testzip()
            assert 'modrinth.index.json' in z.namelist() and 'modpack.mrpack' not in z.namelist()
            assert json.loads(z.read('modrinth.index.json'))==idx
            paths=[p for p in (PACK/'src').rglob('*') if p.is_file()]
            assert set(z.namelist())=={p.relative_to(PACK/'src').as_posix() for p in paths}
            for p in paths:assert z.read(p.relative_to(PACK/'src').as_posix())==p.read_bytes(),p
            assert not any('gptest' in n or 'sgtest' in n or n.lower().endswith(('.exe','.msi','.mrpack')) for n in z.namelist())
            print('release',ver,len(paths),hashlib.sha256(pack.read_bytes()).hexdigest())

if __name__=='__main__':
    args=argparse.ArgumentParser()
    args.add_argument('--usfm',type=Path,help='cmn-cu89s_usfm.zip from eBible.org')
    args.add_argument('--release',action='store_true')
    ns=args.parse_args()
    verify(ns.usfm,ns.release)
