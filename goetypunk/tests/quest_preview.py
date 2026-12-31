"""Rebuild the offline FTB Quests reader for the current pack version."""

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PACK = ROOT / "goetypunk/src"
SOURCE = PACK / "overrides/config/ftbquests/quests"
MODS = ["原版与诡厄巫法", "诡厄巫法进阶", "诡厄巫法 · 启示录", "农夫乐事", "机械动力",
        "诡厄动力", "匠魂", "铁魔法", "暮色森林", "Alex 的洞穴", "天境", "灾变"]

PAGE = r"""<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>诡厄朋克 · 任务书 | __VERSION__</title>
<style>
*{box-sizing:border-box}
:root{color-scheme:dark;--gold:#e5ba79;--dim:#b1a899;--line:#534234;--blue:#8bcfc5;--paper:#f5e6ca;--ink:#131416;--song:"STSong","Songti SC","SimSun",serif}
body{margin:0;color:var(--paper);font:15px/1.6 "Microsoft YaHei","PingFang SC",sans-serif;background:radial-gradient(ellipse at 68% 0%,#28221d,transparent 55%),var(--ink);min-height:100vh}
button,select,input{font:inherit;color:inherit;background:none;border:0;padding:0}
button,select{cursor:pointer}
button:hover,a:hover{color:#fff3c9}
a{color:var(--blue)}
:focus-visible{outline:2px solid var(--blue);outline-offset:2px}
header{display:flex;align-items:center;gap:14px;padding:14px 2.4vw;border-bottom:1px solid var(--line);background:#121215}
header svg{width:43px;color:var(--gold)}
h1,h2,h3{font-family:var(--song);margin:0;letter-spacing:.07em}
h1{font-size:23px}
h1 small{color:var(--gold);font-size:16px;margin-left:12px}
header span,small{font-size:13px;color:var(--dim)}
#find{margin-left:auto;position:relative;width:min(34vw,390px)}
input{width:100%;border:1px solid var(--line);background:#1b1919;padding:9px 14px;border-radius:4px}
#matches{position:absolute;top:calc(100% + 6px);right:0;width:max(100%,300px);z-index:1;max-height:54vh;overflow:auto;background:#201e1c;box-shadow:0 12px 30px #000b}
#matches:not(:empty){border:1px solid var(--line);padding:10px}
#matches button,nav button{display:flex;align-items:center;justify-content:space-between;width:100%;padding:7px 10px;text-align:left;gap:6px}
#matches button:hover,nav button:hover{background:#302921}
#matches small{flex-shrink:0;max-width:45%;text-align:right}
#wrap{display:grid;grid-template-columns:235px minmax(0,1fr);max-width:1800px;margin:auto}
nav{padding:10px 12px 28px;border-right:1px solid var(--line);min-height:calc(100vh - 74px)}
nav h4{letter-spacing:.13em;color:var(--gold);font-weight:500;font-size:13px;padding:0 12px;margin:17px 0 7px}
nav button{border-left:2px solid transparent;color:#d4cbba;line-height:1.55}
nav button[aria-current=true]{border-color:var(--gold);background:linear-gradient(90deg,#4a3524,#29221b);color:#ffeacf}
nav small{display:block;font-size:12px}
nav i{font:14px Georgia;color:#b29a77}
main{padding:clamp(14px,2.2vw,38px);min-width:0}
.row{display:flex;align-items:center;gap:12px;flex-wrap:wrap}
h2{font-size:clamp(23px,2vw,36px);line-height:1.4}
#sub{color:#cec3ad;margin:8px 0 18px;font:17px/1.75 var(--song)}
.tools{margin-left:auto;font-size:14px;color:var(--gold);display:flex;border:1px solid var(--line);border-radius:3px}
.tools button{padding:4px 11px}.tools button+button{border-left:1px solid var(--line)}
#chart{overflow:auto;scrollbar-color:#826144 #181719;border:1px solid #6d5537;background-color:#13171a;background-image:radial-gradient(ellipse at 48% 55%,#39443a42,transparent 70%),radial-gradient(#9c896328 .9px,transparent 1px);background-size:auto,20px 20px;box-shadow:inset 0 0 50px #090808a8}
#chart svg{display:block;margin:auto;max-width:none}
.edge{fill:none;stroke:#9b7850;stroke-width:1.8}
.edge.minor{stroke:#727374;stroke-dasharray:4 4}
.edge.lit{stroke:var(--blue);stroke-width:2.6}
.node{cursor:pointer;color:var(--gold)}
.node.circle{color:#b4b1a7}.node.diamond{color:#e49778}
.node .seal{stroke:currentColor;fill:#241f19;stroke-width:1.6}
.node.circle .seal{fill:#15191b}
.node text{font:15px "Microsoft YaHei","PingFang SC",sans-serif;fill:var(--paper);stroke:#14181a;stroke-width:5;paint-order:stroke}
.node .num{font:15px Georgia;fill:currentColor;stroke:none}
.node[aria-pressed=true],.node:hover,.node:focus-visible{color:var(--blue);outline:none}
.node[aria-pressed=true] .seal,.node:hover .seal,.node:focus-visible .seal{fill:#224642;stroke-width:2.6;filter:drop-shadow(0 0 7px #74f1db80)}
.node[aria-pressed=true] .label{fill:#97f2e7}
.legend{font-size:13px;color:var(--dim);margin:9px 0 20px;gap:18px}
.legend b{font-weight:400;color:var(--gold)}
.legend span:last-child{margin-left:auto}
article{display:grid;grid-template-columns:1.6fr 1fr;border-top:1px solid var(--line);padding-top:22px;gap:28px}
h3{font-size:25px;color:var(--gold)}
#story p{font:18px/1.85 var(--song);margin:10px 0}
#story small{color:var(--blue)}
#facts{border-left:1px solid var(--line);padding-left:24px;min-width:0}
#facts p{margin:0 0 8px;overflow-wrap:anywhere}
#facts small{display:inline-block;margin-right:12px;color:#c5a77e}
#facts button{margin-right:12px;color:var(--blue);text-align:left}
#facts button:hover{text-decoration:underline}
code{font:14px/1.6 Consolas,monospace}
select{display:none}
@media(max-width:900px){
header{flex-wrap:wrap;padding:12px 16px;gap:8px}header svg{width:32px}header span{margin-left:auto}
#wrap{display:block}nav{display:none}select{display:block;background:#24211f;border:1px solid var(--line);padding:7px 10px;width:100%;margin-bottom:20px}
#find{width:100%}#matches{width:100%}article{display:block}#facts{padding:16px 0 0;margin-top:18px;border:0;border-top:1px solid var(--line)}
.legend{gap:10px}.legend span:last-child{margin:0}
input,select{font-size:16px}.tools button{padding:7px 14px}#facts button{padding:6px 0}
h3{font-size:clamp(20px,5.4vw,25px)}
}
</style>
</head>
<body>
<header>
<svg viewBox="0 0 48 48" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="1.5">
<path d="M24 1 43 15 43 33 24 47 5 33 5 15Z M24 7 37 17V31L24 41 11 31V17Z M24 7V41M5 15 43 33M43 15 5 33"/>
<path d="M24 12 33 24 24 36 15 24Z" fill="#121215"/><path d="m24 18 4 6-4 6-4-6Z" fill="#8bcfc5" stroke="none"/></svg>
<h1>诡厄朋克<small>任务书</small></h1>
<span id="count"></span>
<div id="find"><input type="search" aria-label="搜索任务" placeholder="查找任务、经节或物品 ID" autocomplete="off"><div id="matches"></div></div>
</header>
<div id="wrap">
<nav aria-label="章节"></nav>
<main>
<select aria-label="跳转章节"></select>
<div class="row"><h2></h2><small id="mod"></small>
<div class="tools"><button id="minus" aria-label="缩小地图">−</button><button id="fit">全图</button><button id="plus" aria-label="放大地图">＋</button></div></div>
<p id="sub"></p>
<div id="chart" aria-label="任务依赖图"></div>
<div class="row legend"><b>⬡ 主干</b><span>○ 分支</span><span id="fork">◇ 二选一</span><span id="help">点击任务查看详情</span></div>
<article aria-live="polite"><div id="story"></div><div id="facts"></div></article>
</main></div>
<script>
"use strict";
const chapters=__CHAPTERS__;
const $=s=>document.querySelector(s), chart=$("#chart"), inp=$("input"), matches=$("#matches");
const byId=new Map(), next=new Map(), pad=n=>String(n).padStart(2,"0");
const esc=s=>String(s).replaceAll("&","&amp;").replaceAll("<","&lt;").replaceAll(">","&gt;").replaceAll('"',"&quot;");
const distinct=(title,extra)=>extra&&title.replace(/\s/g,"")!==extra.replace(/\s/g,"")?extra:"";
const rewardNames={torch:"火把",bread:"面包",paper:"纸",string:"线",candle:"蜡烛",wheat_seeds:"小麦种子",golden_apple:"金苹果"};
let current=-1, zoom=1, W=0, H=0, active, group;
chapters.forEach((c,i)=>{
 if(c.section!==chapters[i-1]?.section){
   $("nav").insertAdjacentHTML("beforeend","<h4>"+esc(c.section)+"</h4>");
   group=document.createElement("optgroup");group.label=c.section;$("select").append(group);
 }
 const mod=distinct(c.title,c.mod);
 const b=document.createElement("button");
 b.innerHTML="<span>"+esc(c.title)+(mod?"<small>"+esc(mod)+"</small>":"")+"</span><i>"+c.quests.length+"</i>";
 b.onclick=()=>go(c.quests[0].id); $("nav").append(b);
 group.append(new Option(mod?c.title+" · "+mod:c.title,i));
 c.quests.forEach((q,j)=>{
   q.c=i;q.n=pad(j+1);q.dependencies??=[];
   byId.set(q.id,q);
   q.dependencies.forEach(p=>{if(!next.has(p))next.set(p,[]);next.get(p).push(q.id)});
 });
});
$("#count").textContent="__VERSION__　"+chapters.length+" 章 · "+byId.size+" 项";
$("select").onchange=e=>go(chapters[e.target.value].quests[0].id);
function draw(c){
 const top=Math.min(...c.quests.map(q=>q.y)),bottom=Math.max(...c.quests.map(q=>q.y));
 const widths=new Map(),centers=new Map();
 // Keep each label on one line and leave a gutter between its hit area and its neighbour.
 c.quests.forEach(q=>widths.set(q.x,Math.max(widths.get(q.x)||110,Array.from(q.title).length*15+24)));
 W=8; H=120+(bottom-top)*60;
 for(const x of [...widths.keys()].sort((a,b)=>a-b)){
   const width=widths.get(x);centers.set(x,W+width/2);W+=width;
 }
 W+=8;
 const X=q=>centers.get(q.x),Y=q=>46+(q.y-top)*60;
 let paths="",nodes="";
 c.quests.forEach(q=>{
   const x=X(q),y=Y(q);
   q.dependencies.forEach(id=>{
     const p=byId.get(id);if(p.c!==q.c)return;
     const a=X(p),b=Y(p),m=(x+a)/2;
     paths+='<path data-from="'+p.id+'" data-to="'+q.id+'" class="edge '+(q.optional?"minor":"")+'" d="M'+a+" "+b+" C"+m+" "+b+" "+m+" "+y+" "+x+" "+y+'"/>';
   });
   const glyph={circle:'<circle r="16"/>',diamond:'<path d="M0 -23 23 0 0 23 -23 0Z"/>',hexagon:'<path d="M-22 0 -11 -19 11 -19 22 0 11 19 -11 19Z"/>'}[q.shape];
   const hit=widths.get(q.x)-6;
   nodes+='<g role="button" tabindex="0" aria-label="'+esc(q.title)+'" class="node '+q.shape+'" data-id="'+q.id+'" transform="translate('+x+" "+y+')"><rect x="'+(-hit/2)+'" y="-25" width="'+hit+'" height="78" fill="transparent"/><g class="seal">'+glyph+'</g><text class="num" y="5">'+q.n+'</text><text class="label" y="43">'+esc(q.title)+'</text></g>';
 });
 chart.innerHTML='<svg text-anchor="middle" viewBox="0 0 '+W+" "+H+'">'+paths+nodes+'</svg>';
 chart.querySelectorAll(".node").forEach(n=>{
   n.onclick=()=>go(n.dataset.id);
   n.onkeydown=e=>{if(["Enter"," "].includes(e.key)){e.preventDefault();n.onclick()}};
 });
 chart.scrollLeft=0; scale(Math.max(chart.clientWidth<600?1:.93,Math.min(1.1,(chart.clientWidth-2)/W)));
}
function scale(z){
 zoom=Math.max(Math.min(.37,(chart.clientWidth-2)/W),Math.min(z,1.8));
 chart.firstChild.setAttribute("width",W*zoom);
 chart.firstChild.setAttribute("height",H*zoom);
 $("#help").textContent=W*zoom>chart.clientWidth?"左右滑动地图，点击任务查看详情":"点击任务查看详情";
}
function center(){
 const a=chart.querySelector('[aria-pressed="true"]').getBoundingClientRect(),b=chart.getBoundingClientRect();
 if(a.left<b.left||a.right>b.right)chart.scrollLeft+=a.left+a.width/2-b.left-b.width/2;
}
$("#plus").onclick=()=>{scale(zoom+.15);center()};
$("#minus").onclick=()=>{scale(zoom-.15);center()};
$("#fit").onclick=()=>scale(Math.min(1.25,(chart.clientWidth-2)/W));
function links(name,ids){
 if(!ids.length)return "";
 return "<p><small>"+name+"</small>"+ids.map(id=>'<button data-id="'+id+'">'+(byId.get(id).c!==current?"↗ ":"")+esc(byId.get(id).title)+"</button>").join("")+"</p>";
}
function render(id){
 const q=byId.get(id)??chapters[0].quests[0],c=chapters[q.c];
 if(current!==q.c){
   current=q.c;
   document.querySelectorAll("nav button").forEach((b,i)=>b.setAttribute("aria-current",i===current));
   $("select").value=current;$("h2").textContent=c.title;
   $("#mod").textContent=distinct(c.title,c.mod);$("#mod").hidden=!$("#mod").textContent;
   $("#sub").textContent=distinct(c.title,c.subtitle.join(" "));$("#sub").hidden=!$("#sub").textContent;
   $("#fork").hidden=!c.quests.some(a=>a.shape==="diamond");draw(c);
 }
 active=q.id;
 chart.querySelectorAll(".node").forEach(n=>n.setAttribute("aria-pressed",active===n.dataset.id));
 chart.querySelectorAll(".edge").forEach(p=>p.classList.toggle("lit",p.dataset.from===active||p.dataset.to===active));
 center();
 const subtitle=distinct(q.title,q.subtitle);
 $("#story").innerHTML="<h3>"+q.n+"　"+esc(q.title)+"</h3>"+(subtitle?"<small>"+esc(subtitle)+"</small>":"")+q.description.map(t=>"<p>"+esc(t)+"</p>").join("");
 const t=q.tasks[0],r=q.rewards[0];
 const award=r.type==="xp"?r.xp+" 点经验":(rewardNames[r.item.split(":")[1]]||r.item)+" × "+r.count;
 $("#facts").innerHTML="<p><small>"+(t.item?"持有物品":"达成进度")+"</small><code>"+esc(t.item||t.advancement)+"</code></p><p><small>奖励</small>"+esc(award)+"</p>"+links(q.min_required_dependencies===1?"前置任选其一":"前置",q.dependencies)+links("后续",next.get(q.id)||[]);
 $("#facts").querySelectorAll("button").forEach(b=>b.onclick=()=>go(b.dataset.id));
}
function go(id){if(location.hash.slice(1)===id)render(id);else location.hash=id}
window.onhashchange=()=>render(location.hash.slice(1));
function search(){
 const term=inp.value.trim().toLowerCase();matches.replaceChildren();if(!term)return;
 for(const q of byId.values()){
   if(![q.title,q.subtitle,...q.description,chapters[q.c].title,chapters[q.c].mod,q.tasks[0].item,q.tasks[0].advancement].join(" ").toLowerCase().includes(term))continue;
   const b=document.createElement("button");b.innerHTML=esc(q.title)+"<small>"+esc(chapters[q.c].title)+"</small>";
   b.onclick=()=>{go(q.id);matches.replaceChildren();inp.value=""};matches.append(b);
 }
 if(!matches.childElementCount)matches.textContent="没有找到对应的任务";
}
inp.oninput=inp.onfocus=search;
document.addEventListener("keydown",e=>{
 if(e.key==="Escape"){matches.replaceChildren();inp.blur()}
 if(e.key==="Enter"&&document.activeElement===inp)matches.firstElementChild?.click();
});
document.addEventListener("click",e=>{if(!e.target.closest("#find"))matches.replaceChildren()});
render(location.hash.slice(1));
</script>
</body>
</html>"""


