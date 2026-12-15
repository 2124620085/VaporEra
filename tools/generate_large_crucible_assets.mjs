import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('../', import.meta.url));
const assets = `${root}src/main/resources/assets/vaporeora`;
const source = JSON.parse(readFileSync(`${root}references/models/large_crucible_final.bbmodel`, 'utf8'));
const texture = source.textures[0].source;
const palette = 'vaporeora:block/large_crucible_palette';

function write(file, content) {
  mkdirSync(dirname(file), { recursive: true });
  writeFileSync(file, content);
}

function json(file, content) {
  write(file, `${JSON.stringify(content, null, 2)}\n`);
}

if (!texture.startsWith('data:image/png;base64,')) throw new Error('Missing embedded palette');
write(`${assets}/textures/block/large_crucible_palette.png`, Buffer.from(texture.split(',')[1], 'base64'));
const dir = `${assets}/models/block`;
const round = n => +n.toFixed(7);
const tracks = Object.entries(source.animations[0].animators);
const parts = new Map();
function collect(nodes, part = 'assembled') {
  for (const node of nodes) {
    if (typeof node === 'string') { parts.set(node, part); continue; }
    const group = source.groups.find(g => g.uuid === node.uuid);
    const index = tracks.findIndex(([id]) => id === node.uuid);
    collect(node.children, index >= 0 ? `moving_${index}` : group.name.includes('接液槽') ? 'basin' : part);
  }
}
collect(source.outliner);
if (parts.size !== source.elements.length) throw Error('Ungrouped elements');
// Cube corners use XYZ bits. Each face starts at its upper left, viewed from outside.
const corners = {north:[6,2,0,4],south:[3,7,5,1],west:[2,3,1,0],east:[7,6,4,5],up:[2,6,7,3],down:[1,5,4,0]};
function emit(part, elements, transform) {
  if (!elements.length) throw Error(part);
  const name = `large_crucible_${part}`;
  const lines = ['mtllib large_crucible.mtl', `o ${name}`, 'usemtl body'];
  let next = 1;
  for (const e of elements) for (const [side, face] of Object.entries(e.faces)) {
    const keys = face.vertices ?? corners[side];
    const indices = [];
    for (const [i,key] of keys.entries()) {
      const point = face.vertices ? e.vertices[key] : e.from.map((v,j) => key & (4 >> j) ? e.to[j] : v);
      const [u,v] = face.vertices ? face.uv[key] : [face.uv[i===1||i===2?2:0],face.uv[i>=2?3:1]];
      lines.push(`v ${transform(point,e).map(round).join(' ')}`, `vt ${round(u/source.resolution.width)} ${round(v/source.resolution.height)}`);
      indices.push(`${next}/${next}`); next++;
    }
    if (!face.vertices) indices.reverse();
    lines.push(`f ${indices.join(' ')}`);
  }
  write(`${dir}/${name}.obj`,lines.join('\n')+'\n');
  const model = {parent:'minecraft:block/block',loader:'neoforge:obj',model:`vaporeora:models/block/${name}.obj`,automatic_culling:false,ambientocclusion:false,textures:{particle:palette}};
  if (part==='inventory') json(`${assets}/models/item/large_crucible.json`,model);
  else json(`${dir}/${name}.json`,model);
  if (part==='basin') json(`${assets}/models/item/large_crucible_basin.json`,model);
}
write(`${dir}/large_crucible.mtl`, `newmtl body\nKd 1 1 1\nmap_Kd ${palette}\n`);
// The game supplies the actual liquid and its fill level.
const pieces = source.elements.filter(e => e.name !== '炉内金属液');
for (const part of new Set(parts.values())) {
  emit(part,pieces.filter(e=>parts.get(e.uuid)===part),part==='basin' ? ([x,y,z])=>[x+8,y,z+41].map(n=>n/16) : p=>p.map(n=>n/48));
}
emit('inventory',pieces.filter(e=>parts.get(e.uuid)!=='basin'),([x,y,z],e)=>{
  const group = source.groups.find(g=>g.uuid===tracks[+parts.get(e.uuid).split('_')[1]]?.[0]);
  if (group?.rotation[0]) {
    const [,py,pz]=group.origin, a=group.rotation[0]*Math.PI/180;
    [y,z]=[py+(y-py)*Math.cos(a)-(z-pz)*Math.sin(a),pz+(y-py)*Math.sin(a)+(z-pz)*Math.cos(a)];
  }
  return [x/56+.5,y/56+.07,(z+4)/56+.5];
});
// Sample the closing stroke. Reversing the same samples permits mid-stroke changes.
const rows = tracks.map(([id,track])=>{
  const group=source.groups.find(g=>g.uuid===id);
  const [,py,pz]=group.origin;
  function sample(channel,axis,time) {
    const keys=track.keyframes.filter(k=>k.channel===channel).sort((a,b)=>a.time-b.time);
    if (!keys.length) return 0;
    const a=keys.findLast(k=>k.time<=time)??keys[0], b=keys.find(k=>k.time>=time)??keys.at(-1);
    const value=k=>Number(k.data_points[0][axis]);
    return a===b?value(a):value(a)+(value(b)-value(a))*(time-a.time)/(b.time-a.time);
  }
  const frames=Array.from({length:31},(_,i)=>{
    const time=(5+i)/20;
    return [py+sample('position','y',time),pz+sample('position','z',time),group.rotation[0]+sample('rotation','x',time)];
  });
  if (track.name.startsWith('卷帘片') && Math.abs(frames.at(-1)[2])>.001) throw Error(track.name);
  return `        // ${track.name}\n        {${[py,pz,...frames.flat()].map(n=>round(n)+'f').join(', ')}}`;
});
write(`${root}src/main/java/com/vaporeora/vaporeoramod/client/LargeCrucibleMotion.java`, `package com.vaporeora.vaporeoramod.client;

// Generated by tools/generate_large_crucible_assets.mjs. Pivot Y/Z, then frames of Y/Z/X angle.
final class LargeCrucibleMotion
{
    static final float[][] TRACKS = {
${rows.join(',\n')}
    };
}
`);
