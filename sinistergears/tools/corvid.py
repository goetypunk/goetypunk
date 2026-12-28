"""Bake the wind-up bird's Java definition, UV atlas and editable Blockbench model.

Coordinates are in Java model pixels (positive Y down and negative Z forward).
Only Python 3.9+ is needed.
"""
import base64
import json
import math
from pathlib import Path
import struct
import uuid
import zlib

root = Path(__file__).resolve().parents[1]
size = 128
atlas = [[' '] * size for _ in range(size)]
parts = {}
materials = {}
palette = dict(zip("01234567abcdefghijklmnopqrstuvwxy", """
    100e18 1d192d 2e2843 423b5c 5d5578 81759a a79dbc d9cccd
    462130 74362d a05a35 cb8143 e8ab54 ffd778 fff0b5
    473236 75564c a27f63 cfad80 ebd29b fff7d3
    2e1945 45235b 6b3680 9254a5 bb78d9 e2ace7
    15323f 0e5967 0c858c 22bdb6 60f1d7 caffee""".split()))
palette[' '] = '00000000'
ramps = {
    'brass': 'bcdef', 'bone': 'ijklm', 'ink': '01123', 'iron': '12345',
    'plum': '1nopq', 'fire': 'uvwxy', 'gold': 'cdefg', 'steel': '00112',
}


def joint(name, parent='body', pivot=(0, 0, 0), rotation=(0, 0, 0)):
    parts[name] = dict(parent=parent, pivot=pivot, rotation=rotation, boxes=[])
    return name


def box(part, mat, position, dims, detail='', flip=False):
    key = (mat, dims, detail)
    materials.setdefault(key, None)
    x, y, z = position
    parts[part]['boxes'].append((key, (-x - dims[0] if flip else x, y, z), flip))


def shape():
    body = joint('body', None, (0, 17, 0))
    box(body, 'ink', (-3, -3, -4), (6, 6, 8), 'breast')
    box(body, 'plum', (-2.5, -3.65, -4.6), (5, 4, 4))
    box(body, 'brass', (-2.5, -1.4, -5.05), (5, 4, 1), 'torc')
    box(joint('ruby'), 'fire', (-0.5, -0.5, -5.18), (1, 2, 1))
    box(body, 'brass', (-1.5, -3.55, 0.65), (3, 1, 3))
    box(body, 'plum', (-2.5, -2.35, 3.55), (5, 4, 2), 'scarf')
    tail = joint('tail', pivot=(0, -0.6, 4), rotation=(-12, 0, 0))
    box(tail, 'ink', (-1, 0, 0), (2, 1, 8), 'tail')
    key = joint('key', pivot=(0, -3.6, 2.1))
    box(key, 'brass', (-0.5, -5.2, -0.52), (1, 6, 1))
    for y in (-5.8, -3.2):
        box(key, 'gold', (-2.5, y, -0.5), (5, 1, 1))

    head = joint('head', pivot=(0, -3, -3.4))
    box(head, 'ink', (-3.5, -5, -4), (7, 6, 6), 'skull')
    box(head, 'plum', (-1, -5.55, -0.5), (2, 1, 4))
    box(head, 'brass', (-1.5, -1.95, -6.8), (3, 2, 3), 'bill')
    box(head, 'bone', (-1, -1.95, -7.8), (2, 2, 1))
    box(head, 'ink', (-1, -0.2, -6.65), (2, 1, 3))
    box(head, 'brass', (-0.5, -0.1, -7.7), (1, 1, 1))
    eye = joint('eyes', 'head')
    for name, sign in [('left', 1), ('right', -1)]:
        def side(part, mat, pos, dims, detail=''):
            box(part, mat, pos, dims, detail, sign < 0)
        side(key, 'brass', (2.49, -5.4, -0.53), (1, 3, 1))
        side(tail, 'plum', (1, -0.1, 0), (2, 1, 6), 'tail')
        side(head, 'ink', (1.4, -5.4, -1), (2, 1, 4))
        side(head, 'brass', (2.9, -4.4, -3.9), (1, 4, 4), 'goggle')
        side(eye, 'fire', (3.1, -3.4, -2.9), (1, 2, 2), 'lens')
        side(eye, 'fire', (1.5, -3.15, -4.18), (2, 1, 1))
        brow = joint(name+'Brow', head, (sign*1.2, -3.25, -4.05), (0, 0, -17*sign))
        side(brow, 'bone', (0, -0.95, -0.46), (3, 1, 2))
        leg = joint(name+'Leg', pivot=(sign*1.5, 2.4, 0.35))
        side(leg, 'iron', (-1, 0, -1), (2, 2, 2))
        side(leg, 'brass', (-0.5, 1.8, -0.5), (1, 2, 1))
        side(leg, 'gold', (-1, 3.6, -1.95), (2, 1, 3), 'claws')
        side(leg, 'bone', (-0.92, 4.03, -2.4), (1, 1, 1))
        wing = joint(name+'Wing', pivot=(sign*2.85, -1.5, -0.9), rotation=(8, -6*sign, -24*sign))
        side(wing, 'ink', (-0.1, -1, -1.5), (5, 2, 6), 'wing')
        side(wing, 'brass', (0.35, -1.5, -1.85), (3, 3, 3), 'axle')
        side(wing, 'brass', (3.2, -1.25, -1.68), (3, 1, 2))
        side(wing, 'plum', (1.7, -0.75, 3.8), (3, 1, 3))
        fan = joint(name+'Fan', wing, (sign*5, 0, -0.7), (0, -8*sign, 12*sign))
        side(fan, 'brass', (-0.1, -1.12, -1.18), (2, 2, 3), 'knuckle')
        for i, length in enumerate((10, 9, 7, 5)):
            feather = joint(name+'Feather'+str(i), fan, (0, 0.17*i, i*1.68), (0, -i*4*sign, 0))
            side(feather, 'ink' if i % 2 else 'plum', (-0.15, -0.58, -0.95), (length, 1, 2), 'quill')


