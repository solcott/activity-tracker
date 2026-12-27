Object.assign(ICON,{flag:'M14.4,6L14,4H5v17h2v-7h5.6l0.4,2h7V6z',peak:'M11,2h2l6,3 -6,3v3l9,11H2l9,-11z'});
const route='<div class=map><svg viewBox="0 0 360 96" preserveAspectRatio="none"><path d="M40 70C80 20 120 85 170 48S260 12 320 40" fill="none" stroke="#5B3FC4" stroke-width="4"/></svg></div>';
const climbTile='<div class=tile><div>Routes<span>2 of 3 sent</span></div><svg width="100%" height="56" viewBox="0 0 320 56"><g stroke="#5B3FC4" stroke-width="10"><path d="M50 56V30M160 56V8"/><path d="M270 56V20" stroke-dasharray="3 3"/></g></svg></div>';
// p: b badge words, t the rest, plain words without a badge, more, goal. o: A plain, B badge, C one line only
function line(o,p){const n=(p.more||0)+(o=='C'&&p.goal&&(p.t||p.b)?1:0),more=n?` <i>${n} more</i>`:'';
const main=!p.t&&!p.b?'':p.quiet?`<div>${ic('peak',16)}<span>${p.t}${more}</span></div>`:o=='A'?`<div>${ic('trophy',16)}<span>${p.plain}${more}</span></div>`:`<div class=b><b class=bdg>${ic('trophy')}${p.b}</b>${p.t||n?`<span>${p.t}${more}</span>`:''}</div>`;
const goal=p.goal&&!(o=='C'&&main)?`<div>${ic('flag',16)}<span>${p.goal}</span></div>`:'';
return main||goal?`<div class=hl>${main}${goal}</div>`:''}
const feed=(o,c)=>`<div class=fc>${c.head}<div class=bd><div class=who2><i class=av></i>Alice Moreno <span>7:12 AM</span></div><div class=ti>${c.title}</div><div class=figs>${c.f.map(x=>`<div><b>${x[0]}</b><span>${x[1]}</span></div>`).join('')}</div>${line(o,c.p)}<div class=act><span>Like 12</span><span>Comment 3</span></div></div></div>`;
const C={run:{head:route,title:'Tempo along the canal',f:[['10.2 km','Distance'],['46:20','Time'],['4:33 /km','Pace']],p:{b:'PR',t:'5 km in 21:40',plain:'5 km PR in 21:40',more:3,goal:'Weekly distance goal met'}},
ride:{head:route,title:'Corner Canyon loop',f:[['24.1 km','Distance'],['1:38:20','Time'],['610 m','Elevation']],p:{b:'PR',t:'Rattler (eastbound)',plain:'PR on Rattler (eastbound)'}},
climb:{head:climbTile,title:'Muir Valley',f:[['5.11c','Hardest'],['3','Routes'],['3:10:00','Time']],p:{b:'New hardest send',t:'',plain:'New hardest send'}},
hike:{head:route,title:'Up before work',f:[['11.4 km','Distance'],['3:52:10','Time'],['1,310 m','Elevation']],p:{quiet:1,t:'First time on Mount Olympus',goal:'2 goals met'}},
plain:{head:route,title:'Recovery spin',f:[['15.0 km','Distance'],['41:10','Time'],['80 m','Elevation']],p:{}},
many:{head:route,title:'Everything at once',f:[['24.1 km','Distance'],['1:38:20','Time'],['610 m','Elevation']],p:{b:'PR',t:'3 segments',more:1}},
long:{head:route,title:'Long name',f:[['24.1 km','Distance'],['1:38:20','Time'],['610 m','Elevation']],p:{b:'PR',t:'Bonneville Shoreline - Draper → Upper Rattler',more:2,goal:'Monthly moving time goal met'}}};
