"use strict";
const $=q=>document.querySelector(q), $$=q=>Array.from(document.querySelectorAll(q));
const catalog=JSON.parse($("#data").textContent), layouts=JSON.parse($("#shapes").textContent);
const pi=Math.PI,rad=pi/180,clamp=(n,a,b)=>Math.max(a,Math.min(n,b)),mix=(a,b,t)=>a+(b-a)*t;
const ease=n=>{n=clamp(n,0,1);return n*n*(3-2*n)},wheel=(v,h=.7)=>Math.floor(v)+ease((v-Math.floor(v)-h)/(1-h));
const palette=[["#8dd9ff","23,70,115"],["#ff9977","121,40,44"]];
const skills=[
 [["正面重劈","等剑举过王冠，横移两格以上，避开正前方的剑痕。"],
  ["三道长廊","三道平行的金光封住长廊。站到相邻两道光之间。"],
  ["双重地震","先退到五格半以外。前足落地后，立刻踏回内圈。"],
  ["封行与列","战车沿目标所在的行与列行进。斜走到相邻棋格。"],
  ["弧形横扫","剑锋从一侧荡向另一侧，扫过两百度。绕到王座背后。"]],
 [["双斩与纵劈","六足随剑逼近，每刀最多进半格有余。绕到侧后方避开两斩，留意最后一剑沿中线劈下。"],
  ["三轮散射","每轮都有一道射线穿过原位。先离开中线，随扇面换位。"],
  ["交错践踏","左右六足交替落地。躲开两侧的足印，退到七格外。"],
  ["斜线转直线","主教走斜线，随后黑车封行列。先向一侧移动，再让出直线。"],
  ["回旋剑风","先王旋身踏进两步。让出亮起的内圈，在第二圈剑风到来前贴近新的落点。"]]
];
const names={idle:"待机",intro:"登场",march:"六足巡行",court:"行棋",shift:"王躯倒悬",fall:"阵亡"};
const st={phase:1,opened:1,act:"rage1",skill:0,t:0,paused:matchMedia("(prefers-reduced-motion: reduce)").matches,
 spin:false,trail:true,speed:1,yaw:-28,elev:10,zoom:1,view:"full",now:0,point:[0,4.2],ledger:[]};
const layout=()=>layouts[st.phase][st.skill],attack=()=>/^(strike|rage)/.test(st.act);
const duration=()=>catalog.duration[st.act],skillName=()=>catalog.titles[st.phase][st.skill];
const current=()=>attack()?skillName():names[st.act],spell=()=>(st.phase?"rage":"strike")+(st.skill+1);
const title=()=>st.phase?"倒悬王朝":"白骨王朝";
const checked=(node,on)=>node.setAttribute("aria-pressed",on?"true":"false");
function askDraw(){dirty=true}
let dirty=true,sceneDirty=true,modelReady=false;
const canvas=$("#glass");
let gl=null;
try{gl=canvas.getContext("webgl2",{alpha:true,antialias:true,depth:true,premultipliedAlpha:false,preserveDrawingBuffer:true,powerPreference:"low-power"})}catch(_){}
function setupGL(){
 const shader=(type,source)=>{
   const sh=gl.createShader(type);gl.shaderSource(sh,source);gl.compileShader(sh);
   if(!gl.getShaderParameter(sh,gl.COMPILE_STATUS))throw Error(gl.getShaderInfoLog(sh));
   return sh;
 };
 const program=gl.createProgram();
 gl.attachShader(program,shader(gl.VERTEX_SHADER,`#version 300 es
 precision highp float;
 layout(location=0) in vec3 localPos;
 layout(location=1) in vec3 normal;
 layout(location=2) in vec2 uv;
 layout(location=3) in float part;
 uniform highp sampler2D bones;
 uniform mat3 view;
 uniform vec3 aim;
 uniform vec2 projection;
 out vec2 coords;
 flat out vec3 direction;
 void main(){
   int i=int(part+0.5);
   vec4 a=texelFetch(bones,ivec2(0,i),0);
   vec4 b=texelFetch(bones,ivec2(1,i),0);
   vec4 c=texelFetch(bones,ivec2(2,i),0);
   vec4 p=vec4(localPos,1.);
   vec3 world=vec3(dot(a,p),dot(b,p),dot(c,p));
   vec3 v=view*(world-aim);
   direction=view*vec3(dot(a.xyz,normal),dot(b.xyz,normal),dot(c.xyz,normal));
   gl_Position=vec4(v.xy*projection,v.z/350.,1.);
   coords=uv;
 }`));
 gl.attachShader(program,shader(gl.FRAGMENT_SHADER,`#version 300 es
 precision highp float;
 uniform sampler2D cloth;
 uniform sampler2D glow;
 uniform sampler2D lateSkin;
 uniform sampler2D lateGlow;
 uniform float mixPhase;
 uniform float heat;
 in vec2 coords;
 flat in vec3 direction;
 out vec4 color;
 void main(){
   vec4 col=mix(texture(cloth,coords),texture(lateSkin,coords),mixPhase);
   if(col.a<0.25)discard;
   vec4 fire=mix(texture(glow,coords),texture(lateGlow,coords),max(heat,mixPhase));
   vec3 n=normalize(direction);
   float lum=.73+.425*dot(n,vec3(-.46,-.79,-.56));
   vec3 metal=col.rgb*lum*vec3(1.05,1.015,1.01);
   metal+=vec3(.008,.025,.062)*max(n.x,0.)+vec3(.024,.012,.008)*max(-n.y,0.);
   color=vec4(mix(metal,col.rgb*1.12+fire.rgb*(.18+heat*.45),fire.a),1.);
 }`));
 gl.linkProgram(program);
 if(!gl.getProgramParameter(program,gl.LINK_STATUS))throw Error(gl.getProgramInfoLog(program));
 gl.useProgram(program);
 gl.enable(gl.DEPTH_TEST);gl.depthFunc(gl.LEQUAL);gl.clearColor(0,0,0,0);
 const at=name=>gl.getUniformLocation(program,name);
 for(let [i,k] of ["bones","cloth","glow","lateSkin","lateGlow"].entries())gl.uniform1i(at(k),i);
 return Object.fromEntries(["view","aim","projection","mixPhase","heat"].map(k=>[k,at(k)]));
}
function texture(){
 const tex=gl.createTexture();
 gl.bindTexture(gl.TEXTURE_2D,tex);
 for(let name of [gl.TEXTURE_MAG_FILTER,gl.TEXTURE_MIN_FILTER])gl.texParameteri(gl.TEXTURE_2D,name,gl.NEAREST);
 for(let name of [gl.TEXTURE_WRAP_S,gl.TEXTURE_WRAP_T])gl.texParameteri(gl.TEXTURE_2D,name,gl.CLAMP_TO_EDGE);
 return tex;
}
function atlas(src){
 return new Promise((ok,no)=>{
  const im=new Image();
  im.onload=()=>{
   const t=texture();
   gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,gl.RGBA,gl.UNSIGNED_BYTE,im);
   ok(t);
  };
  im.onerror=no;im.src=src;
 });
}

