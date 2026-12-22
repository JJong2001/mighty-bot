import fs from "node:fs";
const files=fs.readdirSync("outputs/b0906").filter(f=>f.endsWith(".tsv"));
const records=[], plans=[];
for (const f of files) {
 const content=fs.readFileSync("outputs/b0906/"+f,"utf8").replace(/^\uFEFF/,"");
 for(const l of content.split(/\r?\n/)) {
  let a=l.split("\t");
  if(a[0]==="PLAN")plans.push({file:f,id:a[1],quick:a[2],fixed:a[3],arm:a[4],ms:+a[5],contract:a[6],friend:a[7],burial:a[8],lead:a[9],second:a[10],reason:a[11]});
  if(a[0]==="PLAY"&&a.length===17)records.push({file:f,id:a[1],quick:a[2],fixed:a[3],seed:a[4],arm:a[5],contract:a[6],friend:a[7],points:+a[8],made:a[9]==="true",backrun:a[10]==="true",chip:+a[11],nominal:+a[12],hands:a[13],kitty:a[14],burial:a[15],history:a[16]});
 }
}
const mean=x=>x.reduce((a,b)=>a+b,0)/x.length;
const ci=x=>{const m=mean(x),se=Math.sqrt(x.map(a=>(a-m)**2).reduce((a,b)=>a+b,0)/(x.length*(x.length-1)));return [m-1.96*se,m+1.96*se]};
const summary=[];
for(const file of files){
 let r=records.filter(a=>a.file===file), pairs=new Map();
 for(const row of r){if(!pairs.has(row.seed))pairs.set(row.seed,{});pairs.get(row.seed)[row.arm]=row;}
 let complete=[...pairs.values()].filter(p=>["A","B","C","hold","rise","suit"].every(k=>p[k]));
 if(!complete.length)continue;
 for(const arm of ["A","B","C","hold","rise","suit"]){
  let rows=complete.map(p=>p[arm]), d=complete.map(p=>p[arm].chip-p.B.chip), h=complete.map(p=>p[arm].chip-p.hold.chip);
  summary.push({file,arm,n:rows.length,contract:rows[0].contract,mean:mean(rows.map(r=>r.chip)),makes:rows.filter(r=>r.made).length,backruns:rows.filter(r=>r.backrun).length,stayMadeButArmFailed:complete.filter(p=>p.hold.made&&!p[arm].made).length,gainsVsHold: h.filter(x=>x>0).reduce((a,b)=>a+b,0),lossesVsHold:h.filter(x=>x<0).reduce((a,b)=>a+b,0),deltaB:mean(d),ciB:ci(d),deltaHold:mean(h),ciHold:ci(h),worst:Math.min(...rows.map(r=>r.chip))});
 }
}
fs.writeFileSync("outputs/b0906/summary.json",JSON.stringify({summary,plans},null,2));
for (const s of summary) console.log(s.file,s.arm,s.n,s.contract,s.mean.toFixed(2),"makes",s.makes,"backruns",s.backruns,"stay-made/set",s.stayMadeButArmFailed,"deltaB",s.deltaB.toFixed(2),s.ciB.map(x=>x.toFixed(2)).join("~"),"deltaHold",s.deltaHold.toFixed(2),s.ciHold.map(x=>x.toFixed(2)).join("~"));
const extremes=[];
for(const f of files){
 const r=records.filter(a=>a.file===f);
 for(const row of r.filter(a=>a.arm==="C")){
  const base=r.find(x=>x.seed===row.seed&&x.arm==="B");
  if(base)extremes.push({delta:row.chip-base.chip,base,trial:row});
 }
}
const best=extremes.sort((a,b)=>b.delta-a.delta).slice(0,5),worst=extremes.sort((a,b)=>a.delta-b.delta).slice(0,5);
fs.writeFileSync("outputs/b0906/extremes.json",JSON.stringify({best,worst},null,2));
const risks=[];
for(const f of files){
 const r=records.filter(a=>a.file===f);
 for(const row of r.filter(a=>a.arm==="rise")){
  const base=r.find(x=>x.seed===row.seed&&x.arm==="hold");
  if(base)risks.push({delta:row.chip-base.chip,base,trial:row});
 }
}
fs.writeFileSync("outputs/b0906/raise-extremes.json",JSON.stringify({best:risks.sort((a,b)=>b.delta-a.delta).slice(0,5),worst:risks.sort((a,b)=>a.delta-b.delta).slice(0,5)},null,2));
