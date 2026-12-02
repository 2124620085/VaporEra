/*
 * Generates the 176x244 metal condenser GUI panel.
 * Run from the project root: node tools/generate_metal_condenser_gui.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const output = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'gui', 'metal_condenser.png');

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
const H = 244;
const pixels = Buffer.alloc(W * H * 4);

const BASE = [58, 53, 48, 255];
const BASE_DARK = [46, 42, 38, 255];
const BASE_LIGHT = [72, 66, 60, 255];
const HEADER = [78, 68, 58, 255];
const INVENTORY = [50, 45, 41, 255];
const INVENTORY_DARK = [42, 38, 34, 255];
const COPPER = [150, 92, 42, 255];
const COPPER_LIGHT = [196, 132, 70, 255];
const SLOT = [30, 27, 24, 255];
const SLOT_EDGE = [22, 20, 18, 255];
const SLOT_LIGHT = [86, 78, 68, 255];

function set(x, y, color) {
  if (x < 0 || y < 0 || x >= W || y >= H) {
    return;
  }
  const i = (y * W + x) * 4;
  pixels[i] = color[0];
  pixels[i + 1] = color[1];
  pixels[i + 2] = color[2];
  pixels[i + 3] = color[3];
}

function rect(x, y, w, h, color) {
  for (let yy = y; yy < y + h; yy++) {
    for (let xx = x; xx < x + w; xx++) {
      set(xx, yy, color);
    }
  }
}

function frame(x, y, w, h, color) {
  for (let xx = x; xx < x + w; xx++) {
    set(xx, y, color);
    set(xx, y + h - 1, color);
  }
  for (let yy = y; yy < y + h; yy++) {
    set(x, yy, color);
    set(x + w - 1, yy, color);
  }
}

function slot(x, y) {
  rect(x, y, 18, 18, SLOT);
  frame(x, y, 18, 18, SLOT_EDGE);
  set(x, y, SLOT_LIGHT);
  set(x + 17, y, SLOT_LIGHT);
}

// Main panel.
rect(0, 0, W, H, BASE);
frame(0, 0, W, H, BASE_LIGHT);
frame(1, 1, W - 2, H - 2, BASE_DARK);
rect(1, 1, W - 2, 15, HEADER);
rect(1, 16, W - 2, 1, COPPER);

// Player inventory panel.
rect(7, 159, 162, 85, INVENTORY);
frame(7, 159, 162, 85, INVENTORY_DARK);
rect(7, 159, 162, 1, BASE_LIGHT);

// Nine mold slots (3x3).
for (let row = 0; row < 3; row++) {
  for (let col = 0; col < 3; col++) {
    slot(19 + col * 18, 17 + row * 18);
  }
}

// Nine output slots (3x3).
for (let row = 0; row < 3; row++) {
  for (let col = 0; col < 3; col++) {
    slot(19 + col * 18, 81 + row * 18);
  }
}

// Substrate slot.
slot(95, 35);

// Reserved coolant tank outlines (P2).
rect(95, 81, 12, 44, SLOT);
frame(95, 81, 12, 44, SLOT_EDGE);
rect(115, 81, 12, 44, SLOT);
frame(115, 81, 12, 44, SLOT_EDGE);
rect(95, 81, 12, 1, SLOT_LIGHT);
rect(115, 81, 12, 1, SLOT_LIGHT);

// Start/stop button base.
rect(95, 139, 66, 16, [60, 45, 30, 255]);
frame(95, 139, 66, 16, COPPER);
rect(96, 140, 64, 1, COPPER_LIGHT);

// Player inventory slots (3x9 + hotbar), matching the menu coordinates.
for (let row = 0; row < 3; row++) {
  for (let col = 0; col < 9; col++) {
    slot(7 + col * 18, 167 + row * 18);
  }
}
for (let col = 0; col < 9; col++) {
  slot(7 + col * 18, 225);
}

// Small copper rivets on the corners.
const rivet = [190, 150, 90, 255];
for (const [x, y] of [[3, 3], [W - 4, 3], [3, H - 4], [W - 4, H - 4]]) {
  rect(x, y, 1, 1, rivet);
}

writePng(output, W, H, pixels);
console.log(`Wrote ${output}`);
