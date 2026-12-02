/*
 * Generates placeholder niter-field assets:
 *   - block/loam.png, niter_overlay_0..3.png, rich_nitrate_soil.png, niter_pile.png
 *   - item/niter_soil.png, manure.png, bucket/urine|niter_liquor overlays
 *   - fluid still/flow textures
 *   - blockstates/models for niter_pile, niter_field, rich_nitrate_soil, fluids
 * Run from the project root: node tools/generate_niter_assets.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const assets = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora');
const texBlock = path.join(assets, 'textures', 'block');
const texItem = path.join(assets, 'textures', 'item');
const models = path.join(assets, 'models');
const blockstates = path.join(assets, 'blockstates');

const CRC_TABLE = (() => {
  const table = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) c = (c & 1) ? (0xEDB88320 ^ (c >>> 1)) : (c >>> 1);
    table[n] = c >>> 0;
  }
  return table;
})();

function crc32(buf) {
  let c = 0xFFFFFFFF;
  for (let i = 0; i < buf.length; i++) c = CRC_TABLE[(c ^ buf[i]) & 0xFF] ^ (c >>> 8);
  return (c ^ 0xFFFFFFFF) >>> 0;
}

function chunk(type, data) {
  const typeBuf = Buffer.from(type, 'ascii');
  const length = Buffer.alloc(4);
  length.writeUInt32BE(data.length, 0);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(Buffer.concat([typeBuf, data])), 0);
  return Buffer.concat([length, typeBuf, data, crc]);
}

function writePng(file, width, height, pixels) {
  const raw = Buffer.alloc((width * 4 + 1) * height);
  for (let y = 0; y < height; y++) {
    const rowStart = y * (width * 4 + 1);
    raw[rowStart] = 0;
    pixels.copy(raw, rowStart + 1, y * width * 4, (y + 1) * width * 4);
  }
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(width, 0);
  ihdr.writeUInt32BE(height, 4);
  ihdr[8] = 8;
  ihdr[9] = 6;
  const png = Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]),
    chunk('IHDR', ihdr),
    chunk('IDAT', zlib.deflateSync(raw)),
    chunk('IEND', Buffer.alloc(0)),
  ]);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, png);
}

function canvas(w = 16, h = 16) {
  const pixels = Buffer.alloc(w * h * 4);
  const set = (x, y, c) => {
    if (x < 0 || x >= w || y < 0 || y >= h) return;
    pixels.set(c, (y * w + x) * 4);
  };
  const rect = (x, y, rw, rh, c) => {
    for (let yy = y; yy < y + rh; yy++) for (let xx = x; xx < x + rw; xx++) set(xx, yy, c);
  };
  return { pixels, set, rect };
}

function writeJson(file, data) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(data, null, 2) + '\n');
}

const CLEAR = [0, 0, 0, 0];
const LOAM = [122, 92, 62, 255];
const LOAM_LIGHT = [146, 112, 76, 255];
const LOAM_DARK = [96, 70, 46, 255];
const ASH = [154, 150, 140, 255];
const ASH_LIGHT = [190, 186, 174, 255];
const STRAW = [170, 142, 78, 255];
const STRAW_DARK = [124, 102, 54, 255];
const NITRATE = [238, 236, 226, 255];
const NITRATE_GRAY = [196, 192, 178, 255];
const MANURE = [116, 82, 48, 255];
const MANURE_LIGHT = [146, 106, 66, 255];
const MANURE_DARK = [82, 56, 30, 255];
const FLUID_LIGHT = [238, 238, 238, 255];
const FLUID_DARK = [204, 204, 204, 255];
const BUCKET_YELLOW = [214, 196, 104, 255];
const BUCKET_YELLOW_LIGHT = [238, 224, 142, 255];
const BUCKET_GRAY = [186, 182, 168, 255];
const BUCKET_GRAY_LIGHT = [216, 212, 198, 255];

function lcg(seed) {
  let s = seed >>> 0;
  return () => {
    s = (s * 1664525 + 1013904223) >>> 0;
    return s / 0x100000000;
  };
}

function loamTexture(seed = 7) {
  const c = canvas();
  c.rect(0, 0, 16, 16, LOAM);
  const rand = lcg(seed);
  for (let i = 0; i < 46; i++) {
    const x = Math.floor(rand() * 16);
    const y = Math.floor(rand() * 16);
    c.set(x, y, rand() < 0.5 ? LOAM_DARK : LOAM_LIGHT);
  }
  return c;
}

function saveBlock(file, c) {
  writePng(path.join(texBlock, `${file}.png`), 16, 16, c.pixels);
}

function saveItem(file, c) {
  writePng(path.join(texItem, `${file}.png`), 16, 16, c.pixels);
}

// Base loam.
saveBlock('loam', loamTexture(7));

// Nitrate overlay layers: 0 empty, 1-3 increasingly dense pale specks.
for (let level = 0; level <= 3; level++) {
  const c = canvas();
  if (level > 0) {
    const rand = lcg(31 + level * 17);
    const count = level === 1 ? 8 : level === 2 ? 22 : 46;
    for (let i = 0; i < count; i++) {
      const x = Math.floor(rand() * 16);
      const y = Math.floor(rand() * 16);
      c.set(x, y, rand() < 0.3 ? NITRATE_GRAY : NITRATE);
    }
  }
  saveBlock(`niter_overlay_${level}`, c);
}

// Rich nitrate soil: loam + dense white dots.
{
  const c = loamTexture(11);
  const rand = lcg(99);
  for (let i = 0; i < 34; i++) {
    c.set(Math.floor(rand() * 16), Math.floor(rand() * 16), rand() < 0.35 ? NITRATE_GRAY : NITRATE);
  }
  saveBlock('rich_nitrate_soil', c);
}

// Niter pile: straw/ash layer.
{
  const c = canvas();
  c.rect(0, 0, 16, 16, STRAW);
  const rand = lcg(23);
  for (let i = 0; i < 90; i++) {
    const x = Math.floor(rand() * 16);
    const y = Math.floor(rand() * 16);
    const r = rand();
    c.set(x, y, r < 0.35 ? STRAW_DARK : r < 0.7 ? ASH : ASH_LIGHT);
  }
  // A few horizontal straw strokes.
  for (let y = 2; y < 16; y += 5) {
    c.rect(0, y, 16, 1, STRAW_DARK);
  }
  saveBlock('niter_pile', c);
}

// Niter soil powder.
{
  const c = canvas();
  const rand = lcg(41);
  const rows = [
    [6, 8, 4],
    [5, 9, 6],
    [4, 10, 8],
    [3, 11, 10],
    [3, 12, 10],
    [4, 13, 8],
  ];
  for (const [x, y, w] of rows) c.rect(x, y, w, 1, [128, 124, 112, 255]);
  c.rect(6, 9, 4, 4, NITRATE_GRAY);
  c.rect(5, 10, 6, 3, NITRATE_GRAY);
  c.rect(4, 11, 8, 1, NITRATE_GRAY);
  for (let i = 0; i < 14; i++) c.set(4 + Math.floor(rand() * 8), 9 + Math.floor(rand() * 5), NITRATE);
  saveItem('niter_soil', c);
}

// Manure pile.
{
  const c = canvas();
  const rows = [
    [6, 8, 4],
    [5, 9, 6],
    [4, 10, 8],
    [3, 11, 10],
    [3, 12, 10],
    [4, 13, 8],
  ];
  for (const [x, y, w] of rows) c.rect(x, y, w, 1, MANURE_DARK);
  c.rect(6, 9, 4, 4, MANURE);
  c.rect(5, 10, 6, 3, MANURE);
  c.rect(4, 11, 8, 1, MANURE_LIGHT);
  c.rect(7, 9, 2, 1, MANURE_LIGHT);
  c.rect(9, 11, 1, 1, MANURE_LIGHT);
  saveItem('manure', c);
}

// Niter mix: manure/ash mound with nitrate-white and urine-yellow specks.
{
  const c = canvas();
  const rows = [
    [6, 8, 4],
    [5, 9, 6],
    [4, 10, 8],
    [3, 11, 10],
    [3, 12, 10],
    [4, 13, 8],
  ];
  for (const [x, y, w] of rows) c.rect(x, y, w, 1, MANURE_DARK);
  c.rect(6, 9, 4, 4, MANURE);
  c.rect(5, 10, 6, 3, MANURE);
  c.rect(4, 11, 8, 1, MANURE_LIGHT);
  const rand = lcg(57);
  for (let i = 0; i < 18; i++) {
    const x = 4 + Math.floor(rand() * 8);
    const y = 8 + Math.floor(rand() * 5);
    c.set(x, y, rand() < 0.55 ? ASH : NITRATE);
  }
  c.set(10, 8, BUCKET_YELLOW);
  c.set(11, 9, BUCKET_YELLOW_LIGHT);
  saveItem('niter_mix', c);
}

// Bucket overlays.
function bucketOverlay(file, fill, light) {
  const c = canvas();
  c.rect(5, 6, 6, 6, fill);
  c.rect(6, 6, 2, 1, light);
  c.rect(5, 11, 6, 1, fill);
  writePng(path.join(texItem, `${file}.png`), 16, 16, c.pixels);
}
bucketOverlay('urine_bucket_overlay', BUCKET_YELLOW, BUCKET_YELLOW_LIGHT);
bucketOverlay('niter_liquor_bucket_overlay', BUCKET_GRAY, BUCKET_GRAY_LIGHT);

// Fluid still/flow textures (grayscale; the client extension tints them).
function fluidTextures(name) {
  const still = canvas();
  still.rect(0, 0, 16, 16, FLUID_LIGHT);
  const rand = lcg(name === 'urine' ? 53 : 67);
  for (let i = 0; i < 40; i++) {
    still.set(Math.floor(rand() * 16), Math.floor(rand() * 16), FLUID_DARK);
  }
  saveBlock(`${name}_still`, still);

  const flow = canvas();
  flow.rect(0, 0, 16, 16, FLUID_DARK);
  for (let x = 0; x < 16; x += 3) {
    flow.rect(x, 0, 1, 16, FLUID_LIGHT);
  }
  for (let x = 1; x < 16; x += 4) {
    flow.rect(x, 0, 1, 16, FLUID_LIGHT);
  }
  saveBlock(`${name}_flow`, flow);
}
fluidTextures('urine');
fluidTextures('niter_liquor');

// Item models.
function itemModel(file, layers) {
  writeJson(path.join(models, 'item', `${file}.json`), {
    parent: 'minecraft:item/generated',
    textures: layers,
  });
}
itemModel('niter_soil', { layer0: 'vaporeora:item/niter_soil' });
itemModel('niter_mix', { layer0: 'vaporeora:item/niter_mix' });
itemModel('manure', { layer0: 'vaporeora:item/manure' });
itemModel('bucket/urine', {
  layer0: 'minecraft:item/bucket',
  layer1: 'vaporeora:item/urine_bucket_overlay',
});
itemModel('bucket/niter_liquor', {
  layer0: 'minecraft:item/bucket',
  layer1: 'vaporeora:item/niter_liquor_bucket_overlay',
});

// Block model helpers.
function cubeModel(file, texture, height = 16) {
  const h = Math.max(1, Math.min(16, height));
  writeJson(path.join(models, 'block', `${file}.json`), {
    textures: { particle: texture, all: texture },
    elements: [{
      from: [0, 0, 0],
      to: [16, h, 16],
      faces: {
        down: { texture: '#all' },
        up: { texture: '#all' },
        north: { texture: '#all' },
        south: { texture: '#all' },
        east: { texture: '#all' },
        west: { texture: '#all' },
      },
    }],
  });
}

// Niter pile: 9 stages, height 2..16.
for (let stage = 0; stage <= 8; stage++) {
  cubeModel(`niter_pile_${stage}`, 'vaporeora:block/niter_pile', (stage + 1) * 2);
}
writeJson(path.join(blockstates, 'niter_pile.json'), {
  variants: Object.fromEntries(
    Array.from({ length: 9 }, (_, i) => [`stage=${i}`, { model: `vaporeora:block/niter_pile_${i}` }])
  ),
});

// Niter field: base cube + thin top overlay, 4 nitrate levels.
for (let level = 0; level <= 3; level++) {
  writeJson(path.join(models, 'block', `niter_field_${level}.json`), {
    textures: {
      particle: 'vaporeora:block/loam',
      base: 'vaporeora:block/loam',
      overlay: `vaporeora:block/niter_overlay_${level}`,
    },
    elements: [
      {
        from: [0, 0, 0],
        to: [16, 16, 16],
        faces: {
          down: { texture: '#base' },
          up: { texture: '#base' },
          north: { texture: '#base' },
          south: { texture: '#base' },
          east: { texture: '#base' },
          west: { texture: '#base' },
        },
      },
      {
        from: [0, 16, 0],
        to: [16, 16.01, 16],
        faces: { up: { texture: '#overlay' } },
      },
    ],
  });
}
const fieldVariants = {};
for (let level = 0; level <= 3; level++) {
  for (const working of ['false', 'true']) {
    fieldVariants[`nitrate=${level},working=${working}`] = { model: `vaporeora:block/niter_field_${level}` };
  }
}
writeJson(path.join(blockstates, 'niter_field.json'), { variants: fieldVariants });

// Rich nitrate soil: 8 layer heights.
for (let layer = 1; layer <= 8; layer++) {
  cubeModel(`rich_nitrate_soil_${layer}`, 'vaporeora:block/rich_nitrate_soil', layer * 2);
}
writeJson(path.join(blockstates, 'rich_nitrate_soil.json'), {
  variants: Object.fromEntries(
    Array.from({ length: 8 }, (_, i) => [`layers=${i + 1}`, { model: `vaporeora:block/rich_nitrate_soil_${i + 1}` }])
  ),
});

// Fluid blockstates/models.
for (const fluid of ['urine', 'niter_liquor']) {
  writeJson(path.join(blockstates, `${fluid}.json`), {
    variants: { '': { model: `vaporeora:block/fluid/${fluid}` } },
  });
  writeJson(path.join(models, 'block', 'fluid', `${fluid}.json`), {
    textures: {
      particle: `vaporeora:block/${fluid}_still`,
      flow: `vaporeora:block/${fluid}_flow`,
    },
  });
}

console.log('Generated niter field assets.');
