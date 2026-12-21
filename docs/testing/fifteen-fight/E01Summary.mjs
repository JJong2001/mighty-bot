// Read only E01's TSV outputs; all differences are paired by source board.
import fs from 'node:fs';
const [files, external] = process.argv.slice(2);
if (!files || !external) throw Error('Usage: node E01Summary.mjs internal-prepare.tsv,internal-d06.tsv external.tsv');
const load = (f) => {
  const [columns, ...lines] = fs.readFileSync(f, 'utf8').trim().split(/\r?\n/);
  const h = columns.replace(/^\uFEFF/,'').split('\t');
  return lines.filter(Boolean).map((line) => {
    const c = line.split('\t');
    return Object.fromEntries(h.map((x,i) => [x,c[i]]));
  });
};
const mean = a => a.reduce((v,x)=>v+x,0)/a.length;
const group = (rows, field) => Map.groupBy(rows,r=>r[field]);
const scoring = r => +(r.actual ?? r.actual_chips);
const good = r => ['true','1'].includes(r.success ?? r.made);
const p = r => +(r.points ?? r.team_pts);
const names = ['auto-20NT-first','auto-20C-DK','20NT-HA-H4','20NT-HA-DA-H4','20NT-CA','16NT-CA','16NT-HA','18C-CA'];
const uniq = (v) => [...new Set(v)];
function inspect(rows, expected) {
  const boards = group(rows,'board');
  if (boards.size !== expected || [...boards.values()].some(a=>a.length!==8 || names.some(n=>!a.some(r=>r.arm===n))))
    throw Error('Incomplete matched input '+boards.size+' / '+expected+'; '+uniq(rows.map(x=>x.arm)));
  if (rows.some(r=>!Number.isFinite(scoring(r))||!Number.isFinite(p(r)))) throw Error('Invalid row');
  return Object.fromEntries([...group(rows,'arm')].map(([arm,a])=>[arm,{
    ev:mean(a.map(scoring)), nominal:mean(a.map(x=>+(x.nominal??x.nominal_chips))),
    makes:a.filter(good).length,
    worst:Math.min(...a.map(scoring)), averagePoints:mean(a.map(p)),
    backruns:a.filter(r=>p(r) <= (arm.startsWith('16')?16:arm.startsWith('18')?18:20)-10).length
  }]));
}
const fmt = (x)=>x.toFixed(2);
const first = (table)=>Object.entries(table).sort((x,y)=>y[1].ev-x[1].ev || x[0].localeCompare(y[0])).map(r=>r[0]);
const actual = load(external);
const table = inspect(actual,128);
const rank = first(table);
const exBoards = group(actual,'board');
for (const arm of rank) {
  const versus = ['auto-20C-DK', '16NT-CA'].map(other=>{
    const diff = [...exBoards.values()].map(rows=>scoring(rows.find(x=>x.arm===arm)) - scoring(rows.find(x=>x.arm===other)));
    const avg=mean(diff);
    const se = Math.sqrt(diff.reduce((sum,x)=>sum+(x-avg)**2,0)/((diff.length-1)*diff.length));
    return {other, avg:fmt(avg), ci:[fmt(avg-1.979*se),fmt(avg+1.979*se)], wtl:[diff.filter(d=>d>0).length,diff.filter(d=>d===0).length,diff.filter(d=>d<0).length]};
  });
  console.log(JSON.stringify({type:'external',arm,...table[arm],versus}));
}
const priors = [];
for (const f of files.split(',')) {
  const src=load(f);
  for (const [policy,rows] of group(src,'policy')) {
    for (const n of [4,8,16,32,64]) {
      const subset=rows.filter(x=>+x.board<n);
      const estimate=inspect(subset,n);
      const ordered=first(estimate);
      const same=ordered.flatMap((a,i)=>ordered.slice(i+1).map(b=>Math.sign(estimate[a].ev-estimate[b].ev)===Math.sign(table[a].ev-table[b].ev))).filter(Boolean).length;
      console.log(JSON.stringify({type:'internal',bank:rows[0].bank,policy,n,rank:ordered,agreePairs:same,ev:Object.fromEntries(ordered.map(k=>[k,+fmt(estimate[k].ev)]))}));
      if(n===64)priors.push({bank:rows[0].bank,policy,estimate});
    }
  }
}
for(const r of priors) {
  console.log(JSON.stringify({type:'bias',bank:r.bank,policy:r.policy,delta:Object.fromEntries(names.map(k=>[k,+fmt(r.estimate[k].ev-table[k].ev)]))}));
}