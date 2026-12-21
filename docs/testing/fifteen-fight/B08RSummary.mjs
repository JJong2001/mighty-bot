import { readFileSync } from 'node:fs';

const [baseline, ...paths] = process.argv.slice(2);
const rows = paths.flatMap(p => readFileSync(p,'utf8').trimEnd().split(/\r?\n/).map(x => x.split('\t')));
const byDeal = new Map(), decisions = new Map(), notCompleted=[];
for (const r of rows) {
  const [kind,a,b,c]=r;
  if (kind === 'DECISION' || kind === 'ARCHIVED_DECISION') {
    const key=[b,c,r[4]].join(':');
    if (decisions.has(key) && decisions.get(key)[5] !== r[5]) {
      throw Error('Inconsistent repeated decision '+key+'; compare runs separately');
    }
    if (!decisions.has(key)) decisions.set(key,r);
    continue;
  }
  if (kind === 'REPLAY_ERROR' || kind === 'DRAW_FAILED') { notCompleted.push(r); continue; }
  if (!['DEAL','RESULT','PATH','ROLE'].includes(kind)) continue;
  const key=a+':'+b;
  if (!byDeal.has(key)) byDeal.set(key,{family:a, type:a===b?'exact':'new', arms:new Map()});
  const deal=byDeal.get(key);
  if (kind === 'DEAL') { deal.type=c; continue; }
  if (!deal.arms.has(c)) deal.arms.set(c,{});
  const arm=deal.arms.get(c);
  if (Object.hasOwn(arm,kind)) throw Error('Duplicate replay '+key+':'+c+':'+kind);
  arm[kind]=r;
}
const mean = values => values.reduce((a,b)=>a+b,0)/values.length;
const quantile = (values,q) => values.toSorted((a,b)=>a-b)[Math.max(0,Math.ceil(values.length*q)-1)];
const t95 = [null,null,12.706,4.303,3.182,2.776,2.571,2.447,2.365,2.306,2.262,2.228,2.201,
  2.179,2.160,2.145,2.131,2.120,2.110,2.101,2.093,2.086,2.080,2.074,2.069,2.064,2.060,
  2.056,2.052,2.048,2.045,2.042,2.040,2.037,2.034];
const idBySeed=new Map([...decisions.values()].map(x=>[x[2],x[1]]));
for (const budget of new Set([...decisions.values()].map(x=>x[3]))) {
  const dd=[...decisions.values()].filter(x=>x[3]===budget);
  for (const a of new Set(dd.map(x=>x[4]))) {
    const sub=dd.filter(x=>x[4]===a);
    const ms=sub.map(x=>+x[6]);
    console.log(JSON.stringify({kind:'clock',budget,arm:a,n:sub.length,median:quantile(ms,.5),
      p95:quantile(ms,.95),max:Math.max(...ms),hard:sub.filter(x=>x[7]==='HARD_LIMIT').length,
      extraLimit:sub.filter(x=>x[7]==='EXTRA_LIMIT').length,
      changedVsBaseline:sub.filter(x=>{const d=decisions.get([x[2],budget,baseline].join(':'));
        return d && d[5]!==x[5];}).length}));
  }
}
for (const type of new Set([...byDeal.values()].map(d=>d.type))) {
  const deals=[...byDeal.values()].filter(x=>x.type===type);
  const arms=new Set(deals.flatMap(d=>[...d.arms.keys()]));
  for (const name of arms) {
    const paired=deals.map(d=>[d,d.arms.get(baseline),d.arms.get(name)])
      .filter(([,a,b])=>a?.RESULT && a?.PATH && b?.RESULT && b?.PATH && b.ROLE);
    if (!paired.length) continue;
    const families = new Map(), roles={}; let succeeded=0,backrun=0, largeLoss=0, worst=0, nominal=0;
    let preKitty=0, afterKitty20=0, changes=0, wins=0, ties=0, losses=0, own=0, ownMade=0;
    for (const [d,a,b] of paired) {
      if (!families.has(d.family)) families.set(d.family,[]);
      const actual=+b.RESULT[10], diff=actual-Number(a.RESULT[10]);
      const role=b.ROLE[4];
      (roles[role]??=[]).push(actual);
      families.get(d.family).push([diff,actual]);
      succeeded += Number(b.PATH[5]==='true');
      backrun += Number(b.PATH[6]==='true');
      largeLoss += Number(actual<=-30);
      worst=Math.min(worst,actual); nominal += +b.RESULT[11];
      preKitty += Number(b.RESULT[6]!==b.RESULT[7]);
      afterKitty20 += Number(!b.RESULT[7].startsWith('20:')&&b.RESULT[8].startsWith('20:'));
      changes += Number(a.RESULT[4]!==b.RESULT[4]);
      wins+=Number(diff>0);ties+=Number(diff===0);losses+=Number(diff<0);
      own+=Number(role==='DECLARER');ownMade+=Number(role==='DECLARER'&&b.PATH[5]==='true');
    }
    const handDeltas=[...families.values()].map(f=>mean(f.map(([d])=>d)));
    const m=mean(handDeltas), n=handDeltas.length;
    const half=n<2?null:(t95[n]??1.96)*Math.sqrt(handDeltas.reduce((a,b)=>a+(b-m)**2,0)/(n*(n-1)));
    console.log(JSON.stringify({kind:'paired',type,baseline,arm:name,paired:paired.length,hands:n,
      unpaired:deals.length-paired.length, actualHandWeighted:mean([...families.values()].map(f=>mean(f.map(x=>x[1])))),
      delta:m,ci95:half===null?null:[m-half,m+half],nominal:nominal/paired.length, firstActionChanges:changes,
      wins,ties,losses,own,ownMade,succeeded,backrun,largeLoss,worst,preKitty,afterKitty20,
      role:Object.fromEntries(Object.entries(roles).map(([r,v])=>[r,{n:v.length,mean:mean(v)}])),
      byHand:[...families].map(([seed,f])=>({seed,id:idBySeed.get(seed),n:f.length,delta:mean(f.map(x=>x[0]))}))}));
  }
}
console.log(JSON.stringify({notCompleted}));