"""Produce a plain Create schematic and matching printable build sheet for each court pattern."""
import gzip, json
from pathlib import Path
from collections import Counter
from thinking_structures import tag
root=Path(__file__).resolve().parents[1]
src=root/'src/main/resources'
out=root/'schematics'
labels=dict(H='铁皮心脏',X='咒纹机壳',W='小齿轮',B='黄铜块',I='铁块',C='切制铜块',G='金块',
            A='紫水晶块',T='铁栏杆',M='诅咒金属块',D='黑暗金属块',E='钻石块',N='下界合金块')

def encode(plan,palette):
    depth=len(plan)
    w,h=len(plan[0][0]),len(plan[0])
    states=[]
    cells=[]
    for layer in range(h):
        for z,plane in enumerate(plan):
            # SOUTH is towards the viewer. Front slice is at z=depth-1, local right is EAST.
            for x,ch in enumerate(plane[h-layer-1]):
                if ch=='.':continue
                spec={'Name':palette[ch]}
                if ch=='H':
                    spec['Properties']={'facing':'south','guide':'0'}
                if ch=='W':
                    spec['Properties']={'axis':'z'}
                if spec not in states:states.append(spec)
                cells.append({'state':states.index(spec),'pos':[x,layer,depth-1-z]})
    assert len({tuple(c['pos'])for c in cells})==len(cells)
    return {'size':[w,h,depth],'DataVersion':3465,'palette':states,'blocks':cells,'entities':[]}

def export():
    spec=json.loads((src/'data/sinistergears/court/formations.json').read_text('utf8'))
    lang=json.loads((src/'assets/sinistergears/lang/zh_cn.json').read_text('utf8'))
    assert spec['palette'].keys()==labels.keys()
    out.mkdir(exist_ok=True)
    results=['# 铁皮王庭 · 六张骨架图纸与双线工坊','',
             '面向心脏正面，从左到右读每一排。各排并列画出，最左边是靠近你的第一排。图中上方是头顶，底部直接放在地面上。句点是空位，H 是唯一的心脏。另备一个活力核心，最后右击 H。','',
             '## 用蓝图加农炮重复搭建','',
             '1. 诡厄朋克 0.2.0 已带六张骨架蓝图与一张双线工坊蓝图。独立版请将完整包内 schematics 下的七个 .nbt 放进游戏实例的 schematics 目录，覆盖同名旧图纸。',
             '2. 在蓝图桌选择下方文件，放入空白蓝图，制成可部署的蓝图。默认心脏朝南，能绕竖轴旋转四个方向。请避免镜像，特别是黑骑的剑和主教的权杖。',
             '3. 在空地部署蓝图。给蓝图加农炮准备火药和装有全部材料的相邻容器。在空地上优先选只放置于空位的模式。蓝图不含地板、活力核心、实体或机械手。',
             '4. 让缠魂机械手隔一格正对 H，保持使用模式，接上动力并提供活力核心。结构完成且落脚点空闲时，它会唤醒仆从。批量搭建时请给出场的机兵留一条出口。','',
             '## 材料代号','',
             '| 字母 | 方块 | 游戏 ID |','| --- | --- | --- |']
    for code,material in spec['palette'].items():
        results.append(f'| {code} | {labels[code]} | {material} |')
    results+=['','C 可用任意氧化阶段的切制铜块，也接受涂蜡版本。随附蓝图按普通切制铜块备料。W 使用机械动力普通小齿轮，蓝图将轮面朝向正面。手搭时不限轴向，不用接动力。不要给骨架上的齿轮包机壳。','']
    for i,(ident,plan) in enumerate(spec['patterns'].items(),1):
        name=lang['entity.sinistergears.'+ident]
        file=f'sg_{i:02}_{ident}.nbt'
        data=encode(plan,spec['palette'])
        (out/file).write_bytes(gzip.compress(b'\x0a\0\0'+tag(data)[1],mtime=0))
        w,h,d=data['size']
        count=Counter(''.join(''.join(rows)for rows in plan).replace('.',''))
        assert count['H']==1 and sum(count.values())==len(data['blocks'])
        y=next(j for j,r in enumerate(reversed(plan[0]),1)if 'H' in r)
        column=plan[0][h-y].index('H')+1
        results+=[f'## {i:02}　{name}', '',
                  f'**{file}**　宽 {w} × 高 {h} × 深 {d}，共 **{sum(count.values())} 块**。心脏位于正面左起第 {column} 列，地面往上数第 {y} 层。','',
                  '、'.join(labels[c]+' ×'+str(count[c]) for c in labels if c in count)+'。','',
                  '~~~text','      '+'     '.join(str(j+1).center(w) for j in range(d)).rstrip()]
        for level in range(h,0,-1):
            results.append(f'{level:2}    '+'     '.join(p[h-level] for p in plan))
        results+=['~~~','']
        print(name,file,data['size'],len(data['blocks']))
    results+=['## 07　双线工坊','',
        '[sg_07_duplex_foundry.nbt](schematics/sg_07_duplex_foundry.nbt)　宽 7 × 高 5 × 深 3。工坊使用普通机械手，与缠魂机械手负责的唤醒站分开。','',
        '备传动杆 ×4、传送带 ×2、齿轮 ×7、机械手 ×6、动力冲压机 ×2、安山漏斗 ×2、木桶 ×10、原版漏斗 ×8、黄铜块 ×2、普通灯笼和灵魂灯笼各一盏。','',
        '将动力接到进料端任意一根外侧轴。让带子朝灯笼转，先装上层辅料，再给低位桶放坯件。详见[夜班工坊指南](夜班工坊指南.md)第 06 节。','',
        '| 出料标志 | 低位进料桶 | 顶层第一桶 | 顶层第二桶 | 顶层第三桶 | 灯下成品 |','| --- | --- | --- | --- | --- | --- |',
        '| 普通灯笼 | 精密构件 | 缚魂齿轮 | 红石粉 | 丧钟薄板 | 铁皮心脏 |',
        '| 灵魂灯笼 | 空法术聚晶 | 活力核心母模 | 缚魂齿轮 | 黄铜板 | 活力核心 |','']
    (root/'王庭结构图纸.md').write_text('\n'.join(results),'utf8')
if __name__=='__main__':export()
