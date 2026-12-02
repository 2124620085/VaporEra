/*
 * Generates the placeholder carcass block/item assets:
 *   - textures/block/carcass.png
 *   - textures/block/carcass_rotten.png
 *   - textures/item/carcass.png
 *   - models/block/carcass.json
 *   - models/block/carcass_rotten.json
 *   - models/item/carcass.json
 *   - blockstates/carcass.json (facing x rotten)
 *
 * Run from the project root: node tools/generate_carcass_assets.js
 * The block model is intentionally simple; a Blockbench model can replace it
 * later without touching the block entity or item logic.
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const assets = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora');
const texBlock = path.join(assets, 'textures', 'block');
const texItem = path.join(assets, 'textures', 'item');
const modelsBlock = path.join(assets, 'models', 'block');
const modelsItem = path.join(assets, 'models', 'item');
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
  console.log('Generated ' + path.basename(file));
}

const SIZE = 16;

function writeTexture(file, rows, palette) {
  if (rows.length !== SIZE) throw new Error('Texture must have 16 rows: ' + file);
  const pixels = Buffer.alloc(SIZE * SIZE * 4);
  rows.forEach((row, y) => {
    if (row.length !== SIZE) throw new Error('Row ' + y + ' must be 16 chars in ' + file + ': ' + row.length);
    for (let x = 0; x < SIZE; x++) {
      const ch = row[x];
      if (ch === '.') continue;
      const color = palette[ch];
      if (!color) throw new Error('Unknown palette char "' + ch + '" in ' + file);
      pixels.set(color, (y * SIZE + x) * 4);
    }
  });
  writePng(file, SIZE, SIZE, pixels);
}

function writeJson(file, value) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(value, null, 2) + '\n');
  console.log('Generated ' + path.relative(assets, file).replace(/\\/g, '/'));
}

// Full-bleed, deliberately irregular fur. The block model samples regions of
// this texture, so there are no transparent corners and no obvious wallpaper
// symmetry when the same 16x16 tile is used on several faces.
function buildFurRows() {
  let seed = 20261119;
  const rand = () => {
    seed = (seed * 1664525 + 1013904223) >>> 0;
    return seed / 4294967296;
  };
  const rows = [];
  for (let y = 0; y < 16; y++) {
    let row = '';
    for (let x = 0; x < 16; x++) {
      const v = rand();
      let ch;
      if (v < 0.54) ch = 'B';
      else if (v < 0.72) ch = 'l';
      else if (v < 0.89) ch = 'b';
      else if (v < 0.96) ch = 'd';
      else ch = 'r';
      row += ch;
    }
    rows.push(row);
  }
  return rows;
}

writeTexture(
  path.join(texBlock, 'carcass.png'),
  buildFurRows(),
  {
    b: [92, 58, 42, 255],
    d: [70, 44, 34, 255],
    B: [120, 74, 52, 255],
    l: [160, 110, 78, 255],
    r: [116, 38, 36, 255],
  }
);

// Rotten state: same fur pattern, desaturated grey-green with dark blotches.
writeTexture(
  path.join(texBlock, 'carcass_rotten.png'),
  buildFurRows(),
  {
    b: [66, 68, 46, 255],
    d: [48, 50, 34, 255],
    B: [80, 82, 56, 255],
    l: [106, 108, 76, 255],
    r: [94, 58, 50, 255],
  }
);

// Icon: a skull at the left attached to a brown ribcage, with two short legs
// at the bottom. The bone-white skull is the clearest "dead animal" signal at
// 16x16, where a purely brown silhouette tends to read as a cut of meat.
writeTexture(
  path.join(texItem, 'carcass.png'),
  [
    '................',
    '................',
    '................',
    '...xxxx.........',
    '..xwwwwx........',
    '..xwxxwx........',
    '..xwwwwx........',
    '...xxxx.........',
    '..xBBBBBBBBx....',
    '.xBBwwBBwwBBx...',
    '.xBBwwBBwwBBx...',
    '.xBBwwBBwwBBx...',
    '..xBBBBBBBBx....',
    '...xx....xx.....',
    '................',
    '................',
  ],
  {
    x: [56, 34, 28, 255],
    B: [120, 74, 52, 255],
    w: [220, 206, 176, 255],
  }
);

writeJson(path.join(modelsItem, 'carcass.json'), {
  parent: 'minecraft:item/generated',
  textures: {
    layer0: 'vaporeora:item/carcass',
  },
});

const blockModel = {
  parent: 'minecraft:block/block',
  textures: {
    particle: 'vaporeora:block/carcass',
    carcass: 'vaporeora:block/carcass',
  },
  elements: [
    {
      from: [3, 0, 2],
      to: [13, 5, 14],
      faces: {
        north: { uv: [3, 11, 13, 16], texture: '#carcass' },
        east: { uv: [2, 11, 14, 16], texture: '#carcass' },
        south: { uv: [3, 11, 13, 16], texture: '#carcass' },
        west: { uv: [2, 11, 14, 16], texture: '#carcass' },
        up: { uv: [3, 2, 13, 12], texture: '#carcass' },
        down: { uv: [3, 2, 13, 12], texture: '#carcass' },
      },
    },
    {
      from: [6, 1, 13],
      to: [10, 5, 16],
      faces: {
        north: { uv: [6, 11, 10, 15], texture: '#carcass' },
        east: { uv: [13, 11, 16, 15], texture: '#carcass' },
        south: { uv: [6, 11, 10, 15], texture: '#carcass' },
        west: { uv: [13, 11, 16, 15], texture: '#carcass' },
        up: { uv: [6, 13, 10, 16], texture: '#carcass' },
        down: { uv: [6, 13, 10, 16], texture: '#carcass' },
      },
    },
    {
      from: [7, 1, 0],
      to: [9, 3, 2],
      faces: {
        north: { uv: [7, 13, 9, 15], texture: '#carcass' },
        east: { uv: [0, 13, 2, 15], texture: '#carcass' },
        south: { uv: [7, 13, 9, 15], texture: '#carcass' },
        west: { uv: [0, 13, 2, 15], texture: '#carcass' },
        up: { uv: [7, 0, 9, 2], texture: '#carcass' },
        down: { uv: [7, 0, 9, 2], texture: '#carcass' },
      },
    },
  ],
};
writeJson(path.join(modelsBlock, 'carcass.json'), blockModel);

const rottenModel = JSON.parse(JSON.stringify(blockModel));
rottenModel.textures.particle = 'vaporeora:block/carcass_rotten';
rottenModel.textures.carcass = 'vaporeora:block/carcass_rotten';
writeJson(path.join(modelsBlock, 'carcass_rotten.json'), rottenModel);

const variants = {};
for (const [facing, y] of [['south', 0], ['west', 90], ['north', 180], ['east', 270]]) {
  variants['facing=' + facing + ',rotten=false'] = { model: 'vaporeora:block/carcass', y };
  variants['facing=' + facing + ',rotten=true'] = { model: 'vaporeora:block/carcass_rotten', y };
}
writeJson(path.join(blockstates, 'carcass.json'), { variants });
