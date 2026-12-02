/*
 * Generates a simple 176x166 placeholder GUI for the smoking oven.
 * Run from the project root: node tools/generate_smoking_oven_gui.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const output = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'gui', 'smoking_oven.png');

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
  const png = Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]),
    chunk('IHDR', ihdr),
    chunk('IDAT', zlib.deflateSync(raw)),
    chunk('IEND', Buffer.alloc(0)),
  ]);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, png);
}

function canvas(width, height) {
  return { width, height, pixels: Buffer.alloc(width * height * 4) };
}

function setPixel(c, x, y, color) {
  if (x < 0 || y < 0 || x >= c.width || y >= c.height) return;
  const i = (y * c.width + x) * 4;
  c.pixels[i] = color[0];
  c.pixels[i + 1] = color[1];
  c.pixels[i + 2] = color[2];
  c.pixels[i + 3] = color[3] === undefined ? 255 : color[3];
}

function fillRect(c, x, y, w, h, color) {
  for (let yy = y; yy < y + h; yy++) {
    for (let xx = x; xx < x + w; xx++) {
      setPixel(c, xx, yy, color);
    }
  }
}

function frame(c, x, y, w, h, color) {
  for (let xx = x; xx < x + w; xx++) {
    setPixel(c, xx, y, color);
    setPixel(c, xx, y + h - 1, color);
  }
  for (let yy = y; yy < y + h; yy++) {
    setPixel(c, x, yy, color);
    setPixel(c, x + w - 1, yy, color);
  }
}

function slot(c, x, y) {
  fillRect(c, x - 1, y - 1, 18, 18, [30, 26, 24, 255]);
  setPixel(c, x - 1, y - 1, [112, 98, 80, 255]);
  setPixel(c, x + 16, y - 1, [88, 76, 62, 255]);
  setPixel(c, x - 1, y + 16, [88, 76, 62, 255]);
  setPixel(c, x + 16, y + 16, [52, 46, 40, 255]);
}

const c = canvas(176, 166);

// Base panel and border.
fillRect(c, 0, 0, 176, 166, [62, 54, 46, 255]);
frame(c, 0, 0, 176, 166, [28, 24, 20, 255]);
frame(c, 1, 1, 174, 164, [108, 94, 78, 255]);
frame(c, 3, 3, 170, 160, [44, 38, 34, 255]);

// 3x3 input slots.
for (let row = 0; row < 3; row++) {
  for (let col = 0; col < 3; col++) {
    slot(c, 26 + col * 18, 18 + row * 18);
  }
}

// Fuel slot.
slot(c, 116, 36);

// Progress bar background.
fillRect(c, 84, 26, 24, 8, [30, 26, 24, 255]);
frame(c, 84, 26, 24, 8, [112, 98, 80, 255]);

// Burn indicator background.
fillRect(c, 116, 58, 14, 14, [30, 26, 24, 255]);
frame(c, 116, 58, 14, 14, [112, 98, 80, 255]);

// Separator above the player inventory.
fillRect(c, 8, 78, 160, 1, [44, 38, 34, 255]);

// Player inventory slots.
for (let row = 0; row < 3; row++) {
  for (let col = 0; col < 9; col++) {
    slot(c, 8 + col * 18, 84 + row * 18);
  }
}
for (let col = 0; col < 9; col++) {
  slot(c, 8 + col * 18, 142);
}

writePng(output, c.width, c.height, c.pixels);
console.log(`Wrote ${output}`);
