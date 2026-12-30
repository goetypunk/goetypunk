"""High resolution stills from the actual game rigs."""
from pathlib import Path
import numpy as np
from PIL import Image,ImageFilter
from audition import B,C,opened,released,combine
from horologist import ID as A,latepose
from court_preview import render,keypose
import json
from court import ASSETS,SKINS
from time import perf_counter

root=Path(__file__).resolve().parents[1]
here=root/'gallery/棋庭候选'
here.mkdir(exist_ok=True,parents=True)
cache=here/'stills'
cache.mkdir(exist_ok=True,parents=True)
def pose(k,phase,gesture=None):
    base=[latepose,opened,released][k]() if phase else {}
    if gesture:
        base=combine(base,keypose([A,B,C][k],*gesture))
    return base
def frame(k,phase,angle,el,name,S=6,gesture=None):
    base=pose(k,phase,gesture)
    path=cache/(name+'.png')
    out=render([A,B,C][k],angle,el,pose=base,damage=int(phase),S=S,ao=True)
    out.save(path)
    print(path.name,out.size,flush=True)
if __name__=='__main__':
    for i,angle in enumerate([20,-18,-9]):
        for phase in (0,1):
            frame(i,phase,angle if not phase else -angle,5 if i!=1 else 8,'ABC'[i]+str(phase),S=8)
    for i in range(3):
        frame(i,0,146,11,'ABC'[i]+'r',S=5)
        frame(i,0,0,0,'ABC'[i]+'f',S=5)
