/*
 * Generates the 16x16 medicine item textures.
 * Run from the project root: node tools/generate_medicine_textures.js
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

const CORK = [126, 92, 55, 255];
const CORK_DARK = [88, 62, 36, 255];
const GLASS = [188, 202, 208, 255];
const GLASS_DARK = [112, 132, 140, 255];
const GLASS_LIGHT = [228, 238, 240, 255];
const LABEL = [226, 216, 184, 255];
const LABEL_DARK = [168, 154, 122, 255];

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

function drawBottle(liquid, liquidLight, liquidDark, file) {
  pixels.fill(0);

  // Cork.
  rect(7, 1, 3, 2, CORK);
  set(7, 1, CORK_DARK);
  set(9, 2, CORK_DARK);

  // Neck and body glass.
  rect(7, 3, 3, 3, GLASS);
  rect(4, 6, 9, 9, GLASS);
  rect(4, 6, 1, 9, GLASS_DARK);
  rect(12, 6, 1, 9, GLASS_DARK);
  rect(4, 14, 9, 1, GLASS_DARK);
  set(8, 3, GLASS_LIGHT);
  set(5, 7, GLASS_LIGHT);

  // Liquid.
  rect(5, 8, 7, 5, liquid);
  rect(5, 8, 7, 1, liquidLight);
  rect(5, 12, 7, 1, liquidDark);
  set(10, 10, liquidDark);

  // Paper label.
  rect(5, 9, 7, 2, LABEL);
  rect(5, 11, 7, 1, LABEL_DARK);

  writePng(file, SIZE, SIZE, pixels);
  console.log('Generated ' + path.basename(file));
}

function generate(name, liquid, liquidLight, liquidDark) {
  drawBottle(liquid, liquidLight, liquidDark, path.join(outDir, name + '.png'));
}

generate('iron_hydroxide_antidote', [142, 84, 42, 255], [176, 112, 62, 255], [104, 58, 28, 255]);
generate('cough_syrup', [186, 116, 42, 255], [216, 154, 72, 255], [136, 78, 26, 255]);
generate('activated_charcoal', [42, 42, 48, 255], [72, 72, 80, 255], [26, 26, 30, 255]);
