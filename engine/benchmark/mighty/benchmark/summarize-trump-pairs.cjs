const fs = require('node:fs');
for (const file of process.argv.slice(2)) {
  const rows = fs.readFileSync(file, 'utf8').trim().split(/\r?\n/).slice(1);
  let changes = 0, gains = 0, losses = 0, net = 0, points = 0;
  for (let i = 0; i < rows.length; i += 2) {
    const [id, w, p, n, a] = rows[i].split(',');
    const [other, v, q, m, b] = rows[i+1].split(',');
    if (id !== other || w !== '0.3' || v !== '0.05' ||
        a.split('-').length !== 50 || b.split('-').length !== 50) throw Error(id);
    if (a !== b) {
      changes++;
      const right = b.split('-');
      const pos = a.split('-').findIndex((x,k) => x !== right[k]);
      console.log(id, pos+1, a.split('-')[pos], right[pos], m-n);
    }
    if (+m > +n) gains++;
    if (+m < +n) losses++;
    net += m-n;
    points += q-p;
  }
  console.log(file, {pairs:rows.length/2,changes,gains,losses,net,points});
}
