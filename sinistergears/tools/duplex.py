"""A survival-cost, twin-belt assembly shop. Its schematic stores no items, energy or owners."""
from collections import Counter
import gzip
from pathlib import Path
from thinking_structures import tag
root=Path(__file__).resolve().parents[1]
file=root/'schematics/sg_07_duplex_foundry.nbt'

def plan():
    states,cells=[],[]
    def place(x,y,z,block,nbt=None,**props):
        state={'Name':block}
        if props:state['Properties']=props
        if state not in states:states.append(state)
        b={'pos':[x,y,z],'state':states.index(state)}
        if nbt is not None:b['nbt']=nbt
        cells.append(b)
    # Belts advance east. One turn of either exposed input shaft drives all eight workstations.
    for z in (0,2):
        outward='south' if z==2 else 'north'
        for x in range(6):
            pos='start' if x==0 else 'end' if x==5 else 'middle'
            info=dict(id='create:belt',Length=6,Index=x,Controller=dict(X=0,Y=0,Z=z),
                      IsController=int(x==0),Casing='NONE')
            place(x,0,z,'create:belt',info,part=pos,slope='horizontal',facing='east',casing='false',waterlogged='false')
        place(0,1,z,'minecraft:hopper',facing='down',enabled='true')
        place(0,2,z,'minecraft:barrel',facing='west',open='false')
        for x in [1,2,3]:
            place(x,2,z,'create:deployer',facing='down',axis_along_first='false')
            place(x,3,z,'minecraft:hopper',facing='down',enabled='true')
            place(x,4,z,'minecraft:barrel',facing=outward,open='false')
        place(4,2,z,'create:mechanical_press',facing=outward)
        place(5,1,z,'create:andesite_belt_funnel',facing='west',powered='false',shape='pulling',waterlogged='false')
        place(6,0,z,'create:brass_block')
        place(6,1,z,'minecraft:barrel',facing='east',open='false')
        place(6,2,z,'minecraft:lantern' if z==2 else 'minecraft:soul_lantern',hanging='false',waterlogged='false')
    for x,y in [(0,0),(0,1)]+[(x,2)for x in range(5)]:
        place(x,y,1,'create:cogwheel',axis='z')
    cells.sort(key=lambda c:(c['pos'][1],c['pos'][2],c['pos'][0]))
    assert len({tuple(c['pos'])for c in cells})==len(cells)
    return dict(size=[7,5,3],DataVersion=3465,palette=states,blocks=cells,entities=[])

def export():
    result=plan()
    file.parent.mkdir(exist_ok=True,parents=True)
    file.write_bytes(gzip.compress(b'\x0a\0\0'+tag(result)[1],mtime=0))
    print(file.name,len(result['blocks']),'blocks',Counter(result['palette'][c['state']]['Name'] for c in result['blocks']))
if __name__=='__main__':export()
