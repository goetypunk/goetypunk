"""Build the original workshop block art. Run with Python 3.9+, no dependencies.

Each glyph below represents a single texel. Java block UVs and the embedded
Blockbench sources are generated together to keep the editable models in sync.
"""
import base64
import json
import struct
import uuid
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'src/main/resources/assets/sinistergears'
TEX = ASSETS / 'textures/block'
BB = ROOT / 'artwork'
SIDES = ('north', 'east', 'south', 'west')
FACES = (*SIDES, 'up', 'down')
PREFIX = 'sinistergears:block/'


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2, ensure_ascii=False) + '\n', encoding='utf-8')


def ramp(keys, colors):
    values = colors.split()
    assert len(values) == len(keys)
    return dict(zip(keys, values))


METAL = {
    **ramp('01234567', '13101c 211e2e 332e42 464057 5c546e 7b7287 a094ab c2b8c2'),
    **ramp('abcdefg', '462130 74362d a05a35 cb8143 e8ab54 ffd778 fff0b5'),
    **ramp('hijklm', '473236 75564c a27f63 cfad80 ebd29b fff7d3'),
    **ramp('nopqrs', '2e1945 45235b 6b3680 9254a5 bb78d9 e2ace7'),
}
FIRE = ramp('tuvwxyz', '15323f 0e5967 0c858c 22bdb6 60f1d7 b7ffed eefffb')
EMBER = ramp('tuvwxyz', '171628 282040 45295c 64417d 935ca9 b875c8 e19ce3')


def blank():
    return [list('1' * 16) for _ in range(16)]


def stamp(canvas, x, y, text, mirror=False):
    rows = text.split()
    for i, row in enumerate(rows):
        if mirror:
            row += row[::-1]
        assert len(row) == len(rows[0]) * (2 if mirror else 1), row
        assert x + len(row) <= 16 and y + i < 16, row
        canvas[y + i][x:x + len(row)] = list(row)


def chunk(key, payload):
    return (struct.pack('>I', len(payload)) + key + payload +
            struct.pack('>I', zlib.crc32(key + payload)))


def texture(name, frames, lit=False, ticks=4):
    TEX.mkdir(parents=True, exist_ok=True)
    palette = {**METAL, **(FIRE if lit else EMBER)}
    raw = b''.join(b'\0' + bytes.fromhex(''.join(palette[c] for c in row))
                   for frame in frames for row in frame)
    ihdr = struct.pack('>2I5B', 16, len(frames) * 16, 8, 2, 0, 0, 0)
    (TEX / (name + '.png')).write_bytes(
        b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', ihdr) +
        chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))
    if len(frames) > 1:
        write(TEX / (name + '.png.mcmeta'), {'animation': {'frametime': ticks}})


def hardware():
    shell = blank()
    stamp(shell, 0, 0, """
        12433343
        2feeb110
        4d3cc231
        3ecb0432
        3bc0350e
        11243bd1
        12330e0p
        2012c0ox
        2012b0ox
        12330d0o
        11232bc1
        3bc0240c
        3ecb0332
        2c3bc221
        1eccb110
        11222232
    """, True)
    # Single bone-white needle through the central, violet seal.
    stamp(shell, 4, 5, """
        33c00c33
        1e0qq0e1
        d0plzlp0
        c0ojyjo0
        1c0pp0c1
        22b00b22
    """)
    texture('hexed_casing', [shell])

    parts = blank()
    stamp(parts, 0, 0, """edcedffeddddeffe bccbabccbcbccbab 0aa00a00aa0aa0a0""")
    stamp(parts, 0, 3, """3443344343344334 2112211221122112 1000110011100111""")
    stamp(parts, 0, 6, """efdd c3eb daab 2221""")     # corner feet
    stamp(parts, 4, 6, """fge edc bba""")             # column cuffs
    stamp(parts, 7, 6, """ec ed db db cb bc""")       # fluted brass
    stamp(parts, 9, 6, """mlk klj kji jii""")        # ivory
    stamp(parts, 12, 6, """343 454 232""")            # iron
    stamp(parts, 0, 10, """ffed ecdb dbbb baab""")   # brass cap
    stamp(parts, 4, 10, """fdd ecb dcb""")
    stamp(parts, 7, 12, """mlk lkj kjj""")
    stamp(parts, 10, 10, """334333 343233 232332 221222 112221 221111""")
    stamp(parts, 0, 14, """3533343 1222221""")
    texture('foundry_hardware', [parts])


