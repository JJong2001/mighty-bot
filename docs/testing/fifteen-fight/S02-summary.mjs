import fs from 'node:fs';
const dir=process.argv[2]??new URL('./s02-data/',import.meta.url);
const rel=(name)=>typeof dir==='string'?dir+'/'+name:new URL(name,dir);
function data(mode){
 let ls=fs.readFileSync(rel(mode+'.tsv'),'utf8').split(/\r?\n/).map(l=>l.split('\t'));
 let bs=ls.filter(a=>a[0]=='BOARD' && a.length===20);
 let frames=ls.filter(a=>a[0]=='JVIEW' && a.length===17);
 for (const cheap of ['false','true']){
  let b=bs.filter(a=>a[4]===cheap&&a[5]==='0');
  for(const mask of [...new Set(bs.filter(a=>a[4]===cheap).map(a=>a[5]))].filter(x=>x!=='0')){
   const pairs=b.map(a=>[a,bs.find(x=>x[2]===a[2]&&x[4]===cheap&&x[5]===mask)]).filter(x=>x[1]);
   const delta=pairs.map(([a,c])=>+c[mode==='friend'||mode==='opp'?16:14]-+a[mode==='friend'||mode==='opp'?16:14]);
   const mean=delta.reduce((a,b)=>a+b,0)/delta.length;
   const sd=Math.sqrt(delta.reduce((s,d)=>s+(d-mean)**2,0)/(delta.length-1||1));
   let actions=pairs.filter(([a,c])=>a[19]!==c[19]);
   let assist=pairs.flatMap(([a,c])=>{let p=frames.filter(f=>f[2]===a[2]&&f[3]===cheap&&f[4]==='0'),q=frames.filter(f=>f[2]===c[2]&&f[3]===cheap&&f[4]===mask);let z=p.find(f=>q.some(h=>h[7]===f[7]&&h[9]!==f[9]&&h[15]===f[15]&&h[16]===f[16]));return z?[{row:a[2],trick:z[8],before:z[9],after:q.find(h=>h[7]===z[7])[9],chips:[a[14],c[14]],roleChips:[a[16],c[16]]}]:[]});
   console.log(JSON.stringify({mode,cheap,mask,pairs:pairs.length,mean,pairedSE:sd/Math.sqrt(delta.length),changedBoards:actions.length,changedIdenticalActorStates:assist,expiry:pairs.map((_,i)=>i).reduce((v,i)=>[v[0]+(pairs[i][0][11]==='10'),v[1]+(pairs[i][1][11]==='10')],[0,0]),success:[pairs.filter(([a])=>a[18]==='true').length,pairs.filter(([,a])=>a[18]==='true').length]}));
  }
 }
}
for(const mode of ['seed','archive','fresh','friend','opp']){try{data(mode)}catch(e){if(e.code!=='ENOENT')throw e}}