def build(output_dir=ROOT / "dist/goetypunk"):
    version = json.loads((PACK / "modrinth.index.json").read_text("utf8"))["versionId"]
    if not re.fullmatch(r"[0-9A-Za-z][0-9A-Za-z.+_-]*", version):
        raise ValueError(f"Invalid versionId {version!r}")
    output = output_dir / f"任务书-{version}.html"
    groups = json.loads((SOURCE / "chapter_groups.snbt").read_text("utf8"))
    names = {row["id"]: row["title"] for row in groups["chapter_groups"]}
    rows = []
    for path, mod in zip(sorted((SOURCE / "chapters").glob("*.snbt")), MODS, strict=True):
        ch = json.loads(path.read_text("utf8"))
        rows.append(dict(ch, mod=mod, section=names[ch["group"]]))
    quests = [q for c in rows for q in c["quests"]]
    ids = {q["id"] for q in quests}
    assert len(quests) == len(ids)
    for q in quests:
        assert q["shape"] in {"hexagon", "diamond", "circle"}
        assert set(q.get("dependencies", [])) <= ids
        assert len(q["tasks"]) == len(q["rewards"]) == 1
        assert q["tasks"][0]["type"] in ("item", "advancement")
        assert q["rewards"][0]["type"] in ("xp", "item")
    data = json.dumps(rows, ensure_ascii=False, separators=(",", ":")).replace("<", r"\u003c")
    output_dir.mkdir(parents=True, exist_ok=True)
    output.write_text(PAGE.replace("__VERSION__", version).replace("__CHAPTERS__", data), encoding="utf8")
    print(output, len(rows), "chapters,", len(quests), "quests")
    return output


if __name__ == "__main__":
    build()
