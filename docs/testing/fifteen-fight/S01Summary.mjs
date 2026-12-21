import {readFileSync} from 'node:fs';
const [,,...paths]=process.argv;
const mean=x=>x.reduce((a,b)=>a+b,0)/x.length;
function delta(ds){let m=mean(ds);let se=ds.length>1?Math.sqrt(ds.reduce((a,b)=>a+(b-m)**2,0)/(ds.length-1)/ds.length):0;let df=ds.length-1;let t=({1:12.706,2:4.303,3:3.182,4:2.776,5:2.571,6:2.447,7:2.365,8:2.306,9:2.262,10:2.228,11:2.201,12:2.179,13:2.160,14:2.145,15:2.131,16:2.120,17:2.110,18:2.101,19:2.093,20:2.086,21:2.080,22:2.074,23:2.069,24:2.064,25:2.060,26:2.056,27:2.052,28:2.048,29:2.045,30:2.042})[df]??(1.959964+2.3723/df+2.8225/df**2);return [m,df?m-t*se:null,df?m+t*se:null,ds.filter(x=>x>0).length,ds.filter(x=>x===0).length,ds.filter(x=>x<0).length]}
for(const p of paths){
 const groups={};const rows=readFileSync(p,'utf8').split(/\r?\n/).filter(l=>l.startsWith('BOARD\t')).map(l=>l.split('\t'));
 for(const r of rows){const k=r[1]+':'+(r[3]==20?'full':'ordinary'); (groups[k]??={})[r[2]]??=[]; groups[k][r[2]][r[5]]=r;}
 for(const [group,m] of Object.entries(groups)){
  const boards=Object.values(m).filter(b=>b.length===5&&b.every(x=>x));
  if(!boards.length) continue;
  for(const [arm,base] of [[1,0],[2,0],[3,4]]){
   const ps=boards.map(b=>[b[arm],b[base]]);
   const dr=i=>delta(ps.map(([a,b])=>+a[i]-+b[i]));
   const shift=ps.filter(([a,b])=>a[12]!==b[12]).map(([a,b])=>b[12]+'→'+a[12]);
   const adopted=ps.filter(([a])=>+a[14]>=0);
   console.log(JSON.stringify({group,arm,base,n:ps.length,target:dr(7),declarer:dr(8),friend:dr(9),
    oppAverage:dr(10),pts:dr(11),made:[ps.filter(([a])=>a[12]==='true').length, ps.filter(([,b])=>b[12]==='true').length],
    backrun:[ps.filter(([a])=>a[13]==='true').length, ps.filter(([,b])=>b[13]==='true').length],
    changed:adopted.length,guardFrames:ps.reduce((n,[a])=>n+ +a[15],0),flip:shift,
    conditionalTarget:adopted.length?delta(adopted.map(([a,b])=>+a[7]-+b[7])):null}));
  }
 }
}
