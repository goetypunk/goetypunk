"""Invoke the shipping Java hoof solver to animate the knight outside of Minecraft."""
import json, os, subprocess, tempfile
from pathlib import Path
import numpy as np

ROOT=Path(__file__).resolve().parents[1]
SOLVER=ROOT/'src/main/java/dev/sinistergears/KnightGait.java'
HARNESS=ROOT/'tools/GaitSamples.java'
RIG=json.loads((ROOT/'src/main/resources/assets/sinistergears/rigs/ominous_knight.json').read_text('utf8'))
BONES={b['name']:b for b in RIG['parts']}
LEGS=[('hindL','hockL','rearShoeL'),('foreL','kneeL','shoeL'),
      ('hindR','hockR','rearShoeR'),('foreR','kneeR','shoeR')]
SPEEDS={'walk':.105,'trot':.255,'canter':.45,'gallop':.815}

def samples(cases,count=128,track=False):
    java=Path(os.environ['JAVA_HOME'])/'bin' if 'JAVA_HOME' in os.environ else Path()
    with tempfile.TemporaryDirectory(prefix='sg_steps_') as tmp:
        subprocess.run([str(java/'javac'),'-encoding','UTF-8','-d',tmp,str(SOLVER),str(HARNESS)],check=True)
        args=[str(java/'java'),'-cp',tmp,'dev.sinistergears.GaitSamples',str(count)]
        if track:
            data=subprocess.check_output(args+['track'],input=len(cases).to_bytes(4,'big')+
                                         np.asarray(cases,dtype='>f8').tobytes())
        else:
            for row in cases:
                args.extend(str(x) for x in row)
            data=subprocess.check_output(args)
    return np.frombuffer(data,dtype='>f8').astype(float).reshape(len(cases),count+1,66)

def legs(data):
    return data[...,18:].reshape((*data.shape[:-1],4,12))

def pose(row,speed=None):
    d=np.rad2deg
    effort=min(1.,(speed if speed is not None else (row[1]/32-.52)/7.05)*8)
    p={'mount':[d(row[3]),0,0,0,row[2],0],'chest':[d(row[4]+effort*.06),0,0],
       'head':[d(row[5]),0,0],'cape':[d(effort*.29),0,0],
       'armR':[d(-row[13]*.09),0,0],'armL':[d(row[13]*.075),0,0],
       'forearmL':[d(row[13]*.055),0,0]}
    for side in 'LR':
        for i in range(8):p[f'flank{side}t{i}']=[0,0,d(row[12])]
    for i,b in enumerate(('tail','tailMid','tailTip')):
        p[b]=[d(row[6+i]),0,d(row[9+i])]
    for (upper,middle,shoe),a in zip(LEGS,legs(row)):
        x=BONES[upper]
        p[upper]=[d(a[4])-x['rotation'][0],0,d(a[11]),0,a[9],a[10]-x['pivot'][2]]
        p[middle]=[d(a[5])-BONES[middle]['rotation'][0],0,0]
        p[shoe]=[d(a[6])-BONES[shoe]['rotation'][0],d(a[7]),d(a[8])]
    return p

def clips():
    cases=[(speed,0,1,False,False) for speed in SPEEDS.values()]
    data=samples(cases,120)
    out={}
    for (key,speed),rows in zip(SPEEDS.items(),data):
        duration=rows[0,1]/(speed*32)
        frames=[pose(row,speed) for row in rows]
        channels={}
        for bone,values in frames[0].items():
            for i,axis in enumerate(('rx','ry','rz','x','y','z')[:len(values)]):
                seq=[round(float(p[bone][i]),4) for p in frames]
                if any(seq):channels[bone+'.'+axis]=seq
        out[key]=dict(times=[round(float(t*duration),6) for t in rows[:,0]],sampled=True,
                      hold=True,joints=channels,speed=speed*20,
                      contact=(legs(rows)[:,:,0]<1.e-7).astype(int).tolist())
    return out
