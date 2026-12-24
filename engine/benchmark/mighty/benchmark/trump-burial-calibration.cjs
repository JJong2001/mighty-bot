// Each row is one card at one decision. Seat 5 represents burial, not a player.
const fs = require('node:fs');
const rows = fs.readFileSync(process.argv[2], 'utf8').trim().split(/\r?\n/).slice(1).map(line => {
  const [seed,trick,observer,card,owner,buriedCount,...raw] = line.split(',');
  const p = raw.map(Number);
  const residual = 1 - p.reduce((a,v) => a + v, 0);
  // Zero burial mass is a valid inference. Ignore only floating-point noise around zero.
  const b = Math.abs(residual) < 1e-12 ? 0 : residual;
  if (p.length !== 5 || p.some(v => !(v >= 0 && v <= 1)) || !(b >= 0 && b < 1)
      || !(+owner >= 0 && +owner <= 5)) throw Error(line);
  const max = Math.max(...p);
  const hit = p[+owner] === max ? 1 / p.filter(v => v === max).length : 0;
  return {seed:+seed,trick:+trick,owner:+owner,buriedCount:+buriedCount,p,b,max,hit};
});
const mean = values => values.reduce((a,x) => a+x,0) / values.length;
const fmt = value => Number.isFinite(value) ? value.toFixed(5) : 'NA';
function score(row, weight) {
  const b = row.b * weight / 0.3;
  const denom = 1 - row.b + b;
  const loss = [...row.p,b].reduce((sum,x,i) => sum + (x/denom - Number(i===row.owner))**2,0);
  return {loss,top:row.max/denom};
}
function report(label, data) {
  const deals = new Set(data.map(r => r.seed));
  console.log(label, 'deals', deals.size, 'rows', data.length,
    'buried deals', new Set(data.filter(r=>r.buriedCount).map(r=>r.seed)).size);
  for (const w of [.3,.15,.05,.01]) {
    const paired = new Map();
    let sum = 0;
    const scored = data.map(r => {
      const s = score(r,w);
      const diff = s.loss - score(r,.3).loss;
      const d = paired.get(r.seed) || {n:0,total:0};
      d.n++; d.total+=diff; sum+=diff; paired.set(r.seed,d);
      return {...s,hit:r.hit};
    });
    const delta = sum/data.length;
    const residual = [...paired.values()].reduce((total,d)=>total+(d.total-d.n*delta)**2,0);
    const margin = deals.size < 30 ? 'NA' :
      fmt(1.96*Math.sqrt(residual*deals.size/(deals.size-1))/data.length);
    const high = scored.filter(x=>x.top>=.9);
    console.log(w, 'Brier',fmt(mean(scored.map(x=>x.loss))), 'delta',fmt(delta), '+/-',margin,
      'top/hit', fmt(mean(scored.map(x=>x.top))),fmt(mean(scored.map(x=>x.hit))),
      '90+', high.length, fmt(mean(high.map(x=>x.top))), fmt(mean(high.map(x=>x.hit))));
  }
}
report('all', rows);
if (!process.argv.includes('stress')) {
  report('first',rows.filter(r=>r.seed<120));
  report('second',rows.filter(r=>r.seed>=120));
  for(const t of [3,6,9]) report('trick'+t,rows.filter(r=>r.trick===t));
}
