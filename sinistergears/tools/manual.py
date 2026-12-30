"""Build the portable Chinese player manual from the shipped model data and authoritative patterns."""
import base64, io, json
from pathlib import Path
from PIL import Image
from court import names,ROOT,ASSETS,SKINS
from court_preview import render
import gaits
folder=Path(__file__).parent
def read(f):return f.read_text('utf8')
def encode(b,fmt='png'):return 'data:image/'+fmt+';base64,'+base64.b64encode(b).decode('ascii')
def nbt_url(path):return 'data:application/octet-stream;base64,'+base64.b64encode(path.read_bytes()).decode('ascii')
def png(im):
    archive=io.BytesIO()
    im.save(archive,format='PNG',optimize=True)
    return encode(archive.getvalue())
def data():
    pattern=json.loads(read(ROOT/'src/main/resources/data/sinistergears/court/formations.json'))
    lang=json.loads(read(ASSETS/'lang/zh_cn.json'))
    source=read(ROOT/'src/main/java/dev/sinistergears/CourtPiece.java')
    roles=[]
    for i,k in enumerate(names):
        stats=source.split('("'+k+'",',1)[1].split(')',1)[0].split(',')
        defs=[float(n.strip().rstrip('f')) for n in stats]
        hp,armor,speed,melee,shot,limit=defs[:6]
        role=dict(id=k,zh=lang['entity.sinistergears.'+k],en=k.replace('_',' ').upper(),
                  hp=int(hp),armor=int(armor),speed=speed,melee=int(melee),shot=int(shot),limit=int(limit),width=defs[6],size=defs[7],
                  layers=pattern['patterns'][k],rig=json.loads(read(ASSETS/'rigs'/(k+'.json'))),
                  skins=[encode((SKINS/(k+suffix+'.png')).read_bytes()) for suffix in ['','_cracked','_fractured']])
        blueprint=ROOT/'schematics'/f'sg_{i+1:02}_{k}.nbt'
        role['file']=blueprint.name
        if i==1:role['gaits']=gaits.clips()
        role['schematic']=nbt_url(blueprint)
        role['preview']=[]
        for d in range(3):
            im=render(k,[23,39,-14,31,-13,-18][i],8,damage=d,S=5,ao=True)
            im.thumbnail((455,516),Image.Resampling.LANCZOS)
            role['preview'].append(png(im))
        if i in (4,5):
            role['unmasked']=[]
            for d in range(3):
                im=render(k,-13 if i==4 else -18,8,damage=d,S=5,ao=True,pose={'unmasked':True})
                im.thumbnail((455,516),Image.Resampling.LANCZOS)
                role['unmasked'].append(png(im))
        if i==0:
            role['damagedShield']=[]
            for charges in range(3):
                row=[]
                for d in range(3):
                    im=render(k,23,8,damage=d,S=4,ao=True,pose={'studs':charges})
                    im.thumbnail((455,516),Image.Resampling.LANCZOS)
                    row.append(png(im))
                role['damagedShield'].append(row)
        roles.append(role)
    return roles
def bake():
    html=read(folder/'manual_layout.html')
    shop=ROOT/'schematics/sg_07_duplex_foundry.nbt'
    html=html.replace('/*COURT_FACTORY*/',nbt_url(shop))
    for code,side in [('IN','进料'),('SIDE','正面'),('OUT','出料')]:
        html=html.replace('/*COURT_'+code+'*/',encode((ROOT/'gallery'/f'工坊_{side}.png').read_bytes()))
    scripts='\n'.join(read(folder/n) for n in ['manual_model.js','manual_ui.js','manual_impact.js'])
    html=html.replace('/*COURT_CSS*/',read(folder/'manual.css')).replace('/*COURT_JS*/',scripts)
    html=html.replace('/*COURT_DATA*/',json.dumps(data(),separators=(',',':'),ensure_ascii=False))
    assert '/*COURT_' not in html
    target=ROOT/'铁皮王庭搭建手册.html'
    target.write_text(html,'utf8')
    print(target.name,target.stat().st_size)
if __name__=='__main__':bake()
