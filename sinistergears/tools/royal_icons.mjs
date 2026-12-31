// Original inventory sprites, expressed on the game's native square grid.
// node tools/royal_icons.mjs [preview.png]    (no packages required)
import { writeFileSync } from 'node:fs';
import { deflateSync } from 'node:zlib';
const folder=new URL('../src/main/resources/assets/sinistergears/textures/item/',import.meta.url);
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
const metal=[0x140f1d,0x38202a,0x6a362d,0xaf5c30,0xe89c43,0xffd57a,0xfff0b4,0xfffbdc];
const iron=[0x111221,0x261e30,0x403347,0x625465,0xa69587,0xede0c0];
const wax=[0x1e0f20,0x410f27,0x70132f,0xa51d34,0xd53537,0xf76244,0xffac69];
const ice=[0x102032,0x123349,0x105875,0x058da1,0x12c6c1,0x64f5da,0xc0fff0,0xf8ffef];
const palette={k:iron[0],d:iron[1],s:iron[2],v:iron[3],w:iron[4],m:metal[1],b:metal[2],t:metal[3],o:metal[4],g:metal[5],h:metal[6],i:metal[7],
  z:wax[1],a:wax[2],r:wax[3],R:wax[4],u:wax[5],y:wax[6],j:ice[1],n:ice[2],e:ice[3],l:ice[4],c:ice[5],f:ice[6],p:ice[7]};
