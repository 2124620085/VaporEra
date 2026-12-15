/*
 * Generates assets for the specialized liquid fertilizers:
 *   - models/item/bucket/{fish,feather,potassium}_fertilizer.json
 *   - models/block/fluid/{fish,feather,potassium}_fertilizer.json
 *   - blockstates/{fish,feather,potassium}_fertilizer.json
 * The in-world still/flow textures are reused from the existing liquid
 * fertilizer; each fluid type gets its own client tint.
 * Run from the project root: node tools/generate_liquid_fertilizer_assets.js
 */
const writeBucket = require('./write_bucket');
const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '..');
const assets = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora');
const models = path.join(assets, 'models');
const blockstates = path.join(assets, 'blockstates');

function writeJson(file, data) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(data, null, 2) + '\n');
}

const FLUIDS = [
  'fish_fertilizer',
  'feather_fertilizer',
  'manure_fertilizer',
  'mixed_fertilizer',
  'potassium_fertilizer',
  'nitrogen_solution',
  'phosphorus_solution',
  'potassium_solution',
];

for (const id of FLUIDS) {
  writeBucket(id);

  writeJson(path.join(models, 'block', 'fluid', `${id}.json`), {
    textures: {
      particle: 'vaporeora:block/liquid_fertilizer_still',
      flow: 'vaporeora:block/liquid_fertilizer_flow',
    },
  });

  writeJson(path.join(blockstates, `${id}.json`), {
    variants: {
      '': {
        model: `vaporeora:block/fluid/${id}`,
      },
    },
  });
}

console.log('Generated specialized liquid fertilizer assets.');
