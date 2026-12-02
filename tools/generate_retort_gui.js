/*
 * Generates the 176x180 retort GUI panel.
 * Run from the project root: node tools/generate_retort_gui.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const output = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'gui', 'retort.png');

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
const H = 190;
const pixels = Buffer.alloc(W * H * 4);

const BASE = [58, 53, 48, 255];
const BASE_DARK = [48, 44, 40, 255];
const BASE_LIGHT = [68, 62, 56, 255];
const HEADER = [74, 66, 58, 255];
const HEADER_DARK = [62, 55, 48, 255];
const HEADER_LIGHT = [86, 77, 67, 255];
const INVENTORY = [51, 46, 42, 255];
const INVENTORY_DARK = [43, 39, 35, 255];
const INVENTORY_LIGHT = [60, 54, 49, 255];
const DARK = [28, 25, 22, 255];
const INNER = [90, 81, 72, 255];
const RECESS = [36, 31, 27, 255];
const COPPER = [176, 122, 58, 255];
const COPPER_LIGHT = [216, 168, 96, 255];
const COPPER_DARK = [120, 80, 36, 255];

function setPixel(x, y, color) {
  if (x < 0 || y < 0 || x >= W || y >= H) return;
  const i = (y * W + x) * 4;
  pixels[i] = color[0];
  pixels[i + 1] = color[1];
  pixels[i + 2] = color[2];
  pixels[i + 3] = color[3] === undefined ? 255 : color[3];
}

function rect(x, y, w, h, color) {
  for (let yy = y; yy < y + h; yy++) {
    for (let xx = x; xx < x + w; xx++) {
      setPixel(xx, yy, color);
    }
  }
}

function noise(x, y, w, h, base, dark, light, seed) {
  for (let yy = y; yy < y + h; yy++) {
    for (let xx = x; xx < x + w; xx++) {
      const n = (xx * 7 + yy * 13 + seed) % 23;
      setPixel(xx, yy, n === 0 ? dark : n === 5 ? light : base);
    }
  }
}

function rivet(x, y) {
  rect(x, y, 2, 2, COPPER_LIGHT);
  setPixel(x + 1, y + 1, COPPER_DARK);
}

function slotFrame(x, y) {
  rect(x - 1, y - 1, 20, 20, COPPER);
  rect(x, y, 18, 18, RECESS);
  rect(x, y, 18, 1, INNER);
  rect(x, y, 1, 18, INNER);
  rivet(x + 1, y + 1);
  rivet(x + 16, y + 1);
  rivet(x + 1, y + 16);
  rivet(x + 16, y + 16);
}

// Stone base
noise(0, 0, W, H, BASE, BASE_DARK, BASE_LIGHT, 0);

// Outer and inner frame
rect(0, 0, W, 1, DARK);
rect(0, H - 1, W, 1, DARK);
rect(0, 0, 1, H, DARK);
rect(W - 1, 0, 1, H, DARK);
rect(1, 1, W - 2, 1, INNER);
rect(1, H - 2, W - 2, 1, INNER);
rect(1, 1, 1, H - 2, INNER);
rect(W - 2, 1, 1, H - 2, INNER);

// Header
noise(2, 2, W - 4, 12, HEADER, HEADER_DARK, HEADER_LIGHT, 3);
rect(2, 13, W - 4, 1, COPPER);
rect(2, 14, W - 4, 1, DARK);
rivet(4, 4);
rivet(W - 6, 4);

// 3x3 can slots.
for (let row = 0; row < 3; row++) {
  for (let col = 0; col < 3; col++) {
    slotFrame(26 + col * 18, 17 + row * 18);
  }
}

// Water gauge frame.
rect(84, 15, 16, 58, COPPER);
rect(85, 16, 14, 56, RECESS);
rect(85, 16, 14, 1, INNER);
rect(85, 16, 1, 56, INNER);
rivet(85, 17);
rivet(97, 17);
rivet(85, 69);
rivet(97, 69);

// Heat bar frame.
rect(100, 15, 10, 58, COPPER);
rect(101, 16, 8, 56, RECESS);
rect(101, 16, 8, 1, INNER);
rect(101, 16, 1, 56, INNER);

// Two control buttons.
rect(115, 15, 54, 20, COPPER);
rect(116, 16, 52, 18, RECESS);
rect(115, 37, 54, 20, COPPER);
rect(116, 38, 52, 18, RECESS);

// Relief valve slot under the buttons.
slotFrame(150, 58);

// Progress and pressure bar recesses.
rect(25, 74, 56, 5, COPPER_DARK);
rect(26, 75, 54, 3, RECESS);
rect(25, 81, 56, 5, COPPER_DARK);
rect(26, 82, 54, 3, RECESS);

// Player inventory panel.
rect(4, 106, 169, 1, COPPER);
rect(4, 106, 1, 81, DARK);
rect(W - 4, 106, 1, 81, DARK);
rect(4, 188, 169, 1, DARK);
noise(5, 107, W - 10, 81, INVENTORY, INVENTORY_DARK, INVENTORY_LIGHT, 7);
rect(8, 165, W - 16, 1, HEADER);
rivet(6, 108);
rivet(W - 8, 108);
rivet(6, 186);
rivet(W - 8, 186);

writePng(output, W, H, pixels);
console.log('Generated ' + output);
