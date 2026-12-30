"""Sparse, reproducible Java 1.20.1 templates for three abandoned works.
The data markers are consumed exclusively by DerelictWorks during worldgen.
The player schematics omit guards and caches with loot NBT."""
from pathlib import Path
from collections import Counter
import gzip, json,sys
from thinking_structures import tag
from sunken_court import state
ROOT=Path(__file__).resolve().parents[1]
DATA=ROOT/'src/main/resources/data/sinistergears'
SIZE={'broken_pump':(17,15,15,2),'boiler_yard':(25,22,21,4),'loom_tower':(17,30,17,6)}
class Site:
    def __init__(self,key):
        self.key=key
        self.blocks={}
        self.size=SIZE[key][:3]
        self.guards=[]
        self.chest=None
    def put(self,x,y,z,b):
        assert all(0<=a<d for a,d in zip((x,y,z),self.size)),(x,y,z,b)
        if b is None:self.blocks.pop((x,y,z),None)
        else:self.blocks[x,y,z]=b if ':' in b else 'minecraft:'+b
    def box(self,x,y,z,X,Y,Z,b):
        def span(p,q):return range(min(p,q),max(p,q)+1)
        for j in span(y,Y):
            for i in span(x,X):
                for k in span(z,Z):self.put(i,j,k,b)
    def loot(self,x,y,z):
        assert self.chest is None
        self.chest=(x,y,z)
        self.put(x,y,z,'barrel[facing=up,open=false]')
    def guard(self,x,y,z):
        assert (x,y,z) not in self.guards
        self.guards.append((x,y,z))
    def output(self):
        assert len(self.guards)==SIZE[self.key][3]
        assert self.chest and 'barrel' in self.blocks[self.chest]
        for x,y,z in self.guards:
            assert self.blocks.get((x,y-1,z)),(self.key,'missing footing',x,y,z)
            assert all((x,k,z) not in self.blocks for k in range(y,y+3)),(self.key,'not free',x,y,z)
        for real in (False,True):
            raw=self.blocks.copy()
            if real:
                for pos in self.guards:raw[pos]='minecraft:structure_block[mode=data]'
            palette=sorted(set(raw.values())); index={b:i for i,b in enumerate(palette)}
            cells=[]
            for pos,b in sorted(raw.items(),key=lambda i:(i[0][1],i[0][2],i[0][0])):
                cell=dict(pos=list(pos),state=index[b])
                if real and pos==self.chest:
                    cell['nbt']=dict(id='minecraft:barrel',LootTable='sinistergears:chests/'+self.key)
                if real and pos in self.guards:
                    cell['nbt']=dict(id='minecraft:structure_block',mode='DATA',metadata='sentry')
                cells.append(cell)
            tree={'size':list(self.size),'DataVersion':3465,'palette':[state(b) for b in palette],'blocks':cells,'entities':[]}
            binary=gzip.compress(b'\x0a\0\0'+tag(tree)[1],compresslevel=9,mtime=0)
            f=DATA/'structures'/(self.key+'.nbt') if real else ROOT/'schematics'/('sg_'+self.key+'.nbt')
            f.parent.mkdir(exist_ok=True,parents=True)
            f.write_bytes(binary)
        count=Counter(b.partition('[')[0] for b in self.blocks.values())
        (ROOT/'schematics'/('sg_'+self.key+'.csv')).write_text('block,count\n'+''.join(f'{k},{v}\n' for k,v in sorted(count.items())),'utf8')
        print(self.key,len(self.blocks),'blocks',len(palette),'materials',len(self.guards),'guards, supply barrel at',self.chest)
def make(key):
    import importlib
    s=Site(key)
    importlib.import_module('ruin_'+key.split('_')[1 if key=='broken_pump' else 0]).build(s)
    s.output()
if __name__=='__main__':
    for key in sys.argv[1:] or SIZE:make(key)
