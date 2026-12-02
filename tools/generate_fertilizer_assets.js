/*
 * Generates placeholder fertilizer-chain assets:
 *   - item/dried_fish.png, fish_bundle.png, fish_meal.png
 *   - item/feather_bundle.png, dried_feather.png, feather_meal.png (16x16)
 *   - matching item models
 * Run from the project root: node tools/generate_fertilizer_assets.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const itemDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'item');
const modelDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'models', 'item');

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

function canvas(w, h) {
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

const T = [0, 0, 0, 0];
const OUTLINE = [48, 34, 24, 255];
const FISH = [148, 96, 54, 255];
const FISH_LIGHT = [190, 136, 84, 255];
const FISH_DARK = [96, 56, 30, 255];
const FISH_BELLY = [216, 178, 120, 255];
const ROPE = [198, 164, 94, 255];
const ROPE_DARK = [138, 104, 54, 255];
const MEAL = [176, 138, 92, 255];
const MEAL_LIGHT = [214, 184, 134, 255];
const MEAL_DARK = [116, 82, 48, 255];
const FEATHER = [224, 220, 204, 255];
const FEATHER_LIGHT = [248, 246, 238, 255];
const FEATHER_DARK = [166, 160, 146, 255];
const FEATHER_TIP = [116, 108, 96, 255];
const FEATHER_MEAL = [206, 202, 186, 255];
const FEATHER_MEAL_LIGHT = [238, 234, 220, 255];
const FEATHER_MEAL_DARK = [146, 140, 126, 255];

function drawItem(file, painter) {
  const c = canvas(16, 16);
  painter(c);
  writePng(path.join(itemDir, `${file}.png`), 16, 16, c.pixels);
  const model = {
    parent: 'minecraft:item/generated',
    textures: { layer0: `vaporeora:item/${file}` },
  };
  fs.mkdirSync(modelDir, { recursive: true });
  fs.writeFileSync(path.join(modelDir, `${file}.json`), JSON.stringify(model, null, 2) + '\n');
}

function drawFishBody(c, x, y, scale = 1) {
  // Small side-view fish: body, tail, eye.
  const body = [
    [3, 5, 7, 1],
    [2, 6, 9, 1],
    [1, 7, 11, 1],
    [2, 8, 9, 1],
    [3, 9, 7, 1],
  ];
  for (const [bx, by, bw, bh] of body) {
    c.rect(x + bx, y + by, bw * scale, bh * scale, OUTLINE);
  }
  // Fill inside with a lighter color.
  c.rect(x + 3, y + 6, 7 * scale, 2 * scale, FISH);
  c.rect(x + 3, y + 8, 7 * scale, 1 * scale, FISH_LIGHT);
  c.rect(x + 4, y + 7, 6 * scale, 1 * scale, FISH_BELLY);
  // Tail.
  c.set(x + 1, y + 6, OUTLINE);
  c.set(x + 1, y + 9, OUTLINE);
  c.rect(x, y + 7, 2, 2, FISH_DARK);
  // Eye.
  c.set(x + 10, y + 7, OUTLINE);
  c.set(x + 10, y + 8, FISH_LIGHT);
}

function drawDriedFish(c) {
  drawFishBody(c, 1, 2);
  // A small drying string.
  c.rect(7, 1, 1, 2, ROPE_DARK);
  c.set(6, 0, ROPE);
  c.set(8, 0, ROPE);
}

function drawSmallFish(c, x, y) {
  // Compact 9x3 fish for the bundle icon.
  c.rect(x + 2, y, 6, 1, OUTLINE);
  c.rect(x + 1, y + 1, 8, 1, OUTLINE);
  c.rect(x + 2, y + 2, 6, 1, OUTLINE);
  c.rect(x + 2, y + 1, 6, 1, FISH);
  c.rect(x + 3, y + 2, 4, 1, FISH_LIGHT);
  c.rect(x, y + 1, 1, 1, FISH_DARK);
  c.set(x + 7, y + 1, OUTLINE);
}

function drawFishBundle(c) {
  // Three compact dried fish bound with a horizontal rope.
  drawSmallFish(c, 3, 1);
  drawSmallFish(c, 3, 6);
  drawSmallFish(c, 3, 11);
  c.rect(2, 7, 12, 2, ROPE_DARK);
  c.rect(3, 7, 10, 1, ROPE);
  c.rect(7, 5, 2, 5, ROPE_DARK);
  c.set(8, 5, ROPE);
  c.rect(2, 6, 1, 4, ROPE_DARK);
  c.rect(13, 6, 1, 4, ROPE_DARK);
}

function drawFishMeal(c) {
  // Powder mound with a few pale specks.
  const rows = [
    [6, 8, 4],
    [5, 9, 6],
    [4, 10, 8],
    [3, 11, 10],
    [3, 12, 10],
    [4, 13, 8],
  ];
  for (const [x, y, w] of rows) {
    c.rect(x, y, w, 1, OUTLINE);
  }
  c.rect(6, 9, 4, 4, MEAL);
  c.rect(5, 10, 6, 3, MEAL);
  c.rect(4, 11, 8, 1, MEAL);
  c.rect(7, 9, 2, 1, MEAL_LIGHT);
  c.rect(6, 10, 1, 1, MEAL_LIGHT);
  c.rect(9, 11, 1, 1, MEAL_LIGHT);
  c.rect(5, 12, 1, 1, MEAL_DARK);
  c.rect(10, 12, 1, 1, MEAL_DARK);
}

function drawFeather(c, x, y, lean) {
  // A simple feather: central quill and barbs.
  for (let i = 0; i < 10; i++) {
    const yy = y + i;
    const xx = x + Math.round(lean * i);
    c.set(xx, yy, OUTLINE);
    if (i > 1) {
      c.set(xx - 1, yy, FEATHER);
      c.set(xx + 1, yy, FEATHER);
      if (i < 8) {
        c.set(xx - 2, yy, FEATHER_LIGHT);
        c.set(xx + 2, yy, FEATHER);
      }
    }
  }
  c.set(x + Math.round(lean * 10), y + 10, FEATHER_TIP);
}

function drawFeatherBundle(c) {
  drawFeather(c, 5, 1, 0);
  drawFeather(c, 8, 2, 0);
  drawFeather(c, 11, 1, 0);
  c.rect(4, 9, 11, 2, ROPE_DARK);
  c.rect(5, 9, 9, 1, ROPE);
}

function drawDriedFeather(c) {
  drawFeather(c, 8, 2, 0);
  c.rect(7, 12, 3, 1, FEATHER_DARK);
  c.set(9, 13, FEATHER_TIP);
}

function drawFeatherMeal(c) {
  const rows = [
    [6, 8, 4],
    [5, 9, 6],
    [4, 10, 8],
    [3, 11, 10],
    [3, 12, 10],
    [4, 13, 8],
  ];
  for (const [x, y, w] of rows) {
    c.rect(x, y, w, 1, OUTLINE);
  }
  c.rect(6, 9, 4, 4, FEATHER_MEAL);
  c.rect(5, 10, 6, 3, FEATHER_MEAL);
  c.rect(4, 11, 8, 1, FEATHER_MEAL);
  c.rect(7, 9, 2, 1, FEATHER_MEAL_LIGHT);
  c.rect(6, 10, 1, 1, FEATHER_MEAL_LIGHT);
  c.rect(9, 11, 1, 1, FEATHER_MEAL_LIGHT);
  c.rect(5, 12, 1, 1, FEATHER_MEAL_DARK);
  c.rect(10, 12, 1, 1, FEATHER_MEAL_DARK);
  // A tiny feather sticking out.
  c.rect(11, 6, 1, 4, FEATHER);
  c.rect(10, 7, 1, 1, FEATHER_LIGHT);
  c.rect(12, 8, 1, 1, FEATHER_LIGHT);
}

drawItem('dried_fish', drawDriedFish);
drawItem('fish_bundle', drawFishBundle);
drawItem('fish_meal', drawFishMeal);
drawItem('feather_bundle', drawFeatherBundle);
drawItem('dried_feather', drawDriedFeather);
drawItem('feather_meal', drawFeatherMeal);

console.log('Generated fertilizer item textures and models.');
