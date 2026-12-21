import {readFileSync} from 'node:fs';
const all=readFileSync(process.argv[2],'utf8').trim().split(/\r?\n/).map(l=>l.split('\t'));
const rows=all.filter(r=>r[0]==='RESULT');
const errors=all.filter(r=>r[0]==='ERROR');
const n=all.filter(r=>r[0]==='SOURCE').length;
const avg=a=>a.length?a.reduce((x,y)=>x+y,0)/a.length:null;
const q=(a,p)=>a.length?a.toSorted((a,b)=>a-b)[Math.ceil(p*a.length)-1]:null;
for(const prep of ['fixed','sampled-prep'])for(const mode of ['live','trial']){
  const data=rows.filter(r=>r[2]===prep&&r[3]===mode);
  const groups=Map.groupBy(data,r=>r[1]);
  const complete=[...groups.values()].filter(g=>g.length===4&&new Set(g.map(r=>r[4])).size===4)
      .map(g=>g.toSorted((a,b)=>+a[4]-+b[4]));
  for(let arm=0;arm<4;arm++){
    const d=complete.map(g=>+g[arm][5]-+g[0][5]);const mean=avg(d);
    const se=d.length>1?Math.sqrt(d.reduce((x,y)=>x+(y-mean)**2,0)/(d.length*(d.length-1))):null;
    const play=complete.map(g=>+g[arm][11]/1e6);
    console.log(JSON.stringify({prep,mode,arm,n:complete.length,incomplete:n-complete.length,
      meanDelta:mean,ci95:d.length===24?[mean-2.069*se,mean+2.069*se]:null,
      made:complete.filter(g=>g[arm][7]==='true').length,
      changed08:complete.filter(g=>+g[arm][8]).length,
      changed15:complete.filter(g=>+g[arm][9]).length,
      avgMs:avg(play),medianMs:q(play,.5),p95Ms:q(play,.95),
      losses:complete.flatMap((g,i)=>d[i]<0?[[g[arm][1],+g[0][5],+g[arm][5],g[arm][13]]]:[])}));
  }
}
console.log(JSON.stringify({errors}));
