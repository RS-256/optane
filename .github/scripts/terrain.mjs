import {readFileSync, writeFileSync} from 'node:fs';
import assert from 'node:assert/strict';

const version = process.argv[2];
const base = 'build/terrain/' + version;
const log = readFileSync(base + '.log', 'utf8').split(/\r?\n/);
function read(tag, header) {
  const rows = log.filter(line => line.includes(tag + ',')).map(line => line.slice(line.indexOf(tag) + tag.length + 1).trim());
  writeFileSync(base + '-' + tag + '.csv', [header, ...rows, ''].join('\n'));
  return rows.map(row => row.split(','));
}
function median(list) {
  const a = [...list].sort((a,b) => a-b);
  return (a[Math.floor((a.length-1)/2)] + a[Math.floor(a.length/2)]) / 2;
}
const sum = list => list.reduce((a,b) => a+b,0);
const fps = ns => 1e9 * ns.length / sum(ns);
const p95 = ns => [...ns].sort((a,b) => a-b)[Math.ceil(ns.length*.95)-1]/1e6;
let result;
if (process.argv[3] === 'batching') {
  const rows = read('OPTANE_BATCH', 'views,verifiedViews,pixels,inputs,outputs');
  assert.equal(rows.length, 1);
  const [views, verified, pixels, inputs, outputs] = rows[0].map(Number);
  assert.ok(views === 8 && verified === views && pixels > 0 && inputs > outputs && outputs > 0);
  const totals = read('OPTANE_ALL', 'before,after');
  assert.equal(totals.length, 1);
  const [before, after] = totals[0].map(Number);
  assert.ok(before >= inputs && before - after === inputs - outputs);
  const unit = version === '1.21.11' ? 'indexed ranges' : 'multi-draw calls';
  result = 'Batching: ' + before + ' → ' + after + ' ' + unit + ' across all opaque geometry. ' +
    views + ' matching color/depth comparisons, ' + verified + ' with batched geometry and nonempty depth.';
} else {
  const validation = read('OPTANE_VALIDATE', 'probed,rejected');
  assert.equal(validation.length, 1);
  const [probed, rejected] = validation[0].map(Number);
  assert.ok(probed > 0 && rejected >= 0 && rejected <= probed);
  result = 'Checked ' + probed + ' bounds, verified ' + rejected + ' rejections against real draws.';
}
const frames = read('OPTANE_FRAMES', 'view,pair,order,' +
  Array.from({length:24}, (_,i) => 'frame_' + (i+1) + '_ns').join(','));
const off = [], on = [], changes = [], noise = [];
assert.equal(frames.length, 40);
for (const [idx, [view, pair, order, ...raw]] of frames.entries()) {
  assert.equal(Number(view), Math.floor(idx / 5));
  assert.equal(Number(pair), idx % 5);
  assert.equal(order, ['AA','AB','BA','BA','AB'][pair]);
  const ns = raw.map(Number);
  assert.ok(ns.length === 24 && ns.every(x => x > 0 && Number.isFinite(x)));
  const first = ns.slice(0,12), second = ns.slice(12);
  const [a,b] = order === 'BA' ? [second, first] : [first, second];
  const change = 100 * (1 - sum(b)/sum(a));
  if (order === 'AA') noise.push(Math.abs(change));
  else {
    changes.push(change);
    off.push(...a);
    on.push(...b);
  }
}
console.log('## Minecraft ' + version + ' / Sodium / software OpenGL');
console.log(result);
console.log('FPS ' + fps(off).toFixed(2) + ' → ' + fps(on).toFixed(2) +
  ', p95 ms ' + p95(off).toFixed(2) + ' → ' + p95(on).toFixed(2));
console.log('Median paired frame time reduction ' + median(changes).toFixed(2) +
  '%, OFF/OFF absolute median ' + median(noise).toFixed(2) +
  '%, faster pairs ' + changes.filter(v => v > 0).length + '/' + changes.length);
