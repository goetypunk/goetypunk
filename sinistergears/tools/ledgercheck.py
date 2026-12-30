"""Check all 200x200 PageImage illustrations in unscaled probe screenshots.

Run with a completed probe log, its screenshots/ folder and GUI scale 2.
Check the actual image, not just the presence of the four corner ornaments.
"""
from pathlib import Path
import argparse, json, re
from PIL import Image,ImageChops

assets=Path(__file__).resolve().parents[1]/'src/main/resources/assets'

def inspect(path):
    log=path.read_text('utf8',errors='replace')
    assert 'SG TEST END []' in log
    lang=re.search(r'(?m)^lang:(\w+)',(path.parent/'options.txt').read_text('utf8'))[1]
    entries=assets/'sinistergears/patchouli_books/shift_ledger'/lang/'entries'
    images=dict(re.findall(r'SG ledger_page (\d+) .*?literal\{([\d_.-]+\.png)\}',log))
    pages=re.findall(r'SG LEDGER OPEN PASS (\d+) sinistergears:([^ ]+) page (\d+)',log)
    assert len(images)==len(pages)==63,(len(images),len(pages))
    found=set()
    for number,key,start in pages:
        book=json.loads((entries/(key+'.json')).read_text('utf8'))['pages']
        for side,page in enumerate(book[int(start):int(start)+2]):
            if page['type']!='patchouli:image':continue
            tex,=page['images']
            with Image.open(assets/tex.replace(':','/')) as atlas:
                assert atlas.size==(256,256) and atlas.getbbox()==(0,0,200,200),tex
                art=atlas.convert('RGB').crop((0,0,200,200))
            with Image.open(path.parent/'screenshots'/images[number]) as shot:
                left=shot.width//2+(-226 if side==0 else 26)
                top=shot.height//2-125
                panel=shot.convert('RGB').crop((left,top,left+200,top+200))
            changed=ImageChops.difference(art,panel).getbbox()
            assert changed is None,(lang,number,key,side,tex,changed)
            found.add(Path(tex).stem)
    assert found=={'bishop','cores','dive','gallop','hearts','king','masks','vault','clockmaker','ivory'},found
    print(lang,'Patchouli PASS',len(found),'panels, 200x200 exact pixels,',len(images),'spreads captured')

if __name__=='__main__':
    cli=argparse.ArgumentParser()
    cli.add_argument('logs',nargs='+',type=Path)
    for path in cli.parse_args().logs:inspect(path)
