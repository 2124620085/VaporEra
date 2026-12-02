/*
 * Generates the refined tallow oil fluid assets:
 *   - textures/block/refined_tallow_oil_still.png (grayscale, tinted amber by ClientEvents)
 *   - textures/block/refined_tallow_oil_flow.png  (grayscale, tinted amber by ClientEvents)
 *   - textures/item/refined_tallow_oil_bucket_overlay.png
 *   - models/item/bucket/refined_tallow_oil.json
 *   - blockstates/refined_tallow_oil.json
 *   - models/block/fluid/refined_tallow_oil.json
 *
 * Run from the project root: node tools/generate_refined_oil_assets.js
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
  console.log('Generated ' + path.basename(file));
}

function writeJson(file, value) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(value, null, 2) + '\n');
  console.log('Generated ' + path.relative(assets, file).replace(/\\/g, '/'));
}

const SIZE = 16;

function canvas(light) {
  const pixels = Buffer.alloc(SIZE * SIZE * 4);
  for (let i = 0; i < SIZE * SIZE; i++) {
    pixels[i * 4] = light;
    pixels[i * 4 + 1] = light;
    pixels[i * 4 + 2] = light;
    pixels[i * 4 + 3] = 255;
  }
  return pixels;
}

function set(pixels, x, y, value) {
  if (x < 0 || x >= SIZE || y < 0 || y >= SIZE) return;
  pixels[(y * SIZE + x) * 4] = value;
  pixels[(y * SIZE + x) * 4 + 1] = value;
  pixels[(y * SIZE + x) * 4 + 2] = value;
  pixels[(y * SIZE + x) * 4 + 3] = 255;
}

// Grayscale still: soft amber mottling supplied by the client tint.
const still = canvas(205);
let seed = 20261120;
const rand = () => {
  seed = (seed * 1664525 + 1013904223) >>> 0;
  return seed / 4294967296;
};
for (let i = 0; i < 45; i++) {
  set(still, Math.floor(rand() * 16), Math.floor(rand() * 16), rand() < 0.5 ? 175 : 235);
}
writePng(path.join(texBlock, 'refined_tallow_oil_still.png'), SIZE, SIZE, still);

// Grayscale flow: vertical streaks of warm light and shade.
const flow = canvas(195);
for (let x = 0; x < 16; x += 3) {
  for (let y = 0; y < 16; y++) set(flow, x, y, 155);
}
for (let x = 1; x < 16; x += 4) {
  for (let y = 0; y < 16; y++) set(flow, x, y, 225);
}
writePng(path.join(texBlock, 'refined_tallow_oil_flow.png'), SIZE, SIZE, flow);

// Bucket overlay is drawn in real amber because item models are not tinted.
const bucket = Buffer.alloc(SIZE * SIZE * 4);
const fill = [196, 132, 48, 255];
const light = [232, 178, 92, 255];
for (let y = 6; y < 12; y++) {
  for (let x = 5; x < 11; x++) {
    bucket.set(fill, (y * SIZE + x) * 4);
  }
}
for (let x = 6; x < 8; x++) bucket.set(light, (6 * SIZE + x) * 4);
for (let x = 5; x < 11; x++) bucket.set(fill, (11 * SIZE + x) * 4);
writePng(path.join(texItem, 'refined_tallow_oil_bucket_overlay.png'), SIZE, SIZE, bucket);

writeJson(path.join(models, 'item', 'bucket', 'refined_tallow_oil.json'), {
  parent: 'minecraft:item/generated',
  textures: {
    layer0: 'minecraft:item/bucket',
    layer1: 'vaporeora:item/refined_tallow_oil_bucket_overlay',
  },
});

writeJson(path.join(blockstates, 'refined_tallow_oil.json'), {
  variants: {
    '': { model: 'vaporeora:block/fluid/refined_tallow_oil' },
  },
});

writeJson(path.join(models, 'block', 'fluid', 'refined_tallow_oil.json'), {
  textures: {
    particle: 'vaporeora:block/refined_tallow_oil_still',
    flow: 'vaporeora:block/refined_tallow_oil_flow',
  },
});
