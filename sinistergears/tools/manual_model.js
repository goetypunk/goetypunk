'use strict';
const byId=id=>document.getElementById(id);
function courtViewer(canvas,poster){
  const gl=canvas.getContext('webgl',{alpha:true,antialias:true,preserveDrawingBuffer:true,premultipliedAlpha:false});
  if(!gl){
    byId('spin').hidden=true;
    canvas.hidden=true;
    let active=1,guard=3,damage=0,bare=false;
    function swap(i,d){
      active=i;damage=d;
      poster.src=bare?COURT[i].unmasked[d]:i===0&&guard<3?COURT[i].damagedShield[guard][d]:COURT[i].preview[d];
      poster.alt=COURT[i].zh+['完好','细裂','重伤'][d]+(bare?'摘下面具':'外观');
    }
    return {set:(i,d)=>{bare=false;guard=3;swap(i,d)},stage:d=>swap(active,d),
            mask:off=>{bare=off;swap(active,damage)},guard:s=>{guard=s;swap(active,damage)}};
  }
  const prog=gl.createProgram();
  function shader(type,src){
    const sh=gl.createShader(type);
    gl.shaderSource(sh,src);gl.compileShader(sh);
    if(!gl.getShaderParameter(sh,gl.COMPILE_STATUS))throw Error(gl.getShaderInfoLog(sh));
    gl.attachShader(prog,sh);
  }
  shader(gl.VERTEX_SHADER,'attribute vec3 p;attribute vec2 uv;attribute vec3 light;varying vec2 v;varying vec3 c;void main(){gl_Position=vec4(p,1.);v=uv;c=light;}');
  shader(gl.FRAGMENT_SHADER,'precision mediump float;uniform sampler2D skin;varying vec2 v;varying vec3 c;void main(){vec4 a=texture2D(skin,v);if(a.a<.4) discard;gl_FragColor=vec4(a.rgb*c,1.);}');
  gl.linkProgram(prog);
  if(!gl.getProgramParameter(prog,gl.LINK_STATUS))throw Error(gl.getProgramInfoLog(prog));
  gl.useProgram(prog);
  gl.bindBuffer(gl.ARRAY_BUFFER,gl.createBuffer());
  for(const [name,n,start] of [['p',3,0],['uv',2,3],['light',3,5]]){
    const at=gl.getAttribLocation(prog,name);
    gl.vertexAttribPointer(at,n,gl.FLOAT,false,32,start*4);gl.enableVertexAttribArray(at);
  }
  const tex=gl.createTexture();
  gl.bindTexture(gl.TEXTURE_2D,tex);
  for(const k of [gl.TEXTURE_MAG_FILTER,gl.TEXTURE_MIN_FILTER])gl.texParameteri(gl.TEXTURE_2D,k,gl.NEAREST);
  gl.enable(gl.DEPTH_TEST);
  gl.depthFunc(gl.LEQUAL);
  gl.clearColor(0,0,0,0);
  const rad=Math.PI/180,cos=Math.cos,sin=Math.sin;
  const rot=(x,y,z)=>{
    const a=cos(x*rad),b=cos(y*rad),c=cos(z*rad),d=sin(x*rad),e=sin(y*rad),f=sin(z*rad);
    return [c*b,c*e*d-f*a,c*e*a+f*d,f*b,f*e*d+c*a,f*e*a-c*d,-e,b*d,b*a];
  };
  const mm=(a,b)=>a.map((_,k)=>{
    const i=Math.floor(k/3)*3,j=k%3;
    return a[i]*b[j]+a[i+1]*b[j+3]+a[i+2]*b[j+6];
  });
  const point=(m,v,p=[0,0,0])=>[0,3,6].map((k,i)=>p[i]+m[k]*v[0]+m[k+1]*v[1]+m[k+2]*v[2]);
  const poses=[22,41,-14,31,-13,-18];
  let index=1,damage=0,az=41,el=9,drag=null,valid=false,stamp=0,action=0,frame=0;
  let fit=null,move='leap',tick=0,studs=3,scrubbing=false,bare=false;
  const scrub=byId('frame');
  const plinth=canvas.parentElement.querySelector('.plinth');
  const channels={rx:0,ry:1,rz:2,x:3,y:4,z:5};
  function evaluate(clip,t){
    if(!clip||t<0||(!clip.hold&&t>=clip.times.at(-1)))return {};
    t=Math.min(t,clip.times.at(-1)-.00001);
    const b=clip.times.findIndex(k=>k>t),a=b-1,pts={};
    let w=(t-clip.times[a])/(clip.times[b]-clip.times[a]);
    if(!clip.sampled)w=w*w*(3-2*w);
    for(const [key,values] of Object.entries(clip.joints)){
      const [name,axis]=key.split('.');
      (pts[name]??=[0,0,0,0,0,0])[channels[axis]]=values[a]+w*(values[b]-values[a]);
    }
    return pts;
  }
  const main=['cut','leap','cast','charge','sweep','decree'];
  const names={cut:'挥砍',guard:'举盾',leap:'跳劈',cast:'翻书施法',charge:'冲撞',decree:'王令',imprison:'禁锢',release:'解锁',ready:'换握',sweep:'斜斩',idle:'待机',death:'散架'};
  const steps={walk:'四拍常步',trot:'对角快步',canter:'三拍跑步',gallop:'四拍疾驰'};
  Object.assign(names,steps);
  const choices=[['cut','guard'],['leap','cut',...Object.keys(steps)],['cast'],['charge'],['ready','sweep','cast','imprison','release'],['decree']];
  const timing=byId('gaitTiming'),lanes=byId('groundTracks'),tempo=byId('gaitSpeed');
  const feet=['左后','左前','右后','右前'];
  let rate=Number(tempo.value),track='';
  function footfall(clip){
    const n=clip.contact.length-1,progress=tick/clip.times.at(-1);
    if(track!==move){
      track=move;
      byId('speedRead').textContent=clip.speed.toFixed(1)+' 格 / 秒';
      byId('beatOrder').textContent={
        walk:'左后 → 左前 → 右后 → 右前',trot:'左后＋右前 → 右后＋左前',
        canter:'左后 → 右后＋左前 → 右前',gallop:'左后 → 右后 → 左前 → 右前'
      }[move];
      lanes.replaceChildren();
      feet.forEach((name,leg)=>{
        const row=document.createElement('div'),strip=document.createElement('i');
        row.className='hoofLine';row.append(name,strip);
        for(let i=0;i<n;){
          if(!clip.contact[i][leg]){i++;continue}
          let a=i++;
          while(i<n&&clip.contact[i][leg])i++;
          const support=document.createElement('b');
          support.style.left=a/n*100+'%';support.style.width=(i-a)/n*100+'%';
          strip.append(support);
        }
        lanes.append(row);
      });
    }
    timing.style.setProperty('--at',progress*100+'%');
    const contact=clip.contact[Math.min(n,Math.floor(progress*n))];
    [...lanes.children].forEach((line,i)=>line.classList.toggle('down',!!contact[i]));
    const stance=feet.filter((_,i)=>contact[i]).join('、');
    byId('frameLabel').textContent=stance?stance+' 着地':'四蹄腾空';
    byId('gaitToggle').textContent=action?'暂停':'继续';
  }
  const distance=byId('distance');
  const range=()=>Number(distance.value)-2.875;
  const charge={times:[0,8,10,14,24,28,32,36],joints:{
    'chest.y':[0,.72,.72,0,0,.4,.4,0],'chest.rx':[0,3.2,3.2,-2.8,-2.8,5.2,2,0],
    'ram.z':[0,3,3,-4,-4,2.55,1.3,0],'body.z':[0,2,2,-3,-12,-15,-15,-15]
  },hold:true};
  for(const key of ['wheelR0','wheelR1','wheelL0','wheelL1'])charge.joints[key+'.rx']=[0,0,0,-94,-301,-360,-360,-360];
  function clipFor(name){return name==='charge'?charge:COURT[index].gaits?.[name]??COURT[index].rig.clips?.[name]}
  function titles(key){return key==='cast'&&index===4?'远射':key==='cut'&&index===0?'劈砍':names[key]}
  function buttons(){
    const row=byId('moves');
    row.replaceChildren();
    for(const id of [...choices[index],'idle','death']){
      const b=document.createElement('button');
      b.type='button';b.textContent=titles(id);b.dataset.cue=id;
      b.addEventListener('click',()=>play(id));
      row.appendChild(b);
    }
  }
  function label(){
    const leap=move==='leap',u=Math.min(1,tick/20);
    const reach=range()*u;
    scrub.value=tick;
    byId('distanceBox').hidden=!leap;
    byId('gap').textContent=Number(distance.value).toFixed(2)+' 格　跳程 '+range().toFixed(2)+' 格';
    const title=leap?tick<.1?'跳劈':tick<10?'举剑':tick<16?'蓄势':tick<20?'纵劈':tick<24?'落地':'收剑':
      move==='ready'&&tick>.1?tick<2.5?'松开右手':tick<5.25?'翻腕换握':tick<7?'握紧剑柄':'正手备战':
      move==='sweep'&&tick>.1?tick<8?'转身提剑':tick<11?'踏步蓄力':tick<12.75?'斜斩':tick<13.25?'命中':tick<18?'顺势送剑':tick<27?'收剑':'正手备战':
      move==='cut'&&tick>.1?tick<4?'引剑':tick<8?'出刃':'收剑':titles(move);
    byId('moveName').textContent=title;
    const hint={idle:'齿轮止动',death:'机件脱落',imprison:'禁锢 5 秒',release:'胸门开启',decree:'赐福 15 秒',guard:'格挡 1 次',
      charge:'贯穿 28',ready:'左手托剑，右手换握',sweep:'扇形 40',cast:index===4?'远射 20':'晚祷之矢 13',cut:index===0?'近战 9':'斜斩 20'};
    timing.hidden=!steps[move];
    if(!timing.hidden)footfall(clipFor(move));
    else byId('frameLabel').textContent=tick<=0?'点选动作或拖动逐帧查看':leap?'前进 '+reach.toFixed(2)+' 格　跃高 '+(20*u*(1-u)).toFixed(2)+' 格':
        (tick/20).toFixed(2)+' 秒　'+hint[move];
    byId('action').setAttribute('aria-pressed',String(move===main[index]));
    byId('slash').setAttribute('aria-pressed',String(index===1&&move==='cut'));
    for(const b of byId('moves').children)b.setAttribute('aria-pressed',String(b.dataset.cue===move));
  }
  function geometry(pct,sample=false,time=tick){
    const rig=COURT[index].rig;
    const clip=clipFor(move),pose=evaluate(clip,time);
    const mats={},base=mm(rot(el,0,0),rot(0,az,0));
    const attack=sin(Math.PI*pct), cycle=sin(4*Math.PI*pct)*attack;
    const pieces=[];
    let minX=1e5,minY=1e5,maxX=-1e5,maxY=-1e5;
    for(const node of rig.parts){
      const n=node.name;
      if(bare&&(n==='masque'||n==='relic'))continue;
      if(!(bare&&n==='underface')&&(node.damage>damage||(node.until??2)<damage))continue;
      if(node.parent&&!mats[node.parent])continue;
    if(index===0&&((n==='shield'&&studs===0)||(n==='guard2'&&studs<2)||(n==='guard3'&&studs<3)
        ||(n==='split1'&&studs!==1)||(n==='split2'&&studs>2)))continue;
      const parent=mats[node.parent]||{p:[0,0,0],m:base};
      const off=node.pivot.slice(),r=node.rotation.slice();
      const left=n.endsWith('L')?1:-1;
      if(clip){
        if(pose[n])for(let i=0;i<3;i++){r[i]+=pose[n][i];off[i]+=pose[n][i+3]}
        if(move==='leap'&&n==='body'){
          // Compact displacement keeps the entire figure legible in a close view.
          const f=Math.min(1,time/20);
          off[1]-=44*f*(1-f);
          off[2]-=range()*2.2*f;
        }
      }
      const p=point(parent.m,off,parent.p),m=mm(parent.m,rot(...r));
      mats[n]={p,m};
      for(const [x,y,z,w,h,d,u,v,b] of node.boxes){
        const W=w+2*b,H=h+2*b,D=d+2*b;
        if(sample){
          const C=point(m,[x+w/2,y+h/2,z+d/2],p);
          const dx=(Math.abs(m[0])*W+Math.abs(m[1])*H+Math.abs(m[2])*D)/2;
          const dy=(Math.abs(m[3])*W+Math.abs(m[4])*H+Math.abs(m[5])*D)/2;
          minX=Math.min(minX,C[0]-dx);maxX=Math.max(maxX,C[0]+dx);
          minY=Math.min(minY,C[1]-dy);maxY=Math.max(maxY,C[1]+dy);
          continue;
        }
        const origin=point(m,[x-b,y-b,z-b],p);
        const faces=[
          [[0,0,D],[W,0,0],[0,0,-D],[0,-1,0],u+d,v,w,d],
          [[0,H,D],[W,0,0],[0,0,-D],[0,1,0],u+d+w,v,w,d],
          [[0,0,0],[W,0,0],[0,H,0],[0,0,-1],u+d,v+d,w,h],
          [[W,0,D],[-W,0,0],[0,H,0],[0,0,1],u+2*d+w,v+d,w,h],
          [[0,0,D],[0,0,-D],[0,H,0],[-1,0,0],u,v+d,d,h],
          [[W,0,0],[0,0,D],[0,H,0],[1,0,0],u+d+w,v+d,d,h]];
        for(const [a,du,dv,nrm,tx,ty,tw,th] of faces){
          const normal=point(m,nrm);
          if(normal[2]>=-.0001)continue;
          const o=point(m,a,origin),A=point(m,du),B=point(m,dv);
          const light=.78+.38*(-.48*normal[0]-.77*normal[1]-.53*normal[2]);
          const hue=[1.05*light,1.025*light,light+.14*Math.max(normal[0],0)];
          const Q=[];
          for(const [i,j] of [[0,0],[1,0],[1,1],[0,1]]){
            const q=o.map((v,k)=>v+A[k]*i+B[k]*j);
            minX=Math.min(minX,q[0]);maxX=Math.max(maxX,q[0]);
            minY=Math.min(minY,q[1]);maxY=Math.max(maxY,q[1]);
            Q.push([...q,(tx+i*tw)/rig.size,(ty+j*th)/rig.size,...hue]);
          }
          pieces.push(Q);
        }
      }
    }
    if(sample)return {minX,maxX,minY,maxY};
    const ratio=canvas.width/canvas.height;
    if(clip&&(action||scrubbing)&&!fit){
      // One camera for the entire clip. Fit the widest blade sweep before playback.
      for(let t=0;t<=clip.times.at(-1);t++){
        const q=geometry(0,true,t);
        minX=Math.min(minX,q.minX);maxX=Math.max(maxX,q.maxX);
        minY=Math.min(minY,q.minY);maxY=Math.max(maxY,q.maxY);
      }
    }
    const temp={cx:(minX+maxX)/2,cy:(minY+maxY)/2,s:Math.min(1.63*ratio/(maxX-minX),1.46/(maxY-minY))};
    if(!fit||(!action&&!scrubbing))fit=temp;
    let {cx,cy,s}=fit;
    if(clip?.contact){
      plinth.style.top=(48-50*cy*s)+'%';
      plinth.style.left=(50-50*cx*s/ratio)+'%';
      plinth.style.transform='translate(-50%,-50%)';
      plinth.style.width=Math.max(32,Math.min(96,4600*s/ratio))+'%';
      plinth.style.height=(3+Math.abs(sin(el*rad))*13)+'%';
    }else if(plinth.style.top)plinth.removeAttribute('style');
    if(pct&&!clip){s=Math.min(s,temp.s*1.12);cx+=attack*(temp.cx-cx)*.4;cy+=attack*(temp.cy-cy)*.4}
    const verts=new Float32Array(pieces.length*48);
    let at=0;
    for(const quad of pieces)for(const k of [0,1,2,0,2,3]){
      const q=quad[k];
      verts[at++]=(q[0]-cx)*s/ratio;
      verts[at++]=-(q[1]-cy)*s+.04;
      verts[at++]=q[2]*.0045;
      for(let j=3;j<8;j++)verts[at++]=q[j];
    }
    return verts;
  }
  function draw(){
    if(!valid)return;
    const ratio=Math.min(2,window.devicePixelRatio||1);
    const w=Math.max(2,Math.round(canvas.clientWidth*ratio)),h=Math.max(2,Math.round(canvas.clientHeight*ratio));
    if(canvas.width!==w||canvas.height!==h){canvas.width=w;canvas.height=h;fit=null}
    const clip=clipFor(move);
    let pct=action?(performance.now()-action)/(clip?clip.times.at(-1)*(clip.contact?50/rate:88):1540):0;
    if(clip?.contact)pct%=1;
    if(clip&&action)tick=clip.times.at(-1)*pct;
    if(pct>=1){
      action=0;
      if(clip?.hold){tick=clip.times.at(-1);scrubbing=true}
      else {tick=0;fit=null}
    }
    if(clip)label();
    const verts=geometry(action?pct:0);
    gl.viewport(0,0,w,h);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
    gl.bufferData(gl.ARRAY_BUFFER,verts,gl.DYNAMIC_DRAW);
    gl.drawArrays(gl.TRIANGLES,0,verts.length/8);
    canvas.hidden=false;poster.hidden=true;
    if(action)request();
  }
  function request(){if(!frame)frame=requestAnimationFrame(()=>{frame=0;draw()})}
  function set(i,d,keep=false){
    index=i;damage=d;action=0;fit=null;
    if(!keep){
      az=poses[i];el=9;studs=3;tick=0;scrubbing=false;bare=false;
      move=main[i];buttons();
      scrub.max=clipFor(move).times.at(-1);
      byId('action').removeAttribute('aria-pressed');
      if(move)label();
    }
    const id=++stamp,src=COURT[i];
    poster.src=src.preview[d];poster.alt=src.zh+'外观';
    const img=new Image();
    img.onload=()=>{
      if(stamp!==id)return;
      gl.bindTexture(gl.TEXTURE_2D,tex);
      gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,gl.RGBA,gl.UNSIGNED_BYTE,img);
      valid=true;request();
    };
    img.src=src.skins[d];
  }
  canvas.addEventListener('pointerdown',e=>{drag=[e.clientX,e.clientY,az,el];canvas.setPointerCapture(e.pointerId)});
  canvas.addEventListener('pointermove',e=>{
    if(!drag)return;
    az=drag[2]-(e.clientX-drag[0])*.65;
    el=Math.max(-32,Math.min(54,drag[3]-(e.clientY-drag[1])*.5));fit=null;
    request();
  });
  for(const evt of ['pointerup','pointercancel','lostpointercapture'])canvas.addEventListener(evt,()=>{drag=null});
  byId('left').onclick=()=>{az-=30;fit=null;request()};
  byId('right').onclick=()=>{az+=30;fit=null;request()};
  byId('straight').onclick=()=>{az=el=0;fit=null;request()};
  function play(name){
    if(steps[name]&&!steps[move]){az=-77;el=4}
    if(!steps[name]&&steps[move]){az=poses[index];el=9}
    move=name;tick=0;fit=null;scrubbing=false;
    scrub.max=clipFor(name).times.at(-1);
    action=performance.now();request();
  }
  byId('gaitSide').onclick=()=>{az=-83;el=3;fit=null;request()};
  byId('gaitToggle').onclick=()=>{
    action=action?0:performance.now()-tick*50/rate;
    scrubbing=!action;label();request();
  };
  tempo.onchange=()=>{
    rate=Number(tempo.value);
    if(action&&steps[move])action=performance.now()-tick*50/rate;
    request();
  };
  byId('action').onclick=()=>play(main[index]);
  distance.oninput=()=>{fit=null;label();request()};
  byId('slash').onclick=()=>play('cut');
  scrub.oninput=e=>{
    if(!scrubbing&&!action)fit=null;
    scrubbing=true;action=0;tick=Number(e.target.value);label();request();
  };
  new ResizeObserver(request).observe(canvas);
  return {set,play,stage:d=>{if(d!==damage)set(index,d,true)},mask:off=>{bare=off;fit=null;request()},
          guard:k=>{if(studs!==k){studs=k;fit=null;request()}}};
}
