import {readFileSync} from 'node:fs';
const arms=['A','B','C'], mean=x=>x.length?x.reduce((a,b)=>a+b,0)/x.length:null;
const p95=x=>x.length?[...x].sort((a,b)=>a-b)[Math.ceil(.95*x.length)-1]:null;
function load(path) {
 const rows=[], hands=[], last=[];
 for(const line of readFileSync(path,'utf8').trim().split(/\r?\n/)){
  const f=line.split('\t');
  if(f[0]==='HAND') hands.push(f.slice(1));
  if(f[0]==='COMPLETE') last.push(f[1]);
  if(f[0]!=='BOARD')continue;
  const [_,seed,draw,bucket,trial,env,arm,attack,first,counter,role,award,before,contract,make,back,chip,ms,stop,own,kitty,auction,bury,friend,tricks]=f;
  rows.push({seed,draw,bucket,trial,env,arm,attack,first,counter,role,award,before,contract,make,back,chip:+chip,ms:+ms,stop,own,kitty,auction,bury,friend,tricks});
 }
 return {rows,hands,last};
}
function paired(rows) {
 const by=new Map();
 for(const r of rows){
  const key=[r.seed,r.draw,r.trial,r.env].join('/');
  const board=by.get(key)??{};
  if(board[r.arm])throw Error('Duplicate '+key+'/'+r.arm);
  board[r.arm]=r;by.set(key,board);
 }
 return {complete:[...by.values()].filter(r=>arms.every(a=>r[a])),unfinished:[...by.values()].filter(r=>!arms.every(a=>r[a])).length};
}
function freq(x){return Object.fromEntries([...new Set(x)].sort().map(k=>[k,x.filter(a=>a===k).length]));}
function interval(groups){
 if(groups.length<2)return null;
 let state=0x13170509;
 function draw(){state=(Math.imul(1664525,state)+1013904223)>>>0;return state/4294967296;}
 const vals=[];
 for(let i=0;i<5000;i++){
  let sum=0,n=0;
  for(const _ of groups){const g=groups[Math.floor(draw()*groups.length)];sum+=g.reduce((a,b)=>a+b,0);n+=g.length;}
  vals.push(sum/n);
 }
 vals.sort((a,b)=>a-b);
 return [vals[125],vals[4874]];
}
function margins(ci){
 if(!ci)return null;
 return Object.fromEntries([.5,1,2].map(m=>[m,ci[0]>=-m?(ci[1]<=m?'equivalent':'loss-bounded'):ci[1]<-m?'loss':'unresolved']));
}
function summary(boards){
 const output={n:boards.length,hands:new Set(boards.map(r=>r.A.seed)).size};
 for(const a of arms){
  const r=boards.map(x=>x[a]), d=new Map(), deltas=boards.map(x=>x[a].chip-x.A.chip);
  r.forEach((x,i)=>{const g=d.get(x.seed)??[];g.push(deltas[i]);d.set(x.seed,g);});
  const cluster=interval([...d.values()]), times=r.filter(x=>x.first!=='-');
  output[a]={chip:mean(r.map(x=>x.chip)),delta:mean(deltas),board95:interval(deltas.map(x=>[x])),
   hand95:cluster,handAverage:mean([...d.values()].map(mean)),margins:margins(cluster),
   first:freq(r.map(x=>x.first)),attack:r.filter(x=>x.attack==='true').length,
   counter:r.filter(x=>x.counter==='true').length,role:freq(r.map(x=>x.role)),
   makes:r.filter(x=>x.make==='true').length,back:r.filter(x=>x.back==='true').length,
   contract:Object.fromEntries([...new Set(r.map(x=>x.contract))].map(c=>{
    const rr=r.filter(x=>x.contract===c);return [c,[rr.length,rr.filter(x=>x.make==='true').length,rr.filter(x=>x.back==='true').length]];
   })),ms:mean(times.map(x=>x.ms)),p95:p95(times.map(x=>x.ms)),stop:freq(times.map(x=>x.stop)),
   handDelta:Object.fromEntries([...d].map(([k,v])=>[k,mean(v)]))};
 }
 return output;
}
const {rows,hands,last}=load(process.argv[2]);
const {complete,unfinished}=paired(rows);
const ownNatural=new Set(hands.filter(h=>h[3]==='15:NO_TRUMP').map(h=>h[0]));
const by={}; const distinct=new Set(rows.map(r=>r.trial+'/'+r.env));
for(const key of distinct){
 const [t,e]=key.split('/'), b=complete.filter(x=>x.A.trial===t&&x.A.env===e);
 const changed=b.filter(x=>x.A.first!==x.C.first);
 const ownNaturalBoards=b.filter(x=>ownNatural.has(x.A.seed));
 const natural=b.filter(x=>e[0]==='0'?x.A.attack==='true':complete.some(y=>y.A.seed===x.A.seed&&y.A.draw===x.A.draw&&y.A.trial===t&&y.A.env==='0'+e[1]&&y.A.attack==='true'));
 const baseKeys=new Set(natural.map(x=>x.A.seed+'/'+x.A.draw));
 const extra=b.filter(x=>x.A.attack==='true'&&!baseKeys.has(x.A.seed+'/'+x.A.draw));
 const competing=b.filter(x=>x.A.counter==='true'||x.C.counter==='true');
 by[key]=Object.fromEntries(Object.entries({all:b,changed,ownNatural:ownNaturalBoards,natural,extra,competing}).filter(([_,r])=>r.length).map(([k,r])=>[k,summary(r)]));
}
const forcedRows=complete.filter(x=>x.P&&x.N);
const forced=Object.fromEntries(['00','01'].map(e=>{
 const b=forcedRows.filter(x=>x.A.env===e).map(x=>({A:x.P,B:x.B,C:x.N}));
 return [e,b.length?summary(b):null];
}));
const diffs=complete.filter(x=>x.A.chip!==x.C.chip).sort((a,b)=>(a.C.chip-a.A.chip)-(b.C.chip-b.A.chip));
const unique=(input)=>[...new Map(input.map(x=>[x.A.seed+'/'+x.A.draw+'/'+(x.C.chip-x.A.chip),x]).reverse()).values()].reverse();
console.log(JSON.stringify({hands:hands.length,naturalOwn15NT:hands.filter(h=>h[3]==='15:NO_TRUMP').length,handTypes:freq(hands.map(h=>h[1])),last,unfinished,by,forced,
 losses:unique(diffs.filter(x=>x.C.chip<x.A.chip)).slice(0,5),
 gains:unique(diffs.filter(x=>x.C.chip>x.A.chip).reverse()).slice(0,5)},null,2));
