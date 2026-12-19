const fs=require('fs'), path=require('path'), cp=require('child_process');
const [root,outJson,mode]=process.argv.slice(2), dest=path.dirname(outJson);
const files=cp.execFileSync('git',['ls-files','--','engine/test/*.java'],{cwd:root,encoding:'utf8'}).trim().split(/\r?\n/);
const defs=[];
const groups={bidding:'입찰·공약 후보',evaluation:'평가·표집·정산 비교',preparation:'낙찰 후 준비',play:'플레이 정책',game:'게임 규칙·상태·정산',simulation:'대국 시뮬레이션',data:'입력·카드 변환',scenario:'대국 시나리오'};
const label=s=>s.replace(/([a-z0-9])([A-Z])/g,'$1 $2').replace(/([A-Z]+)([A-Z][a-z])/g,'$1 $2');
const strip=(s)=>s.replace(/\/\*[\s\S]*?\*\/|\/\/[^\r\n]*|"""[\s\S]*?"""|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'/g,x=>x.replace(/[^\r\n]/g,' '));
const defsHint=new Map();
for(const p of files){
 const s=fs.readFileSync(path.join(root,p),'utf8'), clean=strip(s);
 const pkg=clean.match(/\bpackage\s+([\w.]+)\s*;/)?.[1]||'';
 const cls=path.basename(p,'.java'), fq=pkg+'.'+cls, grp=Object.entries(groups).find(([k])=>pkg.split('.').includes(k))?.[1]||'공통·기타';
 for(const a of clean.matchAll(/@(Test|ParameterizedTest|RepeatedTest|TestFactory|TestTemplate)\b/g)){
   let ix=a.index+a[0].length;while(/\s/.test(clean[ix]||''))ix++;
   if(clean[ix]==='('){let d=1;for(ix++;ix<clean.length&&d;ix++){if(clean[ix]==='(')d++;if(clean[ix]===')')d--;}}
   const header=clean.slice(ix,ix+4500);
   const m=header.match(/\b(?:void|Stream(?:\s*<[^{};]+?>)?|List(?:\s*<[^{};]+?>)?|Collection(?:\s*<[^{};]+?>)?|Iterable(?:\s*<[^{};]+?>)?|Iterator(?:\s*<[^{};]+?>)?|DynamicNode(?:\[\])?|DynamicTest(?:\[\])?)\s+([A-Za-z_$][\w$]*)\s*\([^{};]*\)\s*(?:throws\s+[^{};]+)?\{/);
   if(!m){console.error('UNPARSED',p,s.slice(a.index,a.index+110));continue;}
   let pos=ix+m.index+m[0].length;let dep=1,end=pos;for(;end<clean.length&&dep;end++){if(clean[end]==='{')dep++;if(clean[end]==='}')dep--;}
   const attrs=s.slice(a.index,ix+m.index), body=s.slice(pos,end-1), bm=clean.slice(pos,end-1);
   const hints=[...new Set([...bm.matchAll(/\b(assert[A-Z]\w*|assume[A-Z]\w*|fail|verify)\s*\(/g)].map(v=>v[1]))].join(', ');
   const df={fq,cls,name:m[1],p,grp,line:s.slice(0,a.index).split('\n').length,type:a[1],attrs,body,hints,run:[]};
   df.key=fq+'#'+df.name;
   const block=attrs+(s.slice(Math.max(0,a.index-350),a.index).match(/(?:^[ \t]*@[\w.]+[^\r\n]*(?:\r?\n|$))+(?:[ \t]*)$/m)?.[0]||'');
   df.display=block.match(/@DisplayName\(\s*"((?:\\.|[^"\\])*)"\s*\)/)?.[1];
   if(df.display){try{df.display=JSON.parse('"'+df.display+'"');}catch{}}
   df.aliases= attrs.includes('CsvSource') && /name\s*=\s*"\{0\}"/.test(attrs)? [...attrs.matchAll(/"([^"\r\n,]+),[^"\r\n]*"/g)].map(x=>x[1].trim()):[];
   defs.push(df);
 }
}

const segments=process.argv.slice(2); // repo, XML run CSV, revision, output path
const runsPath=segments[1], revision=segments[2], output=segments[3];
if(!runsPath||!revision||!output)throw new Error('Usage: node Catalog.cjs <repo> <runs.csv> <verified-revision> <output.csv>');
const csv=(s)=>{let rows=[], r=[], f='', q=false;for(let i=0;i<s.length;i++){
 const x=s[i];if(x==='"'){if(q&&s[i+1]==='"'){f+='"';i++;}else q=!q;}
 else if(x===','&&!q){r.push(f);f='';}
 else if(x==='\n'&&!q){r.push(f.replace(/\r$/,''));rows.push(r);r=[];f='';}
 else f+=x;
}
if(q)throw Error('Unclosed CSV quote');if(r.length||f)rows.push([...r,f]);return rows;
};
const [head,...runRows]=csv(fs.readFileSync(runsPath,'utf8').replace(/^\uFEFF/,''));
if(head.join('|')!=='class|name|method_hint|outcome|seconds|error_type|message|suite')throw Error('Unexpected run schema');
const classes=new Map();
for(const d of defs){
 const source=fs.readFileSync(path.join(root,d.p),'utf8'); const perLine=source.split(/\r?\n/);
 const before=perLine.slice(Math.max(0,d.line-8),d.line-1).join('\n');
 const exactDisplay=[...before.matchAll(/@DisplayName\(\s*"([^"\r\n]+)"\s*\)/g)].at(-1)?.[1];
 if(!d.display&&exactDisplay&&!/[{};]/.test(before.slice(before.lastIndexOf('@DisplayName'))))d.display=exactDisplay;
 d.fixtureAliases = d.attrs.includes('@CsvSource') ? [...d.attrs.matchAll(/"((?:\\.|[^"\\])*)"/g)].map(m=>m[1]).filter(x=>x.includes(',')).map(norm) : [];
 if(!classes.has(d.fq))classes.set(d.fq,[]);classes.get(d.fq).push(d);
}
function norm(s){return s.trim().replace(/^\[\d+\]\s*/,'').replace(/["']/g,'').split(',').map(x=>x.trim().replace(/\s+/g,' ')).join(',');}
const reassignable=new Set(['TestFactory','ParameterizedTest','RepeatedTest']);
let unlinked=0;
for(const r of runRows){
 const cls=r[0].replace(/\$.*$/,''); const ds=classes.get(cls)||[];
 const exact=ds.filter(d=>d.name===r[2]||d.display===r[1]||d.name===r[1]);
 const nameKey=norm(r[1]);
 const alias=ds.filter(d=>d.aliases.includes(nameKey)||d.fixtureAliases.includes(nameKey));
 let d=exact.length===1?exact[0]:alias.length===1?alias[0]:null;
 if(!d&&!exact.length&&!alias.length && /^\[\d+\]\s|^[^()]+:[^()]+/.test(r[1])){
   const candidates=ds.filter(d=>reassignable.has(d.type));
   if(candidates.length===1) d=candidates[0];
 }
 if(d)d.run.push(r);else unlinked++;
}
const curated={
 'RuleBiddingPolicyTest#comparesMoreDealsForUncertainBids':['BID-03','P1 / 느린 E2E','10×10/100×10, 처음 바닥 목록의 prefix와 재조회 값 일치, 후보 순위 반전','표본 확장 재생의 묶음·복원·정산이 바뀌었거나 전략 우위가 바뀌었을 수 있다.'],
 'RuleBiddingPolicyTest#pairedUncertaintyDoesNotTreatSharedKittyVarianceAsBidVariance':['BID-03','P1','두 방향에서 공유 바닥 분산을 제거하고 짝차이의 불확실/확실을 구분','같은 바닥 효과가 후보 간 비교에 잘못 반영되었을 수 있다.'],
 'MightyDrawJokerPlayTest#takesWithJokerAndReturnsTheVisibleRequest':['FR-02','P1 / 미해결','조커로 회수하며 평가 경로도 조커를 쓰고, 높은 ♦7 요청 반환','통합된 높고 낮은 반환 규칙의 우선순위를 확인한다.'],
 'FriendReturnTransitionTest#returnDevelopedOpeningAndUnblockConfirmedRun':['FR-02','P1 / 조건 검토','♠9 초기 반환, ♣ 조커 선출 뒤 ♣Q 반환, 이후 ♣Q 지원','첫 반환 불일치와 뒤의 승격 지원을 분리한다.'],
 'MightyReturnDevelopmentTest#doesNotStealAnAlreadySecuredFriendClubKing':['FR-03','P1','추가 제출이 합법이고 실제 구 승자가 ♣K 프렌드로 유지, 실전/평가 공통','주공이 마이티·조커·일반 카드 중 무엇으로든 안전한 프렌드 승구를 덮었는지 본다.'],
 'FriendIntentAssessmentTest#independentHeartWinnerDoesNotResolveTheSpadeReturnTiming':['FR-04','X / 진단','합법 재생에서 ♠ 반환 가능 및 독립 ♥A 승구, CASH_OR_RETURN, 행동 강제 없음','반환 목적과 타이밍이 진단에서 섞였거나 실제 마스터 판정에 문제가 있다.'],
 'FriendIntentAssessmentTest#leadFrameSeparatesTheAwardFromLaterReturnSignals':['FR-02','X / 진단','낙찰 ♠와 뒤의 ♥ 신호를 함께 표시하고 단일 카드 지시 없음','최초 낙찰과 중간 신호를 혼동했는지 확인한다.'],
 'FriendWinningFeedbackTest#friendTakesPromotedRunRatherThanLeavingItStranded':['FR-03','P1','♠9로 받은 다음 별도 ♠7 후속 선출','회수 후 승격 카드 현금화 판단을 잃었는지 확인한다.'],
 'FriendAllyWinningTest#takesLeadWhenPromotedRunWouldOtherwiseBeStranded':['FR-03','P1','아군 현재 승리, ♠9/♠7 마스터, 필요한 ♠9로 선 확보','마스터를 보유한 프렌드에게 선을 못 넘기는지 확인한다.'],
 'OppositionLeadPressureTest#repeatsTheOpeningSuitAfterAnotherOpponentsRuff':['OPP-01','P1','합법 공개 간 이후 선 되찾음과 ♥10 상·하위 대안을 검사','같은 문양 압박의 지속 판단이 바뀌었는지 확인한다.'],
 'OppositionLeadPressureTest#doesNotOfferThePointCardWhenAnEnemyCanRuff':['OPP-01','P1','합법 공개 간 및 적 무문양, ♥3과 ♥10이 모두 합법','뒤 프렌드의 간에 점수를 줄 위험을 무시했는지 확인한다.'],
 'OperatingPlanTest#jokerFriendAvoidsMightyAttack':['FR-02','P1','조커프 미공개·♠ 반환 합법임에도 실전/평가에서 마이티 문양을 피함','특수카드가 남은 상태의 반환 안전 판단을 확인한다.'],
 'StrategicRoundIntegrationTest#publishesOnlyActualContractChanges':['BID-01','P0 / 미해결','풀 변경 이력을 공개하고 플레이 중 변경을 거절','계획 캐시와 실제 묻기/공약의 연결 예외를 재현한다.'],
 'StrategicRoundIntegrationTest#recommendationsDoNotUseHiddenHands':['DATA-01','P0','상대 패 교환 후 관측과 선택 동일','같은 공개 정보에 숨은 패가 새었거나 테스트 입력이 달라졌다.'],
};
const types=[
 [/^mighty\.game\.(round|bidding)\./,'BID-01/BID-04','P0 / 1차'],
 [/^mighty\.(game|application|data)\./,'DATA-01','P0 / 1차'],
 [/PlayPolicyCharacterization|BoardBaseline|RefactorCompatibility|PreparedEvaluationCompatibility/,'','D / 1차'],
 [/AuctionPosterior|AuctionHybrid|WeakFifteenExperiment/,'BID-05','X / 1차'],
 [/FriendIntentAssessment|FullNoTrumpAwardReturnIntent/,'FR-02','X / 1차'],
 [/NoTrumpJokerFriendTiming/,'DECL-02','X / 1차'],
 [/OppositionFutureForecast|OppositionAttackRefresh/,'OPP-03','X / 1차'],
 [/Friend.*TrumpReturn|FriendTenReturn/,'FR-01','P1 / 1차'],
 [/MightyReturnDevelopment|MightyDraw.*Plan|MightyDraw.*Preparation/,'DECL-01','P1 / 1차'],
 [/MightyDraw.*Play|Friend.*Return|NoTrump.*Return/,'FR-02','P1 / 1차'],
 [/Friend.*Winning|Friend.*Cover/,'FR-03','P1 / 1차'],
 [/Toss|Shedding/,'DECL-02','P1 / 1차'],
 [/OppositionLeadPressure|OppositionAttackPlan|RuffFailure/,'OPP-01','P1 / 1차'],
 [/OppositionStrip|OppositionJokerTrump/,'OPP-02','P1 / 1차'],
 [/Opposition|OperatingSuitDefense/,'OPP-04','P1 / 1차'],
 [/Settlement|ChipProjection/,'BID-04','P0 / 1차'],
 [/Paired|Sampled|Prepared.*Comparison/,'BID-03','P1 / 1차'],
 [/InferenceRoundLegality|LocationInference|PublicCardHistory/,'DATA-01','P0 / 1차'],
];
const header=['테스트 ID','클래스','메서드','표시 이름','테스트 목적','전략 ID','분류','통과 조건','실패의 의미','통과','단언실패','오류','시간초과','건너뜀','검증 기준 커밋','소스','줄','근거 범위'];
const outputRows=defs.map(d=>{
 const manual=curated[d.cls+'#'+d.name];const tier=types.find(([re])=>re.test(d.fq))||[null,'','P1 / 1차'];
 const sums=['PASS','ASSERTION','ERROR','TIMEOUT','SKIP'].map(s=>d.run.filter(r=>r[3]===s).length);
 return [d.key,d.fq,d.name,d.display||'',
 d.display||label(d.name)+' (이름에서 추출, 전략 의미 미확정)',
 manual?.[0]||tier[1], manual?.[1]||tier[2], manual?.[2]||(d.hints ? '정적 추출: '+d.hints : '공통 헬퍼·본문 확인 필요'),
 manual?.[3]||'결과는 원본 입력·단언과 대조. 단일 실패로 엔진 결함 확정 금지.',
 ...sums,revision,d.p,d.line,(manual?'소스 수동 확인':'정적 목록·잠정 분류')+(d.run.length?'':' / 실측 행 미연결')];
});
const quote=x=>'"'+String(x??'').replace(/"/g,'""')+'"';
fs.writeFileSync(output,'\uFEFF'+[header,...outputRows].map(r=>r.map(quote).join(',')).join('\r\n')+'\r\n','utf8');
console.log(JSON.stringify({sourceDefinitions:defs.length, sourceFiles:new Set(defs.map(x=>x.p)).size, executions:runRows.length, executionRowsWithoutSourceMatch:unlinked}));
