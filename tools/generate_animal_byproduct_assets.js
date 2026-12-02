/*
 * Generates the 16x16 item textures and item models for the first batch of
 * animal byproducts: animal_fat and animal_offal.
 * Run from the project root: node tools/generate_animal_byproduct_assets.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const assets = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora');
const texItem = path.join(assets, 'textures', 'item');
const models = path.join(assets, 'models', 'item');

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

const SIZE = 16;

function writeTexture(file, rows, palette) {
  if (rows.length !== SIZE) throw new Error('Texture must be 16 rows: ' + file);
  const pixels = Buffer.alloc(SIZE * SIZE * 4);
  rows.forEach((row, y) => {
    if (row.length !== SIZE) throw new Error('Texture row must be 16 chars: ' + file + ' row ' + y);
    for (let x = 0; x < SIZE; x++) {
      const ch = row[x];
      if (ch === '.') continue;
      const color = palette[ch];
      if (!color) throw new Error('Unknown palette char "' + ch + '" in ' + file);
      pixels.set(color, (y * SIZE + x) * 4);
    }
  });
  writePng(file, SIZE, SIZE, pixels);
  console.log('Generated ' + path.basename(file));
}

function writeItemModel(name) {
  const model = {
    parent: 'minecraft:item/generated',
    textures: {
      layer0: 'vaporeora:item/' + name,
    },
  };
  const file = path.join(models, name + '.json');
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(model, null, 2) + '\n');
  console.log('Generated ' + name + '.json');
}

// Creamy suet with a pink meat edge.
writeTexture(
  path.join(texItem, 'animal_fat.png'),
  [
    '................',
    '................',
    '................',
    '.....xxxxxx.....',
    '...xxAAAAAAxx...',
    '..xAAAAAAAAAAx..',
    '.xAAAHHHHHHAAAx.',
    '.xAAHHHHHHHHAAx.',
    '.xAAHHHHHHHHAAx.',
    '.xAAAHHHHHHaAAx.',
    '..xAAAAaaAAAAx..',
    '..xAAAAAAAddAAx.',
    '...xxAAAAAddx...',
    '.....xxxxxxx....',
    '................',
    '................',
  ],
  {
    x: [150, 120, 88, 255],
    A: [240, 226, 188, 255],
    H: [255, 246, 218, 255],
    a: [206, 184, 142, 255],
    d: [222, 168, 152, 255],
  }
);

// Dark red organ mass.
writeTexture(
  path.join(texItem, 'animal_offal.png'),
  [
    '................',
    '................',
    '.....xxxxxx.....',
    '...xxAAAAAAxx...',
    '..xAAAAHHAAAAx..',
    '.xAAAHHHHHHAAAx.',
    '.xAAaHHHHHHAAAx.',
    'xAAAAaHHHHHAAAAx',
    'xAAAbbaHHHaAAAAx',
    'xAAbbbaAAbbAAAAx',
    '.xAAbbaAbbbbAAdx',
    '..xAAAbbAbAAAdx.',
    '...xxAAAAAAddx..',
    '.....xxxxxxx....',
    '................',
    '................',
  ],
  {
    x: [80, 32, 36, 255],
    A: [150, 56, 58, 255],
    H: [190, 82, 78, 255],
    a: [126, 58, 82, 255],
    b: [110, 40, 44, 255],
    d: [88, 30, 34, 255],
  }
);

writeItemModel('animal_fat');
writeItemModel('animal_offal');
