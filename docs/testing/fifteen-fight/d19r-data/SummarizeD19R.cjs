// Research-only aggregation. Usage: node SummarizeD19R.cjs quick.log live.log > summary.json
const fs=require("fs");
const [q,l]=process.argv.slice(2);
const names=["row","group","hand","seed","level","ledger","friend","arm","live","holder","self","decl","made","back","eligible","actual","low","canWin","acePlayed","ruff","firstWinner","friendSeat","kingWin","mightyTurn","mightyTrump","returnTrump","friendJoker","friendTrumps","attack","ms","x","aheadRuff"];
function parse(file) {
 if(!fs.existsSync(file))return [];
 return fs.readFileSync(file,"utf8").split(/\r?\n/).filter(x=>x.startsWith("RESULT\t")).map(line=>{
  const parts=line.split("\t");if(parts.length!==names.length)throw new Error("field count "+parts.length+" / "+names.length);
  const row=Object.fromEntries(names.map((n,i)=>[n,parts[i]]));
  for(const k of ["hand","seed","level","holder","self","decl","firstWinner","friendSeat","kingWin","mightyTurn","friendTrumps","ms"])row[k]=Number(row[k]);
  for(const k of ["live","made","back","eligible","canWin","acePlayed","ruff","mightyTrump","returnTrump","friendJoker","attack","aheadRuff"])row[k]=row[k]==="true";
  row.x=JSON.parse(row.x);row.aceFriend=row.holder===row.friendSeat;
  return row;
 });
}
const avg=x=>x.length?x.reduce((a,b)=>a+b,0)/x.length:null;
const sum=x=>x.reduce((a,b)=>a+b,0);
const rnd=x=>x==null?null:Math.round(x*1000)/1000;
function ci(d){if(!d.length)return null;const m=avg(d);const v=d.length>1?Math.sqrt(sum(d.map(x=>(x-m)**2))/(d.length-1)/d.length):0;return [rnd(m-1.96*v),rnd(m+1.96*v)]}
function boot(groups){
 let state=8811;function rand(){state=(Math.imul(state,1664525)+1013904223)>>>0;return state/2**32;}
 if(!groups.length)return null;
 const samples=[];for(let i=0;i<4000;i++){const picked=[];for(let k=0;k<groups.length;k++)picked.push(groups[Math.floor(rand()*groups.length)]);samples.push(avg(picked));}
 samples.sort((a,b)=>a-b);return [rnd(samples[100]),rnd(samples[3900])];
}
const key=r=>[r.group,r.hand,r.seed,r.level,r.ledger].join(":");
function metric(rs) {
 return {n:rs.length,hands:new Set(rs.map(r=>r.hand)).size,self:rnd(avg(rs.map(r=>r.self))),decl:rnd(avg(rs.map(r=>r.decl))),
  make:rs.filter(r=>r.made).length,back:rs.filter(r=>r.back).length,aceFriend:rs.filter(r=>r.aceFriend).length,acePlayed:rs.filter(r=>r.acePlayed).length,
  firstRuff:rs.filter(r=>r.ruff).length,kingWin:rs.filter(r=>r.kingWin>0).length,mightyTrump:rs.filter(r=>r.mightyTrump).length,
  returnTrump:rs.filter(r=>r.returnTrump).length,friendJoker:rs.filter(r=>r.friendJoker).length,
  threePlusFriendTrumps:rs.filter(r=>r.friendTrumps>=3).length,highFriendTrump:rs.filter(r=>r.friendHighHonors>0).length,earlyMighty:rs.filter(r=>r.mightyTurn>0&&r.mightyTurn<=2).length,
  attack:rs.filter(r=>r.attack).length};
}
function compare(a,b,field){
 const bmap=new Map(b.map(r=>[key(r),r]));
 const pairs=a.filter(r=>bmap.has(key(r))).map(r=>({a:r,b:bmap.get(key(r)),d:r[field]-bmap.get(key(r))[field]}));
 const ds=pairs.map(p=>p.d), groups=new Map();for(const p of pairs){const h=p.a.group+":"+p.a.hand;if(!groups.has(h))groups.set(h,[]);groups.get(h).push(p.d)}
 const ms=[...groups.values()].map(avg);
 return {n:ds.length,hands:groups.size,delta:rnd(avg(ds)),ci:ci(ds),handMean:rnd(avg(ms)),clusterCI:boot(ms),positive:ds.filter(x=>x>0).length,negative:ds.filter(x=>x<0).length,tie:ds.filter(x=>x===0).length,
  worse:pairs.sort((x,y)=>x.d-y.d).slice(0,3).map(p=>[p.a.hand,p.a.seed,p.a[field],p.b[field],p.d]),
  better:pairs.sort((x,y)=>y.d-x.d).slice(0,3).map(p=>[p.a.hand,p.a.seed,p.a[field],p.b[field],p.d])};
}
const all=[...parse(q),...parse(l)];