function grid(){
  const rows=Array.from({length:32},()=>Array(32).fill(null));
  function put(x,y,c){if(rows[y]&&x>=0&&x<32)rows[y][x]=typeof c==='string'?palette[c]:c}
  function tile(x,y,pattern,flip=false){
    for(let [iy,line] of pattern.entries())for(let [ix,key] of [...line].entries()){
      if(key!=='.')put(x+(flip?line.length-1-ix:ix),y+iy,key);
    }
  }
  function finish(){
    let adjacent=[];
    for(let y=0;y<32;y++)for(let x=0;x<32;x++)if(rows[y][x]==null &&
      [[-1,0],[1,0],[0,-1],[0,1]].some(([i,j])=>rows[y+j]?.[x+i]!=null))adjacent.push([x,y]);
    for(let [x,y] of adjacent)put(x,y,0x120e1d);
    return (x,y)=>rows[y]?.[x];
  }
  return {put,tile,finish}
}
function seal(){
  const {put,tile,finish}=grid();
  // Two dovetailed ribbons emerge from behind the wax.
  for(let side of [-1,1])for(let row=0;row<12;row++)for(let col=0;col<8;col++){
    if(row>7+Math.abs(col-4))continue;
    const x=side<0?9-Math.floor(row*.43)+col:15+Math.floor(row*.43)+col;
    put(x,18+row,(side<0?'btzarRuz':'zRrazzot')[col]);
    if(row===7+Math.abs(col-4))put(x,18+row,'t');
  }
  for(let y=1;y<=25;y++)for(let x=2;x<=29;x++){
    const dx=x-15.5,dy=y-13.25,angle=Math.atan2(dy,dx);
    let r=Math.hypot(dx,dy), edge=12+.57*Math.sin(angle*9)+.53*Math.cos(angle*5);
    let light=-.64*dx-.77*dy;
    if(r>edge)continue;
    let c=r>edge-1.1?light>0?5:1:r>9.7?light>0?4:2:r>9?1:r>8.15?light>0?3:5:2;
    put(x,y,wax[c]);
    if(r<10&&r>8.35)put(x,y,metal[light>6?6:light>1?4:light>-6?3:2]);
    if(r<8.4)put(x,y,light>4?'d':light<-3?'m':'k');
  }
  tile(9,7,['......gh......','.....hgob.....','g....gogt....o','hot..togb..tgo','oggb.botb.bgob',
    'toggoghhgogotb','bogoogzzgototm','btothzRuzoobtm','mttbogRrtobtbm','..hhhhgggotb..','..bttottttbm..','...oggttoob...']);
  tile(14,3,['.hi.','hogg','bgob','.bt.']);
  for(let x of [5,23])tile(x,12,['ogt','hgt','btb']);
  tile(14,20,['.hh.','goot','bgtb','.bb.']);
  put(8,6,'y');put(7,7,'u');put(6,8,'u');
  return finish();
}
function focus(frame){
  const {put,tile,finish}=grid();
  const heat=[0,0,1,1,2,1,0,0][frame];
  // Brass escapement behind the crystal, separated from its silver setting by air.
  for(let y=3;y<30;y++)for(let x=1;x<31;x++){
    const dx=x-15.5,dy=y-16,angle=Math.atan2(dy,dx);
    const r=Math.hypot(dx,dy), step=Math.cos(angle*12), shine=-.7*dx-.68*dy;
    const outside=step>.43?14.4:12.55;
    if(r>outside||r<9.5||Math.abs(dx)<2.1||Math.abs(dy)<.7)continue;
    let tone=shine>4?5:shine>-4?4:3;
    if(outside-r<1)tone+=shine>0?1:-1;
    if(r<10.5)tone=shine>0?2:5;
    if(step<-.78)tone=1;
    put(x,y,metal[tone]);
    if(step>.82 && r>11.4&&r<12.5)put(x,y,iron[2]);
  }
  for(const s of [-1,1]){
    let flank=s<0?1:24;
    tile(flank,14,['..ht...','.hggbb.','hogccet','.otnnb.','..tb...'],s>0);
  }
  // Facets are fixed. Only the light crossing the gem changes between frames.
  const widths=[1,2,3,4,5,6,7,8,9,9,8,7,6,5,5,4,3,2,1];
  for(let row=0;row<widths.length;row++){
    const w=widths[row],y=10+row;
    for(let x=16-w;x<16+w;x++){
      const dx=x-15.5, side=dx>0?1:-1,d=Math.abs(dx),edge=w-d;
      if(edge<1){put(x,y,row<9?(side<0?'h':'o'):(side>0?'t':'g'));continue;}
      if(edge<2){put(x,y,'k');continue;}
      let a=d/(w-1),tone=side<0?(a>.64?4:2):(a>.65?2:1);
      if(row<7)tone+=1;
      if(row>10)tone=side<0?(a>.6?2:1):(a>.6?4:3);
      if(Math.abs(row-8)<1)tone=4;
      if(Math.abs(row-dx*.57-frame*3+4)<1.1)tone+=2;
      if(Math.abs(row-8)+d<5)tone+=heat;
      put(x,y,ice[Math.min(6,tone)]);
    }
  }
  tile(12,13,['...cc...','...fp...','..lppc..','..cppf..','.cfppfc.','cfppppfc','.cfppfc.','..lppc..','...fp...','...cc...','...ll...']);
  for(let q=0;q<heat;q++)for(let s of [-1,1])put(s<0?11-q:20+q,18,'f');
  // The head of the old king is a five-pronged mechanical crown.
  tile(6,1,['.........hg.........','........hgot........','..g.....gihg.....o..','..ho....ogob....go..','..ggb...btob...ggt..',
    '..oghb..hggt..ogot..','..toggthgzzgtogotb..','...ogohgzuyzgotot...','...btoggzRRzootbb...','....thhhgooggott....','....bttogggottbb....',
    '.....goobttboog.....','......b......b......']);
  tile(12,25,['gt....ot','bot..gob','.goffot.','..tggb..','...ot...','...b....']);
  return finish();
}
const violet=[0x201534,0x391750,0x542182,0x8049c9,0x9e63ed,0xca94ff,0xebd2ff,0xfff6ff];
function portals(frame){
  const {put,tile,finish}=grid();
  for(let y=4;y<28;y++)for(let x=3;x<29;x++){
    let dx=x-15.5,dy=y-15.5;
    let r=Math.hypot(dx,dy), phase=Math.atan2(dy,dx);
    if(r>10.9||r<7.2)continue;
    let c=dx+dy<0?4:3;
    if(r>10)c++;
    if(Math.cos(phase*12)<-.4)c-=2;
    if(r<8.5)c=1;
    put(x,y,metal[c]);
  }
  for(const s of [-1,1]){
    function dot(x,y,c){put(s<0?31-x:x,s<0?31-y:y,c)}
    // Two opposed arrows with gem-cut tails, each emerging from the other ring.
    for(let i=0;i<23;i++){
      let x=i+6, head=i>=15, radius=head?22-i:(i<4?i-1:3);
      for(let d=-radius;d<=radius;d++){
        if(head && i===15 && Math.abs(d)<4)continue;
        let edge=radius-Math.abs(d);
        let tone=d<0?4:2;
        if(d===0)tone=5;
        if(i>14&&d<0)tone++;
        if((i-frame*3+26)%26<=2)tone+=2;
        let t=violet[Math.min(tone,7)];
        if(edge===0)t=iron[0];
        else if(edge===1)t=head?metal[d<0?6:4]:violet[d<0?6:3];
        dot(x,10+d,t);
      }
    }
    for(let i=0;i<5;i++){
      dot(5+i,13+i,metal[6-i]);dot(6+i,13+i,metal[3]);dot(4+i,13+i,metal[2]);
    }
    dot(21,10,'i');dot(24,10,'i');
  }
  tile(12,12,['...hh...','..hggt..','.hgjjob.','hglcfntb','bgneclob','.btnngb.','..botb..','...bb...']);
  tile(5,3,['.h.','hig','.g.']);tile(24,26,['.g.','ghg','.o.']);
  return finish();
}
function shield(frame){
  const {put,tile,finish}=grid();
  const levels=[1,3,5,8,11,13,13,13,13,13,13,13,13,13,12,12,11,11,10,9,8,7,6,5,4,3,2,1];
  for(let row=0;row<levels.length;row++){
    const y=row+2, w=levels[row];
    for(let x=16-w;x<16+w;x++){
      const d=Math.abs(x-15.5),edge=w-d;
      const left=x<16,hot=7+frame*4;
      let a=left?4:2;
      if(row<6)a+=1;
      if(Math.abs(x+y*.62-hot)<2)a+=2;
      let c=wax[Math.min(6,a)];
      if(edge<1 || row<2)c=metal[left?4:2];
      else if(edge<2)c=metal[left?6:4];
      else if(edge<3)c=metal[left?4:3];
      else if(edge<4)c=iron[1];
      else if(edge<5)c=metal[left?3:2];
      else if(row>=8 && d>2)c=iron[left?3:2];
      put(x,y,c);
    }
  }
  tile(8,3,['.......hg.......','.....hgooth.....','...hggtbbtogt...','.hhgtbkzzkbtot..','hgtbkmzRRzmkbott','otbmzauyyuaambto']);
  for(let x of [6,21])tile(x,8,['.hgot','hggto','ogbtb','.bmb.']);
  tile(8,10,['.......hi.......','......hggb......','.....hgghgt.....','.....ogttot.....','..gg.bhhotb.og..',
    '.hhot.ghht.tggo.','bgoob.ghot.bttob','mtbbboghgotbbbom','.htgoghohgoottb.','..botgohgogotb..',
    '....btghgotb....','.....thgotb.....','......ogtb......','.......ot.......']);
  for(let y=12;y<=23;y++)for(let x=12;x<=19;x++){
    const r=Math.abs(x-15.5)*1.6+Math.abs(y-17.5);
    if(r<5.4)put(x,y,r>4.1?'k':ice[Math.min(7,(x<16?5:3)+(r<2?2:0)+([2,3,4].includes(frame)?1:0))]);
  }
  tile(14,24,['.gg.','hotb','.ot.']);
  return finish();
}
const emblem=seal();
const cards=[emblem];
png(new URL('regent_signet.png',folder),32,32,emblem);
for(const [id,draw] of [['regent_focus',focus],['castle_focus',portals],['guard_focus',shield]]){
  const strip=Array.from({length:8},(_,i)=>draw(i));
  cards.push(strip[3]);
  png(new URL(id+'.png',folder),32,256,(x,y)=>strip[y>>5](x,y%32));
  writeFileSync(new URL(id+'.png.mcmeta',folder),JSON.stringify({animation:{frametime:4,interpolate:true}})+'\n');
}
if(process.argv[2])png(process.argv[2],1152,300,(x,y)=>{
  const slot=Math.floor(x/288),sx=x%288,sy=y-6;
  const dark=sx>=8&&sx<280&&sy>=8&&sy<280;
  return cards[slot](Math.floor((sx-32)/7),Math.floor((sy-32)/7))??(dark?0x27232c:0x15141c);
});
