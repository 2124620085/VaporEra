/*
 * Generates the redesigned pit kiln (窖团法) recipe set.
 *
 * Design (2026-11-11):
 *   - 4 ore powder + 1 binder + 100 mB water -> 1 small micelle
 *   - 5 small micelles -> 1 large micelle
 *   - large micelle -> fire pit 800C -> 1 kiln briquette
 *   - briquette + hammer -> 3 rounds x 3 hits, slag may drop each round,
 *     then 1 fragment + 1 byproduct on the final round
 *   - fragment -> TFC crucible 100 mB metal
 *   - 5 x 4 = 20 powder -> 100 mB, matching vanilla TFC's 5 mB per powder
 *   - sulfide first stage: 20 sulfide powder -> 20 oxide powder + 1 byproduct
 *   - no 50% bonus, no probabilistic byproducts
 *
 * Run from the project root:
 *   node tools/generate_pit_kiln_recipes.js
 */
const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '..');
const recipeRoot = path.join(root, 'src', 'main', 'resources', 'data', 'vaporeora', 'recipe');
const tagRoot = path.join(root, 'src', 'main', 'resources', 'data', 'vaporeora', 'tags', 'item');

const BINDER_TAG = 'vaporeora:kiln_binder';
const SMALL_MICELLES_PER_LARGE = 5;
const POWDER_PER_MICELLE = 4;
const OXIDE_PER_SULFIDE_BATCH = SMALL_MICELLES_PER_LARGE * POWDER_PER_MICELLE; // 20
const FRAGMENT_METAL_MB = 100;
const HITS_PER_HAMMER_ROUND = 3;
const HAMMER_ROUNDS = 3;

/*
 * feed tag, item suffix, either a fragment (oxide route) or an oxide result
 * (sulfide route), the fragment byproduct, and the fragment's metal/melt.
 */
const FEEDS = [
  {
    tag: 'copper_oxide',
    name: 'copper',
    fragment: 'copper',
    metal: 'tfc:metal/copper',
    slagMetal: 'copper',
    melt: 1080,
    byproduct: 'vaporeora:powder/zinc_bloom',
  },
  {
    tag: 'copper_sulfide',
    name: 'copper_sulfide',
    slagMetal: 'copper',
    oxide: 'tfc:powder/malachite',
    byproduct: 'vaporeora:powder/zinc_bloom',
  },
  {
    tag: 'iron',
    name: 'iron',
    fragment: 'iron',
    metal: 'tfc:metal/cast_iron',
    slagMetal: 'iron',
    melt: 1535,
    byproduct: 'vaporeora:powder/nickel_oxide',
  },
  {
    tag: 'tin',
    name: 'tin',
    fragment: 'tin',
    metal: 'tfc:metal/tin',
    slagMetal: 'tin',
    melt: 230,
    byproduct: 'tfc:powder/magnetite',
  },
  {
    tag: 'bismuth_oxide',
    name: 'bismuth',
    fragment: 'bismuth',
    metal: 'tfc:metal/bismuth',
    slagMetal: 'bismuth',
    melt: 270,
    byproduct: 'vaporeora:powder/lead_oxide',
  },
  {
    tag: 'bismuth_sulfide',
    name: 'bismuth_sulfide',
    slagMetal: 'bismuth',
    oxide: 'vaporeora:powder/bismite',
    byproduct: 'vaporeora:powder/lead_oxide',
  },
  {
    tag: 'zinc_oxide',
    name: 'zinc',
    fragment: 'zinc',
    metal: 'tfc:metal/zinc',
    slagMetal: 'zinc',
    melt: 420,
    byproduct: 'vaporeora:powder/lead_oxide',
  },
  {
    tag: 'zinc_sulfide',
    name: 'zinc_sulfide',
    slagMetal: 'zinc',
    oxide: 'vaporeora:powder/zinc_bloom',
    byproduct: 'vaporeora:powder/lead_oxide',
  },
  {
    tag: 'nickel_oxide',
    name: 'nickel',
    fragment: 'nickel',
    metal: 'tfc:metal/nickel',
    slagMetal: 'nickel',
    melt: 1453,
    byproduct: 'tfc:powder/magnetite',
  },
  {
    tag: 'nickel_composite',
    name: 'nickel_composite',
    slagMetal: 'nickel',
    oxide: 'vaporeora:powder/nickel_oxide',
    byproduct: 'tfc:powder/magnetite',
  },
];

function writeJson(file, value) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(value, null, 2) + '\n');
  console.log('Generated', path.relative(root, file));
}