def lathe_art(lit, frame):
    face = blank()
    # Bearing seats, an engraved eyelid and two narrow channels for the soul flow.
    stamp(face, 0, 0, """
        2122cddc2212
        30ad0uu0da03
        dce0w00v0ecd
        30txyz0zyxt0
        ccd0v00v0dcc
        20ac0uu0ca02
        1222abba2221
    """)
    if not lit:
        stamp(face, 3, 2, """0uvvu0 vw00wv 0uuuu0""")
    else:
        # The slit glances from side to side every two seconds.
        pupil = (4, 4, 4, 3, 3, 4, 4, 5, 5, 4)[frame]
        for y, pattern in enumerate(['wxxw', 'vwxyyxwv', 'vxxv']):
            stamp(face, 4 if y != 1 else 2, 2 + y, pattern)
            stamp(face, 1 + pupil, 2 + y, ['00', 'z0', '00'][y])
    stamp(face, 0, 7, """
        3434554433455434
        21b0a0a00a0a0b12
        12d0d0d00d0d0d21
        0111111001111110
        4ddc34211243cdd4
        1cca0bxwwxb0acc1
        1122100110012211
        3333333443333333
        1001011001101001
    """)
    if lit:
        stamp(face, 6, 12, ('xvwv', 'wxvw', 'vwxv', 'vvwx', 'vvvw')[frame % 5])
    return face


def crown_art(lit, frame):
    top = blank()
    stamp(top, 0, 0, """
        12233cc3
        2ed3c0ef
        2dbb0d11
        33b0f03w
        2c0f0w23
        c0d0w3e1
        d6102d1t
        3e0w31tw
        3e0311tw
        d61w2c1t
        c0d3w3c1
        2c0e0313
        33b0ew31
        2dbb0d11
        2ed3c0ed
        12233cc3
    """, True)
    # A broken ring of painted inlays underneath the rotating brass plates.
    if lit:
        for i, (x, y) in enumerate([(7, 3), (11, 5), (12, 8), (11, 10), (8, 12),
                                     (5, 11), (3, 7), (4, 5)]):
            top[y][x] = 'vwxyxwvv'[(i - frame) % 8]
    return top


def spindle_art(lit, frame):
    art = blank()
    stamp(art, 0, 0, """
        eecdwxddee
        da01ww10ac
        c0xx002w0c
        d1x1cc1w1e
        wx0d22d00w
        w00d22d0ww
        e1w1dc1x1d
        c0w200xx0e
        c001ww100c
        edddwwedde
    """)
    stamp(art, 0, 10, """cddbaabedc bca0000acb""")
    stamp(art, 10, 0, """vyxwwv wzyxwu uvwvut""")
    stamp(art, 10, 3, """
        uvwxvu
        vwxyxw
        wxyzxx
        vxxyyw
        uvwxwv
        tuvvut
    """)
    stamp(art, 10, 9, """yzx xwv""")
    stamp(art, 10, 11, """yxx zyw xwv""")
    stamp(art, 0, 12, """432 321""")
    if lit:
        x = (1, 2, 3, 4, 4, 3, 2, 1)[frame]
        stamp(art, 10 + x, 1, 'z')
        stamp(art, 10, 9, ('yzx', 'zyy', 'zyx', 'yxx', 'xxw', 'xxw', 'yyx', 'yyx')[frame])
        for i, (u, v) in enumerate([(4, 1), (7, 2), (8, 5), (7, 7),
                                    (5, 8), (2, 7), (1, 4), (2, 2)]):
            art[v][u] = 'xyyxwvvw'[(i + frame) % 8]
    return art


