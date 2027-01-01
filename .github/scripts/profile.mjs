import assert from 'node:assert/strict';
import {readFileSync, writeFileSync} from 'node:fs';

const version = process.argv[2];
const base = 'build/terrain/' + version;
const [liveHeader, ...liveRows] = readFileSync(base + '-live.csv', 'utf8').trim().split(/\r?\n/);
assert.ok(liveRows.length >= 120);
const fields = liveHeader.split(',');
const live = liveRows.map(line => Object.fromEntries(line.split(',').map((v,i) => [fields[i], Number(v)])));
assert.ok(live.every(f => f.mode === -1 && !f.warmup && f.frame_ns > 0));
for (const k of ['fill_ns','fill_calls','all_prepare_ns','solid_cpu_ns','submit_ns','solid_gpu_ns','pass_edges_ns','fade_buffer_ns']) {
  const values = live.map(f => f[k]).filter(x => x >= 0);
  console.log('PROFILE_LIVE,' + k + ',' + values.length + ',' + values.filter(x=>x>0).length + ',' +
    values.reduce((a,b)=>a+b,0)/values.length + ',' + Math.max(...values));
}
const [header, ...data] = readFileSync(base + '.csv', 'utf8').trim().split(/\r?\n/);
const keys = header.split(',');
const frames = data.map((line, i) => {
  const values = line.split(',');
  assert.equal(values.length, keys.length);
  const row = Object.fromEntries(keys.map((k, j) => [k, k === 'pair' ? values[j] : Number(values[j])]));
  for (const k of keys) if (k !== 'pair') assert.ok(Number.isFinite(row[k]), k);
  assert.equal(row.frame, i);
  assert.ok(row.frame_ns > 0 && row.upload_ns <= row.submit_ns);
  assert.equal(row.shadow_enabled, Number(row.mode === 1));
  assert.equal(row.occlusion_enabled, Number(row.mode === 2));
  assert.equal(row.batching_enabled, Number(row.mode === 3));
  assert.equal(row.entity_shadows, 1);
  return row;
});
assert.equal(frames.length, 1408);
const steady = frames.filter(f => !f.warmup);
assert.equal(steady.length, 1024);
const sum = a => a.reduce((s, n) => s + n, 0);
const mean = a => sum(a) / a.length;
const median = a => {
  const b = [...a].sort((x,y) => x-y);
  return (b[Math.floor((b.length-1)/2)] + b[Math.floor(b.length/2)])/2;
};
const metric = (rows, k) => mean(rows.map(f => f[k]).filter(n => n >= 0));
const p95 = rows => rows.map(f => f.frame_ns).sort((a,b) => a-b)[Math.ceil(rows.length*.95)-1];
const measures = keys.slice(keys.indexOf('frame_ns'), keys.indexOf('entity_shadows'));
const lines = [['mc','pair','round','phase','mode','p95_ns',...measures].join(',')];
console.log('## Minecraft ' + version + ' / software OpenGL');
console.log('Paired medians, ON minus OFF in µs. Negative means faster. Control is second OFF minus first OFF.');
console.log('| pair | frame | shadow | fill | Optane prep | submit | upload (subset) | solid CPU | solid GPU | world GPU |');
console.log('|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|');
for (const [id, name] of ['control','shadow','occlusion','batching'].entries()) {
  const blocks = [];
  for (let round = 0; round < 8; round++) {
    const pair = steady.filter(f => f.pair === name && f.round === round);
    const halves = [0,1].map(phase => {
      const part = pair.filter(f => f.phase === phase);
      assert.equal(part.length, 16);
      assert.ok(part.every(f => f.mode === (phase === (round & 1) ? 0 : id)));
      const stats = measures.map(k => metric(part, k));
      assert.ok(stats.every(Number.isFinite), name + ': missing timer in round ' + round);
      lines.push([version,name,round,phase,part[0].mode,p95(part),...stats].join(','));
      return Object.fromEntries(measures.map((k,i) => [k,stats[i]]));
    });
    if (id && round % 2) halves.reverse();
    blocks.push(halves);
  }
  const cells = ['frame_ns','shadow_ns','fill_ns','opt_prepare_ns','submit_ns','upload_ns',
    'solid_cpu_ns','solid_gpu_ns','world_gpu_ns'].map(k => (median(blocks.map(([a,b]) => b[k]-a[k]))/1000).toFixed(3));
  console.log('| ' + name + ' | ' + cells.join(' | ') + ' |');
}
writeFileSync(base + '-blocks.csv', lines.join('\n') + '\n');
for (const line of lines) console.log('PROFILE_BLOCK,' + line);
for (const k of ['world_gpu_ns', 'solid_gpu_ns', 'submit_ns', 'solid_cpu_ns']) {
  const count = steady.filter(f => f[k] > 0).length;
  console.log('PROFILE_COVERAGE,' + k + ',' + count);
  assert.ok(count >= 0.95 * steady.length, k + ': too many missing samples');
}
for (const k of ['fill_calls', 'probes', 'conditional', 'merged','shadow_calls','shadow_pieces']) {
  console.log('PROFILE_EVENTS,' + k + ',' + sum(steady.map(f => f[k])) + ',' + sum(frames.map(f => f[k])));
}
assert.ok(steady.every(f => f.terrain_supported && f.passes === 1));
assert.ok(steady.some(f => f.merged > 0));
assert.ok(frames.some(f => f.probes > 0));
assert.ok(frames.every(f => (!f.merged || f.mode === 3) && (!f.probes || f.mode === 2)));
const log = readFileSync(base + '.log', 'utf8');
assert.equal(log.match(/OPTANE_PAIR,MIXED,/g)?.length, 15);
for (const mode of [0,1,2,3]) {
  const rows = steady.filter(f => f.mode === mode);
  console.log('PROFILE_MODE,' + mode + ',' + rows.length + ',' + p95(rows) + ',' + metric(rows, 'frame_ns'));
}
