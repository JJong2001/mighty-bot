import {execFileSync} from 'node:child_process';
import {existsSync,readFileSync,writeFileSync,mkdirSync} from 'node:fs';
import {basename,join} from 'node:path';
import {fileURLToPath} from 'node:url';
import {gzipSync} from 'node:zlib';
const [input,out]=process.argv.slice(2);
const summarizer=fileURLToPath(new URL('./B08R2IndependentSummary.mjs',import.meta.url));
const files=['independent-final.tsv','natural.tsv','cases-final.tsv','full-single.tsv','full-sentinel.tsv','friend-sensitivity.tsv','before.tsv','pilot-autonomous.tsv','actions.tsv'];
const summary=new Map();
const f=x=>x==null?'—':x.toFixed(2);
const ci=x=>x?.map(f).join(', ')??'—';
const count=(p,k)=>p[k]??0;
mkdirSync(out,{recursive:true});
const sections=[];
for(const name of files){
 const path=join(input,name);
 if(!existsSync(path))continue;
 const content=readFileSync(path);
 if(!content.length)continue;
 writeFileSync(join(out,name+'.gz'),gzipSync(content,{level:9}));
 if(!['independent-final.tsv','natural.tsv','full-single.tsv'].includes(name))continue;
 let x=JSON.parse(execFileSync(process.execPath,[summarizer,path],{encoding:'utf8'}));
 summary.set(name,x);
 writeFileSync(join(out,basename(name,'.tsv')+'.json'),JSON.stringify(x,null,2)+'\n');
 sections.push('## '+name,'');
 sections.push(x.last.length?`완료: ${x.hands}손패, 자연 15노 ${x.naturalOwn15NT}. 미완성 짝 ${x.unfinished}.`:`중간 산출물: 발견 ${x.hands}손패. 완료 마커 없음. 미완성 짝 ${x.unfinished}.`,'');
 sections.push('| 실험·환경 | 집단 | 배분 / 손패 | 공격 / 변경 | 현재 | B08-R | B08-R2 | R2−현재 | 손패 군집 95% | 0.5 / 1 / 2칩 |',
 '|---|---|---:|---:|---:|---:|---:|---:|---|---|');
 for(const [k,data] of Object.entries(x.by))for(const [slice,y] of Object.entries(data)){
   const r=y.C;
   sections.push(`| ${k} | ${slice} | ${y.n} / ${y.hands} | ${y.A.attack} / ${data.changed?.n??0} | ${f(y.A.chip)} | ${f(y.B.chip)} | ${f(r.chip)} | ${f(r.delta)} | [${ci(r.hand95)}] | ${r.margins?[0.5,1,2].map(m=>r.margins[m]).join(' / '):'—'} |`);
 }
 sections.push('','환경은 최초/후속 순서로 0=기존, 1=공격적. changed=첫 응수 변경. natural=기존 상대의 16기루 진입. extra=확대 정책에 추가된 16기루. competing=기존 또는 실험 정책에서 17 이상 재경쟁. 군집 신뢰구간은 최초 손패를 통째로 재추출하고, 배분 단위 구간 및 손패별 평균은 JSON에 제공한다. loss-bounded=손실 한계 통과, equivalent=양쪽 차이 한계 통과, loss=한계보다 유의하게 악화, unresolved=미확정. 작은 군집의 폭이 0인 값은 근거 부족으로 취급한다.','');
 sections.push('| 환경 | 정책 | 첫 응수 없음 / 패스 / 16노 / 17기루 | D/F/O | 상대 재경쟁 | 성공 / 백런 | 응수 평균 / P95 ms | 제한 상태 |',
 '|---|---|---|---|---:|---:|---:|---|');
 for(const [k,data] of Object.entries(x.by)) for(const arm of ['A','B','C']){
  const y=data.all[arm], n=y.first;
  const seventeen=Object.entries(n).filter(([b])=>b.startsWith('17:')&&b!=='17:NO_TRUMP').reduce((a,[,n])=>a+n,0);
  sections.push(`| ${k} | ${arm} | ${count(n,'-')} / ${count(n,'PASS')} / ${count(n,'16:NO_TRUMP')} / ${seventeen} | ${count(y.role,'D')}/${count(y.role,'F')}/${count(y.role,'O')} | ${y.counter} | ${y.makes}/${y.back} | ${f(y.ms)}/${f(y.p95)} | ${JSON.stringify(y.stop)} |`);
 }
 sections.push('','다른 첫 응수 및 최종 공약별 성공/백런은 JSON 원표에 포함. 전체 좌석 40칩에서 대상 좌석의 즉시 실칩 기준. 동일 결정의 시간 기록은 여러 대응 배분에 재사용될 수 있다.','');
 if(Object.values(x.forced).some(Boolean)){
  sections.push('16기루 공개 이후 최초 행동만 강제한 진단(그 뒤 정상 경쟁):','');
  for(const [k,y] of Object.entries(x.forced))if(y)
   sections.push(`- ${k}: ${y.n}배분/${y.hands}손패, 패스 ${f(y.A.chip)} vs 16노 ${f(y.C.chip)}, 차이 ${f(y.C.delta)}, 군집 95% [${ci(y.C.hand95)}].`);
  sections.push('');
 }
}
const all=summary.get('independent-final.tsv');
const natural=summary.get('natural.tsv');
const extremes=(key,order)=>{
 const xs=[...(all?.[key]??[]),...(natural?.[key]??[])];
 xs.sort((a,b)=>order*((a.C.chip-a.A.chip)-(b.C.chip-b.A.chip)));
 const seen=new Set();
 return xs.filter(x=>{if(seen.has(x.A.seed))return false;seen.add(x.A.seed);return true;}).slice(0,5);
};
const cases=join(input,'cases-final.tsv');
if(existsSync(cases)){
 sections.push('## A~P 실제 후속 경로','',
 '| ID | 시드 | 정책 | 첫 응수 | 상대 17+ | 낙찰 → 바닥 전 → 최종 | 대상 실칩 |','|---|---:|---|---|---|---|---:|');
 for(const line of readFileSync(cases,'utf8').trim().split(/\r?\n/)){
  const r=line.split('\t');if(r[0]!=='BOARD')continue;
  sections.push(`| ${r[3]} | ${r[1]} | ${r[6]} | ${r[8]} | ${r[9]} | ${r[11]} → ${r[12]} → ${r[13]} | ${r[16]} |`);
 }
 sections.push('');
}
for(const name of ['full-sentinel.tsv','friend-sensitivity.tsv']){
 const path=join(input,name);
 if(!existsSync(path))continue;
 sections.push('## '+name,'');
 for(const line of readFileSync(path,'utf8').trim().split(/\r?\n/)){
  if(!line)continue;
  const q=line.split('\t');
  if(q[0]==='BOARD')sections.push(`- ${q[3]} ${q[6]}: ${q[8]}, ${q[13]}, ${q[23]}, ${q[16]}칩; ${q[21]}.`);
  if(q[0]==='FRIEND_SENSITIVITY')sections.push(`- ${q[2]}: ${q[3]}점, ${q[4]==='true'?'성공':'실패'}, ${q[5]}칩.`);
 }
 sections.push('');
}
if(all){
 sections.push('## 큰 손실과 이익의 실제 재생','');
 for(const [sign,examples] of [['손실',extremes('losses',1)],['이익',extremes('gains',-1)]])for(const x of examples){
  const d=x.C.chip-x.A.chip;
  sections.push(`### ${sign} ${d>0?'+':''}${d}칩: ${x.A.seed}/${x.A.draw}, ${x.A.trial}/${x.A.env}`,'',
   `내 10장: ${x.A.own}. 바닥: ${x.A.kitty}.`);
  const a=x.A.auction.split(','),c=x.C.auction.split(',');
  const idx=[...Array(Math.max(a.length,c.length)).keys()].find(i=>a[i]!==c[i]);
  sections.push(idx==null?'공개 입찰 이력은 동일.':`최초 갈림: ${idx+1}번째 공개 행동, 현재 ${a[idx]??'종료'} / R2 ${c[idx]??'종료'}. 먼저 입찰 효과로 분류하고 플레이 오류는 별도 수순 검토가 필요하다.`, '');
  for(const arm of ['A','B','C']){
   const q=x[arm];
   sections.push(`- ${arm}: ${q.auction}; 첫 응수 ${q.first} (${q.stop}); 바닥 전 ${q.before}, 최종 ${q.contract} (${q.make==='true'?'성공':'실패'}); 버림 ${q.bury}, ${q.friend}; 대상 ${q.role} ${q.chip}칩.`);
  }
  sections.push('','세 정책의 전체 구별 제출은 해당 JSON의 tricks와 압축 원표에 저장했다. 한 배분의 손실만으로 입찰 원리가 잘못됐다고 단정하지 않는다.','');
 }
}
writeFileSync(join(out,'README.md'),['# B08-R2 독립 재생 결과','',...sections].join('\n').trimEnd()+'\n');
