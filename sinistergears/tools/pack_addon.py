"""Rebuild just Sinister Gears recipes and the Shift Ledger overrides into an explicitly chosen folder."""
from pathlib import Path
from ledger import write_overrides
import argparse,json,shutil
root=Path(__file__).resolve().parents[1]
args=argparse.ArgumentParser(description=__doc__)
args.add_argument('overrides',type=Path,help='Output directory for kubejs/ and schematics/')
output=args.parse_args().overrides
base=output/'kubejs'
sg=root/'src/main/resources'
(output/'schematics').mkdir(exist_ok=True,parents=True)
for file in (root/'schematics').glob('sg_*.nbt'):
    shutil.copyfile(file,output/'schematics'/file.name)
def dump(path,d):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(d,ensure_ascii=False,indent=2)+'\n','utf8')
def item(n):return dict(item=n if ':' in n else 'sinistergears:'+n)
def rite(machine,style,center,cost,seconds,line):
    ingredients=[item(s) for s in line.split()]
    assert len(ingredients) in range(1,9)
    dump(base/'data/sinistergears/recipes'/(machine+'.json'),
        dict(type='goety:ritual',ritual_type='goety:craft',activation_item=item(center),
            craftType=style,soulCost=cost,duration=seconds,ingredients=ingredients,result=item(machine)))
rite('soul_lathe','forge','goety:cursed_infuser',60,8,
     'hexed_casing create:cogwheel create:cogwheel minecraft:amethyst_shard mourning_sheet mourning_sheet')
rite('reliquary','forge','minecraft:soul_lantern',40,6,
     'hexed_casing minecraft:glass_bottle minecraft:lapis_lazuli minecraft:lapis_lazuli goety:dark_fabric goety:dark_fabric')
rite('soulbound_deployer','animation','create:deployer',120,12,
     'goetypunk_servants:haunted_crank goety:animation_core soul_cog soul_cog mourning_sheet mourning_sheet hexed_casing hexed_casing')
write_overrides(output)
