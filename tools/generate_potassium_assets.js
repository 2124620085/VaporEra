/*
 * Generates placeholder potassium-chain assets:
 *   - item/crude_potash.png, potash.png, potassium_chloride.png
 *   - item/potassium_brine_bucket_overlay.png
 *   - block/potassium_brine_still.png, potassium_brine_flow.png
 *   - item models for the three powders and the brine bucket
 *   - blockstate + fluid model for potassium_brine
 * Run from the project root: node tools/generate_potassium_assets.js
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

function lcg(seed) {
  let s = seed >>> 0;
  return () => {
    s = (s * 1664525 + 1013904223) >>> 0;
    return s / 0x100000000;
  };
}

function saveBlock(file, c) {
  writePng(path.join(texBlock, `${file}.png`), 16, 16, c.pixels);
}

function saveItem(file, c) {
  writePng(path.join(texItem, `${file}.png`), 16, 16, c.pixels);
}

// Mound silhouette shared by the three powders.
const MOUND_ROWS = [
  [6, 7, 4],
  [5, 8, 6],
  [4, 9, 8],
  [3, 10, 10],
  [2, 11, 12],
  [2, 12, 12],
  [3, 13, 10],
];

function mound(base, light, dark) {
  const c = canvas();
  for (const [x, y, w] of MOUND_ROWS) c.rect(x, y, w, 1, dark);
  c.rect(6, 8, 4, 5, base);
  c.rect(5, 9, 6, 4, base);
  c.rect(4, 10, 8, 3, base);
  c.rect(3, 11, 10, 2, base);
  c.rect(4, 10, 6, 1, light);
  c.rect(6, 8, 2, 1, light);
  return c;
}

// Crude potash: dirty grey/tan powder with bits of unburnt ash.
{
  const c = mound([176, 168, 148, 255], [206, 198, 176, 255], [130, 120, 100, 255]);
  const rand = lcg(71);
  for (let i = 0; i < 14; i++) {
    c.set(3 + Math.floor(rand() * 10), 8 + Math.floor(rand() * 6), [110, 96, 70, 255]);
  }
  saveItem('crude_potash', c);
}

// Potash: cleaner white powder with a faint pink cast.
{
  const c = mound([232, 226, 214, 255], [250, 246, 238, 255], [190, 182, 166, 255]);
  const rand = lcg(83);
  for (let i = 0; i < 12; i++) {
    c.set(4 + Math.floor(rand() * 8), 8 + Math.floor(rand() * 5), rand() < 0.5 ? [214, 196, 198, 255] : [255, 255, 255, 255]);
  }
  saveItem('potash', c);
}

// Potassium chloride: white cubic crystals.
{
  const c = canvas();
  const crystals = [
    [4, 9, 4, 4],
    [8, 7, 3, 3],
    [6, 11, 3, 3],
    [10, 11, 3, 3],
  ];
  for (const [x, y, w, h] of crystals) {
    c.rect(x, y, w, h, [224, 226, 224, 255]);
    c.rect(x, y, w, 1, [255, 255, 255, 255]);
    c.rect(x, y, 1, h, [246, 246, 244, 255]);
    c.rect(x + w - 1, y + 1, 1, h - 1, [190, 194, 192, 255]);
    c.rect(x + 1, y + h - 1, w - 1, 1, [202, 206, 204, 255]);
  }
  saveItem('potassium_chloride', c);
}

// Brine bucket overlay.
{
  const c = canvas();
  c.rect(5, 6, 6, 6, [228, 222, 210, 255]);
  c.rect(6, 6, 2, 1, [248, 244, 236, 255]);
  c.rect(5, 11, 6, 1, [210, 204, 192, 255]);
  writePng(path.join(texItem, 'potassium_brine_bucket_overlay.png'), 16, 16, c.pixels);
}

// Fluid still/flow textures (grayscale; the client extension tints them).
{
  const still = canvas();
  still.rect(0, 0, 16, 16, [238, 234, 226, 255]);
  const rand = lcg(97);
  for (let i = 0; i < 40; i++) {
    still.set(Math.floor(rand() * 16), Math.floor(rand() * 16), [210, 204, 192, 255]);
  }
  saveBlock('potassium_brine_still', still);

  const flow = canvas();
  flow.rect(0, 0, 16, 16, [210, 204, 192, 255]);
  for (let x = 0; x < 16; x += 3) flow.rect(x, 0, 1, 16, [238, 234, 226, 255]);
  for (let x = 1; x < 16; x += 4) flow.rect(x, 0, 1, 16, [238, 234, 226, 255]);
  saveBlock('potassium_brine_flow', flow);
}

// Item models.
function itemModel(file, layers) {
  writeJson(path.join(models, 'item', `${file}.json`), {
    parent: 'minecraft:item/generated',
    textures: layers,
  });
}
itemModel('crude_potash', { layer0: 'vaporeora:item/crude_potash' });
itemModel('potash', { layer0: 'vaporeora:item/potash' });
itemModel('potassium_chloride', { layer0: 'vaporeora:item/potassium_chloride' });
itemModel('bucket/potassium_brine', {
  layer0: 'minecraft:item/bucket',
  layer1: 'vaporeora:item/potassium_brine_bucket_overlay',
});

// Fluid blockstate + model.
writeJson(path.join(blockstates, 'potassium_brine.json'), {
  variants: { '': { model: 'vaporeora:block/fluid/potassium_brine' } },
});
writeJson(path.join(models, 'block', 'fluid', 'potassium_brine.json'), {
  textures: {
    particle: 'vaporeora:block/potassium_brine_still',
    flow: 'vaporeora:block/potassium_brine_flow',
  },
});

console.log('Potassium assets generated.');
