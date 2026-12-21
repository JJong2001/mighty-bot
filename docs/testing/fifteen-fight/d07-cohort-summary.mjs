import fs from 'node:fs';
const [base,...files]=process.argv.slice(2);
const read=name=>fs.readFileSync(base+'/'+name+'.tsv','utf8').split(/\r?\n/).map(x=>x.split('\t'));
const sum=a=>a.reduce((x,y)=>x+y,0),mean=a=>sum(a)/a.length;
const pct=(a,p)=>{a=[...a].sort((x,y)=>x-y);return p===.5&&a.length%2===0?(a[a.length/2-1]+a[a.length/2])/2:a[Math.ceil(a.length*p)-1]};
const bounds=a=>{const n=a.length,t=[0,12.706,4.303,3.182,2.776,2.571,2.447,2.365,2.306,2.262,2.228,2.201,2.179,2.160,2.145,2.131,2.120,2.110,2.101,2.093,2.086,2.080,2.074,2.069,2.064,2.060,2.056,2.052,2.048,2.045,2.042,2.040][n-1]??2.01,m=mean(a);
 const se=n>1?Math.sqrt(sum(a.map(v=>(v-m)**2))/(n*(n-1))):null;return [m,se===null?null:m-t*se,se===null?null:m+t*se];};
for(const file of files){
 const primary=read(file);
 const follow=file.startsWith('matrix-')?'final-'+file.slice(7):null;
 let rows=primary;
 if(follow&&fs.existsSync(base+'/'+follow+'.tsv')){
   const update=read(follow);
   const k=p=>p[0]==='BOARD'?[p[2],p[4],p[5]].join('/'):p[0]==='JVIEW'?[p[2],p[3],p[4]].join('/'):'-';
   const replaced=new Set(update.filter(p=>p[0]==='BOARD'&&p[7]==='-1').map(k));
   rows=primary.filter(p=>!replaced.has(k(p))).concat(update.filter(p=>replaced.has(k(p))));
 }
 for(const cheap of ['false','true']){
  const board=rows.filter(p=>p[0]==='BOARD'&&p[4]===cheap&&p[6]==='false'&&p[7]==='-1');
  const jv=rows.filter(p=>p[0]==='JVIEW'&&p[3]===cheap&&p[5]==='false');
  const a=new Map(board.filter(p=>p[5]==='0').map(p=>[p[2],p]));
  for(const mask of ['0','1','2','4','3','7']){
   const all=board.filter(p=>p[5]===mask&&a.has(p[2]));
   for(const role of ['all','declarer','friend','opposition']){
    const q=all.filter(p=>role==='all'||a.get(p[2])[9]===role);if(!q.length)continue;
    const f=jv.filter(p=>p[4]===mask&&q.some(b=>b[2]===p[2]));
    const dt=q.map(p=>[p[2],+p[16]-+a.get(p[2])[16],+p[14]-+a.get(p[2])[14]]);
    const changed=q.filter(p=>p[19]!==a.get(p[2])[19]).map(p=>{
     const b=a.get(p[2]);return [p[2],p[9],b[11],p[11],+b[14],+p[14],+b[16],+p[16]];
    });
    console.log(JSON.stringify({file,cheap:cheap==='true',mask:+mask,role,n:q.length,
       declarer:mean(q.map(p=>+p[14])),declarerNominal:mean(q.map(p=>+p[15])),
       actor:mean(q.map(p=>+p[16])),actorNominal:mean(q.map(p=>+p[17])),
       made:q.filter(p=>p[18]==='true').length,
       backruns:q.filter(p=>+p[13]<=+p[8].match(/points=(\d+)/)[1]-10).length,
       succeedFromFail:q.filter(p=>p[18]==='true'&&a.get(p[2])[18]==='false').length,
       failFromSucceed:q.filter(p=>p[18]==='false'&&a.get(p[2])[18]==='true').length,
       last:q.filter(p=>p[11]==='10').length,forced:q.filter(p=>f.some(v=>p[2]===v[2]&&p[11]===v[8]&&v[12]==='true')).length,
       meanTrick:mean(q.map(p=>+p[11])),jokerViews:f.length,
       meanJokerViewUs:mean(f.map(p=>+p[14]/1000)),medianJokerViewUs:pct(f.map(p=>+p[14]/1000),.5),p95JokerViewUs:pct(f.map(p=>+p[14]/1000),.95),
       actorDeltaCI:bounds(dt.map(x=>x[1])),declarerDeltaCI:bounds(dt.map(x=>x[2])),changed}));
   }
  }
 }
}
