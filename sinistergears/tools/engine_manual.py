"""Build the portable Soulfire Engine field guide using local gameplay captures."""
from pathlib import Path
import base64

ROOT = Path(__file__).resolve().parents[1]
FOLDER = ROOT/'gallery'/'魂焰引擎'
TEMPLATE = Path(__file__).with_name('engine_layout.html')


def article():
    text = TEMPLATE.read_text('utf8')
    for key, filename in {'DRIVE':'输出轴.png','WINDOW':'飞轮.png','WORKSHOP':'双匣试车.png','MOTION':'运转.gif'}.items():
        ext = filename.rpartition('.')[2]
        uri='data:image/'+ext+';base64,'+base64.b64encode((FOLDER/filename).read_bytes()).decode('ascii')
        marker='@@'+key+'@@'
        assert text.count(marker)==1
        text=text.replace(marker,uri)
    assert '@@' not in text
    return text


if __name__=='__main__':
    dest = ROOT/'魂焰引擎.html'
    dest.write_bytes(article().encode('utf-8'))
    print(dest.name, dest.stat().st_size, 'bytes')
