const materials={
 H:['铁皮心脏','#ff8271'],X:['咒纹机壳','#a886b5'],B:['黄铜块','#d0a956'],I:['铁块','#d0d6df'],
 C:['切制铜块','#da895e'],G:['金块','#f3c35f'],A:['紫水晶块','#c692ed'],W:['小齿轮','#e7c491'],
 E:['钻石块','#42dcc7'],T:['铁栏杆','#a6b1b8'],M:['诅咒金属块','#6ab2c2'],D:['黑暗金属块','#727b82'],N:['下界合金块','#b2918c']
};
const lore=[
 '三枚亮铆钉各挡一次。第一击崩掉侧沿，第二击裂纹贯穿盾面，第三击碎盾。每锭诅咒金属补一格盾，满血或盾碎也能修。',
 '初次接敌至少相距 5 格才会跃起，过远先接近。跃高 5 格，剑锋瞄准起跳时的目标，落点半径 2.5 格内各受 25 点伤害。脱战 2 秒重置。主人空手右击免鞍骑乘，按住跳跃蓄力，松开起跳，潜行下马。骑乘仍可护主。',
 '翻开经书，举起十字权杖，向 24 格内看得见的敌人发射晚祷之矢。边施法边横移，尝试避开飞来的弹射物。敌人逼近时后撤。长袍破损后露出关节与活塞。',
 '锁定方向后冲向目标身后 4 格，可跨过一格宽的裂隙和一格高的台阶。沿途非友方生物各受一次 28 点伤害，包括村民和牲畜。正撞抛高，擦撞向外，击退抗性削弱力度。车宽 2.56 格、高 2.46 格，墙和断崖会截停战车。',
 '静立垂剑，移动和接敌时换为正握。边远射边逼近，每发 20，6 格内优先近战，3 格内斜斩前方 150°，每个敌人各受 40 点伤害。高低差过大、受阻或挥空时会找射角。孤立敌人进入 1.75 格，或在剑击后幸存，可能被禁锢 5 秒。双方锁定，每秒 10 点伤害，冷却 10 秒。首领免疫禁锢。',
 '不攻击。遇敌由 8 格退到 12 格，受伤远离伤害源，着火寻找浅水，窒息寻找出口。通道留 2 格宽、4 格高。每 10 秒为 200 格内同主的其他机兵抽取力量 III、抗性提升 II 或生命回复 III，持续 15 秒。'
];
const ingots=['诅咒金属锭','诅咒金属锭','金锭','黑暗金属锭','黑暗金属锭','黑暗金属锭'];
const viewer=courtViewer(byId('figure'),byId('fallback'));
let current=1,hp=100,shield=3,angle=31,hi=null,formed=[],height=0,width=0,depth=0,heart,selected=null;
const press=(el,on)=>el.setAttribute('aria-pressed',String(!!on));
const fmt=x=>Number(x.toFixed(1)).toString();
const roman=['I','II','III','IV','V','VI'];
function roster(){
  for(let i=0;i<6;i++){
    const b=document.createElement('button');
    b.innerHTML='<span>'+roman[i]+'</span>'+COURT[i].zh;
    b.onclick=()=>show(i);
    byId('roster').appendChild(b);
    const opt=document.createElement('option');
    opt.textContent=COURT[i].zh;opt.value=i;
    byId('selectUnit').appendChild(opt);
  }
  byId('selectUnit').onchange=e=>show(Number(e.target.value));
  for(let i=0;i<36;i++)byId('ticks').innerHTML+='<path d="M250 36v12" transform="rotate('+i*10+' 250 250)"/>';
}
function show(i){
  current=i;
  byId('impactLab').hidden=i!==3;
  const c=COURT[i];
  [...byId('roster').children].forEach((b,j)=>press(b,i===j));
  byId('selectUnit').value=i;
  byId('plateID').textContent='NO. 0'+(i+1)+'  /  '+roman[i];
  byId('name').textContent=c.zh;
  byId('kind').textContent=c.en;
  byId('quota').textContent=c.limit?'每人上限 '+c.limit:'数量不限';
  byId('bio').textContent=lore[i];
  const offense=i===1?['跳劈 / 挥砍','25/20']:i===5?['攻击','无']:i===4?['近战 / 远程','40/20']:i===3?['冲撞',c.melee]:c.shot?['远程',c.shot]:['近战',c.melee];
  byId('stats').innerHTML=[['生命',c.hp],['护甲',c.armor],['移速属性',c.speed.toFixed(2)],offense].map(([label,n])=>'<div><dt>'+label+'</dt><dd>'+n+'</dd></div>').join('');
  byId('metal').textContent=ingots[i];
  byId('restore').textContent='每锭回复 '+fmt(c.hp/4)+' 点生命'+(i===0?' 和 1 格盾耐久':'');
  shield=3;
  byId('guard').hidden=i!==0;
  byId('royalMask').hidden=i!==4&&i!==5;
  byId('toggleMask').textContent='摘下面具';
  press(byId('toggleMask'),false);
  byId('sequence').hidden=byId('spin').hidden;
  byId('action').textContent=['劈砍','跳劈','翻书','冲撞','横扫','王令'][i];
  byId('slash').hidden=i!==1;
  viewer.set(i,0);
  setHP(100);
  byId('planTitle').textContent=c.zh+' · 搭建图纸';
  byId('download').href=c.schematic;
  byId('download').download=c.file;
  byId('download').title=c.file;
  formed=[];hi=null;angle=31;selected=null;
  depth=c.layers.length;height=c.layers[0].length;width=c.layers[0][0].length;
  c.layers.forEach((plane,z)=>plane.forEach((row,j)=>[...row].forEach((m,x)=>{
    if(m==='.')return;
    const cell={x,y:height-j-1,z,m,key:formed.length};
    formed.push(cell);
    if(m==='H')heart=cell;
  })));
  byId('dimensions').textContent='宽 '+width+' × 高 '+height+' × 深 '+depth;
  byId('blockCount').textContent=formed.length+' 个方块';
  byId('layer').max=height;byId('layer').value=height;byId('slice').checked=false;
  byId('materials').replaceChildren();byId('rows').replaceChildren();
  for(const [code,[label,color]] of Object.entries(materials)){
    const count=formed.filter(f=>f.m===code).length;
    if(!count)continue;
    const b=document.createElement('button');
    b.innerHTML='<b style="--chip:'+color+'">'+code+'</b>'+label+'<span>× '+count+'</span>';
    b.dataset.m=code;b.onclick=()=>{hi=hi===code?null:code;selected=null;drawPlan()};
    byId('materials').appendChild(b);
  }
  c.layers.forEach((plane,z)=>{
    const g=document.createElement('div'),title=document.createElement('h4'),grid=document.createElement('div');
    title.textContent=z===0?'正面 · 第 1 排':z===depth-1?'背面 · 第 '+(z+1)+' 排':'中间 · 第 '+(z+1)+' 排';
    grid.className='diagram';grid.style.gridTemplateColumns='repeat('+width+',1fr)';
    plane.forEach((row,j)=>[...row].forEach((m,x)=>{
      const cell=formed.find(c=>c.x===x&&c.y===height-j-1&&c.z===z);
      if(!cell){
        const sp=document.createElement('span');sp.className='tile blank';grid.appendChild(sp);
      }else{
        const btn=document.createElement('button');
        btn.className='tile';btn.style.setProperty('--chip',materials[m][1]);btn.textContent=m;
        btn.dataset.key=cell.key;btn.dataset.m=m;btn.title=cellText(cell);btn.setAttribute('aria-label',btn.title);
        btn.onclick=()=>choose(cell);grid.appendChild(btn);
      }
    }));
    g.append(title,grid);byId('rows').appendChild(g);
  });
  drawPlan();
}
function setHP(v){
  hp=Math.max(1,Math.min(100,v));
  const dmg=hp<=100/3?2:hp<=200/3?1:0,c=COURT[current];
  byId('hp').value=String(hp);
  byId('current').textContent=fmt(c.hp*hp/100)+' / '+c.hp+' HP';
  byId('wear').textContent=['完好','细裂','重伤'][dmg];
  byId('wear').style.color=['var(--aqua)','var(--gold)','#ff9381'][dmg];
  byId('feed').disabled=hp===100 && (current!==0||shield===3);
  if(current===0){
    byId('rivets').textContent='◆'.repeat(shield)+'◇'.repeat(3-shield)+(shield?'　盾牌 '+shield+'/3':'　盾已碎');
    byId('block').disabled=shield===0;
    viewer.guard(shield);
  }
  viewer.stage(dmg);
}
const cellText=c=>{
  const dx=c.x-heart.x,dy=c.y-heart.y,dz=c.z-heart.z;
  if(c.m==='H')return '铁皮心脏 · 自地面数第 '+(c.y+1)+' 层，位于正面第 '+(c.x+1)+' 列';
  const label=[dx?(dx>0?'右':'左')+Math.abs(dx)+' 格':'',dy?(dy>0?'上':'下')+Math.abs(dy)+' 格':'',dz?'后 '+dz+' 格':''].filter(Boolean).join(' · ');
  return materials[c.m][0]+' ｜ 由心脏向'+label+'（面对正面）';
};
function choose(cell){
  if(selected===cell.key){selected=null;hi=null}
  else {selected=cell.key;hi=cell.m;byId('layer').value=cell.y+1;if(!byId('slice').checked)byId('layer').value=height}
  drawPlan();
}
function tint(col,fac){
  const rgb=col.slice(1).match(/../g).map(c=>Math.min(255,Math.round(parseInt(c,16)*fac)));
  return 'rgb('+rgb.join(',')+')';
}
function drawPlan(){
  const layer=Number(byId('layer').value),single=byId('slice').checked;
  const plane=angle===0||angle===180;
  const el=plane?0:24*Math.PI/180,rad=angle*Math.PI/180,cs=Math.cos(rad),sn=Math.sin(rad);
  byId('yLabel').textContent=(single?'第 ':'至第 ')+layer+' / '+height+' 层';
  byId('viewlabel').textContent=angle===0?'正面':angle===180?'背面':'立体 · '+angle+'°';
  press(byId('iso'),!plane);press(byId('front'),angle===0);press(byId('rear'),angle===180);
  for(const b of byId('materials').children)press(b,b.dataset.m===hi);
  for(const b of byId('rows').querySelectorAll('button')){
    const yes=b.dataset.m===hi;
    b.classList.toggle('accent',yes);b.setAttribute('aria-pressed',String(yes));
  }
  const visible=formed.filter(c=>single?c.y+1===layer:c.y<layer);
  const target=selected===null?null:formed[selected];
  byId('cell').textContent=target?cellText(target):hi?materials[hi][0]+' · 当前范围 '+visible.filter(c=>c.m===hi).length+' 块':cellText(heart);
  let minX=Infinity,minY=Infinity,maxX=-Infinity,maxY=-Infinity;
  function project(x,y,z){
    const u=x*cs+z*sn,v=-x*sn+z*cs,r=[u,-y*Math.cos(el)-v*Math.sin(el),v*Math.cos(el)-y*Math.sin(el)];
    minX=Math.min(minX,r[0]);maxX=Math.max(maxX,r[0]);minY=Math.min(minY,r[1]);maxY=Math.max(maxY,r[1]);
    return r;
  }
  const list=visible.map(c=>{
    const f=(i,j,k)=>project(c.x+i*.476,c.y+j*.476,c.z+k*.476);
    const right=sn>0?1:-1,near=cs>0?-1:1;
    const top=[f(-1,1,-1),f(1,1,-1),f(1,1,1),f(-1,1,1)];
    const side=[f(right,-1,-1),f(right,-1,1),f(right,1,1),f(right,1,-1)];
    const front=[f(-1,-1,near),f(1,-1,near),f(1,1,near),f(-1,1,near)];
    return {c,top,front,side,at:Math.abs(cs)>.66?f(0,0,near):f(right,0,0),d:f(0,0,0)[2]};
  }).sort((a,b)=>b.d-a.d);
  const canvas=byId('schema'),W=canvas.clientWidth,H=canvas.clientHeight;
  const s=Math.min((W-20)/(maxX-minX),(H-14)/(maxY-minY),83);
  const xy=p=>[(p[0]-(minX+maxX)/2)*s+W/2,(p[1]-(minY+maxY)/2)*s+H/2];
  const blocks=list.map(({c,top,front,side,at})=>{
    const paint=materials[c.m][1],present=hi===null||c.m===hi;
    const poly=(ps,f)=>'<polygon points="'+ps.map(p=>xy(p).map(n=>n.toFixed(2)).join(',')).join(' ')+'" fill="'+tint(paint,f)+'" stroke="'+(selected===c.key?'#fffbd9':'#191f27')+'" stroke-width="'+(selected===c.key?2.3:.95)+'"/>';
    const [x,y]=xy(at);
    return '<g data-key="'+c.key+'" opacity="'+(present?1:.14)+'"><title>'+cellText(c)+'</title>'+
      (!plane?poly(top,1.18)+poly(side,Math.abs(sn)>.72?.92:.73):'')+poly(front,1)+
      '<text x="'+x+'" y="'+y+'" style="font-size:'+Math.min(19,Math.max(10,s*.38))+'px">'+c.m+'</text></g>';
  });
  canvas.innerHTML='<svg role="img" aria-label="'+COURT[current].zh+'的多方块结构图" viewBox="0 0 '+W+' '+H+'">'+blocks.join('')+'</svg>';
}
byId('schema').onclick=e=>{const el=e.target.closest('g[data-key]');if(el)choose(formed[Number(el.dataset.key)])};
function turn(a){angle=(a+360)%360;drawPlan()}
byId('iso').onclick=()=>turn(31);
byId('front').onclick=()=>turn(0);
byId('rear').onclick=()=>turn(180);
byId('prev').onclick=()=>turn(angle-90);
byId('next').onclick=()=>turn(angle+90);
byId('layer').oninput=byId('slice').onchange=()=>{selected=null;drawPlan()};
byId('hp').oninput=e=>setHP(Number(e.target.value));
byId('block').onclick=()=>{if(current===0 && shield>0){shield--;setHP(hp)}};
byId('toggleMask').onclick=()=>{
  if(current!==4&&current!==5)return;
  const b=byId('toggleMask'),off=b.getAttribute('aria-pressed')!=='true';
  press(b,off);
  b.textContent=off?'戴回面具':'摘下面具';
  viewer.mask(off);
};
byId('feed').onclick=()=>{if(current===0)shield=Math.min(3,shield+1);setHP(hp+25)};
for(const el of document.querySelectorAll('button[data-v]'))el.onclick=()=>setHP(Number(el.dataset.v));
function route(pack){
  press(byId('pack'),pack);press(byId('solo'),!pack);
  byId('route').innerHTML=pack?
    '<p>在储有灵魂的诅咒之笼上放黑暗祭坛。按仪式类型搭好环境，辅料各占一个基座，最后手持启动物右击祭坛。在《夜班簿》中查阅「两台机器」「缠魂机械手」和「活力核心的母模」。</p>'+
    '<ul><li>摄魂车床 · 锻造仪式，每秒 60 SE，8 秒共 480 SE。手持诅咒注入器。基座上放咒纹机壳、两个齿轮、紫水晶碎片和两块丧钟薄板。</li><li>缄魂匣 · 锻造仪式，每秒 40 SE，6 秒共 240 SE。手持灵魂灯笼。基座上放咒纹机壳、玻璃瓶、两份青金石和两块黑暗布料。</li><li>缠魂机械手 · 活力仪式，每秒 120 SE，12 秒共 1,440 SE。手持机械手。基座上放缠魂曲柄、活力核心、两个缚魂齿轮、两块丧钟薄板和两个咒纹机壳。</li></ul>':
    '<ul><li>摄魂车床 · 工作台中心放诅咒注入器，上放紫水晶碎片，下放咒纹机壳，左右各放一个齿轮。</li><li>缄魂匣 · 中心放灵魂灯笼，上放玻璃瓶，下放咒纹机壳，左右各放一份青金石。</li><li>缠魂机械手 · 中心放机械手，上放活力核心，下放咒纹机壳，左右各放一个缚魂齿轮。</li></ul>';
}
function prepareOrder(){
  const fields=COURT.map((unit,i)=>{
    const label=document.createElement('label');
    const input=document.createElement('input');
    label.textContent=unit.zh;
    input.type='number';input.inputMode='numeric';input.step='1';input.min='0';
    if(unit.limit)input.max=String(unit.limit);
    input.value=String(i===0?1:0);
    input.oninput=recount;
    input.onchange=()=>{input.value=String(amount(input));recount()};
    label.appendChild(input);byId('order').appendChild(label);
    return input;
  });
  function amount(el){
    return Math.max(0,Math.min(el.max?Number(el.max):Number.MAX_SAFE_INTEGER,Math.floor(el.valueAsNumber||0)));
  }
  function list(title,rows){
    return '<div><h3>'+title+'</h3><dl>'+rows.map(([key,n])=>'<div><dt>'+key+'</dt><dd>× '+n.toLocaleString('zh-CN')+'</dd></div>').join('')+'</dl></div>';
  }
  function recount(){
    const display=byId('billResults');
    const counts=fields.map(amount);
    const n=counts.reduce((a,b)=>a+b,0);
    if(fields.some(f=>!f.validity.valid)){
      display.innerHTML='<p role="alert">请输入非负整数。黑骑、主教和战车每种最多 6 名，皇后与国王每种最多 3 名。</p>';return;
    }
    if(!Number.isSafeInteger(n*72)){display.innerHTML='<p role="alert">数量太大，请分批计算。</p>';return}
    if(!n){display.innerHTML='<p>填入任意一种仆从的数量即可查看备料。</p>';return}
    const bill={};
    COURT.forEach((unit,i)=>{
      if(!counts[i])return;
      for(const rows of unit.layers)for(const row of rows)for(const k of row)
        if(k!=='.')bill[k]=(bill[k]||0)+counts[i];
    });
    const materialsNeeded=Object.keys(materials).filter(k=>bill[k]).map(k=>[materials[k][0],bill[k]]);
    const blocks=Object.values(bill).reduce((a,b)=>a+b,0);
    const line=[['精密构件',n],['空法术聚晶',n],['缚魂齿轮',2*n],['红石粉',n],['丧钟薄板',n],['黄铜板',n],['活力核心母模（保留）',1]];
    display.innerHTML='<div class="orderSum">'+n.toLocaleString('zh-CN')+' 名仆从 · 骨架共 '+blocks.toLocaleString('zh-CN')+' 块 · 激活消耗 '+n.toLocaleString('zh-CN')+' 颗活力核心</div><div class="totals">'+
      list('骨架用料 · 含心脏',materialsNeeded)+list('生产上述心脏与核心所需',line)+'</div>'+
      '<p>两条线各生产 '+n.toLocaleString('zh-CN')+' 件，心脏已经计入骨架。若从普通齿轮加工全部缚魂齿轮，另备 '+(2*n).toLocaleString('zh-CN')+' 张丧钟薄板。工坊本身的造价和维修材料另计。</p>';
  }
  byId('emptyBatch').onclick=()=>{for(const f of fields)f.value='0';recount()};
  recount();
}
prepareOrder();
const angles=[...document.querySelectorAll('button[data-shop]')];
for(const view of angles)view.onclick=()=>{
  for(const other of angles){
    press(other,other===view);
    byId('shop-'+other.dataset.shop).hidden=other!==view;
  }
};
byId('pack').onclick=()=>route(true);byId('solo').onclick=()=>route(false);
roster();show(1);route(true);
if(location.hash==='#gaits'&&viewer.play){
  viewer.play('walk');
  document.querySelector('.folio').scrollIntoView();
}
new ResizeObserver(drawPlan).observe(byId('schema'));
