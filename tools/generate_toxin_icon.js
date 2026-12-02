/*
 * Generates the 18x18 arsenic poisoning mob-effect icon.
 * Run from the project root: node tools/generate_toxin_icon.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const outDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'mob_effect');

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

const SIZE = 18;
const pixels = Buffer.alloc(SIZE * SIZE * 4);

const OUTLINE = [42, 66, 28, 255];
const FILL = [112, 162, 82, 255];
const HIGHLIGHT = [186, 220, 148, 255];
const BUBBLE = [72, 118, 58, 255];

function set(x, y, color) {
  if (x < 0 || x >= SIZE || y < 0 || y >= SIZE) return;
  pixels.set(color, (y * SIZE + x) * 4);
}

function rect(x, y, w, h, color) {
  for (let yy = y; yy < y + h; yy++) {
    for (let xx = x; xx < x + w; xx++) {
      set(xx, yy, color);
    }
  }
}

// Dark droplet outline.
rect(8, 1, 2, 1, OUTLINE);
rect(7, 2, 4, 1, OUTLINE);
rect(6, 3, 6, 1, OUTLINE);
rect(5, 4, 8, 1, OUTLINE);
rect(4, 5, 10, 1, OUTLINE);
rect(3, 6, 12, 8, OUTLINE);
rect(4, 14, 10, 1, OUTLINE);
rect(5, 15, 8, 1, OUTLINE);
rect(6, 16, 6, 1, OUTLINE);

// Green body.
rect(8, 2, 2, 1, FILL);
rect(7, 3, 4, 1, FILL);
rect(6, 4, 6, 1, FILL);
rect(5, 5, 8, 1, FILL);
rect(4, 6, 10, 8, FILL);
rect(5, 14, 8, 1, FILL);
rect(6, 15, 6, 1, FILL);
rect(7, 16, 4, 1, FILL);

// Glint and bubbles.
rect(5, 6, 1, 2, HIGHLIGHT);
rect(6, 6, 1, 1, HIGHLIGHT);
rect(10, 9, 2, 2, BUBBLE);
set(9, 12, BUBBLE);
set(12, 7, BUBBLE);

writePng(path.join(outDir, 'arsenic_poisoning.png'), SIZE, SIZE, pixels);
console.log('Generated arsenic_poisoning.png');
