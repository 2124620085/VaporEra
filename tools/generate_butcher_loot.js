/*
 * Generates animal byproduct loot tables, global loot modifiers, and the list
 * of animals whose drops are collected in carcasses.
 *
 * Run from the project root: node tools/generate_butcher_loot.js
 *
 * Design notes:
 * - TFC's own tables are never overwritten. Each modifier uses neoforge:add_table
 *   with a neoforge:loot_table_id condition, so TFC meat/hide/bone and other mods'
 *   modifiers (e.g. Firmalife rennet) keep working.
 * - Livestock counts use tfc:animal_yield. Wild prey and small birds use
 *   fixed or uniform counts.
 * - Both pools use tfc:not_predated: an animal eaten by a predator leaves no
 *   usable fat or offal.
 */
const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '..');
const data = path.join(root, 'src', 'main', 'resources', 'data');
const lootTableDir = path.join(data, 'vaporeora', 'loot_table', 'entities', 'butcher');
const modifierDir = path.join(data, 'vaporeora', 'loot_modifiers', 'animal_byproducts');
const glmIndex = path.join(data, 'neoforge', 'loot_modifiers', 'global_loot_modifiers.json');
const carcassTag = path.join(data, 'vaporeora', 'tags', 'entity_type', 'carcass_animals.json');

// Each group maps to one shared byproduct table. Counts are expressed as
// tfc:animal_yield min -> max(range). min is what the smallest animal yields,
// max is a uniform range for the largest animal.
const GROUPS = {
  large_ruminant: {
    animals: ['cow', 'yak', 'musk_ox'],
    fat: { min: 1.0, range: [2.0, 4.0] },
    offal: { min: 1.0, range: [1.0, 2.0] },
  },
  pig: {
    animals: ['pig'],
    fat: { min: 1.0, range: [3.0, 5.0] },
    offal: { min: 1.0, range: [1.0, 2.0] },
  },
  medium_mammal: {
    animals: ['sheep', 'goat', 'alpaca'],
    fat: { min: 1.0, range: [1.0, 3.0] },
    offal: { min: 1.0, range: [1.0, 2.0] },
  },
  equine_camelid: {
    animals: ['horse', 'donkey', 'mule', 'dromedary_camel', 'bactrian_camel'],
    fat: { min: 1.0, range: [1.0, 3.0] },
    offal: { min: 1.0, range: [1.0, 2.0] },
  },
  bird: {
    animals: ['chicken', 'duck', 'quail', 'grouse', 'pheasant', 'turkey', 'peafowl'],
    fat: { type: 'uniform', min: 0.0, max: 1.0 },
    offal: { type: 'constant', value: 1 },
  },
  wild_large: {
    animals: ['bison', 'moose'],
    fat: { type: 'uniform', min: 2, max: 4 },
    offal: { type: 'uniform', min: 1, max: 2 },
  },
  wild_medium: {
    animals: ['wildebeest', 'bongo', 'gazelle', 'deer', 'caribou'],
    fat: { type: 'uniform', min: 1, max: 2 },
    offal: { type: 'constant', value: 1 },
  },
  wild_boar: {
    animals: ['boar'],
    fat: { type: 'uniform', min: 2, max: 3 },
    offal: { type: 'constant', value: 1 },
  },
  wild_small: {
    animals: ['rabbit'],
    fat: { type: 'uniform', min: 0, max: 1 },
    offal: { type: 'constant', value: 1 },
  },
};

function writeJson(file, value) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(value, null, 2) + '\n');
}

function countProvider(spec) {
  if (spec.type === 'constant') return spec.value;
  if (spec.type === 'uniform') {
    return {
      type: 'minecraft:uniform',
      min: spec.min,
      max: spec.max,
    };
  }
  return {
    type: 'tfc:animal_yield',
    min: spec.min,
    max: {
      type: 'minecraft:uniform',
      min: spec.range[0],
      max: spec.range[1],
    },
  };
}

function itemEntry(item, spec) {
  return {
    type: 'minecraft:item',
    name: item,
    functions: [
      {
        function: 'minecraft:set_count',
        add: false,
        count: countProvider(spec),
      },
    ],
  };
}

function pool(item, spec) {
  return {
    rolls: 1.0,
    bonus_rolls: 0.0,
    conditions: [{ condition: 'tfc:not_predated' }],
    entries: [itemEntry(item, spec)],
  };
}

function butcherTable(group, def) {
  return {
    type: 'minecraft:entity',
    pools: [
      pool('vaporeora:animal_fat', def.fat),
      pool('vaporeora:animal_offal', def.offal),
    ],
    random_sequence: 'vaporeora:entities/butcher/' + group,
  };
}

function modifier(animal, table) {
  return {
    type: 'neoforge:add_table',
    conditions: [
      {
        condition: 'neoforge:loot_table_id',
        loot_table_id: 'tfc:entities/' + animal,
      },
    ],
    table: table,
  };
}

const entries = [];
const carcassAnimals = [];

// TFC fish loot already supplies the corresponding raw food.
const PREDATORY_FISH = [
  'northern_pike', 'red_piranha', 'burbot', 'peacock_bass', 'largemouth_bass',
  'smallmouth_bass', 'lake_trout', 'salmon', 'cod',
];

for (const [group, def] of Object.entries(GROUPS)) {
  const table = 'vaporeora:entities/butcher/' + group;
  writeJson(path.join(lootTableDir, group + '.json'), butcherTable(group, def));
  console.log('Generated loot_table/entities/butcher/' + group + '.json');

  for (const animal of def.animals) {
    const id = 'animal_byproducts/' + animal;
    writeJson(path.join(modifierDir, animal + '.json'), modifier(animal, table));
    entries.push('vaporeora:' + id);
    carcassAnimals.push('tfc:' + animal);
    console.log('Generated loot_modifiers/' + id + '.json');
  }
}

writeJson(glmIndex, { replace: false, entries });
console.log('Generated neoforge/loot_modifiers/global_loot_modifiers.json');
writeJson(carcassTag, { values: [...carcassAnimals, ...PREDATORY_FISH.map(fish => 'tfc:' + fish)] });
console.log('Generated vaporeora/tags/entity_type/carcass_animals.json');
