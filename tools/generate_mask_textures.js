/*
 * Generates the 16x16 clean and dirty cloth mask item textures.
 * Run from the project root: node tools/generate_mask_textures.js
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

const STRAP = [120, 96, 64, 255];
const CLEAN = {
  main: [214, 208, 190, 255],
  light: [238, 232, 214, 255],
  shade: [178, 170, 148, 255],
  fold: [190, 182, 160, 255],
};
const DIRTY = {
  main: [150, 138, 112, 255],
  light: [172, 160, 132, 255],
  shade: [112, 100, 78, 255],
  fold: [112, 100, 78, 255],
};
const STAIN = [88, 70, 48, 255];
const STAIN_DARK = [60, 48, 34, 255];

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

function drawMask(palette, dirty) {
  pixels.fill(0);

  // Side straps: simple horizontal loops read better than diagonal zigzags
  // at 16x16, where a Bresenham line looks like an antenna.
  rect(1, 6, 3, 1, STRAP);
  set(0, 5, STRAP);
  rect(12, 6, 3, 1, STRAP);
  set(15, 5, STRAP);

  // Rounded mask body.
  rect(5, 5, 6, 1, palette.main);
  rect(4, 6, 8, 5, palette.main);
  rect(5, 11, 6, 1, palette.main);

  // Side shading and cloth folds.
  rect(4, 6, 1, 5, palette.shade);
  rect(11, 6, 1, 5, palette.shade);
  rect(5, 7, 6, 1, palette.fold);
  rect(5, 9, 6, 1, palette.fold);

  // Top highlight.
  set(5, 5, palette.light);
  set(6, 5, palette.light);
  set(5, 6, palette.light);

  if (dirty) {
    rect(6, 6, 2, 1, STAIN);
    rect(9, 6, 1, 1, STAIN_DARK);
    rect(8, 8, 2, 1, STAIN);
    set(7, 9, STAIN_DARK);
    set(6, 10, STAIN);
    set(10, 10, STAIN_DARK);
    set(5, 8, STAIN_DARK);
  }

  writePng(path.join(outDir, dirty ? 'dirty_cloth_mask.png' : 'cloth_mask.png'),
    SIZE, SIZE, pixels);
  console.log('Generated ' + (dirty ? 'dirty_cloth_mask.png' : 'cloth_mask.png'));
}

drawMask(CLEAN, false);
drawMask(DIRTY, true);
