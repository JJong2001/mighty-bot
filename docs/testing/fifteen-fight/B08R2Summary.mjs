import {readFileSync} from 'node:fs';
const lines=readFileSync(process.argv[2],'utf8').trim().split(/\r?\n/);
const data=lines.map(line=>{
  const [hand,id,normal,follow,...runs]=line.split('\t');
  if(runs.length!==3) throw Error(line);
  const chips=runs.map(run=>Number(run.split(',')[0]));
  return {hand,id,normal:normal==='true',follow:follow==='true',chips,raised:runs[2].split(',')[1]==='true'};
});
const mean=x=>x.reduce((a,b)=>a+b,0)/x.length;
for(const wide of [false,true]) for(const follow of [false,true]){
  const rows=data.filter(r=>r.follow===follow&&(wide||r.normal));
  const diffs=rows.map(r=>r.chips[2]-r.chips[0]);
  const delta=mean(diffs);
  const se=Math.sqrt(mean(diffs.map(d=>(d-delta)**2))/(rows.length-1));
  console.log({wide,follow,n:rows.length,means:[0,1,2].map(i=>mean(rows.map(r=>r.chips[i])).toFixed(2)),
    vsBase:delta.toFixed(2),pairedApprox95:[delta-1.96*se,delta+1.96*se].map(x=>x.toFixed(2)),
    raised:rows.filter(r=>r.raised).length,allDrawDelta:(delta*rows.length/Number(process.argv[3])).toFixed(3)});
}
