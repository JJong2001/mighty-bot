import fs from 'node:fs';
const [rules,...paths]=process.argv.slice(2);
const read=p=>fs.readFileSync(p,'utf8').split(/\r?\n/).filter(Boolean).map(l=>l.split('\t'));
const target=new Map(read(rules).map(r=>[r[0],r[8]]));
const arms=['BASE','BASE_B08R','E','E_B08R'];
const groups={},sources={};
for(const path of paths)for(const row of read(path)){
  if(row[0]==='SOURCE'){sources[row[1]]=row[6];continue;}
  if(row[0]!=='DECISION')continue;
  const [_,id,seed,budget,arm,action,ms,status,stage,counters,settlements]=row;
  let c=[];try{c=JSON.parse(counters);}catch{}
  ((groups[budget]??={})[id]??={})[arm]={action:action.replace('16:NO_TRUMP','16:NT').replace('17:DIAMOND','17:D'),ms:+ms,status,stage,basePairs:c[7],extraPairs:c[8],settlements};
}
const stat={};for(const [budget,rows] of Object.entries(groups)){
  const q=(a,p)=>a.length?[...a].sort((x,y)=>x-y)[Math.max(0,Math.ceil(a.length*p)-1)]:null;
  const full=Object.entries(rows).filter(([id,b])=>arms.every(a=>b[a]));
  stat[budget]={matched:full.length,completeNormal:full.filter(([id,b])=>arms.every(a=>b[a].status==='NORMAL')).length,
    byArm:Object.fromEntries(arms.map(a=>{
      let x=Object.entries(rows).filter(([id,b])=>b[a]), ms=x.map(([id,b])=>b[a].ms);
      return [a,{requests:x.length,normal:x.filter(([id,b])=>b[a].status==='NORMAL').length,
        agreement:x.filter(([id,b])=>b[a].action===target.get(id)).length,
        matchedInput:x.filter(([id])=>sources[id]==="MATCH").length,
        matchedInputAgreement:x.filter(([id,b])=>sources[id]==="MATCH"&&b[a].action===target.get(id)).length,
        median:q(ms,0.5),p95:q(ms,0.95),max:q(ms,1)}];
    }))};
}
console.log(JSON.stringify({stat,sources,groups},null,2));
