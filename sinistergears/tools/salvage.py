"""Build the offline field guide from captured game frames and item art."""
import base64,json,sys
from pathlib import Path
from blueprint_assets import A,roles,structures
def image(file):
    return 'data:image/png;base64,'+base64.b64encode(Path(file).read_bytes()).decode('ascii')
def render(src,film,to):
    captures={k:v['0'] for k,v in json.loads(src.read_text('utf8')).items()}
    captures.update({k:v['0'] for k,v in json.loads(film.read_text('utf8')).items() if k in ['gate','corridor']})
    sites=[]
    def add(id,title,info,story,goal,cache,head,note,photos):
        sites.append(dict(id=id,name=title,meta=info,text=story,focus=goal,find=cache,risk=head,odds=note,
            images=[(label,image(captures[(id+'_' if id in structures else '')+key])) for key,label in photos]))
    add('broken_pump','废弃抽水站','01　/　地表　·　两名守卫','树冠之间露出的两根吊链，连着一架停摆的抽水机。绕过断裂的飞轮，泵房就在梁架后面。','搜寻泵房','找到地面上的物资桶，取出不祥黑骑制作蓝图。留意梁架下的两名诅咒机兵。','守卫携带的图纸','守卫最大生命 44，初始生命在 1/3 至 2/3 之间连续随机，盾可格挡三次。击败后掉 1 至 3 枚诅咒金属锭，另有 35% 概率掉落诅咒机兵制作蓝图。',[('high1','林间泵房'),('detail2','断裂飞轮'),('guard','持盾守卫'),('barrel','物资桶')])
    add('boiler_yard','废弃锅炉厂','02　/　地表　·　四名守卫','一高一低两根烟囱已经冷却。铜锈爬满半塌的厂顶。沿外墙的粗管绕到黄黑相间的大门。','登上走道','穿过锅炉间，顺楼梯登上二层走道。桶内必有亵渎主教制作蓝图，另有 25% 机会找到铁面皇后图纸。','厂区布防','四名受损机兵分守门廊与厂房。守卫随遗迹一次生成，离开后再回来不会刷新。',[('low2','厂门'),('detail1','门廊'),('guard','炉旁守卫'),('high0','塌顶')])
    add('loom_tower','断梭纺机塔','03　/　地表　·　六名守卫','吊臂停在塔顶，断掉的传动带仍垂在砖墙上。沿巨大铜轮下的拱门进入，小心楼上的脚步声。','大轮后的高台','沿内墙找两段木梯。高台上的物资桶必有灵魂战车制作蓝图，另有 45% 概率开出铁面皇后、35% 概率开出虚伪国王。两张可同时出现。','上下夹击','四名受损机兵守着地面，另两名在回廊。每名守卫都会独立判定是否掉落诅咒机兵制作蓝图。',[('low0','正面'),('detail0','拱门'),('guard','楼内守卫'),('high0','吊臂')])
    add('sunken_court','沉日铸庭','04　/　地底　·　逆刻先王','预言地图会把你带到南门上方。标记以南约两格，挖阶梯下至 Y = -21，面北找青灯。顺灯带找到中央的青色玻璃，凿开两层，沿内廊向北。','预言仪式','主世界黑暗祭坛旁放置水晶球、骷髅头颅与 16 支点燃的蜡烛。五个基座分放昼印棋砖、夜印棋砖、时钟、紫水晶碎片和灵质。用空地图启动，消耗 10 点灵魂能量。','双响棋钟','用棋钟右击白方走道的铁皮心脏。开战与半血时，先王返回黑方席位，分八批召集双方棋子。',[('hall_high','全厅'),('gate','南门'),('hall_corridor','红砖内廊'),('hall_wall','装饰细节')])
    lang=json.loads((A/'lang/zh_cn.json').read_text('utf8'))
    rates=['遗迹守卫 35%','抽水站物资桶','锅炉厂物资桶','纺机塔物资桶','锅炉厂 25% · 纺机塔 45%','纺机塔 35%']
    plans=[(image(A/'textures/item'/(k+'_blueprint.png')),lang['entity.sinistergears.'+k],rate) for k,rate in zip(roles,rates)]
    from works_decor import names
    tiles=[(image(A/'textures/block'/(key+'.png')),title[0]) for key,title in names.items()]
    doc=Path(__file__).with_suffix('.html').read_text('utf8').replace('__DATA__',json.dumps(dict(sites=sites,plans=plans,tiles=tiles),ensure_ascii=False))
    to.write_text(doc,'utf8')
if __name__=='__main__':render(*map(Path,sys.argv[1:]))
