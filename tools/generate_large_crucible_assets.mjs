import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('../', import.meta.url));
const assets = `${root}src/main/resources/assets/vaporeora`;
const data = `${root}src/main/resources/data/vaporeora`;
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

const round = value => Math.round(value * 10000) / 10000;
const isBasin = element => element.name.startsWith('Raised_basin_');
const isLid = element => /^(Sliding_lid|Lid_|Handle_)/.test(element.name);
const unlit = /^(Bath(?:_|$)|Caught_metal|Gold_metal_stream|Falling_stream|Coal_glow|Heat_inside_lower_glow)/;
function convert(element, transform) {
  if (element.rotation?.some(value => value !== 0)) throw new Error(`Unexpected rotation: ${element.name}`);
  const from = transform(...element.from).map(round);
  const to = transform(...element.to).map(round);
  if ([...from, ...to].some(value => value < -16 || value > 32)) throw new Error(`Model bounds: ${element.name}`);
  const faces = Object.fromEntries(Object.entries(element.faces).map(([name, face]) => [name, {
    texture: '#palette',
    uv: face.uv.map((value, index) => round(value * 16 / (index % 2 ? source.resolution.height : source.resolution.width))),
  }]));
  return { from, to, faces };
}

function model(name, elements) {
  json(`${assets}/models/block/${name}.json`, {
    parent: 'minecraft:block/block', ambientocclusion: false,
    textures: { palette, particle: palette }, elements,
  });
}

function basinCoordinates(x, y, z) {
  return [x * 16 / 18 + 8, y, (z + 44) * 16 / 19];
}

const basin = source.elements.filter(isBasin);
if (basin.length !== 13) throw new Error(`Expected 13 catch basin elements, got ${basin.length}`);
model('large_crucible_basin', basin.map(element => convert(element, basinCoordinates)));
const lid = source.elements.filter(isLid);
model('large_crucible_lid', lid.map(element => convert(element, (x, y, z) => [x / 3, y / 3, z / 3])));
const leaf = lid.find(element => element.name === 'Sliding_lid');
model('large_crucible_lid_extension', [convert(leaf, (x, y, z) => [x * 0.98 / 3, (44.7 + (y - 44.9) * 0.85) / 3, z / 3])]);
const troughPieces = new Set(['Trough_base', 'Trough_left_wall', 'Trough_right_wall']);
model('large_crucible_assembled', source.elements.filter(element => !isBasin(element) && !isLid(element) && !unlit.test(element.name))
  .map(element => troughPieces.has(element.name) ? { ...element, from: [element.from[0], element.from[1], element.from[2] + 5] } : element)
  .map(element => convert(element, (x, y, z) => [x / 3, y / 3, z / 3])));

const ids = ['large_crucible', 'large_crucible_casing', 'large_crucible_basin'];
json(`${assets}/models/block/large_crucible_casing.json`, {
  parent: 'minecraft:block/cube_all', textures: { all: 'minecraft:block/bricks' },
});
json(`${assets}/models/block/large_crucible.json`, {
  parent: 'minecraft:block/orientable',
  textures: { top: 'minecraft:block/bricks', side: 'minecraft:block/bricks', front: 'minecraft:block/furnace_front' },
});

for (const id of ids) {
  const blockModel = `vaporeora:block/${id}`;
  const variants = {};
  for (const formed of [false, true]) {
    if (id === 'large_crucible') {
      for (const [facing, y] of [['north', 0], ['east', 90], ['south', 180], ['west', 270]]) {
        for (const closed of [false, true]) variants[`facing=${facing},formed=${formed},lid_closed=${closed}`] = { model: blockModel, y };
      }
    } else {
      variants[`formed=${formed}`] = { model: blockModel };
    }
  }
  json(`${assets}/blockstates/${id}.json`, { variants });
  json(`${assets}/models/item/${id}.json`, { parent: blockModel });
  json(`${data}/loot_table/blocks/${id}.json`, {
    type: 'minecraft:block', pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name: `vaporeora:${id}` }],
      conditions: [{ condition: 'minecraft:survives_explosion' }] }],
  });
}
