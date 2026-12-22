const fs=require("fs");
function parse(path){const out=new Map(),hands=new Map();for(const line of fs.readFileSync(path,"utf8").split(/\r?\n/)){const x=line.split("\t");if(x[0]==="HAND")hands.set(x[1],{id:x[1],len:+x[4],kept:x[9],trump:x[2]});if(x[0]==="RESULT")out.set([x[1],x[2],x[3],x[4]].join("|"),{...hands.get(x[1]),bid:+x[3],arm:x[4],chips:+x[6],points:+x[7],win:x[8]==="true",back:x[9]==="true"});}return out;}
const q=parse(process.argv[2]),l=parse(process.argv[3]);
const rows=[];for(const [k,a] of l){const b=q.get(k);if(b)rows.push({...a,q:b.chips,qw:b.win,qp:b.points});}
const mean=x=>x.reduce((a,b)=>a+b,0)/x.length;
for(const bid of [15,16])for(const arm of ['FIRST','JOKER','ACE']){const r=rows.filter(x=>x.bid===bid&&x.arm===arm);if(!r.length)continue;console.log(JSON.stringify({bid,arm,n:r.length,quick:mean(r.map(x=>x.q)),live:mean(r.map(x=>x.chips)),sameSettlement:r.filter(x=>x.q===x.chips).length,quickWin:r.filter(x=>x.qw).length,liveWin:r.filter(x=>x.win).length}));}
for(const bid of [15,16])for(const len of [4,5,6,7]){const r=rows.filter(x=>x.bid===bid&&x.len===len);if(r.length)console.log(JSON.stringify({bid,len,n:r.length/3,F:mean(r.filter(x=>x.arm==='FIRST').map(x=>x.chips)),J:mean(r.filter(x=>x.arm==='JOKER').map(x=>x.chips)),A:mean(r.filter(x=>x.arm==='ACE').map(x=>x.chips))}));}
