const fs=require("fs");
const read=file=>fs.readFileSync(require("path").join(process.argv[2] || "build/audit18",file),"utf8").trim().split(/\r?\n/).map(l=>l.split(","));
const sum=a=>a.reduce((s,x)=>s+x,0);
const stats=a=>[a.length,a.filter(x=>x>0).length,a.filter(x=>!x).length,a.filter(x=>x<0).length,sum(a)];
const nt=read("nt.csv"), by=new Map();
for(const [id,s,m,p,n,line] of nt){
 const k=id+" "+s;
 if(!by.has(k))by.set(k,{});
 if(by.get(k)[m])throw Error(k);
 by.get(k)[m]={p:+p,n:+n,line};
}
let data=[...by.values()];
if(data.length!==152||data.some(r=>Object.keys(r).length!==17))throw Error("NT missing");
console.log("mask changes better same worse chips successes interaction first4 last4");
for(const m of Object.keys(data[0])){
 const a=data.filter(r=>r[m].line!==r[0].line);
 const singles=[1,2,4,8,16].filter(b=>m&b);
 const delta=r=>r[m].n-r[0].n;
 const inter=r=>delta(r)-sum(singles.map(b=>r[b].n-r[0].n));
 console.log(m,...stats(a.map(delta)),data.filter(r=>r[m].p>=17).length,sum(data.map(inter)),... [0,1].map(k=>sum([...by].filter(([s])=>(+s.split(" ")[1]>=81004)==!!k).map(([,r])=>delta(r)))));
}
console.log("case chips by mask 1 2 4 8 16 31");
for(const id of new Set(nt.map(r=>r[0]))){
 const g=[...by].filter(([s])=>s.startsWith(id+" ")).map(([,r])=>r);
 console.log(id,...[1,2,4,8,16,31].map(m=>sum(g.map(r=>r[m].n-r[0].n))));
}
for (const [file,start,count] of [["support.csv",0,240],["confirm.csv",960,120]]) {
const sup=read(file),done=sup.filter(a=>a[0]==="D"&&a.length===5);
if(done.length!==count||done.some((r,i)=>+r[1]!==i+start)) throw Error("Missing support replay");
console.log("completed",done.length,"friend",done.filter(r=>r[4]==="true").length);
console.log("trial changes better same worse chips firstHalf lastHalf contractFlips");
for(const id of [14,16,17,19,20,21,23,24,25,26,27,29,30]){
 const g=sup.filter(a=>a[0]==="P"&&a[2]==="C"+id&&a.length===14);
 console.log("C"+id,...stats(g.map(a=>a[8]-a[7])),...[0,1].map(k=>sum(g.filter(a=>(+a[1]>=start+count/2)==!!k).map(a=>a[8]-a[7]))),g.filter(a=>(+a[9]>=+a[11])!=(+a[10]>=+a[11])).length);
}
const overlap={};
for(const a of sup.filter(a=>a[0]==="H"&&a[3]?.includes(";"))){
 const k=a[3].replace(/=[^;]+/g,"");
 overlap[k]=(overlap[k]||0)+1;
 if(a[3].split(";").some(x=>x.split("=")[1]!=a[4]))console.log("conflict",a);
}
console.log(overlap);
}
const hold = new Map();
for (const [id,seed,mask,points,net,path] of read("holdout.csv")) {
  const k = id+" "+seed;
  if(!hold.has(k))hold.set(k,{id});
  if(hold.get(k)[mask])throw Error(k);
  hold.get(k)[mask]={p:+points,n:+net,line:path};
}
const h=[...hold.values()];
if(h.length!==256 || h.some(r=>![0,8,16,24].every(m=>r[m])))throw Error("holdout missing");
console.log("case mask changes better same worse chips winsOff winsOn lostWins");
for(const id of ["all",...new Set(h.map(r=>r.id))]){
  const g=h.filter(r=>id==="all"||r.id===id);
  for(const m of [8,16,24]){
    const a=g.filter(r=>r[m].line!==r[0].line);
    console.log(id,m,...stats(a.map(r=>r[m].n-r[0].n)),g.filter(r=>r[0].p>=17).length,
      g.filter(r=>r[m].p>=17).length,g.filter(r=>r[0].p>=17&&r[m].p<17).length);
  }
}
