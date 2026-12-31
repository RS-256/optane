import { readFileSync, writeFileSync } from 'node:fs';
import assert from 'node:assert/strict';

const version = process.argv[2];
const base = `build/shadows/${version}`;
function rows(count, tag) {
  return readFileSync(`${base}-${count}.log`, 'utf8').split(/\r?\n/)
    .filter(line => line.includes(tag + ','))
    .map(line => line.slice(line.indexOf(tag) + tag.length + 1).trim());
}
const checks = rows(true, 'OPTANE_CHECK');
const pairs = rows(false, 'OPTANE_PAIR');
const scenes = ['MIXED', 'COW', 'CORNER', 'SINGLE'];
assert.equal(checks.length, scenes.length);
assert.equal(pairs.length, scenes.length * 15);
writeFileSync(base + '-checks.csv', ['scene,inputs,pieces,off_calls,on_calls', ...checks, ''].join('\n'));
writeFileSync(base + '-pairs.csv', [
  'scene,pair,order,inputs,wall1_ns,cpu1_ns,bytes1,wall2_ns,cpu2_ns,bytes2', ...pairs, ''
].join('\n'));

function median(numbers) {
  const sorted = [...numbers].sort((a, b) => a - b);
  const i = Math.floor(sorted.length / 2);
  return sorted.length % 2 ? sorted[i] : (sorted[i - 1] + sorted[i]) / 2;
}

console.log(`## Minecraft ${version} — ground shadow extraction`);
console.log('A = OFF, B = ON. Positive deltas mean faster. CPU and allocations are for the client thread. No FPS measurement.\n');
console.log('| Scene | Pieces | Lookups A → B | CPU ns/input A → B | CPU gain | A/A noise¹ | Wins | Wall gain | Bytes/input A → B |');
console.log('|---|---:|---:|---:|---:|---:|---:|---:|---:|');
for (const scene of scenes) {
  const check = checks.filter(row => row.startsWith(scene + ','));
  assert.equal(check.length, 1);
  const [, inputs, pieces, off, on] = check[0].split(',').map(Number);
  assert.ok(inputs > 0 && pieces > 0 && off >= on && on > 0);
  const trials = pairs.filter(row => row.startsWith(scene + ',')).map(line => {
    const [, id, order, ...values] = line.split(',');
    const [n, ...raw] = values.map(Number);
    assert.equal(raw.length, 6);
    assert.ok(n > 0 && raw.every(v => Number.isFinite(v) && v >= 0));
    const [w1, c1, b1, w2, c2, b2] = raw.map(v => v / n);
    assert.ok(Math.min(w1, c1, w2, c2) > 0);
    const [wa, ca, ba, wb, cb, bb] = order === 'BA'
      ? [w2, c2, b2, w1, c1, b1] : [w1, c1, b1, w2, c2, b2];
    return {id, order, ca, cb, ba, bb, cpu: 100 * (1 - cb / ca), wall: 100 * (1 - wb / wa)};
  });
  assert.equal(new Set(trials.map(t => t.id)).size, 15);
  for (const order of ['AA', 'AB', 'BA']) assert.equal(trials.filter(t => t.order === order).length, 5);
  const comparisons = trials.filter(t => t.order !== 'AA');
  const noise = median(trials.filter(t => t.order === 'AA').map(t => Math.abs(t.cpu)));
  const mid = key => median(comparisons.map(t => t[key])).toFixed(2);
  const wins = comparisons.filter(t => t.cpu > 0).length;
  console.log(`| ${scene} | ${pieces} | ${off} → ${on} | ${mid('ca')} → ${mid('cb')} | ${mid('cpu')}% | ${noise.toFixed(2)}% | ${wins}/10 | ${mid('wall')}% | ${mid('ba')} → ${mid('bb')} |`);
}
console.log('\n¹ Median absolute paired CPU change across five OFF/OFF controls. Gains are medians of ten paired changes.\n');