def vessel_art(lit, frame):
    art = blank()
    stamp(art, 0, 0, """
        1atttttta1
        btvuuuuutb
        duuvvvvuuc
        1wvuuuuuv1
        cvuuuuuutd
        1vuuuuuuu1
        duvvwvvvud
        bvwvwwvwvb
        a0uuuvv00a
    """)
    if lit:
        for x, y in [(2, 2), (7, 5), (8, 3), (3, 0), (6, 1), (4, 7)]:
            art[1 + (y - frame) % 7][x] = 'w' if x % 2 else 'u'
        lift = (0, 0, 1, 1, 1, 0, 0)[frame]
        stamp(art, 2, 2 - lift, """uyzzyu yzyyyy xtxxtx xtwwtx uxvvxu""")
        stamp(art, 10, 5, """fwd dxc bab""")
    else:
        stamp(art, 1, 1, """
            21tttt12
            32ttuutt
            4utttutt
            32ttttut
            32uttuuu
            3vwuvuvv
            vwxwwxwv
        """)
    stamp(art, 10, 0, """ddd eff b3c ccb 0ab""")
    if not lit:
        stamp(art, 10, 5, """frd dpc bab""")
    stamp(art, 13, 0, """fdb dcb eca daa cba eca dba""")
    stamp(art, 0, 9, """
        34433344333443
        21cdbaaaabdc12
        cffd3xwwx3dffc
        0aa0b1001b0aa0
        efdbaccccabdfe
        cabdffdeffdbac
        11121100112111
    """)
    return art


def lid_art():
    art = blank()
    stamp(art, 0, 0, """
        2cab3dd
        cea3de0
        ba2de0a
        b3de0cc
        3de0cde
        de0cdf0
        d0ace02
        d0acd02
        de0cde0
        3de0cdc
        b3dd0cc
        ba2cd0a
        cca3cc0
        2cab3cc
    """, True)
    stamp(art, 3, 3, """
        ccdeedcc
        c42ee24c
        d1d00d1d
        f0cggc0f
        e0ceec0e
        c1c00c1c
        b22cc22b
        bbccccbb
    """)
    stamp(art, 0, 14, """3433effe3343 101bddddb101""")
    return art


def paint():
    hardware()
    texture('reliquary_lid', [lid_art()])
    for name, art, count, ticks in [
            ('lathe_iris', lathe_art, 10, 5), ('lathe_crown', crown_art, 8, 3),
            ('soul_spindle', spindle_art, 8, 4), ('soul_glass', vessel_art, 7, 5)]:
        texture(name, [art(False, 0)])
        texture(name + '_lit', [art(True, t) for t in range(count)], True, ticks)


def patch(tex, u, v, width, height, light=0):
    assert 0 <= u < u + width <= 16 and 0 <= v < v + height <= 16
    face = {'texture': '#' + tex, 'uv': [u, v, u + width, v + height]}
    if light:
        face['forge_data'] = {'block_light': light, 'ambient_occlusion': False}
    return face


def metal(u, v, width, height):
    return patch('metal', u, v, width, height)


IRON = metal(10, 10, 6, 6)
BRASS = metal(0, 10, 4, 4)
IVORY = metal(7, 12, 3, 3)
CUFF = metal(4, 6, 3, 3)


def cube(name, a, b, side, top=None, bottom=None, angle=0, **changes):
    faces = {k: side for k in SIDES}
    faces.update(up=top, down=bottom, **changes)
    result = {'name': name, 'from': list(a), 'to': list(b),
              'faces': {k: v for k, v in faces.items() if v is not None}}
    if angle:
        result['rotation'] = {'axis': 'y', 'angle': angle, 'origin': [8, 8, 8]}
    return result


def four(name, a, b, *args, **kwargs):
    """Repeat a cuboid around the centre, rotating side assignments as well."""
    for i in range(4):
        part = cube(name + ' ' + str(i + 1), a, b, *args, **kwargs)
        part['faces'] = {(SIDES[(SIDES.index(k) + i) % 4] if k in SIDES else k): v
                         for k, v in part['faces'].items()}
        yield part
        a, b = (16 - b[2], a[1], a[0]), (16 - a[2], b[1], b[0])