function bake(data){
 const v=[], index=Object.create(null),size=data.size;
 const parts=data.parts.map((node,i)=>{
   index[node.name]=i;
   for(const [x,y,z,w,h,d,u,l,e] of node.boxes){
     const W=w+2*e,H=h+2*e,D=d+2*e;
     function face(origin,a,b,n,tx,ty,tw,th){
       for(const [p,q] of [[0,0],[1,0],[1,1],[0,0],[1,1],[0,1]]){
         let pos=[x-e,y-e,z-e];
         for(let j=0;j<3;j++)pos[j]+=origin[j]+a[j]*p+b[j]*q;
         v.push(...pos,...n,(tx+.015+(tw-.03)*p)/size,(ty+.015+(th-.03)*q)/size,i);
       }
     }
     face([0,0,D],[W,0,0],[0,0,-D],[0,-1,0],u+d,l,w,d);
     face([0,H,D],[W,0,0],[0,0,-D],[0,1,0],u+d+w,l,w,d);
     face([0,0,0],[W,0,0],[0,H,0],[0,0,-1],u+d,l+d,w,h);
     face([W,0,D],[-W,0,0],[0,H,0],[0,0,1],u+2*d+w,l+d,w,h);
     face([0,0,D],[0,0,-D],[0,H,0],[-1,0,0],u,l+d,d,h);
     face([W,0,0],[0,0,D],[0,H,0],[1,0,0],u+d+w,l+d,d,h);
   }
   return {parent:node.parent==null?-1:index[node.parent],p:node.pivot,r:node.rotation};
 });
 const vertex=gl.createVertexArray();gl.bindVertexArray(vertex);
 const buffer=gl.createBuffer();gl.bindBuffer(gl.ARRAY_BUFFER,buffer);
 gl.bufferData(gl.ARRAY_BUFFER,new Float32Array(v),gl.STATIC_DRAW);
 for(let [i,dim,start] of [[0,3,0],[1,3,3],[2,2,6],[3,1,8]]){
   gl.enableVertexAttribArray(i);
   gl.vertexAttribPointer(i,dim,gl.FLOAT,false,36,start*4);
 }
 let frames={};
 for(let [k,clip] of Object.entries(data.clips)){
   const tracks=[];
   for(let [id,values] of Object.entries(clip.joints)){
     let [name,channel]=id.split("."),offset=["rx","ry","rz","x","y","z"].indexOf(channel);
     if(!Object.hasOwn(index,name))throw Error("无法解析关节 "+name);
     tracks.push([index[name]*6+offset,values]);
   }
   frames[k]={times:clip.times,hold:clip.hold,sampled:clip.sampled,tracks};
 }
 const palette=texture();
 gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA32F,3,parts.length,0,gl.RGBA,gl.FLOAT,null);
 return {parts,vertex,count:v.length/9,index,frames,palette,world:new Float32Array(parts.length*12),
   pose:new Float64Array(parts.length*6),local:new Float64Array(12),sheets:[]};
}
function sample(model,name,t,weight=1){
 const clip=model.frames[name];if(!clip||t<0||weight<=0)return;
 const {times,tracks}=clip;
 if(!clip.hold&&t>times[times.length-1])return;
 let j=0;while(j<times.length-2&&t>=times[j+1])j++;
 let f=clamp((t-times[j])/(times[j+1]-times[j]),0,1);
 if(!clip.sampled)f=ease(f);
 for(const [k,v] of tracks)model.pose[k]+=weight*mix(v[j],v[j+1],f);
}

