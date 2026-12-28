// Flat-ground view of the same contact normal and resistance used by BattleGoal.launch.
(()=>{
  const side=byId('contactSide'),angle=byId('headingRam'),resist=byId('resistRam'),friend=byId('friendRam');
  const radians=Math.PI/180;
  function paint() {
    const s=Number(side.value)/100, bearing=Number(angle.value);
    const yaw=Math.asin(s*Math.sin(75*radians));
    const pitch=(39-23*Math.abs(s))*radians;
    const gain=friend.checked ? 0 : 1-Number(resist.value)/100;
    const push=1.07*gain, horizontal=push*Math.cos(pitch);
    const number=(num)=>num.toFixed(2);
    const direction=(value)=>Math.abs(value)<.00001?'正前方':(value>0?'右偏 ':'左偏 ')+Math.abs(value).toFixed(1)+'°';
    byId('ramAxis').setAttribute('transform','rotate('+bearing+')');
    byId('ramTarget').setAttribute('transform','translate('+(s*33)+' 0)');
    const projection=horizontal*83;
    const arrow=byId('ramVector');
    arrow.setAttribute('d','M0 0 L'+projection*Math.sin(yaw)+' '+(-projection*Math.cos(yaw)));
    arrow.setAttribute('opacity',gain>0?1:0);
    byId('sideLabel').textContent=s===0?'车头正中':(s<0?'车头左侧 ':'车头右侧 ')+Math.abs(Number(side.value))+'%';
    byId('headingLabel').textContent=direction(bearing);
    byId('resistLabel').textContent=resist.value+'%';
    const stats=[['基础伤害',friend.checked?'0':'28'],['仰角',gain?(pitch/radians).toFixed(1)+'°':'—'],
      ['水平速度',number(horizontal)],['上抛速度',number(push*Math.sin(pitch))]];
    byId('impactStats').innerHTML=stats.map(([label,value])=>'<div><dt>'+label+'</dt><dd>'+value+'</dd></div>').join('');
    byId('ramNote').textContent=friend.checked?'主人、友方队员和他们的宠物均免受冲撞伤害与击飞。':
      gain?'相对车头 · '+direction(yaw/radians)+'　速度单位为格 / 刻。':'满击退抗性 · 仍承受伤害，击飞速度为零。';
  }
  for(const field of [angle,side,resist,friend])field.addEventListener('input',paint);
  byId('resetRam').onclick=()=>{side.value=angle.value=resist.value=0;friend.checked=false;paint()};
  paint();
})();
