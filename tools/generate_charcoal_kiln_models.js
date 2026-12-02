/*
 * Generates the charcoal kiln core models and blockstate.
 *
 * The core is split into two layers, following the way GregTech Modern's
 * multiblock parts work:
 *   - base: a full cube using the wall material (vanilla bricks / TFC fire bricks)
 *   - overlay: a transparent door/arch plane on the front face
 *
 * The block entity picks SHELL=bricks or SHELL=fire_bricks from the 17 wall
 * blocks, so one model set covers both materials.
 *
 * Run from the project root: node tools/generate_charcoal_kiln_models.js
 */
const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '..');
const assets = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora');
const blockModels = path.join(assets, 'models', 'block');
const blockstates = path.join(assets, 'blockstates');

const MODELS = {
  'charcoal_kiln': {
    base: 'minecraft:block/bricks',
    overlay: 'vaporeora:block/charcoal_kiln_door',
  },
  'charcoal_kiln_lit': {
    base: 'minecraft:block/bricks',
    overlay: 'vaporeora:block/charcoal_kiln_door_lit',
  },
  'charcoal_kiln_fire_bricks': {
    base: 'tfc:block/fire_bricks',
    overlay: 'vaporeora:block/charcoal_kiln_door',
  },
  'charcoal_kiln_fire_bricks_lit': {
    base: 'tfc:block/fire_bricks',
    overlay: 'vaporeora:block/charcoal_kiln_door_lit',
  },
};

const FACING_ROTATION = {
  north: 0,
  east: 90,
  south: 180,
  west: 270,
};

const baseModel = {
  parent: 'minecraft:block/block',
  render_type: 'minecraft:cutout',
  textures: {
    particle: '#base',
    base: 'minecraft:block/bricks',
    overlay: 'vaporeora:block/charcoal_kiln_door',
  },
  elements: [
    {
      // Full cube inset by 0.01 so the front overlay at z=0 never z-fights.
      from: [0, 0, 0.01],
      to: [16, 16, 16],
      faces: {
        north: { uv: [0, 0, 16, 16], texture: '#base', cullface: 'north' },
        east: { uv: [0, 0, 16, 16], texture: '#base', cullface: 'east' },
        south: { uv: [0, 0, 16, 16], texture: '#base', cullface: 'south' },
        west: { uv: [0, 0, 16, 16], texture: '#base', cullface: 'west' },
        up: { uv: [0, 0, 16, 16], texture: '#base', cullface: 'up' },
        down: { uv: [0, 0, 16, 16], texture: '#base', cullface: 'down' },
      },
    },
    {
      // Front door/arch overlay. Transparent pixels let the base material show.
      from: [0, 0, 0],
      to: [16, 16, 0],
      faces: {
        north: { uv: [0, 0, 16, 16], texture: '#overlay', cullface: 'north' },
      },
    },
  ],
};

function writeJson(file, value) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(value, null, 2) + '\n');
  console.log('Generated ' + file);
}

writeJson(path.join(blockModels, 'charcoal_kiln_base.json'), baseModel);

for (const [name, textures] of Object.entries(MODELS)) {
  writeJson(path.join(blockModels, name + '.json'), {
    parent: 'vaporeora:block/charcoal_kiln_base',
    textures,
  });
}

const variants = {};
for (const shell of ['bricks', 'fire_bricks']) {
  for (const lit of [false, true]) {
    let model = 'vaporeora:block/charcoal_kiln';
    if (shell === 'fire_bricks') {
      model = lit ? 'vaporeora:block/charcoal_kiln_fire_bricks_lit'
        : 'vaporeora:block/charcoal_kiln_fire_bricks';
    } else if (lit) {
      model = 'vaporeora:block/charcoal_kiln_lit';
    }

    for (const [facing, y] of Object.entries(FACING_ROTATION)) {
      const key = 'facing=' + facing + ',lit=' + lit + ',shell=' + shell;
      variants[key] = y === 0 ? { model } : { model, y };
    }
  }
}

writeJson(path.join(blockstates, 'charcoal_kiln.json'), { variants });
