'use strict';
const fs = require('node:fs');
const path = require('node:path');
const [build, output, reference] = process.argv.slice(2);
if (!build || !output) throw Error('node Inventory.cjs <engine build directory> <output.csv> [reference.csv]');
if (reference && path.resolve(output).toLowerCase() === path.resolve(reference).toLowerCase())
  throw Error('비교 출력은 기준 파일과 다른 경로를 지정하세요.');

function category(cls, method) {
  const name = cls.split('.').at(-1);
  if (/^Pending(AuctionComparison|PreparationComparison|StrategyCounterfactual)Test$/.test(name))
    return '비교 실험';
  if (name === 'NoTrumpClubKingDiscardTest' && method === 'keepsClubKingAndCallsClubAceOnTheSameCandidate')
    return '판단 보류';
  if (name === 'NoTrumpClubKingDiscardTest' && method === 'preservesTheSameCallRouteRegardlessOfTheUnresolvedRaise'
      || name === 'HeartContestTest' || name === 'LongTrumpRiskTest') return '전략 원칙';
  if (/^mighty\.(game|data|application)\.|^mighty\.CardTest$/.test(cls)
      || /^(DealSpace|HoldingControl|BiddingHand|SuitHolding|AuctionDiagnostics|RuleBiddingTimeout|PairedSettlementComparison|ConditionalDeal|ReturnStratifiedDeals|InferenceRoundLegality|PreparationExecutionParity)Test$/.test(name))
    return '규칙·기반';
  if (/^(ObservedRoute|LongSuitTransition|BlockedPointMightyOpening|FriendReturnTransition|MightyDrawJokerPlay|HighNoTrumpJokerReturn|LongSuitReplay|SideDevelopmentDiscard)Test$/.test(name)
      || name === 'PreparationFeedbackTest' && ['preservesEstablishedTopsOverBlockedOrMerelyConnectedSide','doesNotCutProtectedSideJackToAvoidSingletonWater'].includes(method))
    return '전략 원칙';
  return '기존 동작';
}

const html = path.join(build, 'reports/tests/test');
const xml = path.join(build, 'test-results/test');
const decode = s => s.replace(/<[^>]+>/g, '').trim()
    .replaceAll('&quot;', '"').replaceAll('&#39;', "'").replaceAll('&lt;', '<')
    .replaceAll('&gt;', '>').replaceAll('&amp;', '&');
const rows = [];
const totals = new Map();
for (const file of fs.readdirSync(html, {recursive:true}).sort()) {
  if (!file.endsWith('index.html') || !file.includes(path.sep)) continue;
  const cls = file.split(path.sep)[0];
  const all = fs.readFileSync(path.join(html, file), 'utf8').split('<h2>All</h2>').at(-1);
  for (const row of all.matchAll(/<tr>([\s\S]*?)<\/tr>/g)) {
    if (row[1].includes('/index.html')) continue;
    const cols = Array.from(row[1].matchAll(/<td[^>]*>([\s\S]*?)<\/td>/g), x => decode(x[1]));
    if (!cols[1]?.includes('(')) continue;
    const method = cols[1].split('(')[0];
    if (cols[2] !== '1') throw Error('Unexpected test report format ' + file);
    const status = +cols[3] ? 'FAIL' : +cols[4] ? 'SKIP' : 'PASS';
    rows.push([cls,cols[1],cols[0],category(cls,method),status]);
    const counts = totals.get(cls) || {PASS:0, FAIL:0, SKIP:0};
    counts[status]++;
    totals.set(cls,counts);
  }
}
if (!rows.length) throw Error('Empty report');
for (const file of fs.readdirSync(xml).filter(f => f.endsWith('.xml'))) {
  const suite = fs.readFileSync(path.join(xml,file),'utf8').match(/<testsuite [^>]*>/)[0];
  const fields = Object.fromEntries([...suite.matchAll(/(\w+)="([^"]*)"/g)].map(m=>[m[1],m[2]]));
  const counts = totals.get(fields.name);
  if (!counts || counts.FAIL !== +fields.failures + +fields.errors || counts.SKIP !== +fields.skipped
      || counts.PASS + counts.FAIL + counts.SKIP !== +fields.tests) throw Error('XML mismatch ' + file);
  totals.delete(fields.name);
}
if (totals.size) throw Error('Missing XML for ' + [...totals.keys()]);
const csv = r => r.map(x => '"' + x.replaceAll('"','""') + '"').join(',');
const lines = rows.map(csv).sort();
const index = new Map();
for (const line of lines) {
  const key = line.slice(0,line.lastIndexOf(','));
  if (index.has(key)) throw Error('Duplicate test ' + key);
  index.set(key, line);
}
if (reference) {
  const previous = fs.readFileSync(reference,'utf8').trimEnd().split(/\r?\n/).slice(1);
  if (!previous.length) throw Error('Empty reference');
  for (const line of previous) {
    const key = line.slice(0,line.lastIndexOf(','));
    if (index.get(key) !== line) {
      console.error('Changed or missing',line,index.get(key));
      process.exitCode = 1;
    }
    index.delete(key);
  }
  if (index.size) {
    console.error('Unreviewed tests', [...index.values()]);
    process.exitCode = 1;
  }
}
fs.writeFileSync(output, '\uFEFF' + [csv(['클래스','메서드와 순번','표시명','검사 역할','결과']), ...lines].join('\n') + '\n');
const counts = {};
for (const [, , , category, status] of rows) {
  const group = category + ' ' + status;
  counts[group] = (counts[group] || 0) + 1;
}
console.log(rows.length,counts);