function matrices(model){
 const W=model.world,D=model.pose,L=model.local;
 for(let i=0;i<model.parts.length;i++){
    const {parent,p,r}=model.parts[i],k=6*i;
    const rx=(r[0]+D[k])*rad,ry=(r[1]+D[k+1])*rad,rz=(r[2]+D[k+2])*rad;
    const a=Math.cos(rx),b=Math.cos(ry),c=Math.cos(rz),d=Math.sin(rx),e=Math.sin(ry),f=Math.sin(rz);
    L[0]=b*c;L[1]=d*e*c-a*f;L[2]=a*e*c+d*f;L[3]=p[0]+D[k+3];
    L[4]=b*f;L[5]=d*e*f+a*c;L[6]=a*e*f-d*c;L[7]=p[1]+D[k+4];
    L[8]=-e;L[9]=d*b;L[10]=a*b;L[11]=p[2]+D[k+5];
    if(parent<0){W.set(L,i*12);continue}
    for(let j=0;j<12;j+=4){
      const o=12*parent+j,v=12*i+j,P=W[o],Q=W[o+1],R=W[o+2];
      W[v]=P*L[0]+Q*L[4]+R*L[8];
      W[v+1]=P*L[1]+Q*L[5]+R*L[9];
      W[v+2]=P*L[2]+Q*L[6]+R*L[10];
      W[v+3]=P*L[3]+Q*L[7]+R*L[11]+W[o+3];
    }
 }
}
let uniforms,rig;
function fit(c){
 const pr=Math.min(2,window.devicePixelRatio||1);
 const w=Math.max(1,Math.round(c.clientWidth*pr)),h=Math.max(1,Math.round(c.clientHeight*pr));
 if(w!==c.width||h!==c.height){c.width=w;c.height=h}
 return [w,h];
}
function pose(m,t) {
 m.pose.fill(0);
 const add=(name,k,x)=>{m.pose[m.index[name]*6+k]+=x};
 const phase=st.act==="shift"?t/32:st.phase;
 sample(m,"change",phase);
 const age=t,clock=st.act==="intro"?Math.max(0,t-35):t;
 if(st.act!=="fall"){
  let tooth=wheel(clock/14,.7)*(phase>.52?-1:1);
  for(const [name,q] of [["orrery",30],["watch",-45],["hiddenSun",-30],["bearingR",45],["bearingL",-45]])add(name,2,tooth*q);
  const life=st.act==="intro"?ease((t-15)/30):1;
  add("oracle",4,-life*.91*Math.sin(age*.082));
  add("aureole",2,life*.028*Math.sin(age*.053)/rad);
  add("carriage",4,-life*.64*Math.sin(age*.067));
  for(let i=0;i<2;i++){
    const side=i?"L":"R";
    add("flap"+side,0,life*Math.sin(age*.094+i*2)*.049/rad);
    add("pennon"+side+"1",2,life*Math.sin(age*.085+i*1.1)*.045/rad);
  }
  if(st.act==="court")add(phase>.52?"ancestor":"visage",0,.108/rad);
 }
 if(st.act!=="idle"&&st.act!=="shift")sample(m,st.act==="march"&&phase===1?"march2":st.act,t);
 matrices(m);
 return phase;
}
function pivot(m,name){
 const i=12*m.index[name],W=m.world;
 return [W[i+3],W[i+7],W[i+11]];
}
function swordPoint(m){
 const i=12*m.index.edgeFang,W=m.world;
 return [W[i+3]-5*W[i+1],W[i+7]-5*W[i+5],W[i+11]-5*W[i+9]];
}
// Calculate a single framing for the complete motion, so an overhead cut
// does not cause the camera to zoom out and recoil with the weapon.
const ranges=new Map();
function prepare(m){
 const key=st.phase+st.act;
 if(ranges.has(key))return ranges.get(key);
 const W=m.world,tips=[],body=[];
 const boxes=[];
 for(let [i,p] of catalog.parts.entries()){
  if(!p.boxes.length)continue;
  const lo=[Infinity,Infinity,Infinity],hi=[-Infinity,-Infinity,-Infinity];
  for(let b of p.boxes)for(let k=0;k<3;k++){
   lo[k]=Math.min(lo[k],b[k]-b[8]);hi[k]=Math.max(hi[k],b[k]+b[k+3]+b[8]);
  }
  boxes.push([12*i,...lo.map((a,j)=>(a+hi[j])/2),...lo.map((a,j)=>(hi[j]-a)/2)]);
 }
 for(let step=0;step<=duration()*2;step++){
  pose(m,step/2);tips.push(swordPoint(m));
  if(step%2)continue;
  const lo=[Infinity,Infinity,Infinity],hi=[-Infinity,-Infinity,-Infinity];
  for(let [i,x,y,z,rx,ry,rz] of boxes){
   for(let j=0;j<3;j++,i+=4){
    let u=W[i]*x+W[i+1]*y+W[i+2]*z+W[i+3];
    let h=Math.abs(W[i])*rx+Math.abs(W[i+1])*ry+Math.abs(W[i+2])*rz;
    lo[j]=Math.min(lo[j],u-h);hi[j]=Math.max(hi[j],u+h);
   }
  }
  body.push({lo,hi});
 }
 const out={tips,body};ranges.set(key,out);return out;
}
function camera(m,views,vecX,vecY){
 if(st.view==="sword"){
  const hand=pivot(m,"blade"),tip=swordPoint(m);
  return [hand.map((u,k)=>mix(u,tip[k],.38)),165,165];
 }
 if(st.view==="detail"){
  const eye=pivot(m,st.opened>.52?"ancestor":"visage");
  eye[2]-=7;
  return [eye,108,108];
 }
 // Extreme horizontal and vertical extents for this viewing direction.
 const norm=(a,b,c)=>Math.abs(a)+Math.abs(b)+Math.abs(c);
 const proj=(v,x,y,z)=>v[0]*x+v[1]*y+v[2]*z;
 let x1=Infinity,x2=-Infinity,y1=Infinity,y2=-Infinity;
 for(let {lo,hi} of views.body){
  const [x,y,z]=lo.map((a,j)=>(a+hi[j])/2),[w,h,d]=hi.map((a,j)=>(a-lo[j])/2);
  let u=proj(vecX,x,y,z),v=proj(vecY,x,y,z);
  let r=norm(vecX[0]*w,0,vecX[2]*d),s=norm(vecY[0]*w,vecY[1]*h,vecY[2]*d);
  x1=Math.min(x1,u-r);x2=Math.max(x2,u+r);
  y1=Math.min(y1,v-s);y2=Math.max(y2,v+s);
 }
 let x=(x1+x2)/2,y=(y1+y2)/2;
 if(st.act==="idle"||st.act==="march"||st.act==="court")x*=.38;
 let aim=vecX.map((u,i)=>u*x+vecY[i]*y);
 return [aim,Math.max(240,(x2-x1)*1.045),Math.max(270,(y2-y1)*1.065)];
}
function drawModel(){
 if(!gl||!modelReady)return;
 const m=rig,[w,h]=fit(canvas),views=prepare(m);
 let a=st.yaw*rad,e=st.elev*rad,b=Math.cos(a),c=Math.sin(a),s=Math.sin(e),t=Math.cos(e);
 const x=[b,0,c],y=[s*c,t,-s*b],z=[-t*c,s,t*b];
 st.opened=pose(m,st.t);
 const [aim,span,rise]=camera(m,views,x,y);
 const zoom=st.zoom*Math.min(w/span,h/rise);
 gl.viewport(0,0,w,h);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
 gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,m.palette);
 gl.texSubImage2D(gl.TEXTURE_2D,0,0,0,3,m.parts.length,gl.RGBA,gl.FLOAT,m.world);
 for(let i=0;i<4;i++){gl.activeTexture(gl.TEXTURE1+i);gl.bindTexture(gl.TEXTURE_2D,m.sheets[i])}
 gl.uniformMatrix3fv(uniforms.view,false,[b,s*c,-t*c, 0,t,s, c,-s*b,t*b]);
 gl.uniform3fv(uniforms.aim,aim);
 gl.uniform2f(uniforms.projection,zoom*2/w,-zoom*2/h);
 gl.uniform1f(uniforms.mixPhase,ease((st.opened-.27)/.48));gl.uniform1f(uniforms.heat,0);
 gl.bindVertexArray(m.vertex);
 gl.drawArrays(gl.TRIANGLES,0,m.count);
 $("#angle").textContent=String(Math.round((st.yaw%360+360)%360)%360).padStart(3,"0")+"°  /  "+st.zoom.toFixed(1)+"×";
 const path=$("#path"),pen=path.getContext("2d");fit(path);pen.clearRect(0,0,w,h);
 const tipLabel=st.view==="sword"&&st.trail?"金色箭头指示刃向":"拖动旋转　·　滚轮缩放";
 if($("#tip").textContent!==tipLabel)$("#tip").textContent=tipLabel;
 if(!st.trail)return;
 function screen(p){
  let xx=w/2,yy=h/2;
  for(let i=0;i<3;i++){xx+=zoom*x[i]*(p[i]-aim[i]);yy+=zoom*y[i]*(p[i]-aim[i])}
  return [xx,yy];
 }
 const tip=screen(swordPoint(m));
 let line=[...views.tips.slice(Math.max(0,Math.floor(st.t*2)-12),Math.ceil(st.t*2)).map(screen),tip];
 pen.save();pen.lineCap="round";pen.shadowColor=pen.strokeStyle=palette[st.phase][0];
 pen.shadowBlur=6;
 for(let i=1;i<line.length;i++){
  pen.beginPath();pen.moveTo(...line[i-1]);pen.lineTo(...line[i]);
  pen.globalAlpha=.78*i/line.length;pen.lineWidth=(1+i*3/line.length)*Math.max(1,w/850);pen.stroke();
 }
 pen.globalAlpha=.85;pen.shadowBlur=4;pen.lineWidth=Math.max(1.5,w/470);pen.strokeStyle="#fff1cd";
 pen.beginPath();pen.arc(...tip,Math.max(4,w/160),0,2*pi);pen.stroke();
 // The gold arrow is the cutting edge (-local X), independent of the
 // tip's previous or next position. It rolls with the weapon's tang.
 if(st.view==="sword"){
  const i=m.index.blade*12,W=m.world;
  let at=(x,y)=>screen([i,i+4,i+8].map(j=>W[j+3]+W[j]*x+W[j+1]*y));
  let p=at(-6,-71),q=at(-23,-71),a=Math.atan2(q[1]-p[1],q[0]-p[0]);
  const len=Math.hypot(q[1]-p[1],q[0]-p[0]),unit=Math.min(len*.25,Math.max(5,w/100));
  if(len>5){
   pen.globalAlpha=.98;pen.shadowColor="#150b02";pen.shadowBlur=4;pen.lineWidth=Math.max(2,w/320);
   pen.strokeStyle="#ffcb64";pen.beginPath();pen.moveTo(...p);pen.lineTo(...q);
   for(let j of [-1,1]){pen.moveTo(...q);pen.lineTo(q[0]-unit*Math.cos(a+.48*j),q[1]-unit*Math.sin(a+.48*j))}
   pen.stroke();
  }
 }
 pen.restore();
}
function flat(){
 modelReady=false;gl=null;canvas.hidden=true;
 $("#still").hidden=false;$("#still").src=catalog.poster[st.phase];
 $("#tip").textContent="无 WebGL 2，显示静态图　·　可试走位";$("#angle").textContent="";
 for(const btn of $$(".tools button"))btn.disabled=true;
 $("#path").hidden=true;
}
async function loadRig(){
 if(!gl){flat();return}
 try{
   uniforms=setupGL();
   rig=bake(catalog);
   rig.sheets=await Promise.all(catalog.skin.map(atlas));
   modelReady=true;askDraw();
 }catch(e){console.warn("3D 模型加载失败。",e);flat()}
}
canvas.addEventListener("webglcontextlost",flat);
function backdrop(){
 const bg=$("#scenery"),[w,h]=fit(bg),ctx=bg.getContext("2d");
 ctx.clearRect(0,0,w,h);
 const x=w/2,y=h*.49,r=Math.min(h*.442,w*.43),[ink,tint]=palette[st.phase];
 const g=ctx.createRadialGradient(x,y,0,x,y,r*1.1);
 g.addColorStop(0,"rgba("+tint+",.75)");g.addColorStop(.7,"rgba("+tint+",.21)");g.addColorStop(1,"rgba("+tint+",0)");
 ctx.fillStyle=g;ctx.fillRect(0,0,w,h);
 const point=(a,d)=>[x+Math.cos(a)*d,y+Math.sin(a)*d];
 ctx.lineWidth=w>900?1.5:1;
 function line(a,b,col){ctx.beginPath();ctx.moveTo(...a);ctx.lineTo(...b);ctx.strokeStyle=col;ctx.stroke()}
 function diamond(x,y,n,c){ctx.fillStyle=c;ctx.beginPath();ctx.moveTo(x,y-n);ctx.lineTo(x+n,y);ctx.lineTo(x,y+n);ctx.lineTo(x-n,y);ctx.fill()}
 for(let scale of [1.01,1,.95,.94,.79,.64]){
  ctx.beginPath();ctx.arc(x,y,r*scale,0,2*pi);ctx.strokeStyle=ink+(scale===1?"4b":"1e");ctx.stroke();
 }
 for(let i=0;i<120;i++){
    let a=pi*i/60;line(point(a,r),point(a,r*(i%5===0?.89:.96)),ink+(i%5===0?"4c":"32"));
    if(i%10===0)diamond(...point(a,r*.925),r*.019,ink+"76");
 }
 for(let sign of [-1,1])for(let n=0;n<3;n++){
   ctx.beginPath();ctx.moveTo(x,h*.017+n*6);
   ctx.bezierCurveTo(x+sign*r*.5,h*.06+n*4,x+sign*(r*1.08-n*5),y*.52,x+sign*(r*1.08-n*5),y);
   ctx.lineTo(x+sign*(r*1.08-n*5),h*.91);ctx.strokeStyle=ink+(n===0?"44":"1b");ctx.stroke();
 }
 function tile(i,j){
   const f=Math.pow(j/6,1.58);
   return [x+r*(i-5)*(.14+.086*f),h*(.829+.116*f)];
 }
 for(let j=0;j<6;j++)for(let i=0;i<10;i++){
    ctx.beginPath();
    for(let p of [tile(i,j),tile(i+1,j),tile(i+1,j+1),tile(i,j+1)])ctx.lineTo(...p);
    ctx.closePath();ctx.fillStyle=ink+((i+j)%2?"10":"03");ctx.fill();ctx.strokeStyle=ink+"20";ctx.stroke();
 }
 ctx.save();ctx.translate(x,h*.874);ctx.scale(1,.17);
 let sh=ctx.createRadialGradient(0,0,0,0,0,r*.76);sh.addColorStop(0,"#000d");sh.addColorStop(1,"#0000");
 ctx.fillStyle=sh;ctx.fillRect(-r,-r,r*2,r*2);ctx.restore();
}
const board=$("#plan"),ctx=board.getContext("2d");