def rects(u, v, w, h, d):
    yield 'top', u+d, v, w, d
    yield 'bottom', u+d+w, v, w, d
    yield 'left', u, v+d, d, h
    yield 'front', u+d, v+d, w, h
    yield 'right', u+d+w, v+d, d, h
    yield 'back', u+2*d+w, v+d, w, h


def paint(mat, part, face, w, h):
    ramp = ramps[mat]
    def shade(x, y):
        i = 2 + int(y == 0) - int(y == h-1) - int(face == 'bottom') + int(face == 'top')
        i += ((x * 77 + y * 39 + x * y * 3) % 17) // 6 - 1
        return ramp[min(4, max(0, i))]
    out = [''.join(shade(x, y) for x in range(w)) for y in range(h)]
    if mat == 'fire' and face == 'front':
        if w == 2 and h == 1: return ['yx']
        if w == 1 and h == 2: return ['y', 'w']
    if part == 'skull':
        if face == 'front': return ['2345432','1d232d1','002g200','001d100','2121212','01non10']
        if face == 'top': return ['3234323','2234322','1233321','2123212','1213121','1021201']
        if face == 'back': return ['1223221','2123212','1312131','0102010','1n101n1','0101010']
    if part == 'goggle' and face in ('left', 'right'): return ['2ef2','e11d','d01c','1cb1']
    if part == 'lens' and face in ('left', 'right'): return ['yx', 'wv']
    if part == 'bill' and face in ('left','right'): return ['efc', 'c0b']
    if part == 'axle' and face in ('front', 'back', 'top'): return ['fef','d1d','bcb']
    if part == 'claws' and face == 'top': return ['km','cd','bb']
    if part == 'torc' and face == 'front': return ['ecgce','bdwdb','0cxc0','01d10']
    if part == 'breast' and face in ('left','right'): return ['12233211','2233oo12','122oon12','decedced','aababaac','01121110']
    if part == 'scarf' and face == 'back': return ['opqpo','noeon','0npcn','1o1on']
    if part == 'wing' and face in ('top', 'bottom'): return ['deeed','bcbbc','34333','23222','1opon','0non1']
    if part == 'tail' and face in ('top', 'bottom'):
        out[-3:] = ['ed','22','xv']
    if part == 'quill':
        if face in ('top', 'bottom'):
            line = '2321212' if mat == 'ink' else '3qpopop'
            return [line[:w-3]+'dc2', '1010101'[:w-3]+'cbx']
        if face in ('front', 'back'):
            return [out[0][:-3]+'edx' if face == 'front' else 'xcd'+out[0][3:]]
        if face == 'right': return ['wx']
    return out