def lathe(lit):
    glow = 14 if lit else 0
    body = [
        *four('Socket', (0.5, 0.5, 0.5), (10, 4, 6),
              None, IRON, IRON, north=patch('iris', 0, 7, 10, 4),
              west=patch('iris', 10, 7, 6, 4), south=metal(0, 3, 10, 3)),
        *four('Anvil', (0, 0, 0), (4, 3.5, 4), metal(0, 6, 4, 4), BRASS, IRON),
        cube('The watcher', (2, 4, 2), (14, 10.25, 14),
             patch('iris', 0, 0, 12, 7, glow), None, IRON),
        *four('Brass piston', (1, 4, 1), (3, 10.25, 3), metal(7, 6, 2, 6)),
        *four('Boot', (0.5, 4, 0.5), (3.5, 5.5, 3.5), CUFF, BRASS, IRON),
        *four('Collar', (0.5, 8.75, 0.5), (3.5, 10.25, 3.5), CUFF, None, IRON),
        cube('Rune table', (0, 10.25, 0), (16, 12, 16),
             patch('iris', 0, 11, 16, 3), patch('crown', 0, 0, 16, 16), IRON),
        *four('Fang socket', (1, 12, 1), (3.75, 13, 3.75), metal(12, 6, 3, 3), IRON),
        *four('Ossuary tooth', (1.25, 13, 1.25), (3.25, 15.25, 3.25),
              metal(9, 6, 3, 4), IVORY),
        *four('Ossuary tip', (2.25, 15.25, 2.25), (4.5, 16, 4.5),
              metal(9, 6, 3, 1), IVORY, IVORY)
    ]
    spin = [
        cube('Runic flywheel', (4, 12, 4), (12, 13, 12),
             patch('spindle', 0, 10, 10, 2), patch('spindle', 0, 0, 10, 10, glow),
             angle=45),
        cube('Prism', (5.625, 13, 5.625), (10.375, 15, 10.375), patch('spindle', 10, 0, 6, 3, glow),
             patch('spindle', 10, 3, 6, 6, glow)),
        cube('Keystone', (6.5, 15, 6.5), (9.5, 16, 9.5),
             patch('spindle', 10, 9, 3, 2, glow), patch('spindle', 10, 11, 3, 3, glow),
             angle=45),
    ]
    return body, spin


def reliquary(lit):
    glass = patch('glass', 0, 0, 10, 9, 15 if lit else 0)
    return [
        cube('Plinth', (1, 0, 1), (15, 3, 15), patch('glass', 0, 9, 14, 4),
             IRON, patch('lid', 0, 0, 14, 14)),
        cube('Bottle seat', (2, 3, 2), (14, 4, 14), metal(2, 0, 12, 2), BRASS),
        cube('Bottled souls', (3, 4, 3), (13, 12, 13), glass),
        *four('Tie rod', (1.5, 3, 1.5), (3.5, 12, 3.5), patch('glass', 13, 0, 3, 7)),
        *four('Rune bolt', (1, 5.5, 1), (4, 8.5, 4), patch('glass', 10, 5, 3, 3),
              BRASS, IRON),
        *four('Capitals', (1, 10, 1), (4, 12, 4), patch('glass', 10, 0, 3, 3),
              None, IRON),
        cube('Seal', (1, 12, 1), (15, 14, 15), patch('glass', 0, 13, 14, 3),
             patch('lid', 0, 0, 14, 14), IRON),
        cube('Lid', (2, 14, 2), (14, 15, 14), patch('lid', 0, 14, 12, 2),
             patch('lid', 1, 1, 12, 12)),
        cube('Keyway', (4, 15, 4), (12, 16, 12), metal(0, 0, 8, 3),
             patch('lid', 3, 3, 8, 8), angle=45),
    ]


def casing():
    panel = patch('casing', 0, 0, 16, 16)
    element = cube('Hex plate', (0, 0, 0), (16, 16, 16), panel, panel, panel)
    element['faces'] = {k: dict(v, cullface=k) for k, v in element['faces'].items()}
    return [element]


def model(name, elements, textures, particle, project=False):
    obj = {'parent': 'minecraft:block/block', 'textures': {'particle': PREFIX + textures[particle]},
           'elements': elements}
    for part in elements:
        assert all(0 <= a < b <= 16 for a, b in zip(part['from'], part['to']))
        for face in part['faces'].values():
            key = face['texture'][1:]
            obj['textures'][key] = PREFIX + textures[key]
    write(ASSETS / 'models/block' / (name + '.json'), obj)
    if project:
        blockbench(name, obj)