function has(zone,pos){
 let [cx,cz,a,arc,inner,outer,w]=zone,x=pos[0]-cx,z=pos[1]-cz;
 let across=x*Math.cos(a)+z*Math.sin(a),s=x*x+z*z;
 if(w>0&&arc<0)return x>=-outer&&x<outer&&z>=-w&&z<w;
 if(w>0)return Math.abs(across)<=outer&&Math.abs(z*Math.cos(a)-x*Math.sin(a))<=w;
 return s>=inner*inner&&s<=outer*outer&&(arc>=2*pi||s<.01||across/Math.sqrt(s)>=Math.cos(arc/2));
}
function bindPoint(el,onPoint){
 let drag=null;
 el.onpointerdown=e=>{
    if(e.button!==0||drag)return;
    el.setPointerCapture(e.pointerId);drag={id:e.pointerId,x:e.clientX,y:e.clientY};onPoint(e,0,0);
 };
 el.onpointermove=e=>{
    if(drag&&e.pointerId===drag.id){onPoint(e,e.clientX-drag.x,e.clientY-drag.y);drag.x=e.clientX;drag.y=e.clientY}
 };
 el.onpointerup=el.onlostpointercapture=el.onpointercancel=e=>{if(drag?.id===e.pointerId)drag=null};
}
function mapView(){
 const v=layout();
 if(v.grand)return {size:42,x:23.5,z:17.25};
 if(st.skill===1)return {size:31,x:15.5,z:13.5};
 return {size:25,x:12.5,z:12.5};
}
function move(x,z){
 const p=mapView();
 st.point=[clamp(x,.9-p.x,p.size-p.x-.9),clamp(z,.9-p.z,p.size-p.z-.9)];askDraw();
}
bindPoint(board,e=>{
 const p=mapView(),rect=board.getBoundingClientRect();
 move((e.clientX-rect.left)*p.size/rect.width-p.x,(e.clientY-rect.top)*p.size/rect.height-p.z);
});
function tactical(){
 const v=layout(),active=attack(),{size,x:mx,z:mz}=mapView(),T=board.width/size;
 const t=active?st.t:0,beats=v.beats;
 const count=beats.filter(b=>t>=b.hit).length;
 st.ledger.length=Math.min(st.ledger.length,count);
 while(st.ledger.length<count){
   let b=beats[st.ledger.length];
   st.ledger.push(b.zones.some(zone=>has(zone,st.point))?b.damage:0);
 }
 const done=count===beats.length;
 const flash=count>0&&t-beats[count-1].hit<1.6;
 const n=flash||done?count-1:count;
 const beat=beats[n],start=n===0?0:beats[n-1].hit;
 const f=clamp((t-start)/(beat.hit-start),0,1);
 let danger=beat.zones.some(zone=>has(zone,st.point));
 const stamp=(st.phase?["#ffac72","#ff776c","#fc5268"]:["#8bd7ff","#d5a5ff"])[n];
 ctx.setTransform(T,0,0,T,mx*T,mz*T);ctx.fillStyle="#0a0d16";ctx.fillRect(-mx,-mz,size,size);
 const step=v.grand?5:2,rows=v.grand?8:Math.ceil(size/step)+1;
 const x0=v.grand?-22.5:-Math.ceil(mx/step)*step,z0=v.grand?-16.25:-Math.ceil(mz/step)*step;
 for(let i=0;i<rows+1;i++)for(let j=0;j<rows+1;j++){
   if(v.grand&&(i>=8||j>=8))continue;
   ctx.fillStyle=v.grand?(i+j)%2?"#21232e":"#5f5346":(i+j)%2?"#171c27":"#202432";
   ctx.fillRect(x0+i*step,z0+j*step,step,step);
   ctx.lineWidth=.043;ctx.strokeStyle="#d8ae5e25";
   ctx.strokeRect(x0+i*step,z0+j*step,step,step);
 }
 const line=(x,z,a,b,c,w)=>{ctx.beginPath();ctx.moveTo(x,z);ctx.lineTo(a,b);ctx.strokeStyle=c;ctx.lineWidth=w;ctx.stroke()};
 for(let [x,z,a,s,inside,r,w] of beat.zones){
   ctx.save();ctx.translate(x,z);ctx.rotate(a);ctx.beginPath();
   if(w>0)ctx.rect(-r,-w,r*2,w*2);
   else{
     ctx.arc(0,0,r,-s/2,s/2);
     if(inside)ctx.arc(0,0,inside,s/2,-s/2,true);else if(s<pi*2)ctx.lineTo(0,0);
     ctx.closePath();
   }
   ctx.lineWidth=size*.005;
   ctx.fillStyle=stamp+(flash?"c9":active&&!done?"63":"42");ctx.fill();
   ctx.strokeStyle=stamp+(done&&!flash?"8c":"ef");ctx.stroke();
   if(active&&!done&&!flash){
     if(w>0)line(-r,-w+2*f*w,r,-w+2*f*w,"#fff2d5b8",size*.005);
     else{ctx.beginPath();ctx.arc(0,0,mix(inside,r,f),-s/2,s/2);ctx.strokeStyle="#fff2d5b8";ctx.stroke()}
   }
   ctx.restore();
 }
 let r=size*.03;
 ctx.save();
 if(v.travel){
   const k=Math.floor(t),dz=mix(v.travel[k],v.travel[k+1]??v.travel[k],t-k);
   line(0,0,0,dz,"#ffd385aa",size*.01);
   ctx.translate(0,dz);
 }
 ctx.rotate(pi/4);ctx.fillStyle="#ffba61";
 ctx.fillRect(-r,-r,2*r,2*r);ctx.fillStyle="#301619";ctx.fillRect(-r*.53,-r*.53,r*1.06,r*1.06);ctx.restore();
 function circle(x,z,r,fill,border){ctx.beginPath();ctx.arc(x,z,r,0,pi*2);ctx.fillStyle=fill;ctx.fill();ctx.lineWidth=size*.006;ctx.strokeStyle=border;ctx.stroke()}
 circle(0,v.target,r*.55,"#2117149a","#ffebc1");
 const [px,pz]=st.point;
 circle(px,pz,r*1.48,danger?"#ff724c33":"#92e8ca18",danger?"#fe9a88":"#7ef6d4");
 circle(px,pz,r*.87,"#65f6cf","#102b27");
 ctx.setTransform(1,0,0,1,0,0);ctx.lineWidth=4;ctx.strokeStyle="#775942";ctx.strokeRect(2,2,board.width-4,board.height-4);
 const score=st.ledger.reduce((sum,d)=>sum+d,0);
 const caption=!active?"选招播放，点图移动青点":done?"已避开 "+st.ledger.filter(v=>!v).length+" / "+count+" 击":flash?
   "第 "+count+" 击　"+(st.ledger[n]?"命中":"避开"):"第 "+(n+1)+" 击　"+((beat.hit-t)/20).toFixed(2)+" 秒";
 $("#judgement").textContent=caption;
 $("#risk").textContent=done?"共承受 "+score+" 点":danger?"危险区域":"当前安全";
 $("#risk").classList.toggle("warn",done?score>0:danger);
 for(let [i,b] of [...$(".beater").children].entries())b.classList.toggle("current",active&&i===n);
}

