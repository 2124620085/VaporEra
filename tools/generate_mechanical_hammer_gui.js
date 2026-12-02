/*
 * Generates the 176x166 mechanical hammer GUI panel.
 * Run from the project root: node tools/generate_mechanical_hammer_gui.js
 *
 * The screen draws the dynamic fuel/progress/temperature fills and the status
 * light on top of this background. No text is baked into the panel.
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const output = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'gui', 'mechanical_hammer.png');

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
const IRON = [118, 122, 128, 255];
const IRON_LIGHT = [170, 174, 180, 255];
const FLAME = [224, 122, 32, 255];
const FLAME_LIGHT = [255, 192, 96, 255];
const FLUX = [208, 208, 196, 255];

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

function panel(x, y, w, h) {
  rect(x, y, w, h, COPPER);
  rect(x + 1, y + 1, w - 2, h - 2, RECESS);
  rect(x + 1, y + 1, w - 2, 1, INNER);
  rect(x + 1, y + 1, 1, h - 2, INNER);
}

function slot(x, y) {
  rect(x - 1, y - 1, 18, 18, COPPER_DARK);
  rect(x, y, 16, 16, RECESS);
  rect(x, y, 16, 1, DARK);
  rect(x, y, 1, 16, DARK);
}

function hammerIcon(x, y) {
  rect(x + 3, y + 1, 2, 2, IRON_LIGHT);
  rect(x + 1, y + 2, 6, 2, IRON);
  rect(x + 3, y + 4, 2, 5, COPPER_LIGHT);
  setPixel(x + 3, y + 8, COPPER_DARK);
}

function flameIcon(x, y) {
  rect(x + 3, y + 1, 2, 2, FLAME_LIGHT);
  rect(x + 2, y + 3, 4, 2, FLAME);
  rect(x + 1, y + 5, 6, 3, FLAME);
  rect(x + 2, y + 6, 4, 1, FLAME_LIGHT);
}

function fluxIcon(x, y) {
  rect(x + 1, y + 5, 7, 2, COPPER_DARK);
  rect(x + 2, y + 3, 5, 2, FLUX);
  rect(x + 3, y + 1, 3, 2, FLUX);
  setPixel(x + 3, y + 2, COPPER_LIGHT);
}

// Stone base.
noise(0, 0, W, H, BASE, BASE_DARK, BASE_LIGHT, 0);

// Outer frame.
rect(0, 0, W, 1, DARK);
rect(0, H - 1, W, 1, DARK);
rect(0, 0, 1, H, DARK);
rect(W - 1, 0, 1, H, DARK);
rect(1, 1, W - 2, 1, INNER);
rect(1, H - 2, W - 2, 1, INNER);
rect(1, 1, 1, H - 2, INNER);
rect(W - 2, 1, 1, H - 2, INNER);

// Header with supply icons.
noise(2, 2, W - 4, 12, HEADER, HEADER_DARK, HEADER_LIGHT, 3);
rect(2, 13, W - 4, 1, COPPER);
rect(2, 14, W - 4, 1, DARK);
rivet(4, 4);
rivet(W - 6, 4);
hammerIcon(28, 2);
flameIcon(64, 2);
fluxIcon(100, 2);

// Supply slot panel.
panel(20, 16, 102, 25);
rivet(22, 18);
rivet(117, 18);
rivet(22, 37);
rivet(117, 37);
slot(26, 20);
slot(62, 20);
slot(98, 20);

// Fuel burn strip under the fuel slot.
rect(61, 41, 20, 5, COPPER);
rect(62, 42, 18, 3, RECESS);

// Progress track.
rect(25, 45, 72, 9, COPPER);
rect(26, 46, 70, 7, RECESS);
rect(25, 45, 72, 1, COPPER_LIGHT);

// Temperature gauge.
rect(131, 17, 14, 58, COPPER);
rect(132, 18, 12, 56, RECESS);
rect(131, 17, 14, 1, COPPER_LIGHT);
rivet(132, 70);
rivet(141, 70);

// Status light recess.
rect(150, 44, 12, 12, COPPER);
rect(151, 45, 10, 10, RECESS);
rect(150, 44, 12, 1, COPPER_LIGHT);

// Player inventory panel.
rect(4, 78, 169, 1, COPPER);
rect(4, 78, 1, 84, DARK);
rect(W - 4, 78, 1, 84, DARK);
rect(4, H - 4, 169, 1, DARK);
noise(5, 79, W - 10, 83, INVENTORY, INVENTORY_DARK, INVENTORY_LIGHT, 7);
rect(8, 140, W - 16, 1, HEADER);
rivet(6, 80);
rivet(W - 8, 80);
rivet(6, H - 6);
rivet(W - 8, H - 6);

writePng(output, W, H, pixels);
console.log('Generated ' + output);