const traces=new Map();
for(const file of [q,l]){
 if(!fs.existsSync(file))continue;
 const txt=fs.readFileSync(file,"utf8");
 const trumpMap=new Map();
 for(const line of txt.split(/\r?\n/)){
   const p=line.split("\t");
   if(p[0]==="HAND")trumpMap.set(p[1]+":"+p[2],({SPADE:"S",DIAMOND:"D",HEART:"H",CLUB:"C"})[p[3]]);
   if(p[0]!=="TRACE")continue;
   const id=[p[1],p[2],p[3],p[4],p[5],p[6],p[7],p[8]].join(":");
   const hands=new Map();
   for(const m of p[11].matchAll(/Seat\[index=(\d+)\]=\[([^\]]*)\]/g))hands.set(Number(m[1]),m[2].split(", "));
   traces.set(id,{trump:trumpMap.get(p[1]+":"+p[2]),hands});
 }
}
for(const row of all){
 const id=[row.group,row.hand,row.seed,row.level,row.ledger,row.friend,row.arm,row.live].join(":");
 const t=traces.get(id);
 row.friendHighHonors=t&&t.hands.get(row.friendSeat)?t.hands.get(row.friendSeat).filter(c=>c[0]===t.trump&&["Q","K","A"].includes(c.slice(1))).length:0;
}