function zoom(k){st.zoom=clamp(st.zoom*k,.52,3.8);askDraw()}
function stopSpin(){st.spin=false;checked($("#spin"),false)}
function lens(key="full"){
 st.view=st.view===key?"full":key;st.zoom=1;
 st.yaw=st.view==="back"?164:st.view==="detail"?-7:st.view==="sword"?-37:-15;
 st.elev=st.view==="sword"?13:st.view==="detail"?2:5;stopSpin();
 $("#stage").classList.toggle("closeup",st.view==="sword"||st.view==="detail");
 for(let id of ["detail","sword","back"])checked($("#"+id),st.view===id);
 askDraw();
}
bindPoint(canvas,(_,x,y)=>{stopSpin();st.yaw+=x*.55;st.elev=clamp(st.elev-y*.32,-45,60);askDraw()});
canvas.addEventListener("wheel",e=>{e.preventDefault();zoom(Math.exp(-clamp(e.deltaY,-160,160)*.0014))},{passive:false});
canvas.ondblclick=()=>lens();
for(let id of ["detail","sword","back"])$("#"+id).onclick=()=>lens(id);
$("#spin").onclick=()=>{st.spin=!st.spin;checked($("#spin"),st.spin);askDraw()};
$("#trail").onclick=()=>{st.trail=!st.trail;checked($("#trail"),st.trail);askDraw()};
$("#reset").onclick=()=>lens();
function pause(value){
 st.paused=value;
 $("#playing").setAttribute("aria-label",st.paused?"播放":"暂停");
 $("#playing").innerHTML='<svg viewBox="0 0 24 24" aria-hidden="true"><path d="'+(st.paused?"M5 3 21 12 5 21Z":"M5 4H10V20H5Z M14 4H19V20H14Z")+'"/></svg>';
 askDraw();
}
function resetPoint(){st.point=[0,layout().target]}
function restart(play=true,reset=true){
 st.t=0;st.ledger=[];
 if(reset)resetPoint();
 if(play)pause(false);
 askDraw();
}
function seek(t){
 pause(true);st.t=clamp(t,0,duration());askDraw();
}
function labels(){
 const v=layout(),[color,tint]=palette[st.phase];
 document.documentElement.style.setProperty("--accent",color);document.documentElement.style.setProperty("--shade",tint);
 $("#chapter").textContent=st.act==="shift"?"两朝交替":title();
 $("#gesture").textContent=current();
 $("#ordinal").textContent=st.phase?"II　/　倒悬王朝":"I　/　白骨王朝";
 $("#verse").textContent=st.phase?"金面从背后翻起。号令未落，第二剑已到。":"先王死后，铸工在他的背上又葬了一位王。";
 $("#scale").textContent=v.grand?"棋面每格五方块　·　点时间定格":"每格两方块　·　点时间定格";
 $("#signal").textContent=skillName();$("#evade").textContent=skills[st.phase][st.skill][1];
 if(!gl)$("#still").src=catalog.poster[st.phase];
 for(let el of $$("[data-form]"))checked(el,+el.dataset.form===st.phase);
 for(let el of $$("[data-motion]"))checked(el,el.dataset.motion===st.act);
 for(let el of $$("[data-act]")){
  const k=+el.dataset.act;
  el.children[1].textContent=catalog.titles[st.phase][k];el.children[2].textContent=skills[st.phase][k][0];
  el.children[3].innerHTML=layouts[st.phase][k].beats.map(b=>b.damage).join("<span>+</span>");
  checked(el,attack()&&k===st.skill);
 }
 $("#scrub").max=duration();
 $("#ticks").replaceChildren();
 const marker=(tick,hit)=>{
  let el=document.createElement("i");el.style.left=tick*100/duration()+"%";if(hit)el.classList.add("hit");$("#ticks").append(el);
 };
 for(let i=0;i<=duration();i+=5)marker(i,false);
 $(".beater").replaceChildren();
 for(let [i,b] of v.beats.entries()){
  if(attack())marker(b.hit,true);
  const el=document.createElement("button");
  el.textContent=(b.hit/20).toFixed(2)+"s";
  el.title="定格第 "+(i+1)+" 击　"+b.damage+" 点";
  el.onclick=()=>{if(!attack())action(st.skill,false);seek(b.hit)};
  $(".beater").append(el);
 }
 sceneDirty=true;askDraw();
}
function phase(k){
 const replay=attack();
 st.phase=k;st.act=replay?spell():"idle";
 restart(!st.paused);labels();
}
function action(k,reset=true){
 if(typeof k==="number"){st.skill=k;st.act=spell()}
 else{
  st.act=k;
  if(k==="intro")st.phase=0;
  if(k==="shift"||k==="fall")st.phase=1;
 }
 restart(true,reset);labels();
}
$$("[data-form]").forEach(b=>b.onclick=()=>phase(+b.dataset.form));
$$("[data-act]").forEach(b=>b.onclick=()=>action(+b.dataset.act));
$$("[data-motion]").forEach(b=>b.onclick=()=>action(b.dataset.motion));
function toggle(){
 if(st.paused&&st.t>=duration())restart(true,false);else pause(!st.paused);
}
$("#playing").onclick=toggle;
$("#again").onclick=()=>restart(true,false);
$("#slow").onclick=()=>{st.speed=st.speed===1?.5:st.speed===.5?.25:1;$("#slow").textContent=(st.speed===1?"1.0":st.speed)+"×"};
$("#return").onclick=()=>restart(false);
$("#scrub").oninput=e=>seek(+e.target.value);
window.addEventListener("keydown",e=>{
 if(e.ctrlKey||e.altKey||e.metaKey)return;
 let k=e.key.toLowerCase();
 if([",","，",".","。"].includes(k)){e.preventDefault();seek(Math.round(st.t)+(k===","||k==="，"?-1:1));return}
 if(e.repeat&&e.key.length===1)return;
 if(k==="h")phase(1-st.phase);
 else if(/^[1-5]$/.test(k))action(+k-1);
 else if(k===" "&&e.target.tagName!=="SUMMARY"){e.preventDefault();toggle()}
 else if(k==="+"||k==="="||k==="-")zoom(k==="-"?.9:1.1);
 else if(k.startsWith("arrow")&&(e.target===board||e.target===canvas)){
    e.preventDefault();
    let x=k==="arrowright"?1:k==="arrowleft"?-1:0,z=k==="arrowup"?-1:k==="arrowdown"?1:0;
    if(e.target===board)move(st.point[0]+x,st.point[1]+z);
    else{stopSpin();st.yaw+=8*x;st.elev=clamp(st.elev-5*z,-45,60);askDraw()}
 }
});
new ResizeObserver(()=>{sceneDirty=true;askDraw()}).observe($("#stage"));
const frameTime=1000/40;
function render(now){
 requestAnimationFrame(render);
 if(document.hidden)return;
 if(now-st.now<frameTime-.6&&!dirty)return;
 const dt=Math.min(.09,Math.max(0,(now-st.now)/1000));
 st.now=now;
 if(!st.paused&&(!gl||modelReady)){
   st.t+=dt*20*st.speed;
   if(st.t>=duration()){
    if(["shift","intro","fall"].includes(st.act)){st.t=duration();pause(true)}
    else{st.t%=duration();st.ledger=[]}
   }
   dirty=true;
 }
 if(st.spin){st.yaw+=dt*25;dirty=true}
 if(!dirty)return;
 dirty=false;
 if(sceneDirty){backdrop();sceneDirty=false}
 drawModel();tactical();
 $("#scrub").value=st.t;
 $("#scrub").style.setProperty("--progress",(st.t*100/duration()).toFixed(2)+"%");
 $("#time").textContent=(st.t/20).toFixed(2)+" / "+(duration()/20).toFixed(2);
}
// Bookmarks are plain local fragments. Optional @tick opens a paused pose.
function bookmark(){
 const matched=location.hash.match(/^#(idle|intro|march|court|shift|fall|strike[1-5]|rage[1-5])(?:@(\d{1,3}(?:\.\d+)?))?$/);
 if(!matched)return;
 const [,act,tick]=matched;
 if(/^(strike|rage)/.test(act)){st.phase=act.startsWith("rage")?1:0;action(+act.slice(-1)-1)}
 else action(act);
 if(tick!==undefined)seek(+tick);
 else if(matchMedia("(prefers-reduced-motion: reduce)").matches)pause(true);
}
window.addEventListener("hashchange",bookmark);
labels();pause(st.paused);bookmark();loadRig();requestAnimationFrame(render);
