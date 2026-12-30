"""Paint the two houses from named enamels in the original court's palette.
The carved geometry and UVs are shared. Table actors and their army have distinct skins."""
from court import MODELS,SKINS,names,ramps
from pathlib import Path
from PIL import Image,ImageDraw
import json,base64,io
import numpy as np

palettes={
'ivory':[
'382a38 695864 a6988e dccfb5 f8ebc9 fff8e5 fffef9',
'231e2f 4d444a 7b6c66 bba88a e2c9a1 fff1cd fffeda',
'25182a 71321c a15824 d69435 f8c966 ffe59e fffbc8',
'142037 20425b 277987 32c7c3 7af5dd d3fff6 f9fffa',
'242139 474052 817b83 a8afae d8dcd4 fff3d8 fffef5'],
'onyx':[
'050713 090c18 101526 181f34 282f46 465275 788398',
'080511 0d0911 190d20 261627 453041 654454 965166',
'190f19 422536 6f3439 9c5e40 d29255 f1c679 ffd998',
'340a22 65102b b51731 f13037 ff6b4c ffa875 ffeed2',
'090816 171422 232339 353a53 5b5772 928fa5 bab4b1']}

def house(team):
    table={}
    groups=[('blue','plate','pewter','worn','silver','steel','bone','enamel','pearl'),
            ('wine','velvet','royal','hide'),('copper','brass','patina','gold','bronze'),
            ('soul','ember','frost'),('pitch',)]
    for group,new in zip(groups,palettes[team]):
        colors=[tuple(bytes.fromhex(c))+(255,) for c in new.split()]
        for mat in group:
            table.update(zip(ramps[mat],colors))
    folder=SKINS/team
    folder.mkdir(exist_ok=True)
    (MODELS/'endgame').mkdir(exist_ok=True)
    for name in names:
        for ending in ('','_glow','_cracked','_fractured'):
            img=Image.open(SKINS/(name+ending+'.png')).convert('RGBA')
            out=img.copy()
            out.putdata([table.get(v,v) for v in img.get_flattened_data()])
            path=folder/(name+ending+'.png')
            out.save(path)
            if ending:continue
            bb=json.loads((MODELS/(name+'.bbmodel')).read_text('utf8'))
            bb['name']=bb['model_identifier']=team+'_'+name
            tex=bb['textures'][0]
            tex['name']=team+'_'+name+'.png'
            tex['source']='data:image/png;base64,'+base64.b64encode(path.read_bytes()).decode('ascii')
            (MODELS/'endgame'/(bb['name']+'.bbmodel')).write_text(json.dumps(bb,ensure_ascii=False,separators=(',',':'))+'\n','utf8')

def contact():
    from court_preview import render
    sheet=Image.new('RGBA',(1380,540),'#34323d')
    for j,team in enumerate(palettes):
        for i,name in enumerate(names):
            img=render(name,az=(-1 if j else 1)*24,el=11,skin=team+'/'+name,S=3.0,ao=True)
            img.thumbnail((224,247),Image.Resampling.LANCZOS)
            sheet.alpha_composite(img,(i*230+(230-img.width)//2,j*270+253-img.height))
    sheet.save(MODELS.parent/'gallery'/'棋庭双色.png')
if __name__=='__main__':
    for side in palettes:house(side)
    contact()
