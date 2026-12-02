/*
 * Generates placeholder assets for the creative FE source:
 *   - textures/block/creative_energy.png
 *   - blockstates/creative_energy.json
 *   - models/block/creative_energy.json
 *   - models/item/creative_energy.json
 * Run from the project root: node tools/generate_creative_energy_assets.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const assets = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora');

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
  ihdr[10] = 0;
  ihdr[11] = 0;
  ihdr[12] = 0;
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
const pixels = Buffer.alloc(SIZE * SIZE * 4);

function set(x, y, r, g, b, a = 255) {
  if (x < 0 || x >= SIZE || y < 0 || y >= SIZE) return;
  const i = (y * SIZE + x) * 4;
  pixels[i] = r;
  pixels[i + 1] = g;
  pixels[i + 2] = b;
  pixels[i + 3] = a;
}

for (let y = 0; y < SIZE; y++) {
  for (let x = 0; x < SIZE; x++) {
    const edge = x === 0 || y === 0 || x === SIZE - 1 || y === SIZE - 1;
    const frame = x === 1 || y === 1 || x === SIZE - 2 || y === SIZE - 2;
    if (edge) {
      set(x, y, 28, 30, 33);
    } else if (frame) {
      set(x, y, 92, 96, 102);
    } else {
      const dx = x - 7.5;
      const dy = y - 7.5;
      const dist = Math.sqrt(dx * dx + dy * dy);
      if (dist < 2.2) {
        set(x, y, 235, 255, 255);
      } else if (dist < 3.8) {
        const t = 1 - (dist - 2.2) / 1.6;
        set(x, y, 40, Math.round(190 + 60 * t), Math.round(210 + 40 * t));
      } else {
        const shade = 18 + ((x + y) % 4) * 3;
        set(x, y, shade, shade + 6, shade + 12);
      }
    }
  }
}

writePng(path.join(assets, 'textures', 'block', 'creative_energy.png'), SIZE, SIZE, pixels);

const blockstate = {
  variants: {
    '': { model: 'vaporeora:block/creative_energy' },
  },
};
fs.writeFileSync(
  path.join(assets, 'blockstates', 'creative_energy.json'),
  JSON.stringify(blockstate, null, 2) + '\n'
);

const blockModel = {
  parent: 'minecraft:block/cube_all',
  textures: { all: 'vaporeora:block/creative_energy' },
};
fs.writeFileSync(
  path.join(assets, 'models', 'block', 'creative_energy.json'),
  JSON.stringify(blockModel, null, 2) + '\n'
);

const itemModel = { parent: 'vaporeora:block/creative_energy' };
fs.writeFileSync(
  path.join(assets, 'models', 'item', 'creative_energy.json'),
  JSON.stringify(itemModel, null, 2) + '\n'
);

console.log('creative energy assets written');
