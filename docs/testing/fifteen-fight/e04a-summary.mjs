// Run from project root: node docs/testing/fifteen-fight/e04a-summary.mjs replay.tsv [archive.tsv]
import { readFileSync } from 'node:fs';
const [,,p,archive]=process.argv;
const read=(p)=>{const [header,...rows]=readFileSync(p,'utf8').replace(/^\uFEFF/,'').trimEnd().split(/\r?\n/).map(l=>l.split('\t'));
return rows.map(r=>Object.fromEntries(header.map((k,i)=>[k,r[i]])));};
const mean=(xs)=>xs.length?xs.reduce((a,b)=>a+b,0)/xs.length:null;
const count=(rows,p)=>rows.filter(p).length;
const freq=(xs)=>{const x={};for(const a of xs)x[a]=(x[a]??0)+1;return x};
const any=(r,k)=>r[k]==='true';
const numeric=(rows,k)=>rows.map(r=>Number(r[k]));
const arms=['bury-HK','keep-HK'];
const stats=(rows)=>{
 const recovered=rows.filter(r=>r.recover_trick>0);
 return {n:rows.length,actual:mean(numeric(rows,'actual')),nominal:mean(numeric(rows,'nominal')),points:mean(numeric(rows,'points')),
 made:count(rows,r=>any(r,'made')),backrun:count(rows,r=>any(r,'backrun')),worst:Math.min(...numeric(rows,'actual')),
 fail_actual:mean(numeric(rows.filter(r=>!any(r,'made')),'actual')),
 full_prefix:count(rows,r=>r.forced=== '2'),entry:count(rows,r=>r.entry_win_trick>0),entry2:count(rows,r=>r.entry_win_trick==='2'),
 recovery:recovered.length,direct_return:count(rows,r=>any(r,'direct_friend_return')),recovery_delay:mean(recovered.map(r=>r.recover_trick-r.entry_win_trick)),
 recovery_cards:freq(recovered.map(r=>r.recover_card)),extra_friend_tricks:count(rows,r=>r.friend_tricks>=2),
 hk_won:count(rows,r=>any(r,'hk_won'))};
};
const delta=(pairs,k)=>{
 const d=pairs.map(([a,b])=>Number(b[k])-Number(a[k]));
 const m=mean(d), half=(d.length===128?1.9788:1.97)*Math.sqrt(d.reduce((sum,x)=>sum+(x-m)**2,0)/(d.length-1)/d.length);
 return {mean:m,ci95:[m-half,m+half],wtl:[count(d,v=>v>0),count(d,v=>v===0),count(d,v=>v<0)]};
};
const rows=read(p);
if(archive){
 const ref=new Map(read(archive).filter(r=>r.arm==='16NT-CA').map(r=>[r.board,r]));
 const common=rows.filter(r=>r.bank==='fixed128'&&r.arm==='keep-HK');
 const fields=['actual','nominal','points','made','trace'];
 console.log(JSON.stringify({archive_size:ref.size,rechecked:common.length,matched:Object.fromEntries(fields.map(k=>[k,count(common,r=>ref.get(r.board)?.[k]===r[k])]))}));
}
for(const bank of new Set(rows.map(r=>r.bank))){
 const x=rows.filter(r=>r.bank===bank); if(x.length%2)throw Error('Incomplete pair');
 const pairs=[];
 for(let i=0;i<x.length;i+=2){
 const [a,b]=x.slice(i,i+2);
 if(a.board!==b.board||a.hands!==b.hands||a.kitty!==b.kitty||a.arm!==arms[0]||b.arm!==arms[1])throw Error('Unpaired '+i);
 pairs.push([a,b]);
 }
 const ranked=pairs.map(([a,b])=>({board:a.board,pay:[Number(a.actual),Number(b.actual)],delta:Number(b.actual)-Number(a.actual),
 diff:a.trace.split(';').findIndex((t,j)=>t!==b.trace.split(';')[j])+1,recovery:[a.recover_card,b.recover_card],hk_won:b.hk_won})).sort((a,b)=>a.delta-b.delta);
 console.log(JSON.stringify({bank,arms:Object.fromEntries(arms.map((name,i)=>[name,stats(pairs.map(x=>x[i]))])),
 keep_minus_bury:Object.fromEntries(['actual','nominal','points'].map(k=>[k,delta(pairs,k)])),
 success_transitions:freq(pairs.map(([a,b])=>a.made+'→'+b.made)),
 hk_win_descriptive:Object.fromEntries(['true','false'].map(v=>{const d=pairs.filter(([a,b])=>b.hk_won===v).map(([a,b])=>b.actual-a.actual);return [v,{n:d.length,delta:mean(d)}]})),
 extremes:[ranked[0],ranked.at(-1)]}));
}