function mixingBowl(feed) {
  return {
    type: 'firmalife:mixing_bowl',
    fluid_ingredients: {
      amount: 100,
      fluid: 'minecraft:water',
    },
    item_ingredients: [
      { tag: `vaporeora:kiln_feed/${feed.tag}` },
      { tag: `vaporeora:kiln_feed/${feed.tag}` },
      { tag: `vaporeora:kiln_feed/${feed.tag}` },
      { tag: `vaporeora:kiln_feed/${feed.tag}` },
      { tag: BINDER_TAG },
    ],
    result_item: {
      count: 1,
      id: `vaporeora:micelle/${feed.name}`,
    },
  };
}

function largeMicelle(feed) {
  const micelle = { item: `vaporeora:micelle/${feed.name}` };
  return {
    type: 'minecraft:crafting_shapeless',
    category: 'misc',
    ingredients: Array.from({ length: SMALL_MICELLES_PER_LARGE }, () => ({ ...micelle })),
    result: {
      count: 1,
      id: `vaporeora:large_micelle/${feed.name}`,
    },
  };
}

function briquette(feed) {
  return {
    type: 'tfc:heating',
    ingredient: {
      item: `vaporeora:large_micelle/${feed.name}`,
    },
    result_item: {
      count: 1,
      id: `vaporeora:kiln_briquette/${feed.name}`,
    },
    temperature: 800,
  };
}

function hammerAnvil(feed) {
  const base = {
    type: 'vaporeora:hammer_anvil',
    input: {
      item: `vaporeora:kiln_briquette/${feed.name}`,
    },
    tool: {
      tag: 'c:tools/hammer',
    },
    byproduct: {
      count: 1,
      id: feed.byproduct,
    },
    tool_damage: 1,
    hits: HITS_PER_HAMMER_ROUND,
    rounds: HAMMER_ROUNDS,
    round_slag: {
      metal: feed.slagMetal,
      metal_mb: 0,
      source: 'kiln',
    },
    round_byproduct_chance: 0.5,
  };

  if (feed.fragment) {
    return {
      ...base,
      result: {
        count: 1,
        id: `vaporeora:kiln_fragment/${feed.fragment}`,
      },
    };
  }

  return {
    ...base,
    result: {
      count: OXIDE_PER_SULFIDE_BATCH,
      id: feed.oxide,
    },
  };
}

function fragmentHeating(feed) {
  return {
    type: 'tfc:heating',
    ingredient: {
      item: `vaporeora:kiln_fragment/${feed.fragment}`,
    },
    result_fluid: {
      amount: FRAGMENT_METAL_MB,
      id: feed.metal,
    },
    temperature: feed.melt,
  };
}

// Binder: clay ball or straw. Both are early-game, non-food binders.
writeJson(path.join(tagRoot, 'kiln_binder.json'), {
  replace: false,
  values: [
    'minecraft:clay_ball',
    'tfc:straw',
  ],
});

// The new roasting chain produces copper oxide; let the pit kiln accept it too.
writeJson(path.join(tagRoot, 'kiln_feed', 'copper_oxide.json'), {
  replace: false,
  values: [
    'tfc:powder/malachite',
    'vaporeora:powder/copper_oxide',
  ],
});

let mixingCount = 0;
let largeCount = 0;
let briquetteCount = 0;
let hammerCount = 0;
let fragmentCount = 0;

for (const feed of FEEDS) {
  writeJson(path.join(recipeRoot, 'mixing_bowl', `${feed.tag}.json`), mixingBowl(feed));
  mixingCount++;

  writeJson(path.join(recipeRoot, 'crafting', `kiln_large_micelle_${feed.name}.json`), largeMicelle(feed));
  largeCount++;

  writeJson(path.join(recipeRoot, 'heating', `kiln_briquette_${feed.name}.json`), briquette(feed));
  briquetteCount++;

  writeJson(path.join(recipeRoot, 'hammer_anvil', `${feed.name}.json`), hammerAnvil(feed));
  hammerCount++;

  if (feed.fragment) {
    writeJson(path.join(recipeRoot, 'heating', `kiln_fragment_${feed.fragment}.json`), fragmentHeating(feed));
    fragmentCount++;
  }
}

console.log('');
console.log(`Pit kiln recipes generated:`);
console.log(`  mixing bowl:      ${mixingCount}`);
console.log(`  large micelle:    ${largeCount}`);
console.log(`  kiln briquette:   ${briquetteCount}`);
console.log(`  hammer anvil:     ${hammerCount}`);
console.log(`  fragment heating: ${fragmentCount}`);
console.log(`  total:            ${mixingCount + largeCount + briquetteCount + hammerCount + fragmentCount}`);
console.log('');
console.log(`Each batch: ${SMALL_MICELLES_PER_LARGE} x ${POWDER_PER_MICELLE} = ${OXIDE_PER_SULFIDE_BATCH} powder -> ${FRAGMENT_METAL_MB} mB metal.`);
