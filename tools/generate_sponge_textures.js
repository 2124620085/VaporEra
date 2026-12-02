/*
 * Generates 16x16 item textures for the roasting/smelting chain:
 *   - copper oxide powder
 *   - nickel calcine
 *   - nickel matte
 *   - sponge copper / bismuth / zinc / tin
 *
 * Run from the project root: node tools/generate_sponge_textures.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const itemDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'item');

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

function set(pixels, x, y, color) {
  if (x < 0 || x >= SIZE || y < 0 || y >= SIZE) return;
  pixels.set(color, (y * SIZE + x) * 4);
}

function row(pixels, y, x0, x1, color) {
  for (let x = x0; x <= x1; x++) set(pixels, x, y, color);
}

function drawPile(palette) {
  const pixels = Buffer.alloc(SIZE * SIZE * 4);
  const { outline, dark, fill, light, speck } = palette;

  row(pixels, 14, 4, 11, outline);
  row(pixels, 13, 3, 12, outline);
  row(pixels, 13, 5, 10, fill);
  row(pixels, 12, 3, 12, fill);
  row(pixels, 12, 4, 5, light);
  row(pixels, 11, 4, 11, fill);
  row(pixels, 11, 5, 7, light);
  row(pixels, 10, 5, 10, fill);
  row(pixels, 10, 9, 10, dark);
  row(pixels, 9, 6, 9, fill);
  row(pixels, 9, 7, 8, light);
  row(pixels, 8, 7, 8, outline);
  row(pixels, 7, 7, 7, outline);

  set(pixels, 3, 8, speck);
  set(pixels, 12, 7, speck);
  set(pixels, 6, 6, speck);
  set(pixels, 10, 5, speck);
  set(pixels, 4, 10, dark);
  set(pixels, 13, 10, dark);
  return pixels;
}

function drawSponge(palette) {
  const pixels = Buffer.alloc(SIZE * SIZE * 4);
  const { outline, dark, fill, light, hole } = palette;

  row(pixels, 14, 5, 10, outline);
  row(pixels, 13, 3, 12, outline);
  row(pixels, 13, 5, 10, fill);
  row(pixels, 12, 2, 13, outline);
  row(pixels, 12, 3, 12, fill);
  row(pixels, 11, 2, 13, fill);
  row(pixels, 11, 3, 5, light);
  row(pixels, 10, 2, 13, fill);
  row(pixels, 10, 6, 7, hole);
  row(pixels, 9, 2, 13, fill);
  row(pixels, 9, 9, 10, hole);
  row(pixels, 8, 3, 12, fill);
  row(pixels, 8, 5, 6, hole);
  row(pixels, 7, 4, 11, fill);
  row(pixels, 7, 9, 10, light);
  row(pixels, 6, 5, 10, fill);
  row(pixels, 6, 7, 8, hole);
  row(pixels, 5, 6, 9, outline);

  set(pixels, 4, 12, dark);
  set(pixels, 12, 9, dark);
  set(pixels, 6, 11, light);
  set(pixels, 10, 8, light);
  return pixels;
}

function drawMatte(palette) {
  const pixels = Buffer.alloc(SIZE * SIZE * 4);
  const { outline, dark, fill, light, speck } = palette;

  // Small upper-left nugget.
  row(pixels, 11, 3, 7, outline);
  row(pixels, 10, 2, 8, outline);
  row(pixels, 10, 3, 7, fill);
  row(pixels, 9, 2, 8, fill);
  row(pixels, 9, 3, 4, light);
  row(pixels, 8, 3, 7, outline);
  set(pixels, 6, 10, dark);

  // Larger lower-right nugget.
  row(pixels, 7, 5, 9, outline);
  row(pixels, 6, 4, 11, outline);
  row(pixels, 6, 5, 10, fill);
  row(pixels, 5, 4, 11, fill);
  row(pixels, 5, 5, 6, light);
  row(pixels, 4, 5, 10, outline);
  set(pixels, 8, 6, dark);
  set(pixels, 9, 5, speck);
  set(pixels, 3, 9, speck);
  return pixels;
}

const PILES = {
  'powder/copper_oxide': {
    outline: [28, 38, 28, 255],
    dark: [48, 64, 44, 255],
    fill: [70, 90, 60, 255],
    light: [106, 128, 86, 255],
    speck: [148, 166, 118, 255],
  },
  nickel_calcine: {
    outline: [42, 46, 44, 255],
    dark: [70, 76, 72, 255],
    fill: [104, 112, 106, 255],
    light: [146, 154, 146, 255],
    speck: [186, 192, 180, 255],
  },
};

const MATTES = {
  nickel_matte: {
    outline: [38, 40, 44, 255],
    dark: [62, 66, 72, 255],
    fill: [92, 98, 106, 255],
    light: [132, 138, 146, 255],
    speck: [176, 182, 190, 255],
  },
};

const SPONGES = {
  copper: {
    outline: [70, 38, 26, 255],
    dark: [108, 58, 38, 255],
    fill: [158, 84, 52, 255],
    light: [208, 126, 80, 255],
    hole: [60, 32, 22, 255],
  },
  bismuth: {
    outline: [68, 52, 60, 255],
    dark: [106, 82, 92, 255],
    fill: [156, 124, 136, 255],
    light: [206, 174, 186, 255],
    hole: [58, 44, 50, 255],
  },
  zinc: {
    outline: [54, 60, 68, 255],
    dark: [88, 98, 108, 255],
    fill: [130, 142, 154, 255],
    light: [180, 192, 204, 255],
    hole: [46, 52, 58, 255],
  },
  tin: {
    outline: [60, 62, 66, 255],
    dark: [96, 100, 106, 255],
    fill: [142, 146, 154, 255],
    light: [194, 198, 206, 255],
    hole: [50, 52, 56, 255],
  },
  nickel: {
    outline: [48, 50, 52, 255],
    dark: [78, 81, 84, 255],
    fill: [118, 122, 126, 255],
    light: [172, 176, 180, 255],
    hole: [40, 42, 44, 255],
  },
};

for (const [name, palette] of Object.entries(PILES)) {
  writePng(path.join(itemDir, `${name}.png`), SIZE, SIZE, drawPile(palette));
  console.log('Generated', path.join(itemDir, `${name}.png`));
}

for (const [name, palette] of Object.entries(MATTES)) {
  writePng(path.join(itemDir, `${name}.png`), SIZE, SIZE, drawMatte(palette));
  console.log('Generated', path.join(itemDir, `${name}.png`));
}

for (const [name, palette] of Object.entries(SPONGES)) {
  writePng(path.join(itemDir, 'sponge', `${name}.png`), SIZE, SIZE, drawSponge(palette));
  console.log('Generated', path.join(itemDir, 'sponge', `${name}.png`));
}
