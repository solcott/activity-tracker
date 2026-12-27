const ICON={
trophy:'M19,5h-2V3H7v2H5C3.9,5 3,5.9 3,7v1c0,2.55 1.92,4.63 4.39,4.94c0.63,1.5 1.98,2.63 3.61,2.96V19H7v2h10v-2h-4v-3.1c1.63,-0.33 2.98,-1.46 3.61,-2.96C19.08,12.63 21,10.55 21,8V7C21,5.9 20.1,5 19,5zM5,8V7h2v3.82C5.84,10.4 5,9.3 5,8zM19,8c0,1.3 -0.84,2.4 -2,2.82V7h2V8z',
medal:'M7,2h10v5.6l-2.6,1.7A6.5,6.5 0 1 1 9.6,9.3L7,7.6zM12,11.2l1.3,2.7 2.9,0.4 -2.1,2 0.5,2.9 -2.6,-1.4 -2.6,1.4 0.5,-2.9 -2.1,-2 2.9,-0.4z',
seg:'M14,6l-3.75,5 2.85,3.8 -1.6,1.2C9.81,13.75 7,10 7,10l-6,8h22L14,6z',
people:'M16,11c1.66,0 2.99,-1.34 2.99,-3S17.66,5 16,5c-1.66,0 -3,1.34 -3,3s1.34,3 3,3zM8,11c1.66,0 2.99,-1.34 2.99,-3S9.66,5 8,5C6.34,5 5,6.34 5,8s1.34,3 3,3zM8,13c-2.33,0 -7,1.17 -7,3.5V19h14v-2.5c0,-2.33 -4.67,-3.5 -7,-3.5zM16,13c-0.29,0 -0.62,0.02 -0.97,0.05 1.16,0.84 1.97,1.97 1.97,3.45V19h6v-2.5c0,-2.33 -4.67,-3.5 -7,-3.5z'};
const ic=(n,s=14,c='')=>`<svg class="${c}" width="${s}" height="${s}" viewBox="0 0 24 24" fill="currentColor" fill-rule="evenodd"><path d="${ICON[n]}"/></svg>`;
const mark={pr:`<b class="pr">${ic('trophy')}PR</b>`,first:'<span>First time</span>',second:'<span>2nd best</span>',third:'<span>3rd best</span>',best:`<b class="pr">${ic('trophy')}Best</b>`,past:`<b class="best">${ic('trophy')}PR</b>`};
const place=p=>`<span class="pl">${/^[123](st|nd|rd)/.test(p)?ic('medal',14,'amber'):''}${p} overall</span>`;
// r: name,time,mark,gain,place,depth,bar[start,end],note,last,sub(value label)
function row(r){const m=[r.mark&&mark[r.mark],r.gain&&`<span>${r.gain} faster</span>`,r.place&&place(r.place)].filter(Boolean).join('');
return `<div class="row d${r.depth||0} ${r.last?'last':''}"><div class="line"><div class="who"><div class="nm">${r.name}</div>${r.note?`<div class="note">${r.note}</div>`:''}${m?`<div class="marks">${m}</div>`:''}</div><div class="tm">${r.time}${r.sub?`<small>${r.sub}</small>`:''}</div></div>${r.bar?`<div class="bar"><i style="left:${r.bar[0]}%;width:${r.bar[1]-r.bar[0]}%"></i></div>`:''}</div>`}
const card=(h,sum,groups)=>`<div class="sec"><h3>${h}</h3>${sum?`<span>${sum}</span>`:''}</div><div class="card">${groups.map(g=>`<div class="grp">${g.map(row).join('')}</div>`).join('')}</div>`;
const story=items=>`<div class="card panel"><div class="ph"><div class="kick">RIDE · YESTERDAY AT 7:12 AM</div><h2>Morning Ride</h2><div class="au">Alice <span>· Garmin Edge 840</span></div></div><div class="story">${items.join('')}</div></div>`;
const st=(i,t,c='')=>`<span>${ic(i,16,c)}${t}</span>`;
const mixed=[[{name:'Rattler (eastbound)',time:'15:08',mark:'pr',gain:'12 s',place:'2nd',bar:[0,100]},{name:'Bonneville Shoreline - Draper → Upper Rattler Connector',time:'8:54',mark:'second',bar:[0,59],depth:1},{name:'Upper Rattler Connector → Ghost Falls',time:'6:14',mark:'pr',gain:'9 s',place:'5th',bar:[59,100],depth:1,last:1}],[{name:'Ghost Falls: Ghost Connector → Corner Canyon Road',time:'10:01',mark:'first'}],[{name:'Rush › Exit Stage Left → Bonneville Shoreline',time:'9:34'}]];
const mixedSum='2 PRs, 1 first time';
