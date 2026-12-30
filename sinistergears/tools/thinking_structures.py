"""Compile workshop and court Ponder scenes from the server's formation library."""
import gzip
import json
import struct
from pathlib import Path

OUT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/sinistergears/ponder"


def utf(text):
    raw = text.encode("utf-8")
    return struct.pack(">H", len(raw)) + raw


def tag(value):
    if isinstance(value, int):
        return 3, struct.pack(">i", value)
    if isinstance(value, float):
        return 5, struct.pack(">f", value)
    if isinstance(value, str):
        return 8, utf(value)
    if isinstance(value, list):
        parts = [tag(v) for v in value]
        child = parts[0][0] if parts else 0
        assert all(t == child for t, _ in parts)
        return 9, struct.pack(">Bi", child, len(parts)) + b"".join(p for _, p in parts)
    if isinstance(value, dict):
        encoded = bytearray()
        for name, entry in value.items():
            t, data = tag(entry)
            encoded.extend(bytes([t]) + utf(name) + data)
        return 10, bytes(encoded) + b"\0"
    raise TypeError(value)


def structure(name, assembly, dim=5, high=4):
    palette, blocks = [], []

    def add(x, y, z, block, be=None, **props):
        entry = {"Name": block}
        if props:
            entry["Properties"] = props
        if entry not in palette:
            palette.append(entry)
        block = {"pos": [x, y, z], "state": palette.index(entry)}
        if be:
            block["nbt"] = be
        blocks.append(block)

    for x in range(dim):
        for z in range(dim):
            distance = abs(x - 2) + abs(z - 2)
            material = ("waxed_cut_copper" if distance == 4 else
                        "polished_andesite" if distance == 3 else
                        "smooth_quartz" if distance % 2 else "calcite")
            if dim!=5:
                edge=min(x,dim-1-x,z,dim-1-z)
                material=('waxed_cut_copper' if edge==0 and (x+z)%4==0 else 'waxed_oxidized_cut_copper'
                          if edge==0 else 'iron_block' if (x+z)%2==0 else 'waxed_weathered_cut_copper')
            add(x, 0, z, "minecraft:" + material)
    assembly(add)
    assert len({tuple(b["pos"]) for b in blocks}) == len(blocks)
    assert all(0<=v<limit for b in blocks for v,limit in zip(b['pos'],[dim,high,dim]))
    data = {"DataVersion": 3465, "size": [dim, high, dim], "entities": [],
            "palette": palette, "blocks": blocks}
    encoded = b"\x0a\x00\x00" + tag(data)[1]
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / (name + ".nbt")).write_bytes(gzip.compress(encoded, mtime=0))
    print(name, len(blocks), "blocks")


def engine(add):
    add(2, 1, 2, "sinistergears:soul_engine", {"id": "sinistergears:soul_engine"}, lit="false")
    add(3, 1, 2, "sinistergears:reliquary", {"id": "sinistergears:reliquary", "Souls": 12}, lit="false")
    for y, part in [(2, "shaft"), (3, "cogwheel")]:
        add(2, y, 2, "create:"+part, {"id": "create:simple_kinetic", "Speed": 0.},
            axis="y", waterlogged="false")
    add(1, 1, 2, "minecraft:lever", face="floor", facing="north", powered="false")


def lathe(add):
    add(2, 1, 2, "create:creative_motor", {"id": "create:motor", "Speed": 32., "ScrollValue": 32},
        facing="up")
    add(2, 2, 2, "create:shaft", {"id": "create:simple_kinetic", "Speed": 32.},
        axis="y", waterlogged="false")
    add(2, 3, 2, "sinistergears:soul_lathe", {"id": "sinistergears:soul_lathe", "Speed": 32.}, lit="false")
    for y in (1, 2):
        add(3, y, 2, "sinistergears:hexed_casing")
    add(3, 3, 2, "sinistergears:reliquary", {"id": "sinistergears:reliquary", "Souls": 48}, lit="true")


def reliquary(add):
    add(2, 1, 2, "sinistergears:reliquary", {"id": "sinistergears:reliquary"}, lit="false")
    add(2, 2, 2, "minecraft:hopper", facing="down", enabled="true")
    add(2, 3, 2, "minecraft:barrel", facing="west", open="false")
    # Comparator FACING points toward the source, not the lamp.
    add(1, 1, 2, "minecraft:comparator", facing="east", mode="compare", powered="false")
    add(0, 1, 2, "minecraft:redstone_lamp", lit="false")


def courts():
    data=json.loads((OUT.parents[2]/'data/sinistergears/court/formations.json').read_text('utf8'))
    def layout(add,name,center,front):
        slices=data['patterns'][name]
        hx=next(line.index('H') for line in slices[0] if 'H' in line)
        for depth,rows in enumerate(slices):
            for y,row in enumerate(reversed(rows),1):
                for x,symbol in enumerate(row):
                    if symbol=='.':continue
                    at=(center+hx-x,y,front+depth)
                    block=data['palette'][symbol]
                    if symbol=='H':add(*at,block,{'id':block},facing='north',guide='0')
                    elif symbol=='W':add(*at,block,{'id':'create:simple_kinetic'},axis='z')
                    else:add(*at,block)
    for k in data['patterns']:
        structure(k,lambda add:layout(add,k,4,3),9,10)
    def proxy(add):
        layout(add,'cursed_soldier',3,4)
        add(3,2,2,'sinistergears:soulbound_deployer',dict(id='sinistergears:soulbound_deployer',Speed=64.,Mode='USE',State='WAITING',
            HeldItem={'id':'goety:animation_core','Count':1}),facing='south',axis_along_first='true')
        add(4,2,2,'create:creative_motor',{'id':'create:motor','Speed':64.,'ScrollValue':64},facing='west')
    structure('soulbound_deployer',proxy,7,5)

if __name__ == "__main__":
    structure("soul_lathe", lathe)
    structure("reliquary", reliquary)
    structure("soul_engine", engine)
    courts()
