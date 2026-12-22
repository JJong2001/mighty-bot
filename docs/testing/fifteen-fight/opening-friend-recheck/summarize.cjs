const fs=require("fs");
function read(path,tag){
 const hands=new Map(), rows=[];
 for(const line of fs.readFileSync(path,"utf8").split(/\r?\n/)){
 const v=line.split("\t");
 if(v[0]==="HAND")hands.set(v[1],{id:tag+v[1],trump:v[2],mighty:v[3]==="true",len:+v[4],rank:+v[5],initial:v[6],kitty:v[7],buried:v[8],kept:v[9],lead:v[10],ace:v[11]});
 if(v[0]==="RESULT"){
 const h=hands.get(v[1]);if(!h)throw Error("missing hand");
 rows.push({...h,seed:+v[2],bid:+v[3],arm:v[4],chips:+v[6],points:+v[7],win:v[8]==="true",back:v[9]==="true",first:+v[10],friend:+v[11],kind:v[12],aceFirst:v[13]==="true",kingWin:+v[14],jk:+v[15],ms:+v[16],rec:+v[17],allyStarts:+v[18],returnTrump:+v[19],friendJoker:v[20]==="true",friendWins:+v[21],firstFriend:v[22]==="true",friendMighty:v[23]==="true",friendTrumps:+v[24]});
 }
 } return rows;
}
const mean=a=>a.reduce((x,y)=>x+y,0)/a.length;
const pct=(a,f)=>+(100*mean(a.map(x=>+f(x)))).toFixed(1);
const fmt=x=>+x.toFixed(2);
function armStats(rows){
 return {n:rows.length,ev:fmt(mean(rows.map(r=>r.chips))),points:fmt(mean(rows.map(r=>r.points))),win:pct(rows,r=>r.win),back:rows.filter(r=>r.back).length,firstFriend:pct(rows,r=>r.firstFriend),firstRuff:pct(rows,r=>r.kind==="RUFF"),firstMighty:pct(rows,r=>r.kind==="MIGHTY"),aceFirst:pct(rows,r=>r.aceFirst),kingWin:pct(rows,r=>r.kingWin>0),returnTrump:pct(rows,r=>r.returnTrump),rec3:pct(rows,r=>r.rec>0&&r.rec<=3),friendJoker:pct(rows,r=>r.friendJoker),friendWins:fmt(mean(rows.map(r=>r.friendWins))),avgJokerTrick:fmt(mean(rows.map(r=>r.jk))),avgMightyTrick:fmt(mean(rows.map(r=>r.ms)))};
}
function paired(rows,compare){
 const groups=new Map();
 for(const row of rows){
 const key=row.id+"|"+row.seed+"|"+row.bid;
 if(!groups.has(key))groups.set(key,{});groups.get(key)[row.arm]=row;
 }
 const diffs=[];const by=new Map();
 for(const g of groups.values()){
 if(!g.FIRST||!g[compare])continue;
 const d=g.FIRST.chips-g[compare].chips;diffs.push(d);if(!by.has(g.FIRST.id))by.set(g.FIRST.id,[]);by.get(g.FIRST.id).push(d);
 }
 const hh=[...by.values()].map(mean);let state=1234;const rand=()=>{state=(Math.imul(1664525,state)+1013904223)>>>0;return state/4294967296};
 const boot=[];for(let i=0;i<10000;i++){let s=0;for(let j=0;j<hh.length;j++)s+=hh[Math.floor(rand()*hh.length)];boot.push(s/hh.length);}boot.sort((a,b)=>a-b);
 return {n:diffs.length,hands:hh.length,delta:fmt(mean(diffs)),ci:[fmt(boot[250]),fmt(boot[9750])],w:diffs.filter(x=>x>0).length,t:diffs.filter(x=>x===0).length,l:diffs.filter(x=>x<0).length,handW:hh.filter(x=>x>0).length,handT:hh.filter(x=>x===0).length,handL:hh.filter(x=>x<0).length};
}
function report(rows,title){
 for(const bid of [15,16]){
 let r=rows.filter(x=>x.bid===bid);
 if(!r.length)continue;
 let summary={title,bid,arms:Object.fromEntries(["FIRST","JOKER","ACE"].map(a=>[a,armStats(r.filter(x=>x.arm===a))])),pairedJ:paired(r,"JOKER"),pairedA:paired(r,"ACE")};
 console.log(JSON.stringify(summary));
 for(const length of [4,5,6,7]){
 const rr=r.filter(x=>x.len===length); if(rr.length)console.log(JSON.stringify({title,bid,length,arms:Object.fromEntries(["FIRST","JOKER","ACE"].map(a=>[a,armStats(rr.filter(x=>x.arm===a))])),pairedJ:paired(rr,"JOKER"),pairedA:paired(rr,"ACE")}));
 }
 }
}
const original=read(process.argv[2],"old");
report(original.filter(x=>x.mighty),"original-own-mighty");
if(process.argv[3]&&fs.existsSync(process.argv[3])) {
 const newer=read(process.argv[3],"fresh");
 report(newer,"fresh-mighty");
 report(original.filter(x=>x.mighty).concat(newer),"combined-mighty");
}
if(process.argv[4]&&fs.existsSync(process.argv[4]))report(read(process.argv[4],"live"),"live-mighty");
