import fs from 'node:fs';
const lines=fs.readFileSync(process.argv[2],'utf8').replace(/^\uFEFF/,'').trimEnd().split(/\r?\n/).map(l=>l.split('\t'));
const src=new Map(lines.filter(x=>x[0]==='SOURCE').map(x=>[x[2],x.slice(1)]));
const pre=lines.filter(x=>x[0]==='PREP').map(x=>({s:x[1],a:+x[2],ns:+x[3],deadline:x[4],fallback:x[5],plan:x[6]}));
const re=lines.filter(x=>x[0]==='RESULT').map(x=>({s:x[1],a:+x[2],mode:x[3],chips:+x[4],points:+x[5],make:x[6]==='true',back:x[7]==='true',own:+x[8],ns:+x[9],interventions:+x[10],changes:x[11],path:x[12]}));
const keys=new Map(re.map(x=>[[x.s,x.a,x.mode].join(':'),x]));
const pkey=new Map(pre.map(x=>[[x.s,x.a].join(':'),x]));
const get=(s,a,m)=>keys.get([s,a,m].join(':'));
const sum=a=>a.reduce((x,y)=>x+y,0);
const mean=a=>a.length?sum(a)/a.length:null;
const quant=(a,p)=>a.length?[...a].sort((x,y)=>x-y)[Math.ceil(p*a.length)-1]:null;
const median=a=>{const s=[...a].sort((x,y)=>x-y),i=Math.floor(s.length/2);return !s.length?null:s.length%2?s[i]:(s[i-1]+s[i])/2;};
function stat(ds){ const avg=mean(ds),n=ds.length; const se=n>1?Math.sqrt(sum(ds.map(x=>(x-avg)**2))/(n*(n-1))):null;
 const t=[null,12.706,4.303,3.182,2.776,2.571,2.447,2.365,2.306,2.262,2.228,2.201,2.179,2.160,2.145,2.131,2.120,2.110,2.101,2.093,2.086,2.080,2.074,2.069,2.064,2.060,2.056,2.052,2.048,2.045,2.042,2.040,2.037][n-1]??1.96;
 return {n,mean:avg,ci95:se===null?null:[avg-t*se,avg+t*se],win:ds.filter(x=>x>0).length,tie:ds.filter(x=>x===0).length,loss:ds.filter(x=>x<0).length};}
const mode={};
for(const m of ['live','trial']){
 mode[m]=[];
 for(let a=0;a<5;a++){
  const rows=re.filter(x=>x.mode===m&&x.a===a);
  const paired=(b)=>stat(rows.filter(x=>get(x.s,b,m)).map(x=>x.chips-get(x.s,b,m).chips));
  mode[m].push({arm:a,n:rows.length,mean:mean(rows.map(x=>x.chips)),makes:rows.filter(x=>x.make).length,backruns:rows.filter(x=>x.back).length,
    activeHands:rows.filter(x=>x.interventions).length,activeActions:sum(rows.map(x=>x.interventions)),avgOwnMs:mean(rows.map(x=>x.ns/1e6/x.own)),vsA:paired(0),vsPrevious:a?paired(a-1):null});
 }
}
function first(a,b){const x=a.match(/\d+:(?:StandardPlay\[[^\]]+\]|Joker\w+\[[^\]]*\])|SETTING:[^,]+/g)??[];
  const y=b.match(/\d+:(?:StandardPlay\[[^\]]+\]|Joker\w+\[[^\]]*\])|SETTING:[^,]+/g)??[];
  for(let i=0;i<Math.max(x.length,y.length);i++)if(x[i]!==y[i])return {action:i+1,trick:1+Math.floor(x.slice(0,i).filter(p=>!p.startsWith('SETTING')).length/5),live:x[i],trial:y[i]};
  return null;
}
const mismatch=[0,1,2,3,4].map(a=>({arm:a,firstBySeed:re.filter(x=>x.a===a&&x.mode==='live'&&get(x.s,a,'trial')).flatMap(x=>{const y=get(x.s,a,'trial');const f=first(x.path,y.path);return f?[{s:x.s,...f,chips:[x.chips,y.chips]}]:[];})}));
const prep=[0,1,2,3,4].map(a=>{const x=pre.filter(p=>p.a===a);return {arm:a,n:x.length,medianMs:median(x.map(p=>p.ns/1e6)),p95Ms:quant(x.map(p=>p.ns/1e6),.95),explicitDeadline:x.filter(p=>p.deadline==='reported').length,explicitFallback:x.filter(p=>p.fallback==='reported').length,
 planChangesVsA:x.filter(p=>pkey.get(p.s+':0')?.plan!==p.plan).length};});
const worst=re.filter(x=>x.a===4&&x.mode==='live'&&get(x.s,0,x.mode)).map(x=>({s:x.s,delta:x.chips-get(x.s,0,x.mode).chips}))
 .sort((a,b)=>a.delta-b.delta).slice(0,3).map(x=>({...x,source:src.get(x.s),arms:pre.filter(p=>p.s===x.s),paths:re.filter(r=>r.s===x.s)}));
console.log(JSON.stringify({sources:src.size,errors:lines.filter(x=>x[0]==='ERROR'),prep,mode,mismatch,worst},null,2));
