/*
 * Generates placeholder QoL assets:
 *   - item/ore_bag.png, item/seed_bag.png, item/thermos.png (16x16)
 *   - gui/bag.png, gui/thermos.png (176x186)
 * Run from the project root: node tools/generate_qol_assets.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const itemDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'item');
const guiDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'gui');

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
  const frame = (x, y, rw, rh, fill, rim) => {
    rect(x, y, rw, rh, fill);
    rect(x, y, rw, 1, rim);
    rect(x, y + rh - 1, rw, 1, rim);
    rect(x, y, 1, rh, rim);
    rect(x + rw - 1, y, 1, rh, rim);
  };
  return { pixels, set, rect, frame };
}

const TRANSPARENT = [0, 0, 0, 0];
const OUTLINE = [38, 30, 22, 255];
const BROWN = [124, 82, 44, 255];
const BROWN_LIGHT = [164, 116, 66, 255];
const BROWN_DARK = [82, 52, 28, 255];
const ROPE = [206, 178, 112, 255];
const STONE = [176, 168, 150, 255];
const STONE_DARK = [126, 118, 102, 255];
const GREEN = [88, 112, 52, 255];
const GREEN_LIGHT = [126, 150, 76, 255];
const CERAMIC = [118, 132, 146, 255];
const CERAMIC_LIGHT = [160, 176, 190, 255];
const CERAMIC_DARK = [78, 90, 102, 255];
const GOLD = [214, 174, 78, 255];
const SLOT = [34, 31, 28, 255];
const SLOT_RIM = [104, 94, 78, 255];

function drawItem(file, painter) {
  const c = canvas(16, 16);
  painter(c);
  writePng(file, 16, 16, c.pixels);
}

function bagShape(c, body, light, dark) {
  // Sack silhouette with a tied neck.
  c.rect(4, 4, 8, 2, OUTLINE);
  c.rect(5, 6, 6, 8, OUTLINE);
  c.rect(3, 13, 10, 1, OUTLINE);
  c.rect(5, 5, 6, 1, ROPE);
  c.rect(5, 7, 6, 6, body);
  c.rect(5, 7, 6, 1, light);
  c.rect(9, 8, 2, 4, dark);
  c.rect(4, 12, 8, 1, dark);
}

function drawOreBag(c) {
  bagShape(c, BROWN, BROWN_LIGHT, BROWN_DARK);
  c.rect(7, 9, 2, 2, STONE);
  c.rect(8, 10, 1, 1, STONE_DARK);
  c.rect(6, 11, 1, 1, STONE);
}

function drawSeedBag(c) {
  bagShape(c, GREEN, GREEN_LIGHT, [58, 78, 34, 255]);
  c.rect(7, 8, 1, 2, [222, 198, 120, 255]);
  c.rect(9, 9, 1, 2, [222, 198, 120, 255]);
  c.rect(6, 10, 1, 1, [222, 198, 120, 255]);
}

function drawThermos(c) {
  // Ceramic jar with a cloth band and a small lid.
  c.rect(6, 2, 4, 1, OUTLINE);
  c.rect(5, 3, 6, 2, OUTLINE);
  c.rect(4, 5, 8, 9, OUTLINE);
  c.rect(3, 14, 10, 1, OUTLINE);
  c.rect(5, 4, 6, 1, CERAMIC_LIGHT);
  c.rect(5, 5, 6, 8, CERAMIC);
  c.rect(5, 5, 2, 8, CERAMIC_LIGHT);
  c.rect(9, 6, 2, 7, CERAMIC_DARK);
  c.rect(4, 9, 8, 2, BROWN);
  c.rect(4, 9, 8, 1, ROPE);
  c.rect(6, 2, 4, 1, GOLD);
}

function drawGui(file, palette) {
  const W = 176;
  const H = 186;
  const c = canvas(W, H);
  c.rect(0, 0, W, H, palette.base);
  c.frame(0, 0, W, H, palette.base, palette.rim);
  c.frame(2, 2, W - 4, H - 4, palette.base, palette.rimLight);
  c.rect(4, 14, W - 8, H - 18, palette.panel);
  c.rect(4, 14, W - 8, 1, palette.rimLight);

  // 4x4 container slots.
  for (let row = 0; row < 4; row++) {
    for (let col = 0; col < 4; col++) {
      const x = 17 + col * 18;
      const y = 17 + row * 18;
      c.rect(x, y, 16, 16, SLOT);
      c.rect(x, y, 16, 1, SLOT_RIM);
      c.rect(x, y, 1, 16, SLOT_RIM);
    }
  }

  // Player inventory (shifted down by 20 px to make room for the 4x4 grid).
  for (let row = 0; row < 3; row++) {
    for (let col = 0; col < 9; col++) {
      const x = 8 + col * 18;
      const y = 104 + row * 18;
      c.rect(x, y, 16, 16, palette.inventory);
      c.rect(x, y, 16, 1, SLOT_RIM);
      c.rect(x, y, 1, 16, SLOT_RIM);
    }
  }
  for (let col = 0; col < 9; col++) {
    const x = 8 + col * 18;
    const y = 162;
    c.rect(x, y, 16, 16, palette.inventory);
    c.rect(x, y, 16, 1, SLOT_RIM);
    c.rect(x, y, 1, 16, SLOT_RIM);
  }

  writePng(file, W, H, c.pixels);
}

function drawBackpack(c) {
  // Woven body with a flap and two shoulder straps.
  c.rect(4, 5, 8, 8, OUTLINE);
  c.rect(3, 7, 10, 7, OUTLINE);
  c.rect(4, 6, 8, 7, GREEN);
  c.rect(4, 6, 8, 2, GREEN_LIGHT);
  c.rect(4, 10, 8, 3, [58, 78, 34, 255]);
  c.rect(5, 3, 2, 3, BROWN_DARK);
  c.rect(9, 3, 2, 3, BROWN_DARK);
  c.rect(7, 8, 2, 3, ROPE);
  c.rect(7, 8, 2, 1, GOLD);
  c.rect(4, 12, 8, 1, BROWN_DARK);
}

function drawBackpackGui(file, palette) {
  const W = 176;
  const H = 166;
  const c = canvas(W, H);
  c.rect(0, 0, W, H, palette.base);
  c.frame(0, 0, W, H, palette.base, palette.rim);
  c.frame(2, 2, W - 4, H - 4, palette.base, palette.rimLight);
  c.rect(4, 14, W - 8, H - 18, palette.panel);
  c.rect(4, 14, W - 8, 1, palette.rimLight);

  // 3x3 container slots.
  const xs = [26, 44, 62];
  const ys = [20, 38, 56];
  for (const y of ys) {
    for (const x of xs) {
      c.rect(x, y, 16, 16, SLOT);
      c.rect(x, y, 16, 1, SLOT_RIM);
      c.rect(x, y, 1, 16, SLOT_RIM);
    }
  }

  // Tool hint in the first slot: a small pickaxe.
  c.rect(32, 25, 2, 7, [168, 168, 160, 255]);
  c.rect(30, 24, 6, 1, [196, 196, 188, 255]);
  c.rect(30, 25, 2, 1, [168, 168, 160, 255]);
  c.rect(27, 26, 2, 1, [168, 168, 160, 255]);

  // Water-drop hint in the second slot.
  c.rect(51, 25, 2, 2, [92, 148, 210, 255]);
  c.rect(50, 27, 4, 3, [92, 148, 210, 255]);
  c.rect(51, 30, 2, 1, [70, 120, 180, 255]);

  // Player inventory.
  for (let row = 0; row < 3; row++) {
    for (let col = 0; col < 9; col++) {
      const x = 8 + col * 18;
      const y = 84 + row * 18;
      c.rect(x, y, 16, 16, palette.inventory);
      c.rect(x, y, 16, 1, SLOT_RIM);
      c.rect(x, y, 1, 16, SLOT_RIM);
    }
  }
  for (let col = 0; col < 9; col++) {
    const x = 8 + col * 18;
    const y = 142;
    c.rect(x, y, 16, 16, palette.inventory);
    c.rect(x, y, 16, 1, SLOT_RIM);
    c.rect(x, y, 1, 16, SLOT_RIM);
  }

  writePng(file, W, H, c.pixels);
}

drawItem(path.join(itemDir, 'ore_bag.png'), drawOreBag);
drawItem(path.join(itemDir, 'seed_bag.png'), drawSeedBag);
drawItem(path.join(itemDir, 'thermos.png'), drawThermos);
drawItem(path.join(itemDir, 'woven_backpack.png'), drawBackpack);

drawGui(path.join(guiDir, 'bag.png'), {
  base: [58, 52, 44, 255],
  panel: [48, 43, 37, 255],
  inventory: [42, 38, 34, 255],
  rim: [124, 88, 46, 255],
  rimLight: [176, 132, 74, 255],
});
drawGui(path.join(guiDir, 'thermos.png'), {
  base: [54, 60, 66, 255],
  panel: [45, 50, 56, 255],
  inventory: [38, 42, 47, 255],
  rim: [104, 116, 128, 255],
  rimLight: [150, 166, 180, 255],
});
drawBackpackGui(path.join(guiDir, 'backpack.png'), {
  base: [52, 58, 44, 255],
  panel: [44, 49, 38, 255],
  inventory: [38, 42, 34, 255],
  rim: [104, 124, 64, 255],
  rimLight: [150, 176, 96, 255],
});

console.log('Generated QoL item and GUI placeholder assets.');
