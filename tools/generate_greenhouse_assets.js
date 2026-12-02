/*
 * Generates placeholder assets for the greenhouse controller and wall port:
 *   - textures/block/greenhouse_controller.png
 *   - textures/block/greenhouse_port.png
 *   - blockstates/greenhouse_controller.json
 *   - blockstates/greenhouse_port.json
 *   - models/block/greenhouse_controller.json
 *   - models/block/greenhouse_port.json
 *   - models/item/greenhouse_controller.json
 *   - models/item/greenhouse_port.json
 * Run from the project root: node tools/generate_greenhouse_assets.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const assets = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora');
const blockDir = path.join(assets, 'textures', 'block');
const blockstates = path.join(assets, 'blockstates');
const models = path.join(assets, 'models');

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
const makePixels = () => Buffer.alloc(SIZE * SIZE * 4);

function set(p, x, y, c) {
  if (x < 0 || x >= SIZE || y < 0 || y >= SIZE) return;
  p.set(c, (y * SIZE + x) * 4);
}

function rect(p, x, y, w, h, c) {
  for (let yy = y; yy < y + h; yy++) for (let xx = x; xx < x + w; xx++) set(p, xx, yy, c);
}

function frame(p, c, inset = 0, width = 1) {
  for (let i = 0; i < width; i++) {
    rect(p, inset + i, inset + i, 16 - (inset + i) * 2, 1, c);
    rect(p, inset + i, 15 - inset - i, 16 - (inset + i) * 2, 1, c);
    rect(p, inset + i, inset + i, 1, 16 - (inset + i) * 2, c);
    rect(p, 15 - inset - i, inset + i, 1, 16 - (inset + i) * 2, c);
  }
}

const COPPER = [166, 98, 56, 255];
const COPPER_DARK = [96, 52, 30, 255];
const COPPER_LIGHT = [206, 140, 84, 255];
const BRASS = [188, 146, 74, 255];
const BRASS_LIGHT = [224, 184, 106, 255];
const GLASS = [74, 132, 140, 255];
const GLASS_LIGHT = [126, 190, 196, 255];
const GLASS_DARK = [44, 92, 100, 255];
const GAUGE = [226, 214, 170, 255];
const GAUGE_DARK = [120, 104, 58, 255];
const SHADOW = [20, 24, 28, 255];

function controllerTexture() {
  const p = makePixels();
  // Glass centre.
  rect(p, 0, 0, 16, 16, GLASS);
  // Diagonal glass highlights.
  for (let i = 0; i < 12; i++) {
    set(p, 3 + i, 12 - i, GLASS_LIGHT);
    set(p, 4 + i, 12 - i, GLASS_DARK);
  }
  // Copper frame.
  frame(p, COPPER_DARK, 0, 2);
  frame(p, COPPER, 1, 1);
  // Inner seam.
  frame(p, COPPER_DARK, 3, 1);
  // Corner rivets.
  for (const [x, y] of [[1, 1], [13, 1], [1, 13], [13, 13]]) {
    set(p, x, y, BRASS_LIGHT);
    set(p, x + 1, y + 1, COPPER_DARK);
  }
  // Central gauge ring.
  frame(p, COPPER_DARK, 5, 2);
  frame(p, BRASS, 6, 1);
  rect(p, 7, 7, 2, 2, GAUGE);
  set(p, 8, 6, GAUGE_DARK);
  set(p, 8, 7, GAUGE_DARK);
  set(p, 7, 8, GAUGE_DARK);
  // Needle.
  set(p, 8, 5, COPPER_DARK);
  set(p, 9, 4, COPPER_DARK);
  return p;
}

function portTexture() {
  const p = makePixels();
  rect(p, 0, 0, 16, 16, COPPER);
  frame(p, COPPER_DARK, 0, 2);
  frame(p, COPPER_LIGHT, 1, 1);
  // Central pipe opening.
  rect(p, 4, 4, 8, 8, COPPER_DARK);
  frame(p, BRASS, 4, 2);
  rect(p, 6, 6, 4, 4, SHADOW);
  set(p, 7, 7, GLASS_DARK);
  set(p, 8, 8, GLASS_DARK);
  // Bolts.
  for (const [x, y] of [[2, 2], [12, 2], [2, 12], [12, 12]]) {
    set(p, x, y, BRASS_LIGHT);
    set(p, x + 1, y + 1, COPPER_DARK);
  }
  return p;
}

function writeJson(file, value) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(value, null, 2) + '\n');
}

writePng(path.join(blockDir, 'greenhouse_controller.png'), SIZE, SIZE, controllerTexture());
writePng(path.join(blockDir, 'greenhouse_port.png'), SIZE, SIZE, portTexture());

writeJson(path.join(models, 'block', 'greenhouse_controller.json'), {
  parent: 'minecraft:block/cube_all',
  textures: { all: 'vaporeora:block/greenhouse_controller' },
});
writeJson(path.join(models, 'block', 'greenhouse_port.json'), {
  parent: 'minecraft:block/cube_all',
  textures: { all: 'vaporeora:block/greenhouse_port' },
});
writeJson(path.join(models, 'item', 'greenhouse_controller.json'), {
  parent: 'vaporeora:block/greenhouse_controller',
});
writeJson(path.join(models, 'item', 'greenhouse_port.json'), {
  parent: 'vaporeora:block/greenhouse_port',
});
writeJson(path.join(blockstates, 'greenhouse_controller.json'), {
  variants: {
    'formed=false': { model: 'vaporeora:block/greenhouse_controller' },
    'formed=true': { model: 'vaporeora:block/greenhouse_controller' },
  },
});
writeJson(path.join(blockstates, 'greenhouse_port.json'), {
  variants: { '': { model: 'vaporeora:block/greenhouse_port' } },
});

console.log('greenhouse assets written');
