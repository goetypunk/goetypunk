// Tesla Staff geometry, metal atlas and animated discharge. Run with Node 18 or later.
// Optional first argument is a directory to receive the illustrated preview.
import { writeFileSync,readFileSync,mkdirSync } from 'node:fs';
import { join } from 'node:path';
import { deflateSync } from 'node:zlib';
const u32=n=>{const b=Buffer.alloc(4);b.writeUInt32BE(n>>>0);return b};
function chunk(tag,data){
  const payload=Buffer.concat([Buffer.from(tag),data]);let crc=-1;
  for(const byte of payload){crc^=byte;for(let i=0;i<8;i++)crc=(crc>>>1)^((crc&1)?0xedb88320:0)}
  return Buffer.concat([u32(data.length),payload,u32(~crc)]);
}
function png(path,w,h,sample){
  const data=Buffer.alloc((1+w*4)*h);
  for(let y=0;y<h;y++)for(let x=0;x<w;x++){
    let c=sample(x,y); if(c!=null)data.writeUInt32BE((c*256+255)>>>0,y*(w*4+1)+1+x*4);
  }
  writeFileSync(path,Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),
    chunk('IHDR',Buffer.concat([u32(w),u32(h),Buffer.from([8,6,0,0,0])])),
    chunk('IDAT',deflateSync(data,{level:9})),chunk('IEND',Buffer.alloc(0))]));
}
const assets=new URL('../src/main/resources/assets/sinistergears/',import.meta.url);
const atlas=new URL('textures/item/escapement_wand.png',assets);
const paint={
  iron:['151320','242231','343341','504b54','777279'],
  blue:['14182a','222738','3d4457','696e80','9fa1ad'],
  brass:['6b3325','a96129','dc923f','ffc872','fff1b1'],
  gold:['ab612c','dc9337','fcbe58','ffe08e','fff7c9'],
  copper:['371929','642b26','9d4828','cf7138','ffac60'],
  wine:['210e1c','441527','6c1d2c','8d2530','c63a38'],
  ruby:['570f2c','b82239','f64343','ff854c','ffd689'],
  silver:['3e3746','6b6771','9e9390','e6d5bd','fff7df'],
  pool:['102039','0d465e','117485','2db4b1','79f5dd'],
  soul:['0d516a','128ba2','13d4ce','6bf9e3','e5fff7'],
  white:['09bfc6','49f6f5','9dfde6','eafffc','fffef4'],
  black:['0b0b16','10111e','15162b','212437','382e3f'],
  seam:['11101c','2e1b28','432332','65332e','915239'],
  light:['64341f','c6682c','ffb435','fff193','fffbe0'],
  ivory:['7f6752','bda784','efd49f','fff5cc','fffdf4'],
  oil:['101221','141723','222a34','3e5356','65757a']
};
const mats=Object.keys(paint);
function pixel(x,y){
  const m=mats[(x>>3)+4*(y>>3)],u=x%8,v=y%8;
  let k=(v===0||u===0)?3:(u===7||v===7)?1:2;
  if((u===1&&v<5)||(v===1&&u<4))k++;
  if(u===7 && v===7)k=0;
  if(u===5 && v>1 && v<6 && m!=='wine')k--;
  if(m==='wine' && (v+Math.floor(u/2))%4===0)k--;
  if(['soul','pool','white','ruby','light'].includes(m)){
    k=u+v<5?4:u+v<8?3:u+v<11?2:1;
    if(v===2 && u===2)k=4;
  }
  return parseInt(paint[m][k],16);
}
png(atlas,32,32,pixel);
// Two narrow glass cylinders share a single animated sprite. The winding
// copper around the glass stays opaque. No free-floating particles in the HUD.
const arcFile=new URL('textures/item/tesla_discharge.png',assets);
const frames=20;
function discharge(x,y,t) {
 const z=x&7, hot=x>7;
 const p=t*2*Math.PI/frames, h=15-y;
 const axis=3.45+1.23*Math.sin(p*2+y*.64)+.7*Math.sin(p*3-y*1.35);
 const band=Math.abs((h+17-t*.85)%17-1);
 const d=Math.abs(z-axis);
 const side=Math.abs(z-3.5)/3.5;
 const pulse=Math.exp(-.32*Math.min(band,17-band)**2);
 const bolt=Math.exp(-2.2*d*d)*(.47+.53*Math.cos(p*3-y*.2)**2);
 const spark=Math.max(0,1-Math.abs(axis+Math.sin(y*1.8+p*2)*2-z))*(y%5===1?.43:0);
 const v=Math.min(1,.26+.085*Math.cos(p-h*.3)+.21*(1-side)+.31*pulse+.65*bolt+spark+(hot?.20:0));
 const palette=hot ? [0x04304c,0x066e98,0x18b6df,0x61ebff,0xd4fcff,0xffffff] :
                     [0x03253e,0x044e69,0x028aa7,0x0ad4de,0x6afff8,0xf5ffff];
 const a=v*5, i=Math.min(4,Math.floor(a)), f=a-i;
 const channel=b=>Math.round(((palette[i]>>b)&255)*(1-f)+((palette[i+1]>>b)&255)*f);
 return channel(16)*65536+channel(8)*256+channel(0);
}
const arcs=Array.from({length:frames},(_,t)=>Array.from({length:256},(_,i)=>discharge(i&15,i>>4,t)));
png(arcFile,16,16*frames,(x,y)=>arcs[y>>4][(y&15)*16+x]);
writeFileSync(new URL(arcFile.href+'.mcmeta'),JSON.stringify({animation:{frametime:1,interpolate:true}})+'\n');
const id='sinistergears:item/escapement_wand',step=Math.PI/8,cy=12.56;
const f=x=>+x.toFixed(4);
const sides=['north','east','south','west','up','down'];
const models=[];
for(let n=0;n<3;n++){
 const elements=[];
 function box(name,mat,x,y,z,a,b,c,rot=0,axis="z") {
    // All coordinates are relative to the shaft axis. Vanilla JSON allows
    // rotations in 22.5-degree steps up to 45. Fold the long sides as needed.
    while(rot>45){rot-=90;if(axis==="y")[a,c]=[c,a];else [a,b]=[b,a]}
    while(rot< -45){rot+=90;if(axis==="y")[a,c]=[c,a];else [a,b]=[b,a]}
    x+=8;z+=8;
    const i=mats.indexOf(mat);if(i<0)throw Error(mat);
    const u=i%4*4,v=(i>>2)*4;
    const el={name,from:[x-a/2,y-b/2,z-c/2].map(f),to:[x+a/2,y+b/2,z+c/2].map(f)};
    if(rot)el.rotation={origin:[x,y,z].map(f),angle:rot,axis};
    const bright=['soul','white','light','ruby'].includes(mat);
    if(bright)el.shade=false;
    el.faces=Object.fromEntries(sides.map(s=>[s,{uv:[u,v,u+4,v+4],texture:'#metal'}]));
    if(name==='Piston / luminous core'){
       el.forge_data={block_light:15,sky_light:15,ambient_occlusion:false};
       const start=n===2?8:0;
       for(const face of Object.values(el.faces)){
          face.texture='#arc';
          face.uv=[start,0,start+8,16];
       }
    }
    if(el.from.some(e=>e< -16)||el.to.some(e=>e>32))throw Error(name);
    elements.push(el);
 }
 // Each sleeve is a solid octagon with bevels around the shaft (Y).
 // Thin, overlapping end caps are deliberately offset in depth.
 function sleeve(group,mat,y,d,h) {
   for(let i=0;i<4;i++) box(group,mat,0,y,0,d*.4143,h-.010*i,d,i*45,'y');
 }
 function boss(group,mat,x,y,z,d,t) {
   for(let i=0;i<4;i++) box(group,mat,x,y,z,d*.4143,d,t-.009*i,i*45);
 }
 function radial(group,mat,y,r,k,width,h,depth) {
    box(group,mat,r*Math.sin(k*step),y,r*Math.cos(k*step),width,h,depth,k*22.5,'y');
 }
 // Stubby steel ferrule, wire winding, grooved handle and polished draw tube.
 // Extend the butt below the hand stop without moving any of the head or barrel.
 const extraBands=3,pitchPerBand=.79,extension=extraBands*pitchPerBand;
 sleeve('Grip / spine','iron',2.52-extension/2,1.31,15.77+extension);
 sleeve('Grip / bolt','silver',-5.77-extension,1.12,.42);
 sleeve('Grip / ferrule','blue',-5.25-extension,1.79,.65);
 sleeve('Grip / brass band','brass',-4.77-extension,1.93,.36);
 sleeve('Grip / check valve','copper',-4.33-extension,1.53,.54);
 sleeve('Grip / socket','iron',-3.46-extension,1.67,1.24);
 for(let k=0;k<8;k+=2)for(const o of [k,k+8]){
   radial('Grip / vent','black',-3.48-extension,.84,o,.39,.84,.09);
   radial('Grip / pilot','pool',-3.48-extension,.891,o,.17,.58,.04);
 }
 sleeve('Grip / union','brass',-2.67-extension,1.85,.33);
 sleeve('Grip / stop','copper',-2.31-extension,1.70,.41);
 for(let i=-extraBands;i<9;i++)sleeve('Grip / knurl',i%2?'oil':'iron',-1.71+i*pitchPerBand,1.52,.762);
 sleeve('Grip / hand stop','copper',5.15,1.95,.36);
 sleeve('Grip / hand stop','brass',5.48,2.01,.31);
 sleeve('Barrel / feed','blue',7.93,1.55,4.7);
 for(let k=0;k<16;k+=4){
    radial('Barrel / copper feed','copper',7.85,.84,k+2,.28,4.34,.33);
    radial('Barrel / sight','black',7.85,.80,k,.48,3.83,.18);
    for(let i=0;i<3;i++)radial('Barrel / lamp',i<=n?'soul':'pool',6.82+1.05*i,.92,k,.32,.82,.09);
 }
 sleeve('Barrel / coupling','silver',6.01,1.98,.33);
 sleeve('Barrel / coupling','brass',9.76,2.08,.38);
 sleeve('Pump / lower socket','copper',10.17,2.45,.49);
 sleeve('Pump / steel collar','blue',10.71,2.83,.63);
 sleeve('Pump / lower bearing','brass',11.16,3.16,.33);
 // Counter-rotating gear trains sit perpendicular to the long spindle.
 function wheel(y,d,phase,finish){
    sleeve('Rotor / rim','iron',y,d-.10,.79);
    sleeve('Rotor / tire',finish,y,d,.54);
    for(let j=0;j<8;j++){
       const k=phase+j*2;
       radial('Rotor / tooth',j===0?'silver':finish,y,d/2+.18,k,.62,.68,.53);
       radial('Rotor / index',j%4===0?'soul':'black',y,d/2+.462,k,.22,.32,.075);
    }
 }
 wheel(11.9,3.54,n,'brass');
 // The main spring and its moving sleeve are visible between four open
 // side windows. The bore, jacket and guide rods have distinct radii.
 sleeve('Pump / base','blue',12.55,3.75,.48);
 sleeve('Pump / lower gasket','copper',12.94,3.31,.32);
 sleeve('Piston / spindle','pool',15.17,1.32,4.48);
 sleeve('Piston / luminous core',n===2?'white':'soul',15.10,1.36,3.78);
 for(const y of [13.42,14.07,14.72,15.37,16.02,16.67])
   sleeve('Piston / coil','copper',y,1.74,.19);
 sleeve('Piston / movable skirt','blue',13.79+n*1.12,2.08,.76);
 sleeve('Piston / sliding seal','gold',14.15+n*1.12,2.18,.19);
 for(let k=2;k<16;k+=4){
    radial('Cage / piston guide','silver',15.01,1.49,k,.34,4.14,.36);
    radial('Cage / sheath','blue',13.77+n*.28,1.53,k,.62,1.62+n*.56,.57);
    radial('Cage / piston seal','brass',14.56+n*.56,1.53,k,.69,.27,.68);
    radial('Cage / neck','copper',16.70,1.53,k,.56,.67,.54);
 }
 // Two splayed, round-trip steam lines. Both run to the nose manifold.
 for(const s of [-1,1]){
    box('Return / tube','copper',2.14*s,14.96,0,.43,3.12,.49);
    for(const dir of [-1,1]){
       box('Return / bend','copper',1.80*s,14.96+1.86*dir,0,.44,1.12,.47,45*dir*s);
       box('Return / locking nut','brass',2.14*s,14.96+.96*dir,0,.61,.41,.68);
    }
 }
 sleeve('Pump / top gasket','copper',17.24,3.27,.42);
 sleeve('Pump / cap','blue',17.61,3.70,.39);
 wheel(18.24,3.26,1-n,'brass');
 // An eccentric steam gauge attached to the front of the bottom bearing.
 // Its line from the piston goes round the back to a real relief valve.
 const gy=12.99;
 boss('Gauge / socket','iron',0,gy,1.62,2.28,.97);
 boss('Gauge / bezel','brass',0,gy,2.12,2.07,.30);
 boss('Gauge / enamel','ivory',0,gy,2.31,1.67,.17);
 for(let k=-3;k<=3;k++){
   box('Gauge / index',k===3?'ruby':'iron',.66*Math.sin(k*step),gy+.66*Math.cos(k*step),2.415,.094,.18,.087,-k*22.5);
 }
 const a=2-2*n;
 box('Gauge / needle','ruby',-.16*Math.sin(a*step),gy+.16*Math.cos(a*step),2.48,.119,.92,.07,a*22.5);
 box('Gauge / pivot','black',0,gy,2.54,.25,.25,.11);
 box('Return / capillary','copper',0,14.90,-1.80,.44,4.08,.42);
 for(const y of [13.47,16.39])box('Return / coupling','brass',0,y,-1.78,.65,.41,.68);
 boss('Return / manifold','iron',0,15.05,-1.88,1.05,.47);
 boss('Return / bleed valve','wine',0,15.05,-2.16,.81,.26);
 box('Return / screw','silver',0,15.05,-2.33,.46,.14,.12,22.5);
 // Reducing collars and a telescoping nozzle end in a lit ceramic tip.
 sleeve('Nozzle / shoulder','copper',18.85,3.05,.49);
 sleeve('Nozzle / cooling stack','blue',19.74,2.32,1.61);
 for(let i=0;i<3;i++)sleeve('Nozzle / fin',i===2?'brass':'iron',19.21+.53*i,3.19-.24*i,.23);
 sleeve('Nozzle / piston','silver',21.10+.39*n,1.56,1.56+.78*n);
 const h=21.58+n*.78;
 sleeve('Nozzle / packing','copper',h,1.89,.38);
 sleeve('Nozzle / jet','iron',h+.43,1.47,.56);
 sleeve('Nozzle / pilot','soul',h+.89,1.01,.42);
 sleeve('Nozzle / lip','brass',h+1.20,1.16,.20);
 sleeve('Nozzle / electrode',n===2?'white':'silver',h+1.54,.58,.56);
 const pose=(rotation,translation,s)=>({rotation,translation,scale:[s,s,s]});
 const hand=pose([-4,-32,-5],[-.25,1.61,0],.525);
 const third=pose([51,-9,0],[0,3.57,4.50],.84);
 const model={credit:'Sinister Gears / Escapement',gui_light:'front',textures:{metal:id,particle:id,arc:'sinistergears:item/tesla_discharge'},
   display:{gui:pose([0,-23,-43],[-.08,-.08,0],.607),ground:pose([0,0,-36],[0,2,0],.39),
    fixed:pose([0,180,-34],[0,-.08,0],.522),thirdperson_righthand:third,thirdperson_lefthand:third,
    firstperson_righthand:hand,firstperson_lefthand:hand},elements};
 if(!n)model.overrides=[{predicate:{'sinistergears:winding':.5},model:id+'_wind'},{predicate:{'sinistergears:winding':1},model:id+'_open'}];
 const dest='escapement_wand'+['','_wind','_open'][n];
 writeFileSync(new URL('models/item/'+dest+'.json',assets),JSON.stringify(model)+'\n');
 models.push(model);
}

