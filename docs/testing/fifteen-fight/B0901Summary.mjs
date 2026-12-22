import fs from 'node:fs';
const req=['auto','hold16','H6','Main','18S'];
for(const path of process.argv.slice(2)){
 const map=new Map();
 for(const line of fs.readFileSync(path,'utf8').trim().split(/\r?\n/)){
  const [k,id,live,seed,arm,bid,friend,points,win,back,chips,trace]=line.replace(/^\uFEFF/,'').split('\t');
  if(k!=='PLAY'||!trace)continue;
  const key=id+'/'+seed;
  const d=map.get(key)??{}; d[arm]={id,seed,bid,friend,points:+points,win:win==='true',back:back==='true',chips:+chips,trace};map.set(key,d);
 }
 const complete=[...map.values()].filter(d=>req.every(k=>d[k]));
 const report={complete:complete.length,unfinished:map.size-complete.length,arms:{}};
 for(const k of [...req,...(complete.length&&complete.every(d=>d.Direct)?['Direct']:[])]){
  const rs=complete.map(d=>d[k]);const dd=complete.map(d=>d[k].chips-d.hold16.chips);
  const n=dd.length;const diff=n?dd.reduce((a,b)=>a+b,0)/n:null;
  const se=n>1?Math.sqrt(dd.reduce((a,b)=>a+(b-diff)**2,0)/(n*(n-1))):null;
  report.arms[k]={contracts:[...new Set(rs.map(r=>r.bid))],avgPoints:rs.reduce((a,b)=>a+b.points,0)/n,avgChips:rs.reduce((a,b)=>a+b.chips,0)/n,
    makes:rs.filter(r=>r.win).length,back:rs.filter(r=>r.back).length,diff,ci:se===null?null:[diff-1.96*se,diff+1.96*se],
    worst:complete.map(d=>({seed:d[k].seed,delta:d[k].chips-d.hold16.chips,hold:d.hold16.chips,k:d[k].chips})).sort((a,b)=>a.delta-b.delta).slice(0,3)};
 }
 console.log(path,JSON.stringify(report));
}
