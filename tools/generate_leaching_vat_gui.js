/*
 * Generates the 176x166 leaching vat GUI panel.
 * Run from the project root: node tools/generate_leaching_vat_gui.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const output = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'gui', 'leaching_vat.png');

const CRC_TABLE = (() => {
  const table = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) {
      c = (c & 1) ? (0xEDB88320 ^ (c >>> 1)) : (c >>> 1);
    }
    table[n] = c >>> 0;
  }
  return table;
})();

function crc32(buf) {
  let c = 0xFFFFFFFF;
  for (let i = 0; i < buf.length; i++) {
    c = CRC_TABLE[(c ^ buf[i]) & 0xFF] ^ (c >>> 8);
  }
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

const W = 176;
const H = 166;
const pixels = Buffer.alloc(W * H * 4);

const BASE = [58, 53, 48, 255];
const BASE_DARK = [46, 42, 38, 255];
const BASE_LIGHT = [72, 66, 60, 255];
const HEADER = [78, 68, 58, 255];
const INVENTORY = [50, 45, 41, 255];
const INVENTORY_DARK = [42, 38, 34, 255];
const COPPER = [150, 92, 42, 255];
const COPPER_LIGHT = [196, 132, 70, 255];
const SLOT = [38, 35, 32, 255];
const SLOT_RIM = [96, 88, 78, 255];
const TANK = [30, 32, 34, 255];

function set(x, y, color) {
  if (x < 0 || x >= W || y < 0 || y >= H) return;
  pixels.set(color, (y * W + x) * 4);
}

function rect(x, y, w, h, color) {
  for (let yy = y; yy < y + h; yy++) {
    for (let xx = x; xx < x + w; xx++) set(xx, yy, color);
  }
}

function frame(x, y, w, h, fill, rim) {
  rect(x, y, w, h, fill);
  rect(x, y, w, 1, rim);
  rect(x, y + h - 1, w, 1, rim);
  rect(x, y, 1, h, rim);
  rect(x + w - 1, y, 1, h, rim);
}

function noise(x, y, w, h, base, dark, light) {
  let seed = 17;
  for (let yy = y; yy < y + h; yy++) {
    for (let xx = x; xx < x + w; xx++) {
      seed = (seed * 1103515245 + 12345) & 0x7fffffff;
      const v = seed % 7;
      set(xx, yy, v === 0 ? dark : v === 1 ? light : base);
    }
  }
}

// Main panel
noise(0, 0, W, H, BASE, BASE_DARK, BASE_LIGHT);
frame(0, 0, W, H, BASE, COPPER);
frame(2, 2, W - 4, H - 4, BASE, COPPER_LIGHT);

// Header strip
noise(4, 4, W - 8, 18, HEADER, BASE_DARK, BASE_LIGHT);
rect(4, 22, W - 8, 1, COPPER);

// Main machine area
noise(4, 23, W - 8, 48, BASE, BASE_DARK, BASE_LIGHT);

// Inventory area, kept flat so the slot frames read clearly
rect(4, 72, W - 8, 1, COPPER);
rect(4, 73, W - 8, H - 77, INVENTORY);

// Tanks: water left, zinc right
frame(13, 25, 16, 42, TANK, SLOT_RIM);
frame(157, 25, 16, 42, TANK, SLOT_RIM);

// Slot recesses: input and three outputs
for (const [x, y] of [[37, 25], [95, 25], [115, 25], [135, 25]]) {
  frame(x, y, 20, 20, SLOT, SLOT_RIM);
}

// Progress track
frame(62, 34, 26, 5, SLOT, SLOT_RIM);

// Player inventory slot frames (3x9 + hotbar)
for (let row = 0; row < 3; row++) {
  for (let col = 0; col < 9; col++) {
    frame(7 + col * 18, 83 + row * 18, 18, 18, SLOT, SLOT_RIM);
  }
}
for (let col = 0; col < 9; col++) {
  frame(7 + col * 18, 141, 18, 18, SLOT, SLOT_RIM);
}

// Rivets in the corners
for (const [x, y] of [[4, 4], [W - 7, 4], [4, H - 7], [W - 7, H - 7]]) {
  set(x, y, COPPER_LIGHT);
  set(x + 1, y, COPPER);
  set(x, y + 1, COPPER);
}

writePng(output, W, H, pixels);
console.log('Generated', output);
