import fs from 'node:fs';
const path=process.argv[2], rows=fs.readFileSync(path,'utf8').split(/\r?\n/).map(x=>x.split('\t'));
const sources=new Map(rows.filter(r=>r[0]==='ORDINAL').map(r=>[r[2],{ordinal:+r[1],group:r[3]}]));
const failures=rows.filter(r=>r[0]==='ERROR');
const boards=rows.filter(r=>r[0]==='RESULT');
const labels=['BASE','D15R','D08R2','D16','D17','COMBO','COMBO_B08R'];
const mean=x=>x.length?x.reduce((s,v)=>s+v,0)/x.length:null;
const paired=(x)=>{const n=x.length,m=mean(x);if(n<2)return [n,m,null,null];
  const t=[0,0,12.706,4.303,3.182,2.776,2.571,2.447,2.365,2.306,2.262,2.228,2.201,2.179,2.160,2.145,2.131,2.120,2.110,2.101,2.093,2.086,2.080,2.074,2.069][Math.min(n,24)];
  const e=t*Math.sqrt(x.reduce((s,v)=>s+(v-m)**2,0)/(n*(n-1)));return [n,m,m-e,m+e];};
const sections={};
for(const r of boards){
 const [_,seed,prep,policy,arm,chip,points,make,,,n,ns,plan]=r;
 for(const group of ['all',sources.get(seed)?.group||'?']){
  const key=[prep,policy,group].join('/');
  ((sections[key]??={})[seed]??={})[arm]={chip:+chip,points:+points,make:make==='true',n:+n,ns:+ns,plan};
 }
}
let out={ordinals:sources.size,failed:failures,groups:{}};
for(const [section,sub] of Object.entries(sections)){
  let bs=Object.values(sub);
  out.groups[section]=labels.map((label,a)=>{
   let raw=bs.filter(b=>b[a]).map(b=>b[a]), pairedRows=bs.filter(b=>b[a]&&b[0]);
   return {label,games:raw.length,mean:mean(raw.map(r=>r.chip)),makes:raw.filter(r=>r.make).length,
   paired:paired(pairedRows.map(b=>b[a].chip-b[0].chip)),wins:pairedRows.filter(b=>b[a].chip>b[0].chip).length,
   losses:pairedRows.filter(b=>b[a].chip<b[0].chip).length,
   preparationChanges:pairedRows.filter(b=>b[a].plan!==b[0].plan).length};
  });
}
process.stdout.write(JSON.stringify(out,null,2)+'\n');
