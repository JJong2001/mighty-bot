import fs from 'node:fs';
const rows=fs.readFileSync(process.argv[2],'utf8').trim().split(/\r?\n/).map(s=>s.split('\t'));
const result=[];
for(const q of ['false','true']){
 const base=new Map(rows.filter(r=>r[0]==='BASE'&&r[2]===q).map(r=>[r[1],r]));
 if(base.size!==32) throw new Error('Incomplete matched baseline: '+base.size);
 for(const [arm,label] of ['D15-R','D08-R2','D16','D15 legacy'].entries()){
  const armRows=rows.filter(r=>r[0]==='POLICY'&&r[2]===q&&+r[3]===arm);
  if(armRows.length!==base.size) throw new Error('Incomplete '+label);
  const hit=armRows.filter(r=>r[10]!=='-');
  const single=new Map(rows.filter(r=>r[0]==='FIRST_ONLY'&&r[2]===q&&+r[3]===arm).map(r=>[r[1],r]));
  const d=armRows.map(r=>+r[5]- +base.get(r[1])[5]);
  const n=d.length, mean=d.reduce((a,b)=>a+b,0)/n;
  const half=2.04*Math.sqrt(d.reduce((s,v)=>s+(v-mean)**2,0)/(n*(n-1)));
  result.push({path:q==='true'?'cheap':'live',label,n,hit:hit.length,chipChanged:d.filter(x=>x!==0).length,sum:mean*n,
    mean,ci:[mean-half,mean+half],baseMakes:[...base.values()].filter(r=>r[6]==='true').length,
    armMakes:armRows.filter(r=>r[6]==='true').length,baseBackruns:[...base.values()].filter(r=>r[7]==='true').length,
    armBackruns:armRows.filter(r=>r[7]==='true').length,
    hitDetails:hit.map(r=>[r[1],r[10],+base.get(r[1])[5],+r[5],+single.get(r[1])[5]]),
  });
 }
}
console.log(JSON.stringify(result,null,2));
