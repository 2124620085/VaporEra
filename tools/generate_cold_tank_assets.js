/*
 * Generates cold tank / cold water / ice water placeholder assets.
 * Run from the project root: node tools/generate_cold_tank_assets.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const assets = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora');
const blockTexDir = path.join(assets, 'textures', 'block');
const itemTexDir = path.join(assets, 'textures', 'item');
const guiTexDir = path.join(assets, 'textures', 'gui');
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

function writeJson(file, value) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(value, null, 2) + '\n');
}

function makePixels(w, h) {
  return Buffer.alloc(w * h * 4);
}

function set(p, w, h, x, y, c) {
  if (x < 0 || x >= w || y < 0 || y >= h) return;
  p.set(c, (y * w + x) * 4);
}

function rect(p, w, h, x, y, rw, rh, c) {
  for (let yy = y; yy < y + rh; yy++) {
    for (let xx = x; xx < x + rw; xx++) set(p, w, h, xx, yy, c);
  }
}

function frame(p, w, h, x, y, rw, rh, c, t = 1) {
  for (let i = 0; i < t; i++) {
    rect(p, w, h, x + i, y + i, rw - i * 2, 1, c);
    rect(p, w, h, x + i, y + rh - 1 - i, rw - i * 2, 1, c);
    rect(p, w, h, x + i, y + i, 1, rh - i * 2, c);
    rect(p, w, h, x + rw - 1 - i, y + i, 1, rh - i * 2, c);
  }
}

// Cold tank block texture.
{
  const S = 16;
  const p = makePixels(S, S);
  const iron = [70, 82, 92, 255];
  const ironDark = [38, 46, 52, 255];
  const ironLight = [120, 140, 152, 255];
  const ice = [86, 168, 200, 255];
  const iceLight = [176, 232, 246, 255];

  rect(p, S, S, 0, 0, S, S, iron);
  frame(p, S, S, 0, 0, S, S, ironDark, 1);
  rect(p, S, S, 1, 5, 14, 1, ironDark);
  rect(p, S, S, 1, 10, 14, 1, ironDark);
  // Frosted window.
  rect(p, S, S, 4, 5, 8, 7, ice);
  frame(p, S, S, 4, 5, 8, 7, ironLight, 1);
  rect(p, S, S, 6, 7, 4, 2, iceLight);
  // Rivets.
  for (const [x, y] of [[1, 1], [14, 1], [1, 14], [14, 14]]) {
    set(p, S, S, x, y, ironLight);
    set(p, S, S, x + 1, y + 1, ironDark);
  }
  writePng(path.join(blockTexDir, 'cold_tank.png'), S, S, p);
}

// GUI texture.
{
  const W = 176;
  const H = 192;
  const p = makePixels(W, H);
  const bg = [44, 44, 40, 255];
  const bgLight = [60, 60, 54, 255];
  const border = [20, 18, 16, 255];
  const panel = [36, 36, 32, 255];
  const slotLight = [86, 90, 88, 255];
  const input = [28, 52, 66, 255];
  const output = [28, 58, 66, 255];

  rect(p, W, H, 0, 0, W, H, bg);
  frame(p, W, H, 0, 0, W, H, border, 2);
  rect(p, W, H, 2, 2, W - 4, 12, bgLight);
  rect(p, W, H, 2, 14, W - 4, 1, border);
  rect(p, W, H, 97, 17, 14, 58, slotLight);
  rect(p, W, H, 98, 18, 12, 56, input);
  rect(p, W, H, 115, 17, 14, 58, slotLight);
  rect(p, W, H, 116, 18, 12, 56, output);
  rect(p, W, H, 133, 17, 22, 58, slotLight);
  rect(p, W, H, 134, 18, 20, 56, [28, 46, 64, 255]);
  rect(p, W, H, 7, 96, 162, 88, panel);
  frame(p, W, H, 7, 96, 162, 88, border, 1);
  rect(p, W, H, 8, 97, 160, 1, bgLight);
  writePng(path.join(guiTexDir, 'cold_tank.png'), W, H, p);
}

// Bucket overlays.
function bucketOverlay(file, color) {
  const S = 16;
  const p = makePixels(S, S);
  rect(p, S, S, 3, 7, 10, 6, color);
  rect(p, S, S, 4, 6, 8, 1, color);
  rect(p, S, S, 5, 8, 6, 1, [255, 255, 255, 90]);
  writePng(path.join(itemTexDir, file), S, S, p);
}

bucketOverlay('cold_water_bucket_overlay.png', [86, 168, 200, 255]);
bucketOverlay('ice_water_bucket_overlay.png', [176, 232, 246, 255]);

// Block/item models.
writeJson(path.join(models, 'block', 'cold_tank.json'), {
  parent: 'minecraft:block/cube_all',
  textures: { all: 'vaporeora:block/cold_tank' },
});
writeJson(path.join(models, 'item', 'cold_tank.json'), {
  parent: 'vaporeora:block/cold_tank',
});

const variants = {};
for (const facing of ['north', 'east', 'south', 'west']) {
  for (const lit of ['false', 'true']) {
    variants[`facing=${facing},lit=${lit}`] = { model: 'vaporeora:block/cold_tank' };
  }
}
writeJson(path.join(blockstates, 'cold_tank.json'), { variants });

// Fluid blocks.
for (const fluid of ['cold_water', 'ice_water']) {
  writeJson(path.join(models, 'block', 'fluid', `${fluid}.json`), {
    textures: {
      particle: 'vaporeora:block/liquid_fertilizer_still',
      flow: 'vaporeora:block/liquid_fertilizer_flow',
    },
  });
  writeJson(path.join(blockstates, `${fluid}.json`), {
    variants: { '': { model: `vaporeora:block/fluid/${fluid}` } },
  });
  writeJson(path.join(models, 'item', 'bucket', `${fluid}.json`), {
    parent: 'minecraft:item/generated',
    textures: {
      layer0: 'minecraft:item/bucket',
      layer1: `vaporeora:item/${fluid}_bucket_overlay`,
    },
  });
}

console.log('cold tank assets written');
