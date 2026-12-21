// Reproduce the E03 cohort metrics from completed plan/holdout rows only.
import fs from 'node:fs';
const rows=fs.readFileSync(process.argv[2], 'utf8').trim().split(/\r?\n/).map(s=>s.split('\t'));
const arms=['E02_OFF','E02_ORIGINAL','E03_REUSE','E03_DEDUP'];
const base=(s)=>+s<32;
const mean=a=>a.length?a.reduce((s,v)=>s+v,0)/a.length:null;
const quant=(a,p)=>a.length?a.slice().sort((x,y)=>x-y)[Math.ceil(p*a.length)-1]:null;
const kv=(s,k)=>+(s.match(new RegExp(k+'=(\\d+)'))?.[1]??0);
for(const scope of ['all','archive','fresh']){
  const complete=new Set(rows.filter(r=>r[0]==='END' && (scope==='all'||(scope==='archive')===base(r[1]))).map(r=>r[1]));
  if(!complete.size)continue;
  const scoped=rows.filter(r=>complete.has(r[1]));
  const payoff=(k)=>scoped.filter(r=>r[0]==='BOARD'&&r[3]===k);
  const baseline=new Map(payoff('E02_ORIGINAL').map(r=>[r.slice(1,3).join(':') ,+r[5]]));
  for(const k of arms){
    const plans=scoped.filter(r=>r[0]==='PLAN'&&r[2]===k);
    if(!plans.length)continue;
    const traces=scoped.filter(r=>r[0]==='TRACE'&&r[2]===k);
    const joined=traces.filter(r=>r[3].startsWith('E03 memo ')).map(r=>r[3]);
    const hit=joined.reduce((s,r)=>s+kv(r,'replayHits'),0);
    const run=joined.reduce((s,r)=>s+kv(r,'executed'),0);
    const clock=plans.map(r=>+r.at(-1)/1e6);
    const result=payoff(k);
    const pairs=new Map();
    for(const r of result){
      const b=baseline.get(r.slice(1,3).join(':'));
      if(b===undefined)throw Error('Missing counterpart');
      const d=pairs.get(r[1])??[];
      d.push(+r[5]-b);
      pairs.set(r[1],d);
    }
    const d=[...pairs.values()].map(mean), m=mean(d);
    const se=d.length>1?Math.sqrt(d.reduce((s,v)=>s+(v-m)**2,0)/(d.length*(d.length-1))):null;
    console.log(JSON.stringify({scope,arm:k,hands:plans.length,avgMs:mean(clock),medianMs:quant(clock,.5),p95Ms:quant(clock,.95),
      hits:hit,executed:run,hitRate:hit+run?hit/(hit+run):null,
      dedup:joined.reduce((s,r)=>s+kv(r,'dedup'),0),legacyPairs:joined.reduce((s,r)=>s+kv(r,'legacyPairs'),0),
      riskPairs:joined.reduce((s,r)=>s+kv(r,'riskPairs'),0),
      screens:traces.filter(r=>r[3].startsWith('E02 screen pairs=')).length,
      screenStarted:traces.filter(r=>r[3].startsWith('E03 screen source=')).length,
      screenAnyPaired:traces.filter(r=>r[3].startsWith('E02 screen pairs=') ||
        /timeout stage=screen completed=[1-9]/.test(r[3])).length,
      screenLent:traces.filter(r=>r[3].includes('legacy-uniform loan=')).length,
      confirmed:traces.filter(r=>r[3].startsWith('E02 selected pairs=')).length,
      capped:traces.filter(r=>r[3].startsWith('E02 timeout')).length,
      beforeScreen:traces.filter(r=>r[3].includes('timeout stage=before-screen')).length,
      boardCount:result.length,actual:mean(result.map(r=>+r[5])),made:result.filter(r=>r[7]==='true').length,
      backrun:result.filter(r=>+plans.find(p=>p[1]===r[1])[3].split(':')[0] - +r[4]>=10).length,
      pairedDeltaVsE02:m,pairedStandardError:se}));
  }
}
