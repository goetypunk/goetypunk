"""Export Chinese copy from a released MRPACK without modifying the pack.

Use the 0.2.0 reader as the UI and stable review-number map. Translation
keys added since that release get new numbers after its final L record.
Only IDs, source locations and section labels are retained from the template.
"""
import argparse
from collections import Counter
import io
import json
from pathlib import Path
import re
import tomllib
from zipfile import ZipFile


ROOT = Path(__file__).resolve().parents[2]
DIST = ROOT / 'dist/goetypunk'
TEMPLATE = DIST / '诡厄朋克-0.2.0-文案审阅.html'
MARKER = 'const sections='
QUESTS = 'overrides/config/ftbquests/quests/'
ASSETS = 'overrides/kubejs/assets/'
JARS = ('goetypunk_jei_fix', 'goetypunk_servants', 'sinistergears')
SHAPES = {'hexagon': '主干', 'circle': '分支', 'diamond': '结局'}
ILLUSTRATIONS = {
    'patchouli:crafting': '合成', 'patchouli:entity': '实体',
    'patchouli:image': '插图', 'patchouli:multiblock': '结构图',
    'patchouli:spotlight': '物品', 'patchouli:text': '文字',
    'goety:ritual': '仪式', 'sinistergears:altar': '祭坛',
}


def clean(text):
    """Show the visible label of each Patchouli link and keep paragraph breaks."""
    text = text.replace('$(br2)', '\n\n').replace('$(br)', '\n')
    return re.sub(r'\$\((?:l(?::[^)]*)?|bold)?\)', '', text)


def row(code, source, title='', body='', meta=''):
    if not any((title, body, meta)):
        raise ValueError(f'文案为空 {code} {source}')
    return dict(id=code, title=clean(title), meta=clean(meta), body=clean(body), source=source)


def read_assets(pack):
    books, lang, mods = {}, {}, {}

    def read_from(archive, name, path):
        if path.endswith('/lang/zh_cn.json'):
            lang.update(json.loads(archive.read(name)))
        elif '/patchouli_books/' in path and '/zh_cn/' in path and path.endswith('.json'):
            books[path] = json.loads(archive.read(name))

    # KubeJS replaces whole pages but only overrides individual translation keys.
    for mod in JARS:
        names = [n for n in pack.namelist()
                 if n.startswith('overrides/mods/' + mod + '-') and n.endswith('.jar')]
        if len(names) != 1:
            raise ValueError(f'预期有一个 {mod}，找到 {len(names)} 个')
        with ZipFile(io.BytesIO(pack.read(names[0]))) as jar:
            records = tomllib.loads(jar.read('META-INF/mods.toml').decode('utf-8-sig'))['mods']
            mods[mod] = next(m for m in records if m['modId'] == mod)
            for name in jar.namelist():
                if name.startswith('assets/' + mod + '/'):
                    read_from(jar, name, name)
    for name in pack.namelist():
        if name.startswith(ASSETS + 'sinistergears/') or name.startswith(ASSETS + 'goetypunk_servants/') \
                or name.startswith(ASSETS + 'goety/') or name.startswith(ASSETS + 'irons_spellbooks/'):
            read_from(pack, name, name.removeprefix('overrides/kubejs/'))
    water = ASSETS + 'dynamicwaters/lang/zh_cn.json'
    dynamic = json.loads(pack.read(water)) if water in pack.namelist() else {}
    return books, lang, mods, dynamic


def book_row(code, source, books, lang):
    if code == 'N00':
        name, subtitle, landing = (lang[key] for key in source.split(' / '))
        return row(code, source, name, landing, subtitle)
    path, sep, num = source.partition('  #')
    entry = books[path]
    if not sep:
        return row(code, source, '章首', entry['description'])
    page = entry['pages'][int(num) - 1]
    caption = '　'.join(page[k] for k in ('title', 'name') if page.get(k))
    body = page.get('text', '')
    if not caption and not body:
        caption = ILLUSTRATIONS[page['type']] + '图示'
    label = f'第 {num} 页' + ('　' + caption if caption else '')
    return row(code, source, entry['name'], body, label)


def language_row(code, key, lang):
    base, suffix = key.rsplit('.', 1)
    title = ''
    if '.ponder.' in key and suffix.startswith('text_'):
        title = lang.get(base + '.header', '')
    elif suffix.startswith('tip') or suffix == 'info' or suffix == 'desc':
        title = lang.get(base, '')
    return row(code, key, title, lang[key])


