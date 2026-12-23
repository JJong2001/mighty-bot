/** Read the UTF-8 CSV from OwnershipCalibration. Cluster uncertainty by deal. */
const fs = require('node:fs');
const lines = fs.readFileSync(process.argv[2], 'utf8').trim().split(/\r?\n/);
const burial = new Set(fs.readFileSync(process.argv[3], 'utf8').trim().split(/\r?\n/).slice(1));
const groups = new Map();
const seeds = new Set();
function add(key, seed, p, hit) {
  if (!groups.has(key)) groups.set(key, new Map());
  const deals = groups.get(key);
  if (!deals.has(seed)) deals.set(seed, {n:0, predicted:0, actual:0});
  const d = deals.get(seed);
  d.n++;
  d.predicted += p;
  d.actual += hit;
}
for (const row of lines.slice(1)) {
  const [seed, group, trump, trick, observer, card, kind, prob, result, guaranteed, leader] = row.split(',');
  const p = Number(prob), hit = Number(result);
  if (!leader || !(p >= 0 && p <= 1) || ![0,1].includes(hit)) throw Error(row);
  seeds.add(seed);
  if (guaranteed === 'true') {
    if (hit !== 1) throw Error(row);
    add('certain', seed, p, hit);
    continue;
  }
  const buried = burial.has(seed + ',' + card);
  if (buried && hit) throw Error(row);
  const key = group + '/' + kind;
  const band = p < .5 ? '00-50' : p < .7 ? '50-70' : p < .8 ? '70-80' : p < .9 ? '80-90' : '90+';
  add(key + '/' + band, seed, p, hit);
  add(key + '/all', seed, p, hit);
  if (p >= .8) {
    if (kind === 'trump') {
      add(key + (buried ? '/80+buried' : '/80+live'), seed, p, hit);
      if (p >= .9) add(key + (buried ? '/90+buried' : '/90+live'), seed, p, hit);
    }
    add(key + '/80+', seed, p, hit);
    add(key + '/80+T' + trick, seed, p, hit);
    add(key + '/80+' + (leader === '0' ? 'declarer' : 'other'), seed, p, hit);
    add(key + '/80+' + (observer === '0' ? 'byDeclarer' : 'byOther'), seed, p, hit);
  }
}
console.log('observed seeds', seeds.size);
console.log('group/deals/rows/predicted%/actual%/gap(pp)/approx95%margin(pp)');
const pct = x => (100*x).toFixed(2);
for (const key of [...groups.keys()].sort()) {
  const a = [...groups.get(key).values()];
  const sum = f => a.reduce((s,d) => s + f(d), 0);
  const n = sum(d => d.n);
  const p = sum(d => d.predicted)/n, h = sum(d => d.actual)/n;
  const gap = p-h;
  const variance = sum(d => (d.predicted - d.actual - gap*d.n)**2);
  const margin = a.length < 30 ? 'NA' : pct(1.96*Math.sqrt(variance*a.length/(a.length-1))/n);
  console.log(key, a.length, n, pct(p), pct(h), pct(gap), margin);
}
