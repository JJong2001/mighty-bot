import fs from 'node:fs';
const [dir,...files]=process.argv.slice(2);
const arms=[0,1,2,3,4,12,7,15];
const mean=a=>a.reduce((s,x)=>s+x,0)/a.length;
const pct=(a,p)=>{a=[...a].sort((x,y)=>x-y);return p===.5&&a.length%2===0?(a[(a.length>>1)-1]+a[a.length>>1])/2:a[Math.ceil(a.length*p)-1];};
const ci=a=>{const n=a.length,m=mean(a),t=[0,12.706,4.303,3.182,2.776,2.571,2.447,2.365,2.306,2.262,2.228,2.201][n-1]??2.05;
 const se=n>1?Math.sqrt(a.reduce((s,v)=>s+(v-m)**2,0)/(n*(n-1))):null;return [m,se===null?null:m-t*se,se===null?null:m+t*se];};
const prepared={};
for(const file of files){
 const raw=fs.readFileSync(dir+'/'+file+'.tsv','utf8').split(/\r?\n/).map(l=>l.split('\t'));
 const [,mode,group]=raw[0];
 const ends=new Set(raw.filter(r=>r[0]==='END').map(r=>r[3]));
 const base=new Map(raw.filter(r=>r[0]==='BOARD'&&r[5]==='0'&&ends.has(r[3])).map(r=>[[r[3],r[4]].join('/'),r]));
 const bp=new Map(raw.filter(r=>r[0]==='PLAN'&&r[4]==='0'&&ends.has(r[3])).map(r=>[r[3],r[6]]));
 (prepared[group]??={})[mode]=Object.fromEntries(raw.filter(r=>r[0]==='PLAN'&&ends.has(r[3])).map(r=>[r[3]+'/'+r[4],r[6]]));
 for(const arm of arms){
  const all=raw.filter(r=>r[0]==='BOARD'&&r[5]===String(arm)&&ends.has(r[3]));
  const plans=raw.filter(r=>r[0]==='PLAN'&&r[4]===String(arm)&&ends.has(r[3]));
  if(!plans.length)continue;
  const byHand={};
  const diffs=all.map(r=>{const b=base.get([r[3],r[4]].join('/'));const d=b?+r[6]-+b[6]:NaN;(byHand[r[3]]??=[]).push(d);return d;});
  const t=raw.filter(r=>r[0]==='TRACE'&&r[4]===String(arm)&&ends.has(r[3])).map(r=>r[5]);
  const n=(p)=>t.filter(x=>p.test(x)).length;
  const ms=plans.map(r=>+r[7]/1e6);
  console.log(JSON.stringify({file,mode,group,arm,hands:plans.length,boards:all.length,
    mean:mean(all.map(r=>+r[6])),nominal:mean(all.map(r=>+r[7])),
    makes:all.filter(r=>r[9]==='true').length,backruns:all.filter(r=>r[10]==='true').length,
    delta:ci(Object.values(byHand).map(mean)),wins:diffs.filter(x=>x>0).length,losses:diffs.filter(x=>x<0).length,
    changed:plans.filter(r=>r[6]!==bp.get(r[3])).map(r=>r[3]),
    median: pct(ms,.5),p95:pct(ms,.95),max:Math.max(...ms),
    shortlist:n(/^E02 shortlisted/),admitted:n(/^E02 admitted/),screen:n(/^E02 screen pairs/),finalized:n(/^E02 selected/),
    timeoutBefore:n(/^E02 timeout stage=before-screen/),timeoutScreen:n(/^E02 timeout stage=screen/),timeoutConfirm:n(/^E02 timeout stage=confirm/),
    d06Eligible:n(/^D06 candidates=[1-9]/),d06Accepted:n(/^D06 confirmed challenger/),
    d06Timeout:n(/^D06 .*(?:incomplete|exceeded)/),burial:n(/^E04 burialPair=\[(?!\])/),
    riskCompleted:n(/^E04 risk result=/),riskPositive:n(/^E04 risk result=accepted/),
    invalid:n(/^E02 illegal route/)}));
 }
}
for(const [group,modes] of Object.entries(prepared))if(modes.fixed&&modes.timed){
 const cross=Object.entries(modes.timed).filter(([k])=>modes.fixed[k]!==undefined);
 const different=cross.filter(([k,v])=>modes.fixed[k]!==v).map(([k,v])=>({key:k,timed:v,fixed:modes.fixed[k]}));
 console.log(JSON.stringify({group,crossClock:cross.length,different}));
}