def new_translations(slots, lang):
    """Keep the original review IDs, including the three keys already shown in N00."""
    indexed = [r for s in slots for r in s['items'] if r['id'].startswith('L') or r['id'] == 'N00']
    existing = {key for r in indexed for key in r['source'].split(' / ')}
    last = max(int(r['id'][1:]) for r in indexed if r['id'].startswith('L'))
    groups = {'实体名称': [], '音效字幕': [], '其他译文': []}
    for key in sorted(lang.keys() - existing):
        if key.startswith('entity.'):
            title = '实体名称'
        elif key.startswith(('subtitle.', 'subtitles.')):
            title = '音效字幕'
        else:
            title = '其他译文'
        groups[title].append(key)
    for title, keys in groups.items():
        if keys:
            items = [language_row(f'L{i:03}', key, lang) for i, key in enumerate(keys, last + 1)]
            yield dict(part='新增译文', title=title, items=items)
            last += len(items)


def collect(pack, index, slots):
    groups = {r['id']: r['title'] for r in json.loads(
        pack.read(QUESTS + 'chapter_groups.snbt'))['chapter_groups']}
    chapters = {name: json.loads(pack.read(name)) for name in pack.namelist()
                if name.startswith(QUESTS + 'chapters/') and name.endswith('.snbt')}
    tasks = {(path, q['id']): q for path, c in chapters.items() for q in c['quests']}
    books, lang, mods, dynamic = read_assets(pack)
    sections = []
    for group in slots:
        part, title = group['part'], group['title']
        prefix = group['items'][0]['id'][0]
        if prefix == 'P':
            sections.extend(new_translations(slots, lang))
            if dynamic:
                water = [row(f'D{i:03}', key, body=value)
                         for i, (key, value) in enumerate(dynamic.items(), 1)]
                sections.append(dict(part='动态河流', title='河流、工具与指令提示', items=water))
        rows = []
        for slot in group['items']:
            code, source = slot['id'], slot['source']
            if prefix == 'Q':
                filename, sep, qid = source.partition(' #')
                ch = chapters[filename]
                title, part = ch['title'], groups[ch['group']]
                if not sep:
                    rec = row(code, source, '章首', '\n'.join(ch['subtitle']))
                else:
                    q = tasks.pop((filename, qid))
                    meta = '　'.join(filter(None, (SHAPES[q['shape']], q.get('subtitle'))))
                    rec = row(code, source, q['title'], '\n'.join(q['description']), meta)
            elif prefix in ('N', 'B', 'M'):
                rec = book_row(code, source, books, lang)
                if prefix == 'N':
                    part = lang['book.sinistergears.name']
                if '/categories/' in source:
                    title = clean(books[source]['name'])
                elif prefix == 'M':
                    title = rec['title']
            elif prefix == 'L':
                if source not in lang and source in {'gambit.sinistergears.signet_tip','gambit.sinistergears.signet_lost'}:
                    continue
                rec = language_row(code, source, lang)
            elif code == 'P01':
                rec = row(code, source, index['name'], index['summary'], '整合包摘要')
            elif prefix == 'P':
                mod = mods[source.split('/')[0]]
                rec = row(code, source, mod['displayName'], mod['description'].rstrip(), mod['version'])
            else:
                raise ValueError(f'未知原文位置 {code} {source}')
            rows.append(rec)
            if prefix == 'N' and '  #' in source:
                path, _, page = source.partition('  #')
                if not any(other['source'].startswith(path+'  #') and int(other['source'].split('  #')[1]) > int(page)
                           for other in group['items']):
                    for i in range(int(page) + 1, len(books[path]['pages']) + 1):
                        rows.append(book_row(f"{code.rsplit('-', 1)[0]}-{i:02}", f'{path}  #{i}', books, lang))
        if prefix == 'N' and any(r['source'].endswith('/entries/magic/polarity_focus.json  #1') for r in rows):
            # The original reader ends after Polarity. Follow the in-game order
            # for the remaining Gear foci and staff, keeping the old review IDs.
            extra = sorted((entry['sortnum'], name) for name, entry in books.items()
                           if '/entries/magic/' in name and entry.get('sortnum', 0) >= 3)
            for position, path in extra:
                for i in range(1, len(books[path]['pages']) + 1):
                    rows.append(book_row(f'N03-{position+1:02}-{i:02}', f'{path}  #{i}', books, lang))
        sections.append(dict(part=part, title=title, items=rows))

    # Refuse to silently omit new content if a future version needs a larger ID map.
    records = [r for s in sections for r in s['items']]
    if len(records) != len({r['id'] for r in records}) or tasks:
        raise ValueError(f'请核对审阅编号及未收录任务 {list(tasks)}')
    seen = {key for r in records if r['id'].startswith('L') or r['id'] == 'N00'
            for key in r['source'].split(' / ')}
    unmatched = set(lang) ^ seen
    pages = {f'{name}  #{i}' for name, book in books.items() if '/entries/' in name
             for i in range(1, len(book['pages']) + 1)}
    pages.update(name for name in books if '/categories/' in name)
    matched = {r['source'] for r in records if r['id'][0] in 'NBM' and r['id'] != 'N00'}
    if unmatched or pages != matched:
        raise ValueError(f'请核对语言键或页码 {sorted(unmatched | (pages ^ matched))}')
    return sections


