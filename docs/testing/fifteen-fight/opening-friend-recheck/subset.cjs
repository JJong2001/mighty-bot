const fs=require('fs');
const rows=[];for(const [tag,path] of [['old',process.argv[2]],['new',process.argv[3]]]){
 const hands=new Map();for(const line of fs.readFileSync(path,'utf8').split(/\r?\n/)){
 const x=line.split('\t');if(x[0]==='HAND')hands.set(x[1],{m:x[3]==='true',id:tag+x[1],len:+x[4],kept:x[9],lead:x[10],t:x[2],burial:x[8]});
 if(x[0]==='RESULT'&&hands.get(x[1]).m)rows.push({...hands.get(x[1]),seed:x[2],bid:+x[3],arm:x[4],chips:+x[6],points:+x[7],win:x[8]==='true',back:x[9]==='true',kind:x[12],ace:x[13]==='true',kw:+x[14],jf:x[20]==='true',rec:+x[17],tr:+x[19]});
 }}
const groups=new Map();for(const r of rows){let k=r.id+'|'+r.seed+'|'+r.bid;if(!groups.has(k))groups.set(k,{});groups.get(k)[r.arm]=r;}
const all=[...groups.values()].filter(g=>g.FIRST&&g.JOKER&&g.ACE);
const mean=x=>x.reduce((a,b)=>a+b,0)/x.length;
for(const b of [15,16])for(const [label,fn] of Object.entries({K4:g=>g.FIRST.lead.endsWith('4'),trumps5plus:g=>g.FIRST.len>=5,ruff:g=>g.FIRST.kind==='RUFF',side:g=>g.FIRST.kind==='SIDE',recruitsJoker:g=>g.FIRST.jf,noJokerFriend:g=>!g.FIRST.jf,aceUsed:g=>g.FIRST.ace,notAceUsed:g=>!g.FIRST.ace})){
 const s=all.filter(g=>g.FIRST.bid===b&&fn(g));console.log(JSON.stringify({b,label,n:s.length,F:mean(s.map(g=>g.FIRST.chips)),J:mean(s.map(g=>g.JOKER.chips)),A:mean(s.map(g=>g.ACE.chips)),delta:mean(s.map(g=>g.FIRST.chips-g.JOKER.chips)),kwF:mean(s.map(g=>+(g.FIRST.kw>0))),kwJ:mean(s.map(g=>+(g.JOKER.kw>0)))}));
}
for(const b of [15,16]){const hand=new Map();for(const g of all.filter(g=>g.FIRST.bid===b)){let id=g.FIRST.id;if(!hand.has(id))hand.set(id,[]);hand.get(id).push(g);} const hs=[...hand.values()].map(gs=>({id:gs[0].FIRST.id,kept:gs[0].FIRST.kept,t:gs[0].FIRST.t,l:gs[0].FIRST.lead,len:gs[0].FIRST.len,F:mean(gs.map(g=>g.FIRST.chips)),J:mean(gs.map(g=>g.JOKER.chips)),A:mean(gs.map(g=>g.ACE.chips)),d:mean(gs.map(g=>g.FIRST.chips-g.JOKER.chips))})).sort((a,b)=>a.d-b.d); console.log(JSON.stringify({b,worst:hs.slice(0,3),best:hs.slice(-3)}));}
