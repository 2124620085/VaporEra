/*
 * Generates the 16x16 pressure relief valve item texture.
 * Run from the project root: node tools/generate_pressure_relief_valve_texture.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const output = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'item', 'pressure_relief_valve.png');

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

const W = 16;
const H = 16;
const pixels = Buffer.alloc(W * H * 4);
const CLEAR = [0, 0, 0, 0];
const IRON = [62, 62, 66, 255];
const IRON_LIGHT = [98, 98, 104, 255];
const IRON_DARK = [38, 38, 42, 255];
const BRASS = [176, 122, 58, 255];
const BRASS_LIGHT = [224, 180, 96, 255];
const BRASS_DARK = [112, 74, 30, 255];

function setPixel(x, y, color) {
  if (x < 0 || y < 0 || x >= W || y >= H) return;
  const i = (y * W + x) * 4;
  pixels[i] = color[0];
  pixels[i + 1] = color[1];
  pixels[i + 2] = color[2];
  pixels[i + 3] = color[3];
}

function rect(x, y, w, h, color) {
  for (let yy = y; yy < y + h; yy++) {
    for (let xx = x; xx < x + w; xx++) {
      setPixel(xx, yy, color);
    }
  }
}

function circleOutline(cx, cy, radius, color) {
  for (let y = -radius; y <= radius; y++) {
    for (let x = -radius; x <= radius; x++) {
      const d = Math.sqrt(x * x + y * y);
      if (d >= radius - 0.7 && d <= radius + 0.2) {
        setPixel(cx + x, cy + y, color);
      }
    }
  }
}

// Transparent background.
for (let y = 0; y < H; y++) {
  for (let x = 0; x < W; x++) {
    setPixel(x, y, CLEAR);
  }
}

// Iron pipe down the middle.
rect(7, 6, 2, 9, IRON);
rect(7, 6, 1, 9, IRON_LIGHT);
rect(9, 6, 1, 9, IRON_DARK);

// Brass valve body at the top of the pipe.
rect(5, 5, 6, 3, BRASS);
rect(5, 5, 6, 1, BRASS_LIGHT);
rect(5, 7, 6, 1, BRASS_DARK);

// Hand wheel.
circleOutline(8, 5, 4, BRASS_DARK);
circleOutline(8, 5, 3, BRASS);
setPixel(8, 5, BRASS_LIGHT);
rect(8, 2, 1, 6, BRASS_LIGHT);
rect(5, 5, 6, 1, BRASS_LIGHT);
setPixel(8, 1, BRASS_LIGHT);
setPixel(8, 9, BRASS_DARK);

// Small steam vent on the right of the body.
rect(11, 6, 2, 1, IRON_LIGHT);
setPixel(13, 5, CLEAR);
setPixel(13, 6, CLEAR);

writePng(output, W, H, pixels);
console.log('Generated ' + output);
