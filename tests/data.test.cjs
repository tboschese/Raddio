// Dependency-free integrity checks for the bundled catalog and map.
const assert=require('node:assert/strict');
const fs=require('node:fs');
const vm=require('node:vm');
const path=require('node:path');
const root=path.join(__dirname,'..','prototype','assets');
const context=vm.createContext({window:{}});
for(const name of ['catalog.js','map-data.js','iso-codes.js']) vm.runInContext(fs.readFileSync(path.join(root,name),'utf8'),context);
const {RADDIO_CATALOG:rows,RADDIO_CATALOG_DATE:date,RADDIO_MAP:map,RADDIO_COUNTRY_CODES:codes}=context.window;
assert.equal(date,'2026-08-26');
assert.equal(rows.length,7707);
assert.equal(new Set(rows.map(r=>r[0])).size,188);
assert.equal(new Set(rows.map(r=>r[0]+'|'+r[2])).size,rows.length);
assert.ok(rows.every(r=>r.length===12 && r[1] && new URL(r[2]).protocol==='https:' && typeof r[5]==='number'));
assert.ok(rows.some(r=>r[0]==='BR' && /jazz/i.test(r[6])));
assert.ok(rows.some(r=>r[0]==='PT'));
assert.equal(map.length,177);
assert.ok(map.every(r=>r.length===3 && /^[A-Z]{2}$/.test(r[0]) && /^M[0-9.]+,[0-9.]+L/.test(r[2]) && r[2].endsWith('Z')));
assert.ok(map.some(r=>r[0]==='BR'));
assert.ok(map.some(r=>r[0]==='JP'));
// A date-line crossing must not create a clickable stripe through other countries.
for (const code of ['FJ','RU']) {
  const geometry=map.find(region=>region[0]===code)[2];
  for (const ring of geometry.split('M').slice(1)) {
    const x=ring.slice(0,-1).split('L').map(pair=>Number(pair.split(',')[0]));
    for (let i=0;i<x.length;i++) assert.ok(Math.abs(x[i]-x[(i+1)%x.length])<300,code+' crosses the wrong side of the map');
  }
}
assert.equal(codes['076'],'BR');
assert.equal(codes['840'],'US');
console.log('✓ 7.707 rádios HTTPS · 188 países/territórios · 177 geometrias · códigos e dados íntegros');