def text_copy(sections, version, quests_only=False):
    title = '任务书全文' if quests_only else '文案全文'
    lines = [f'《诡厄朋克》{version} {title}', '']
    if not quests_only:
        extra = 'D 为动态河流，' if any(s['items'][0]['id'][0] == 'D' for s in sections) else ''
        lines.extend([
            f'Q 为任务书，N 为《夜班簿》，B 为《黑书》，M 为铁魔法手册，L 为语言表，{extra}P 为发布信息。',
            '编号、主干或分支标记、页码和图示说明供审阅定位。原文保留发布时的字词与标点，手册排版符已转为换行和可见文字。%s 等占位符由游戏替换。',
            '手册按整合包覆盖后的文本收录。语言表存档包含保留在模组内的旧提示和候选角色文本，游戏中未必显示。',
            ''
        ])
    part = None
    for s in sections:
        if quests_only and not s['items'][0]['id'].startswith('Q'):
            continue
        if s['part'] != part:
            part = s['part']
            lines.extend(['', part, '━' * 24])
        lines.extend(['', '【' + s['title'] + '】', ''])
        for rec in s['items']:
            if rec['id'][0] in 'LD':
                label = '〔' + rec['title'] + '〕' if rec['title'] else ''
                lines.append(rec['id'] + '　' + label + rec['body'])
            else:
                lines.append('　'.join(filter(None, (rec['id'], rec['title'], rec['meta']))))
                if rec['body']:
                    lines.append(rec['body'])
                lines.append('')
    return '\n'.join(lines).strip() + '\n'


def export(pack_path, output_dir):
    before, remainder = TEMPLATE.read_text('utf-8-sig').split(MARKER, 1)
    slots, end = json.JSONDecoder().raw_decode(remainder)
    with ZipFile(pack_path) as pack:
        index = json.loads(pack.read('modrinth.index.json'))
        version = index['versionId']
        if not re.fullmatch(r'\d+\.\d+\.\d+', version) or index['versionNumber'] != version:
            raise ValueError('请核对整合包清单版本号')
        sections = collect(pack, index, slots)
    data = json.dumps(sections, ensure_ascii=False, separators=(',', ':')).replace('<', r'\u003c')
    ui = before.replace('0.2.0', version) + MARKER + data + remainder[end:].replace('0.2.0', version)
    if f'goetypunk.{version}.copy-review.v1.' not in ui:
        raise ValueError('未找到当前版本的批注缓存前缀')
    output_dir.mkdir(parents=True, exist_ok=True)
    prefix = f'诡厄朋克-{version}-'
    reader = output_dir / (prefix + '文案审阅.html')
    if reader.resolve() == TEMPLATE.resolve():
        raise ValueError('请用 --output-dir 指定其他目录，以保留原始审阅模板')
    reader.write_text(ui, 'utf8')
    for only, name in [(True, '任务书全文.txt'), (False, '文案全文.txt')]:
        (output_dir / (prefix + name)).write_text(text_copy(sections, version, only), 'utf-8-sig')
    print(reader, len(sections), 'sections', dict(Counter(r['id'][0] for s in sections for r in s['items'])))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description='从已打包的诡厄朋克 MRPACK 导出离线文案审阅页和两份纯文本。')
    parser.add_argument('--pack', type=Path, help='默认按源码版本号选择 dist/goetypunk 下的 MRPACK')
    parser.add_argument('--output-dir', type=Path, default=DIST)
    args = parser.parse_args()
    if args.pack is None:
        current = json.loads((ROOT / 'goetypunk/src/modrinth.index.json').read_bytes())['versionId']
        args.pack = DIST / f'诡厄朋克-{current}-goetypunk.mrpack'
    export(args.pack, args.output_dir)