def blockbench(name, obj):
    def uid(label):
        return str(uuid.uuid5(uuid.NAMESPACE_URL, 'sinistergears/' + name + '/' + label))

    project = {'meta': {'format_version': '4.10', 'model_format': 'java_block', 'box_uv': False},
               'name': name, 'parent': obj['parent'], 'ambientocclusion': True,
               'resolution': {'width': 16, 'height': 16}, 'elements': [], 'outliner': [],
               'textures': []}
    texture_ids = {}
    for key, resource in obj['textures'].items():
        if key == 'particle':
            continue
        file = resource.split('/')[-1] + '.png'
        png = (TEX / file).read_bytes()
        meta = TEX / (file + '.mcmeta')
        ticks = json.loads(meta.read_text())['animation']['frametime'] if meta.exists() else 1
        texture_ids[key] = len(project['textures'])
        project['textures'].append({
            'name': file, 'id': key, 'uuid': uid(file), 'folder': 'block',
            'namespace': 'sinistergears', 'visible': True, 'internal': True, 'saved': True,
            'width': 16, 'height': struct.unpack('>I', png[20:24])[0],
            'uv_width': 16, 'uv_height': 16, 'frame_time': ticks,
            'particle': resource == obj['textures']['particle'],
            'source': 'data:image/png;base64,' + base64.b64encode(png).decode('ascii')})
    groups = {}
    for part in obj['elements']:
        label = part['name']
        angle = part.get('rotation', {}).get('angle', 0)
        group = ('Spindle' if label in ('Runic flywheel', 'Prism', 'Keystone') else
                 'Supports' if label[-1].isdigit() else 'Case')
        if name.startswith('soul_engine') and '/' in label:
            group=label.split('/',1)[0]
        record = {'uuid': uid(label), 'name': label, 'type': 'cube', 'box_uv': False,
                  'autouv': 0, 'origin': [8, 8, 8], 'from': part['from'], 'to': part['to'],
                  'rotation': [0, angle, 0], 'faces': {}}
        for direction in FACES:
            face = part['faces'].get(direction)
            if face is None:
                record['faces'][direction] = {'texture': None, 'uv': [0, 0, 0, 0]}
                continue
            dest = {'texture': texture_ids[face['texture'][1:]], 'uv': face['uv']}
            if 'cullface' in face:
                dest['cullface'] = face['cullface']
            record['faces'][direction] = dest
        project['elements'].append(record)
        groups.setdefault(group, []).append(uid(label))
    for i, (key, members) in enumerate(groups.items()):
        project['outliner'].append({'uuid': uid('group_' + key), 'name': key, 'origin': [8, 8, 8],
                                    'color': i + 1, 'children': members, 'isOpen': False})
    write(BB / (name.replace('_whole', '') + '.bbmodel'), project)


def build():
    paint()
    model('hexed_casing', casing(), {'casing': 'hexed_casing'}, 'casing', True)
    for lit in (False, True):
        suffix = '_lit' if lit else ''
        textures = {'metal': 'foundry_hardware', 'spindle': 'soul_spindle' + suffix,
                    'iris': 'lathe_iris' + suffix, 'crown': 'lathe_crown' + suffix,
                    'glass': 'soul_glass' + suffix, 'lid': 'reliquary_lid'}
        body, spin = lathe(lit)
        model('soul_lathe' + suffix, body, textures, 'crown')
        model('lathe_crystal' + ('' if lit else '_off'), spin, textures, 'spindle')
        model('soul_lathe_whole' + suffix, body + spin, textures, 'crown', True)
        model('reliquary' + suffix, reliquary(lit), textures, 'lid', True)
    for name in ('hexed_casing', 'soul_lathe', 'reliquary'):
        base = PREFIX + name
        variants = ({'': {'model': base}} if name == 'hexed_casing' else
                    {'lit=false': {'model': base}, 'lit=true': {'model': base + '_lit'}})
        write(ASSETS / 'blockstates' / (name + '.json'), {'variants': variants})
        item = base + ('_whole_lit' if name == 'soul_lathe' else '_lit' if name == 'reliquary' else '')
        write(ASSETS / 'models/item' / (name + '.json'), {'parent': item})


if __name__ == '__main__':
    build()