// Leave the spindle and guide rods exposed on the workpiece. The lower
// bearing keeps its steel hub to join the barrel and the piston assembly.
const blank={...models[0],elements:models[0].elements.filter(e=>
  /^(Grip|Barrel|Pump|Piston|Cage) \//.test(e.name) ||
  (e.name==='Rotor / rim' && e.from[1]<13))};
delete blank.overrides;
writeFileSync(new URL('models/item/incomplete_wand.json',assets),JSON.stringify(blank)+'\n');

// Export editable Java block/item projects with the same UVs as the baked game models.
const arcSrc='data:image/png;base64,'+readFileSync(arcFile).toString('base64');
const src='data:image/png;base64,'+readFileSync(atlas).toString('base64');
const outDir=new URL('../artwork/escapement_wand/',import.meta.url);
mkdirSync(outDir,{recursive:true});
const uuid=i=>'9c812e2a-1330-4870-90ac-'+String(i).padStart(12,'0');
for(const [n,model] of models.entries()){
 const groups=new Map();
 const elements=model.elements.map((part,i)=>{
   const parent=part.name.split(' / ')[0];
   if(!groups.has(parent)) groups.set(parent,{name:parent,uuid:uuid(500+groups.size),origin:[8,cy,8],children:[],isOpen:false});
   groups.get(parent).children.push(uuid(i));
   const faces=Object.fromEntries(sides.map(s=>[s,{uv:part.faces[s].uv,texture:part.faces[s].texture==='#arc'?1:0}]));
   return {...part,faces,origin:part.rotation?.origin??[8,cy,8],rotation:['x','y','z'].map(axis=>part.rotation?.axis===axis?part.rotation.angle:0),
     type:'cube',autouv:0,box_uv:false,uuid:uuid(i)};
 });
 const name='escapement_wand'+['','_wind','_open'][n];
 const bb={meta:{format_version:'4.10',model_format:'java_block',box_uv:false},
    name,model_identifier:name,resolution:{width:16,height:16},gui_light:'front',elements,display:model.display,
    outliner:[...groups.values()],textures:[{name:'escapement_wand.png',folder:'item',namespace:'sinistergears',
      id:'metal',uuid:uuid(750),uv_width:16,uv_height:16,width:32,height:32,source:src,mode:'bitmap',saved:false},
      {name:'tesla_discharge.png',folder:'item',namespace:'sinistergears',id:'arc',uuid:uuid(751),
       uv_width:16,uv_height:16,width:16,height:16*frames,frame_time:1,frame_interpolate:true,source:arcSrc,mode:'bitmap',saved:false}]};
 writeFileSync(new URL(name+'.bbmodel',outDir),JSON.stringify(bb)+'\n');
}
// Small orthographic renderer shared by the contact sheet and local viewer.
function render(data,W,H,zBuffer,model,originX,originY,zoom,yaw,pitch,roll,midY,texture,frame=0){
 const c=Math.cos,s=Math.sin;
 function turn(x,y,z){
   const u=x*c(yaw)+z*s(yaw),v=z*c(yaw)-x*s(yaw);
   const b=y*c(pitch)-v*s(pitch),d=v*c(pitch)+y*s(pitch);
   return [originX+(u*c(roll)-b*s(roll))*zoom,originY-(b*c(roll)+u*s(roll))*zoom,d];
 }
 const shade=(col,l)=>Math.min(255,Math.round(col*l));
 for(const part of model.elements){
   const {from:a,to:b}=part;
   const o=part.rotation?.origin??[0,0,0],angle=(part.rotation?.angle??0)*Math.PI/180;
   const points=[];
   for(let i=0;i<8;i++){
      const x=(i&1?b[0]:a[0])-o[0],y=(i&2?b[1]:a[1])-o[1],z=(i&4?b[2]:a[2])-8;
      if(part.rotation?.axis==='y'){
          const nz=z+8-o[2];
          points.push(turn(o[0]+x*c(angle)+nz*s(angle)-8,o[1]+y-midY,o[2]-8+nz*c(angle)-x*s(angle)));
      }else points.push(turn(o[0]+x*c(angle)-y*s(angle)-8,o[1]+x*s(angle)+y*c(angle)-midY,z));
   }
   for(const [name,i,j,k,l] of [['south',6,7,4,5],['north',3,2,1,0],['east',7,3,5,1],
                                 ['west',2,6,0,4],['up',2,3,6,7],['down',4,5,0,1]]){
     const A=points[i],B=points[j],C=points[k],D=points[l];
     const u=B[0]-A[0],v=B[1]-A[1],p=C[0]-A[0],q=C[1]-A[1],det=u*q-v*p;
     if(det<=.00001)continue;
     const uz=B[2]-A[2],vz=C[2]-A[2];
     const nx=(uz*q-v*vz)/zoom,ny=(u*vz-p*uz)/zoom,nz=det/(zoom*zoom);
     const d=Math.hypot(nx,ny,nz);
     const lit=part.shade===false ? 1.14 : .70+.44*Math.max(0,(-.45*nx-.5*ny+.74*nz)/d);
     const xa=Math.max(0,Math.floor(Math.min(A[0],B[0],C[0],D[0]))),xb=Math.min(W-1,Math.ceil(Math.max(A[0],B[0],C[0],D[0])));
     const ya=Math.max(0,Math.floor(Math.min(A[1],B[1],C[1],D[1]))),yb=Math.min(H-1,Math.ceil(Math.max(A[1],B[1],C[1],D[1])));
     const uv=part.faces[name].uv;
     for(let y=ya;y<=yb;y++)for(let x=xa;x<=xb;x++){
       const dx=x+.5-A[0],dy=y+.5-A[1];
       const r=(dx*q-dy*p)/det,t=(dy*u-dx*v)/det;
       if(r<0||t<0||r>=1||t>=1)continue;
       const depth=A[2]+r*uz+t*vz,index=y*W+x;
       if(zBuffer[index]>=depth)continue;
       const value=part.faces[name].texture==='#arc'
         ?arcs[frame%arcs.length][(t*16|0)*16+uv[0]+(r*8|0)]
         :texture[(uv[1]*2+(t*8|0))*32+uv[0]*2+(r*8|0)];
       zBuffer[index]=depth;
       data[index]=shade(value>>16,lit)*65536+shade((value>>8)&255,lit)*256+shade(value&255,lit);
     }
   }
 }
}
const pixels=Array.from({length:1024},(_,i)=>pixel(i%32,i>>5));
if(process.argv[2]){
 const dest=process.argv[2];mkdirSync(dest,{recursive:true});
 const W=1200,H=656,buf=new Uint32Array(W*H),depth=new Float32Array(W*H).fill(-1000);
 for(let y=0;y<H;y++)for(let x=0;x<W;x++){
   const dx=x-889,dy=y-320,r=Math.hypot(dx,dy),t=Math.atan2(dy,dx);
   const glint=Math.max(0,1-r/370)**2, a=Math.max(0,1-Math.hypot(x-380,y-270)/375)**2;
   let b=2+(x+y)%3*.4;
   if(x>620)b+=(r<267?3:0)+glint*6; else b+=a*10;
   let rgb=((13+b*1.13)|0)*65536+((14+b+glint*13)|0)*256+((23+b+glint*13)|0);
   if(x>610){
    if(Math.abs(r-272)<.9||Math.abs(r-264)<.55||Math.abs(r-241)<.45)rgb=0x5c4a34;
    if(r>249&&r<264 && Math.cos(t*96)>.958)rgb=0x947046;
    if(r>241&&r<265 && Math.cos(t*16)>.9994)rgb=0xd9a665;
   }
   if((x===592||x===597) && y>50 && y<606)rgb=0x574231;
   if(y===31||y===H-32)if(x>32&&x<W-33)rgb=0x5d4934;
   if(x===33||x===W-34)if(y>31&&y<H-32)rgb=0x5d4934;
   for(const X of [33,595,W-34])for(const Y of [31,H-32]){
    const f=Math.abs(x-X)+Math.abs(y-Y);
    if(f===9||f<=4)rgb=0xedb563;
   }
   buf[y*W+x]=rgb;
 }
 render(buf,W,H,depth,models[0],304,331,20.8,-.44,-.25,-.68,7.56,pixels);
 render(buf,W,H,depth,models[2],899,365,40.5,.76,.58,.34,15.2,pixels);
 png(join(dest,'escapement.png'),W,H,(x,y)=>{const rgb=buf[y*W+x];if(x<600||y<584||depth[y*W+x]<-999)return rgb;if(y===624)return 0x5d4934;const a=Math.max(0,(623-y)/39);return ((13+((rgb>>16)-13)*a)<<16)+((14+(((rgb>>8)&255)-14)*a)<<8)+Math.floor(23+((rgb&255)-23)*a)});
 writeFileSync(join(dest,'escapement-data.js'),'const models='+JSON.stringify(models)+',pixels='+JSON.stringify(pixels)+',arcs='+JSON.stringify(arcs)+';\n'+render.toString()+'\n');
}
