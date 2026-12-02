/*
 * Converts the Blockbench compost tower model into Java block models.
 *
 * The source .bbmodel is the skill-workspace model copied to
 * references/models/compost_tower.bbmodel. The lit model keeps the firebox
 * embers/flames; the unlit model omits those cubes so the firebox looks empty.
 *
 * Run from the project root: node tools/generate_compost_tower_model.js
 */
const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '..');
const source = path.join(root, 'references', 'models', 'compost_tower.bbmodel');
const blockModelDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'models', 'block');
const itemModelDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'models', 'item');
const blockstateDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'blockstates');

const bb = JSON.parse(fs.readFileSync(source, 'utf8'));
const TEXTURE = 'vaporeora:block/compost_tower_palette';
const FIRE_CUBES = new Set([
  'fb_ember_1',
  'fb_ember_2',
  'fb_ember_3',
  'fb_flame_1',
  'fb_flame_2',
  'fb_back_glow',
  'fb_back_ember',
]);

function round(value) {
  return Number(value.toFixed(4));
}

function toJavaElement(element) {
  const from = [round(element.from[0] + 8), round(element.from[1]), round(element.from[2] + 8)];
  const to = [round(element.to[0] + 8), round(element.to[1]), round(element.to[2] + 8)];
  const faces = {};
  for (const [name, face] of Object.entries(element.faces || {})) {
    if (!face.uv) continue;
    const out = {
      uv: face.uv.map(value => round(value / 8)),
      texture: '#0',
    };
    if (face.cullface) out.cullface = face.cullface;
    if (face.rotation) out.rotation = face.rotation;
    faces[name] = out;
  }
  return { from, to, faces };
}

function buildModel(includeFire) {
  const elements = bb.elements
    .filter(element => includeFire || !FIRE_CUBES.has(element.name))
    .map(toJavaElement);
  return {
    parent: 'minecraft:block/block',
    ambientocclusion: false,
    textures: {
      '0': TEXTURE,
      particle: TEXTURE,
    },
    elements,
  };
}

function writeJson(file, value) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(value, null, 2) + '\n');
}

function facingVariants(model) {
  return {
    'facing=north': { model },
    'facing=south': { model, y: 180 },
    'facing=west': { model, y: 270 },
    'facing=east': { model, y: 90 },
  };
}

function litBlockstate() {
  const unlit = facingVariants('vaporeora:block/compost_tower');
  const lit = facingVariants('vaporeora:block/compost_tower_lit');
  const variants = {};
  for (const [key, value] of Object.entries(unlit)) variants[`${key},lit=false`] = value;
  for (const [key, value] of Object.entries(lit)) variants[`${key},lit=true`] = value;
  return { variants };
}

writeJson(path.join(blockModelDir, 'compost_tower.json'), buildModel(false));
writeJson(path.join(blockModelDir, 'compost_tower_lit.json'), buildModel(true));
writeJson(path.join(blockModelDir, 'compost_tower_top.json'), {
  textures: { particle: TEXTURE },
  elements: [],
});
writeJson(path.join(blockstateDir, 'compost_tower.json'), litBlockstate());
writeJson(path.join(blockstateDir, 'compost_tower_top.json'), {
  variants: { '': { model: 'vaporeora:block/compost_tower_top' } },
});
writeJson(path.join(itemModelDir, 'compost_tower.json'), {
  parent: 'vaporeora:block/compost_tower',
});

console.log('Generated compost tower Java models and blockstates.');