def bake():
    x = y = row = 0
    for key in sorted(materials, key=lambda k: -(k[1][1] + k[1][2])):
        mat, (w, h, d), label = key
        if x + 2*(w+d) > size:
            y, x, row = y+row+1, 0, 0
        row = max(row, h+d)
        materials[key] = (x, y)
        for face, u, v, width, height in rects(x, y, w, h, d):
            painted = paint(mat, label, face, width, height)
            assert len(painted) == height
            for j, line in enumerate(painted):
                assert len(line) == width, (key, line)
                atlas[v+j][u:u+width] = line
        x += 2*(w+d)+1
    def chunk(tag, data):
        return struct.pack('>I', len(data)) + tag + data + struct.pack('>I', zlib.crc32(tag+data))
    colors = {c: bytes.fromhex(rgb) + (b'\xff' if len(rgb)==6 else b'') for c, rgb in palette.items()}
    data = b''.join(b'\0'+b''.join(colors[c] for c in row) for row in atlas)
    return (b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', size, size, 8, 6, 0, 0, 0))
            + chunk(b'IDAT', zlib.compress(data, 9)) + chunk(b'IEND', b''))


def java():
    def floats(seq):
        return ', '.join(f'{value:.6g}f' for value in seq)
    lines = ['package dev.sinistergears;', '', 'import net.minecraft.client.model.geom.PartPose;',
             'import net.minecraft.client.model.geom.builders.*;', '',
             '/** Generated together with the UV atlas by tools/corvid.py. */', 'final class CorvidParts {',
             '    static LayerDefinition create() {', '        MeshDefinition mesh = new MeshDefinition();']
    for name, data in parts.items():
        parent = data['parent'] or 'mesh.getRoot()'
        prefix = 'PartDefinition '+name+' = ' if any(g['parent'] == name for g in parts.values()) else ''
        lines.append(f'        {prefix}{parent}.addOrReplaceChild("{name}", CubeListBuilder.create()')
        for key, pos, flip in data['boxes']:
            u, v = materials[key]
            lines.append(f'                .texOffs({u}, {v}).addBox({floats(pos+key[1])}, {str(flip).lower()})')
        pose = 'offset(' + floats(data['pivot'])
        if any(data['rotation']):
            pose = 'offsetAndRotation(' + floats(data['pivot']+tuple(map(math.radians, data['rotation'])))
        lines[-1] += ','
        lines.append(f'                PartPose.{pose}));')
    lines.extend([f'        return LayerDefinition.create(mesh, {size}, {size});', '    }', '}', ''])
    return '\n'.join(lines)


def blockbench(texture):
    def ident(name):
        return str(uuid.uuid5(uuid.NAMESPACE_DNS, 'sinistergears.corvid.'+name))
    elements, outline, groups = [], [], {}
    for name, data in parts.items():
        parent = groups.get(data['parent'], dict(origin=[0, 24, 0], children=outline))
        def shift(p):
            return [round(x + v*s, 4) for x, v, s in zip(parent['origin'], p, (-1, -1, 1))]
        origin = shift(data['pivot'])
        pitch, yaw, roll = data['rotation']
        group = dict(name=name, origin=origin, rotation=[-pitch, -yaw, roll], uuid=ident(name),
                     isOpen=False, export=True, visibility=True, children=[])
        groups[name] = group
        parent['children'].append(group)
        for index, (key, pos, flip) in enumerate(data['boxes']):
            w, h, d = key[1]
            a = [round(origin[0]-pos[0]-w, 4), round(origin[1]-pos[1]-h, 4), round(origin[2]+pos[2], 4)]
            uid = ident(name+str(index))
            group['children'].append(uid)
            elements.append(dict(name=key[2] or key[0], box_uv=True, autouv=0, uuid=uid, type='cube', origin=origin,
                                 uv_offset=materials[key], mirror_uv=flip, to=[round(x+y, 4) for x,y in zip(a,key[1])],
                                 **{'from':a}, faces={f:dict(texture=0) for f in ('north','south','east','west','up','down')}))
    source = 'data:image/png;base64,' + base64.b64encode(texture).decode()
    return dict(meta=dict(format_version='4.10', model_format='modded_entity', box_uv=True),
                name='Brass Corvid', model_identifier='BrassCorvid', resolution=dict(width=size, height=size),
                elements=elements, outliner=outline, textures=[dict(name='brass_corvid.png', id='0', width=size,
                height=size, uv_width=size, uv_height=size, uuid=ident('skin'), source=source, mode='bitmap')])


if __name__ == '__main__':
    shape()
    png = bake()
    target = root / 'src/main/resources/assets/sinistergears/textures/entity/brass_corvid.png'
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_bytes(png)
    (root/'src/main/java/dev/sinistergears/CorvidParts.java').write_text(java(), encoding='utf-8')
    (root/'artwork').mkdir(exist_ok=True)
    (root/'artwork/brass_corvid.bbmodel').write_text(json.dumps(blockbench(png), ensure_ascii=False), encoding='utf-8')
