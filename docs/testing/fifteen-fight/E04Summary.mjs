// Summarize only complete aligned hand/arm pairs from E04Independent.
import fs from 'node:fs';
const a=fs.readFileSync(process.argv[2],'utf8').trim().split(/\r?\n/).map(r=>r.split('\t'));
const tags=['SHIPPED','E03','BURIAL','DEADLINE','E04'];
const avg=x=>x.length?x.reduce((s,v)=>s+v,0)/x.length:null;
const q=(x,p)=>x.length?x.slice().sort((a,b)=>a-b)[Math.ceil(p*x.length)-1]:null;
const field=(line,k)=>+((line.match(new RegExp(k+'=(\\d+)'))||[])[1]||0);
function stats(x){return {mean:avg(x),median:q(x,.5),p95:q(x,.95)};}
const completed=new Set(a.filter(r=>r[0]==='END').map(r=>r[1]));
for(const sample of ['All','Archive40','Fresh8']){
 const keep=k=>completed.has(k)&&(sample==='All'||(sample==='Archive40')===(+k<40));
 const ready=a.filter(r=>r[0]==='PLAN'&&keep(r[1]));
 const boards=a.filter(r=>r[0]==='BOARD'&&keep(r[1]));
 const trace=a.filter(r=>r[0]==='TRACE'&&keep(r[1]));
 const base=new Map(boards.filter(r=>r[3]==='E03').map(r=>[r[1]+':'+r[2],+r[5]]));
 const bplan=new Map(ready.filter(r=>r[2]==='E03').map(r=>[r[1],r.slice(3,-1).join('|')]));
 for(const arm of tags){
  const p=ready.filter(r=>r[2]===arm);
  if(!p.length)continue;
  const t=trace.filter(r=>r[2]===arm).map(r=>r[3]);
  const b=boards.filter(r=>r[3]===arm);
  const expectedKeys=new Set(base.keys());
  const paired=new Map();
  for(const r of b){
   const k=r[1]+':'+r[2];
   if(!expectedKeys.delete(k))throw Error('unexpected or duplicate paired draw '+k);
   let h=paired.get(r[1])||[];h.push(+r[5]-base.get(k));paired.set(r[1],h);
  }
  if(expectedKeys.size||paired.size!==p.length)throw Error('missing paired draws for '+arm);
  const per=[...paired.values()].map(avg), m=avg(per);
  const se=per.length>1?Math.sqrt(per.reduce((s,v)=>s+(v-m)**2,0)/(per.length*(per.length-1))):null;
  const memo=t.filter(s=>s.startsWith('E03 memo '));
  const sh=t.filter(s=>s.startsWith('E02 screen pairs='));
  const verified=t.filter(s=>s.startsWith('E02 selected pairs='));
  const traceRisk=t.filter(s=>s.startsWith('E04 risk result='));
  const screensWithUpside=sh.filter(s=>{
    const means=[...s.matchAll(/score=\[([^\]]+)\]/g)].map(m=>avg(m[1].split(',').map(Number)));
    return means.slice(1).some(v=>v>means[0]);
  }).length;
  console.log(JSON.stringify({sample,arm,hands:p.length,changed:p.filter(r=>r.slice(3,-1).join('|')!==bplan.get(r[1])).length,
    wallMs:stats(p.map(r=>+r.at(-1)/1e6)),
    generateAndRankMs:stats(t.filter(s=>s.startsWith('E03 generationNs=')).map(s=>field(s,'generationNs')/1e6)),
    legacyMs:stats(memo.map(s=>field(s,'legacyNs')/1e6)),riskMs:stats(memo.map(s=>field(s,'riskNs')/1e6)),
    auditedTrialMs:stats(memo.map(s=>field(s,'trialPlayNs')/1e6)),trialExecuted:memo.reduce((n,s)=>n+field(s,'executed'),0),
    reused:memo.reduce((n,s)=>n+field(s,'replayHits'),0),
    legacyPairs:memo.reduce((n,s)=>n+field(s,'legacyPairs'),0),
    riskPairs:memo.reduce((n,s)=>n+field(s,'riskPairs'),0),
    riskAccepted:traceRisk.filter(s=>s.includes('result=accepted')).length,
    riskRejected:traceRisk.filter(s=>!s.includes('result=accepted')).length,
    riskNofinish:memo.reduce((n,s)=>n+field(s,'e04RiskTimeouts'),0),
    proofMemoHits:memo.reduce((n,s)=>n+field(s,'e04RiskProofHits'),0),
    protectedPairs:t.filter(s=>s.startsWith('E04 burialPair=[PreparationPlan')).length,
    screenStarted:t.filter(s=>s.startsWith('E03 screen source=')).length,
    screenCompleted:sh.length, screensWithUpside,
    finished:verified.length, accepted:verified.filter(s=>s.split(' chosen=')[1]?.includes('exactFriend=true')).length,
    timeout:t.filter(s=>s.startsWith('E02 timeout ')).length,notReached:t.filter(s=>s.includes('timeout stage=before-screen')).length,
    confirmTimedOut:t.filter(s=>s.includes('timeout stage=confirm ')).length,
    b:b.length,ev:avg(b.map(r=>+r[5])),made:b.filter(r=>r[7]==='true').length,
    backruns:b.filter(r=>+p.find(z=>z[1]===r[1])[3].split(':')[0]-+r[4]>=10).length,
    deltaVsE03:m,pairedSE:se}));
 }
}