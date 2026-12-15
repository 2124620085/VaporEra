import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('../', import.meta.url));
const assets = `${root}src/main/resources/assets/vaporeora`;
const source = JSON.parse(readFileSync(`${root}references/models/compost_tower_large.bbmodel`, 'utf8'));
const texture = source.textures[0].source;
const palette = 'vaporeora:block/compost_tower_large';

function write(file, content) {
  mkdirSync(dirname(file), { recursive: true });
  writeFileSync(file, content);
}

function json(file, content) {
  write(file, `${JSON.stringify(content, null, 2)}\n`);
}

if (!texture.startsWith('data:image/png;base64,')) throw new Error('Missing embedded palette');
write(`${assets}/textures/block/compost_tower_large.png`, Buffer.from(texture.split(',')[1], 'base64'));
const dir = `${assets}/models/block`;
const round = n => +n.toFixed(7);
// Cube corners use XYZ bits. Each face starts at its upper left, viewed from outside.
const corners = {north:[6,2,0,4],south:[3,7,5,1],west:[2,3,1,0],east:[7,6,4,5],up:[2,6,7,3],down:[1,5,4,0]};
function emit(part, elements, transform) {
  if (!elements.length) throw Error(part);
  const name = `compost_tower_${part}`;
  const lines = ['mtllib compost_tower.mtl', `o ${name}`, 'usemtl body'];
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
  json(part === 'inventory' ? assets + '/models/item/compost_tower.json' : dir + '/' + name + '.json', model);
}
write(dir + '/compost_tower.mtl', 'newmtl body\nKd 1 1 1\nmap_Kd ' + palette + '\n');
const embers = new Set();
const shaft = new Set();
function visit(nodes, glowing = false, moving = false) {
  for (const node of nodes) {
    if (typeof node === 'string') {
      if (glowing) embers.add(node);
      if (moving) shaft.add(node);
    } else {
      const group = source.groups.find(g => g.uuid === node.uuid);
      visit(node.children, glowing || group.name.includes('\u4f59\u70ec'), moving || group.name.startsWith('08 '));
    }
  }
}
visit(source.outliner);
if (!embers.size) throw Error('Missing firebox embers');
const cold = source.elements.filter(e => !embers.has(e.uuid));
const world = ([x,y,z]) => [x/16 + 0.5, y/16, z/16 + 0.5];
const fixed = source.elements.filter(e => !shaft.has(e.uuid));
if (shaft.size !== 31) throw Error('Unexpected shaft group size ' + shaft.size);
emit('large', fixed.filter(e => !embers.has(e.uuid)), world);
emit('large_lit', fixed, world);
// Origin at the middle of the top port, four blocks above the controller.
emit('shaft', source.elements.filter(e => shaft.has(e.uuid)), ([x,y,z]) => [x/16, y/16 - 4, z/16]);
emit('inventory', cold, ([x,y,z]) => [x/80 + 0.5, y/80, z/80 + 0.5]);
const variants = {};
for (const large of [false,true]) for (const lit of [false,true]) {
  ['north','east','south','west'].forEach((facing,i) => {
    const model = 'vaporeora:block/compost_tower' + (large ? '_large' : '') + (lit ? '_lit' : '');
    variants['facing=' + facing + ',large=' + large + ',lit=' + lit] = { model, y: i * 90 };
  });
}
json(assets + '/blockstates/compost_tower.json', { variants });
json(assets + '/blockstates/compost_tower_part.json', { variants: {'': {model:'vaporeora:block/compost_tower_top'}} });
