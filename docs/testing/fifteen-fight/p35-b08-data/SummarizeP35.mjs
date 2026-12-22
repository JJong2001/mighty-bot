import fs from 'node:fs';
import path from 'node:path';
const dir=process.argv[2]||'outputs/p35b08';
const arms=['A','B','C','D','E'];
const sources=fs.readdirSync(dir).filter(x=>x.endsWith('.tsv')&&!x.includes('input')&&!x.includes('corrected'));
const groups=new Map(), auctions=new Map(), errs=[];
for(const src of sources){
 const b=fs.readFileSync(path.join(dir,src));let str=b.length>1&&b[0]===255&&b[1]===254?b.toString('utf16le'):b.toString('utf8');
 for(const line of str.replace(/^\uFEFF/,'').split(/\r?\n/)){
 const f=line.split('\t');
 if(f[0]==='ERROR')errs.push({src,line});
 if(f[0]==='AUCTION'){auctions.set([f[1],f[2],f[3],f[5],src].join('/'),{first:f[6],nanos:+f[7],stop:f[8],history:f[9]});continue}
 if(f[0]!=='PLAY'||f.length<26||!f[24].includes('StandardPlay')&&!f[24].includes('Joker'))continue;
 const r={group:f[1],seed:+f[2],alloc:+f[3],label:f[4],mode:f[5],arm:f[6],role:f[7],award:f[8],before:f[9],contract:f[10],points:+f[11],success:f[12]==='true',back:f[13]==='true',chips:+f[14],nanos:+f[15],s:+f[16],d:+f[17],reason:f[18],friend:f[19],own:f[20],kitty:f[21],auction:f[22],buried:f[23],history:f[24],hands:f[25],status:f.slice(26).join('\t'),src};
 r.bid=auctions.get([r.group,r.seed,r.alloc,r.arm,src].join('/'))||null;
 const key=r.group+'/'+r.mode;
 if(!groups.has(key))groups.set(key,new Map());
 const map=groups.get(key),k=r.seed+'/'+r.alloc;
 if(!map.has(k))map.set(k,{});
 map.get(k)[r.arm]=r;
 }
}
const mean=x=>x.length?x.reduce((s,v)=>s+v,0)/x.length:null;
const quant=(x,p)=>x.length?[...x].sort((a,b)=>a-b)[Math.max(0,Math.min(x.length-1,Math.ceil(p*x.length)-1))]:null;
const ci=x=>{if(x.length<2)return [null,null];let m=mean(x),sd=Math.sqrt(x.reduce((s,v)=>s+(v-m)**2,0)/(x.length-1)),d=1.96*sd/Math.sqrt(x.length);return [m-d,m+d]};
const stat=(rows)=>{const d=rows.filter(r=>r.role==='D'),solo=d.filter(r=>r.friend==='NONE'),sorted=rows.map(r=>r.chips).sort((a,b)=>a-b);
 return {n:rows.length,mean:mean(sorted),min:sorted[0],tail5:mean(sorted.slice(0,Math.max(1,Math.ceil(.05*sorted.length)))),roles:Object.fromEntries(['D','F','O'].map(x=>[x,rows.filter(r=>r.role===x).length])),ownMakes:d.filter(r=>r.success).length,ownBack:d.filter(r=>r.back).length,solo:solo.length,soloMakes:solo.filter(r=>r.success).length,soloBack:solo.filter(r=>r.back).length,prepMedianMs:quant(rows.map(r=>r.nanos/1e6),.5),prepP95Ms:quant(rows.map(r=>r.nanos/1e6),.95),sGenerated:d.filter(r=>r.s>0).length,dGenerated:d.filter(r=>r.d>0).length,newReason:d.filter(r=>/FRIEND_RECOVERY|NAMED_ACE/.test(r.reason)).length,warning:d.filter(r=>/timeout|NO_COMPLETED_SAMPLE|INSUFFICIENT/i.test(r.status)).length,bidTimeout:rows.filter(r=>r.bid?.stop==='HARD_LIMIT').length,first:rows.reduce((x,r)=>(x[r.bid?.first||'-']=(x[r.bid?.first||'-']||0)+1,x),{})}}
