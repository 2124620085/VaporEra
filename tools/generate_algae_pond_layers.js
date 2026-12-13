/**
 * Generates the four-layer algae mat / pond sediment models and blockstates.
 *
 * Mat layers stack flat pads at increasing heights, like a stack of lily pads.
 * Sediment layers grow taller mud. Run from the project root:
 *   node tools/generate_algae_pond_layers.js
 */
const fs = require('fs');
const path = require('path');

const ROOT = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'vaporeora');
const MODELS = path.join(ROOT, 'models', 'block');
const BLOCKSTATES = path.join(ROOT, 'blockstates');

const FLOATING = {
  fresh: 'tfc:block/plant/green_algae/green_algae',
  marine: 'tfc:block/plant/laminaria/small',
  starved_p: 'minecraft:block/dead_bush',
  starved_k: 'minecraft:block/fern',
  rich_p: 'minecraft:block/azalea_leaves',
  rich_k: 'minecraft:block/flowering_azalea_leaves',
  harmful: 'minecraft:block/brown_mushroom_block',
};

const SEDIMENT = {
  basic: 'minecraft:block/mud',
  rich_p: 'minecraft:block/clay',
  rich_k: 'minecraft:block/muddy_mangrove_roots_top',
  harmful: 'minecraft:block/soul_soil',
  fish_feces: 'minecraft:block/podzol_top',
};

const write = (file, value) => fs.writeFileSync(file, JSON.stringify(value, null, 2) + '\n');

function floatingPlane(height)
{
  return {
    from: [0, height, 0],
    to: [16, height, 16],
    faces: {
      up: { uv: [16, 0, 0, 16], texture: '#pad' },
      down: { uv: [16, 16, 0, 0], texture: '#pad' },
    },
  };
}

function matGeometry(layers)
{
  return {
    ambientocclusion: false,
    textures: { particle: '#pad' },
    elements: Array.from({ length: layers }, (_, i) => floatingPlane(0.25 + 0.5 * i)),
  };
}

function sedimentGeometry(layers)
{
  const height = 3 * layers;
  return {
    elements: [{
      from: [0, 0, 0],
      to: [16, height, 16],
      faces: {
        down: { texture: '#mud' },
        up: { texture: '#mud' },
        north: { texture: '#mud' },
        south: { texture: '#mud' },
        west: { texture: '#mud' },
        east: { texture: '#mud' },
      },
    }],
  };
}

for (let layers = 1; layers <= 4; layers++)
{
  write(path.join(MODELS, `algae_mat_layers_${layers}.json`), matGeometry(layers));
  write(path.join(MODELS, `pond_sediment_layers_${layers}.json`), sedimentGeometry(layers));

  for (const [type, texture] of Object.entries(FLOATING))
  {
    write(path.join(MODELS, `algae_mat_${type}_${layers}.json`), {
      parent: `vaporeora:block/algae_mat_layers_${layers}`,
      render_type: 'minecraft:cutout',
      textures: { pad: texture },
    });
  }
  for (const [type, texture] of Object.entries(SEDIMENT))
  {
    write(path.join(MODELS, `pond_sediment_${type}_${layers}.json`), {
      parent: `vaporeora:block/pond_sediment_layers_${layers}`,
      textures: { mud: texture, particle: texture },
    });
  }
}

const matVariants = {};
for (const type of ['fresh', 'marine', 'starved_p', 'starved_k', 'rich_p', 'rich_k', 'harmful'])
{
  for (let layers = 1; layers <= 4; layers++)
  {
    matVariants[`type=${type},layers=${layers}`] = { model: `vaporeora:block/algae_mat_${type}_${layers}` };
  }
}
for (let layers = 1; layers <= 4; layers++)
{
  matVariants[`type=edible,layers=${layers}`] = { model: 'vaporeora:block/algae_mat_edible' };
}

const sedimentVariants = {};
for (const type of Object.keys(SEDIMENT))
{
  for (let layers = 1; layers <= 4; layers++)
  {
    sedimentVariants[`type=${type},layers=${layers}`] = { model: `vaporeora:block/pond_sediment_${type}_${layers}` };
  }
}

write(path.join(BLOCKSTATES, 'algae_mat.json'), { variants: matVariants });
write(path.join(BLOCKSTATES, 'pond_sediment.json'), { variants: sedimentVariants });

const roeModels = path.join(ROOT, 'models', 'item', 'roe');
fs.mkdirSync(roeModels, { recursive: true });
const fish = [
  'bluegill', 'crappie', 'lake_trout', 'largemouth_bass', 'rainbow_trout', 'salmon',
  'smallmouth_bass', 'northern_pike', 'burbot', 'arctic_char', 'muksun', 'tilapia',
  'spotted_gudgeon', 'peacock_bass', 'pacu', 'red_piranha', 'cod', 'tropical_fish', 'pufferfish',
];
for (const species of fish)
{
  write(path.join(roeModels, `${species}.json`), {
    parent: 'minecraft:item/generated',
    textures: { layer0: 'minecraft:item/magma_cream' },
  });
}

console.log('Generated layered algae mat and pond sediment assets.');
