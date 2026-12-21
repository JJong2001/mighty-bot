import fs from 'node:fs';
const groups=new Map();
const roles=['declarer','friend','opposition'];
const avg=a=>a.length?a.reduce((s,x)=>s+x,0)/a.length:null;
const q=(a,p)=>a.length?a.toSorted((x,y)=>x-y)[Math.ceil(a.length*p)-1]:null;
const tc=[0,12.706,4.303,3.182,2.776,2.571,2.447,2.365,2.306,2.262,2.228,2.201,2.179,2.160,2.145,2.131,2.120,2.110,2.101,2.093,2.086,2.080,2.074,2.069,2.064,2.060,2.056,2.052,2.048,2.045,2.042,2.040];
const arr=s=>JSON.parse(s);
for(const f of process.argv.slice(2)){
 let active;
 for(const line of fs.readFileSync(f,'utf8').replace(/^\uFEFF/,'').split(/\r?\n/)){
  const r=line.split('\t');
  if(r[0]==='START') {
    const [idx,seed,arm,first,layout]=r.slice(1);
    const g=groups.get(arm)??new Map();groups.set(arm,g);
    if(g.has(idx))throw Error('duplicate '+arm+':'+idx);
    active={idx,seed,first,layout,arm,status:'unterminated',bid:[],prep:[],play:[],limit:0,extra:0,actors:0};
    g.set(idx,active);continue;
  }
  if(!active)continue;
  if(r[0]==='ACT'){
    if(r[1]!==active.idx)throw Error('action outside board');
    const role=r[2]==='BID'?'bid':r[2]==='PLAY'?'play':'prep';
    active[role].push(+r.at(-1));
    const expected=active.arm==='all'||active.arm==='solo'&&r[3]==='0'?'1111111111':'0000000000';
    if(r[4]!==expected)throw Error('profile mismatch '+active.arm+':'+active.idx+':'+r[3]);
    active.actors++;
    if(role==='bid'&&r[6]==='HARD_LIMIT')active.limit++;
    if(role==='bid'&&r[6]==='EXTRA_LIMIT')active.extra++;
  }
  if(r[0]==='RESULT'){
    const goal=+r[6].match(/points=(\d+)/)[1];
    Object.assign(active,{status:'complete',dec:+r[3],friend:+r[4],contract:r[6],
      team:+r[7],made:+r[7]>=goal,back:+r[7]<=goal-10,actual:arr(r[8]),nominal:arr(r[9]),wall:+r[10]});
  }
  if(['NO_ROUND','INCOMPLETE','ABORT'].includes(r[0]))active.status=r[0];
 }
}
const base=groups.get('base')??new Map();
for(const [arm,m] of groups){
 const records=[...m.values()], certain=records.filter(x=>x.status==='complete');
 const counts=Object.fromEntries(['complete','NO_ROUND','INCOMPLETE','ABORT','unterminated'].map(k=>[k,records.filter(x=>x.status===k).length]));
 const matched=certain.filter(x=>base.get(x.idx)?.status==='complete');
 const signed=matched.map(x=>{
  const y=base.get(x.idx);if(x.seed!==y.seed||x.first!==y.first||x.layout!==y.layout)throw Error('unpaired '+x.idx);
  return x.actual[0]-y.actual[0];
 });
 const n=signed.length, dv=avg(signed), e=n>1?(tc[n-1]??1.96)*Math.sqrt(signed.reduce((s,x)=>s+(x-dv)**2,0)/(n*(n-1))):null;
 const rp=Object.fromEntries(roles.map(k=>{
  const paid=matched.flatMap(x=>x.actual.map((v,i)=>[v,x.nominal[i],i===x.dec?'declarer':i===x.friend?'friend':'opposition'])).filter(p=>p[2]===k);
  return [k,{actual:avg(paid.map(x=>x[0])),nominal:avg(paid.map(x=>x[1])),seats:paid.length}];
 }));
 const timing=Object.fromEntries(['bid','prep','play'].map(k=>{const a=records.flatMap(r=>r[k]);return [k,[q(a,.5),q(a,.95),q(a,1)]]}));
 console.log(JSON.stringify({arm,attempted:records.length,counts,matched:n,nonpaired:certain.length-n,
   verifiedActions:records.reduce((s,r)=>s+r.actors,0),
   baselineFocusOnPair:avg(matched.map(x=>base.get(x.idx).actual[0])),
   focusActual:avg(matched.map(x=>x.actual[0])),focusNominal:avg(matched.map(x=>x.nominal[0])),
   delta:dv,ci:e===null?null:[dv-e,dv+e],win:signed.filter(x=>x>0).length,lose:signed.filter(x=>x<0).length,
   worst:matched.length?Math.min(...matched.map(x=>x.actual[0])):null,
   largeLoss:matched.filter(x=>x.actual[0]<=-30).length,awards:matched.filter(x=>x.dec===0).length,
   made:matched.filter(x=>x.made).length,backruns:matched.filter(x=>x.back).length,
   bidTimeouts:records.reduce((s,r)=>s+r.limit,0),extraLimits:records.reduce((s,r)=>s+r.extra,0),timing,byRole:rp}));
}
