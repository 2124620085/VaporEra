/*
 * Generates the placeholder butcher's block assets:
 *   - textures/block/butcher_block.png
 *   - models/block/butcher_block.json (empty)
 *   - models/block/butcher_block_filled.json (table + simple carcass)
 *   - models/item/butcher_block.json
 *   - blockstates/butcher_block.json
 *
 * Run from the project root: node tools/generate_butcher_block_assets.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const assets = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora');
const texBlock = path.join(assets, 'textures', 'block');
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

writeTexture(
  path.join(texBlock, 'butcher_block.png'),
  [
    'gggggggggggggggg',
    'ghggghggghggghgg',
    'ggghggghggghgggg',
    'gggggggggggggggg',
    'WWWWWWWWWWWWWWWW',
    'gggggggggggggggg',
    'ghggghggghggghgg',
    'ggghggghggghgggg',
    'gggggggggggggggg',
    'WWWWWWWWWWWWWWWW',
    'gggggggggggggggg',
    'ghggghggghggghgg',
    'ggghggghggghgggg',
    'gggggggggggggggg',
    'WWWWWWWWWWWWWWWW',
    'gggggggggggggggg',
  ],
  {
    W: [80, 54, 32, 255],
    g: [140, 98, 60, 255],
    h: [170, 124, 78, 255],
  }
);

const woodTexture = '#wood';
const carcassTexture = '#carcass';

function woodFaces(sideUv, topUv) {
  return {
    north: { uv: sideUv, texture: woodTexture },
    east: { uv: sideUv, texture: woodTexture },
    south: { uv: sideUv, texture: woodTexture },
    west: { uv: sideUv, texture: woodTexture },
    up: { uv: topUv, texture: woodTexture },
    down: { uv: topUv, texture: woodTexture },
  };
}

const tableElements = [
  {
    from: [0, 8, 0],
    to: [16, 12, 16],
    faces: woodFaces([0, 0, 16, 4], [0, 0, 16, 16]),
  },
  {
    from: [1, 0, 1],
    to: [4, 8, 4],
    faces: woodFaces([0, 0, 3, 8], [0, 0, 3, 3]),
  },
  {
    from: [12, 0, 1],
    to: [15, 8, 4],
    faces: woodFaces([0, 0, 3, 8], [0, 0, 3, 3]),
  },
  {
    from: [1, 0, 12],
    to: [4, 8, 15],
    faces: woodFaces([0, 0, 3, 8], [0, 0, 3, 3]),
  },
  {
    from: [12, 0, 12],
    to: [15, 8, 15],
    faces: woodFaces([0, 0, 3, 8], [0, 0, 3, 3]),
  },
];

function carcassFaces(sideUv, topUv) {
  return {
    north: { uv: sideUv, texture: carcassTexture },
    east: { uv: sideUv, texture: carcassTexture },
    south: { uv: sideUv, texture: carcassTexture },
    west: { uv: sideUv, texture: carcassTexture },
    up: { uv: topUv, texture: carcassTexture },
    down: { uv: topUv, texture: carcassTexture },
  };
}

const filledElements = [
  ...tableElements,
  {
    from: [3, 12, 3],
    to: [13, 16, 14],
    faces: carcassFaces([3, 11, 13, 16], [3, 2, 13, 14]),
  },
  {
    from: [6, 13, 14],
    to: [10, 16, 16],
    faces: carcassFaces([6, 11, 10, 15], [6, 13, 10, 16]),
  },
  {
    from: [7, 13, 1],
    to: [9, 15, 3],
    faces: carcassFaces([7, 13, 9, 15], [7, 0, 9, 2]),
  },
];

writeJson(path.join(modelsBlock, 'butcher_block.json'), {
  parent: 'minecraft:block/block',
  textures: {
    particle: 'vaporeora:block/butcher_block',
    wood: 'vaporeora:block/butcher_block',
  },
  elements: tableElements,
});

writeJson(path.join(modelsBlock, 'butcher_block_filled.json'), {
  parent: 'minecraft:block/block',
  textures: {
    particle: 'vaporeora:block/butcher_block',
    wood: 'vaporeora:block/butcher_block',
    carcass: 'vaporeora:block/carcass',
  },
  elements: filledElements,
});

writeJson(path.join(modelsItem, 'butcher_block.json'), {
  parent: 'vaporeora:block/butcher_block',
});

writeJson(path.join(blockstates, 'butcher_block.json'), {
  variants: {
    'filled=false': { model: 'vaporeora:block/butcher_block' },
    // The block entity renderer draws the actual species on top of the table.
    'filled=true': { model: 'vaporeora:block/butcher_block' },
  },
});