const result={};
for(const mode of [false,true]){
 const type=mode?"LIVE":"QUICK";result[type]={};
 for(const group of ["REP","NEW"]){
  const r=all.filter(x=>x.live===mode&&x.group===group&&x.ledger==="EQ");
  if(!r.length)continue;
  const get=(friend,arm)=>r.filter(x=>x.friend===friend&&x.arm===arm);
  const a=get("FIRST","A"), low=get("FIRST","LOW"), auto=get("FIRST","AUTO"),win=get("FIRST","WIN"),ev=get("FIRST","EV"),jk=get("JOKER","AUTO"),named=get("ACE","AUTO"),atk=get("JOKER","ATTACK");
  const eligible=a.filter(x=>x.eligible),keys=new Set(eligible.map(key));const eligibleOf=rs=>rs.filter(x=>keys.has(key(x)));
  const eo=eligibleOf(low),ea=eligibleOf(auto),ee=eligibleOf(ev);
  const cond=(name,p)=>{const c=eligible.filter(p);return [name,compare(c,eo,"self")];};
  result[type][group]={
    all:{A:metric(a),LOW:metric(low),AUTO:metric(auto),WIN:metric(win),EV:metric(ev),JOKER:metric(jk),ACE:metric(named),ATTACK:metric(atk)},
    eligible:{A:metric(eligible),LOW:metric(eo),AUTO:metric(ea),EV:metric(ee),AminusLOW:compare(eligible,eo,"self"),AminusAUTO:compare(eligible,ea,"self"),EVminusAUTO:compare(ee,ea,"self")},
    declarer:{AminusLOW:compare(a,low,"decl"),WINminusAUTO:compare(win,auto,"decl"),LOWminusAUTO:compare(low,auto,"decl"),EVminusAUTO:compare(ev,auto,"decl"),AUTOminusJOKER:compare(auto,jk,"decl"),AUTOminusNAMED:compare(auto,named,"decl"),ATTACKminusJOKER:compare(atk,jk,"decl")},
    partitions:Object.fromEntries([
      cond("winning-now",x=>x.canWin),cond("not-winning-now",x=>!x.canWin),
      cond("ahead-ruff",x=>x.aheadRuff),cond("not-ahead-ruff",x=>!x.aheadRuff),
      cond("A-with-Joker",x=>x.x[5]===1),cond("A-without-Joker",x=>x.x[5]===0),
      cond("trumps-0/1",x=>x.x[3]<=1),cond("trumps-2/3",x=>x.x[3]>=2&&x.x[3]<=3),cond("trumps>=4",x=>x.x[3]>=4),
      cond("high-trump",x=>x.x[4]>0),cond("no-high-trump",x=>x.x[4]===0),
      cond("other-side-ace",x=>x.x[6]>0),cond("no-other-side-ace",x=>x.x[6]===0),
      ...[1,2,3,4].map(s=>cond("seat-"+s,x=>x.holder===s)),...[15,16,17].map(p=>cond("bid-"+p,x=>x.level===p))]),
    outcomes:{A_ruff_block:eligible.filter(x=>x.acePlayed&&!x.aceFriend&&x.ruff).length,A_no_friend:eligible.filter(x=>!x.aceFriend).length,
       low_friend:eo.filter(x=>x.aceFriend).length,low_opp_back:eo.filter(x=>!x.aceFriend&&x.back).length,low_opp_set:eo.filter(x=>!x.aceFriend&&!x.made).length,
       A_make_friend:eligible.filter(x=>x.aceFriend&&x.made).length,A_fail_friend:eligible.filter(x=>x.aceFriend&&!x.made).length,evA:ee.filter(x=>x.acePlayed).length}
  };
 }
}
result.balances={};
for(const ledger of ["EQ","H4","D4"]){
 const r=all.filter(x=>!x.live&&x.group==="NEW"&&x.ledger===ledger&&x.seed%1000===0&&x.friend==="FIRST");
 const a=r.filter(x=>x.arm==="A"&&x.eligible), l=r.filter(x=>x.arm==="LOW");
 result.balances[ledger]={A:metric(a),LOW:metric(l.filter(x=>new Set(a.map(key)).has(key(x)))),cmp:compare(a,l,"self")};
}
const train=[...new Map(all.filter(x=>x.group==="TRAIN").map(r=>[key(r)+":"+r.arm,r])).values()];
result.training={n:train.filter(x=>x.arm==="A").length,AminusLOW:compare(train.filter(x=>x.arm==="A"),train.filter(x=>x.arm==="LOW"),"self")};
result.parity={};for(const group of ["REP","NEW"]){const r=all.filter(x=>x.group===group&&x.ledger==="EQ");const q=r.filter(x=>!x.live),l=r.filter(x=>x.live);const byId=new Map(q.map(x=>[key(x)+":"+x.friend+":"+x.arm,x]));const p=l.filter(x=>byId.has(key(x)+":"+x.friend+":"+x.arm)).map(x=>[x,byId.get(key(x)+":"+x.friend+":"+x.arm)]);result.parity[group]={n:p.length,action:p.filter(([a,b])=>a.actual===b.actual).length,self:p.filter(([a,b])=>a.self===b.self).length,decl:p.filter(([a,b])=>a.decl===b.decl).length,make:p.filter(([a,b])=>a.made===b.made).length};}
console.log(JSON.stringify(result,null,2));