const out={errors:errs,groups:{}}, extreme=[];
for(const [k,map] of groups){const complete=[...map.values()].filter(r=>arms.every(a=>r[a]));
 const gs={n:complete.length,hands:new Set(complete.map(r=>r.A.seed)).size,incomplete:map.size-complete.length,arms:{},pair:{}};
 for(const arm of arms){gs.arms[arm]=stat(complete.map(b=>b[arm]));if(arm==='A')continue;
 const baseline=arm==='E'?'D':'A',diffs=complete.map(b=>({a:b[baseline],b:b[arm],d:b[arm].chips-b[baseline].chips}));
 const byHand=new Map();for(const r of diffs){const h=r.a.seed;if(!byHand.has(h))byHand.set(h,[]);byHand.get(h).push(r.d);}
 const clusters=[...byHand.values()].map(mean);
 const changed=diffs.filter(x=>x.a.role!==x.b.role||x.a.award!==x.b.award||x.a.contract!==x.b.contract||x.a.friend!==x.b.friend||x.a.buried!==x.b.buried||x.a.history.split(';')[0]?.split(',')[0]!==x.b.history.split(';')[0]?.split(',')[0]||x.a.auction!==x.b.auction);
 const sameSolo=diffs.filter(x=>x.a.role==='D'&&x.a.friend==='NONE');
 gs.pair[arm]={baseline,delta:mean(diffs.map(x=>x.d)),clusterMean:mean(clusters),clusterCI:ci(clusters),boardCI:ci(diffs.map(x=>x.d)),changed:changed.length,changedDelta:mean(changed.map(x=>x.d)),firstChanged:diffs.filter(x=>x.a.bid?.first!==x.b.bid?.first).length,retainedBaselineSolo:sameSolo.filter(x=>x.b.role==='D'&&x.b.friend==='NONE').length,baselineSolo:sameSolo.length,
 sameBidChangedPrep:diffs.filter(x=>x.a.auction===x.b.auction&&(x.a.buried!==x.b.buried||x.a.friend!==x.b.friend||x.a.contract!==x.b.contract)).length};
 for(const direction of [1,-1]){
 for(const x of diffs.filter(z=>direction*z.d>0).sort((p,q)=>direction*(q.d-p.d)).slice(0,5))extreme.push({k,arm,direction,...x});
 }
 }
 out.groups[k]=gs;
}
fs.writeFileSync(path.join(dir,'summary.json'),JSON.stringify(out,null,2));
fs.writeFileSync(path.join(dir,'extremes.json'),JSON.stringify(extreme,null,2));
let doc='# Phase 3.5 paired cases (review before interpreting)\n';
for(const x of extreme){doc+='\n## '+x.k+' '+x.arm+' '+(x.direction>0?'gain':'loss')+' '+x.a.seed+'/'+x.a.alloc+' delta '+x.d+'\n- original 10: '+x.a.own+'; kitty: '+x.a.kitty+'\n- baseline '+x.a.role+' '+x.a.chips+'; '+x.a.contract+'; '+x.a.friend+'; bury '+x.a.buried+'\n- candidate '+x.b.role+' '+x.b.chips+'; '+x.b.contract+'; '+x.b.friend+'; bury '+x.b.buried+'\n- first divergence: '+(x.a.auction!==x.b.auction?'auction':x.a.contract!==x.b.contract||x.a.buried!==x.b.buried||x.a.friend!==x.b.friend?'preparation':'play (or timing)')+'\n- baseline bids '+x.a.auction+'\n- candidate bids '+x.b.auction+'\n- baseline full history '+x.a.history+'\n- candidate full history '+x.b.history+'\n';}
fs.writeFileSync(path.join(dir,'review.md'),doc);
console.log(JSON.stringify(out,null,2));