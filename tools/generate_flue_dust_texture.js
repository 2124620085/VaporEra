/*
 * Generates the 16x16 mixed flue dust item texture.
 * Run from the project root: node tools/generate_flue_dust_texture.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const outDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'item');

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

const SIZE = 16;
const pixels = Buffer.alloc(SIZE * SIZE * 4);

const OUTLINE = [48, 43, 37, 255];
const DARK = [82, 72, 60, 255];
const FILL = [120, 106, 88, 255];
const LIGHT = [158, 141, 116, 255];
const SPECK = [196, 179, 148, 255];

function set(x, y, color) {
  if (x < 0 || x >= SIZE || y < 0 || y >= SIZE) return;
  pixels.set(color, (y * SIZE + x) * 4);
}

function row(y, x0, x1, color) {
  for (let x = x0; x <= x1; x++) set(x, y, color);
}

// Main pile: an irregular mound sitting on the bottom rows.
row(14, 4, 11, OUTLINE);
row(13, 3, 12, OUTLINE);
row(13, 5, 10, FILL);
row(12, 3, 12, FILL);
row(12, 4, 5, LIGHT);
row(11, 4, 11, FILL);
row(11, 5, 7, LIGHT);
row(10, 5, 10, FILL);
row(10, 9, 10, DARK);
row(9, 6, 9, FILL);
row(9, 7, 8, LIGHT);
row(8, 7, 8, OUTLINE);
row(7, 7, 7, OUTLINE);

// Loose specks above the pile, so it reads as dust rather than a rock.
set(3, 8, SPECK);
set(12, 7, SPECK);
set(6, 6, SPECK);
set(10, 5, SPECK);
set(4, 10, DARK);
set(13, 10, DARK);

writePng(path.join(outDir, 'flue_dust.png'), SIZE, SIZE, pixels);
console.log('Generated', path.join(outDir, 'flue_dust.png'));
