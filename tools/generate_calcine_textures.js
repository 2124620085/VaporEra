/*
 * Generates the four 16x16 metal calcine item textures.
 * Run from the project root: node tools/generate_calcine_textures.js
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

const PALETTES = {
  copper_calcine: {
    outline: [58, 32, 20, 255],
    dark: [92, 51, 30, 255],
    fill: [138, 81, 46, 255],
    light: [190, 124, 78, 255],
    speck: [224, 168, 112, 255],
  },
  zinc_calcine: {
    outline: [55, 58, 62, 255],
    dark: [92, 98, 104, 255],
    fill: [138, 146, 154, 255],
    light: [190, 198, 206, 255],
    speck: [232, 236, 240, 255],
  },
  iron_calcine: {
    outline: [50, 30, 25, 255],
    dark: [86, 45, 36, 255],
    fill: [128, 64, 48, 255],
    light: [176, 94, 68, 255],
    speck: [214, 136, 98, 255],
  },
  bismuth_calcine: {
    outline: [55, 42, 48, 255],
    dark: [92, 70, 78, 255],
    fill: [138, 108, 118, 255],
    light: [190, 154, 166, 255],
    speck: [224, 196, 206, 255],
  },
  dearsenized_dust: {
    outline: [45, 48, 40, 255],
    dark: [78, 84, 68, 255],
    fill: [112, 120, 98, 255],
    light: [156, 164, 136, 255],
    speck: [196, 204, 168, 255],
  },
  iron_slag: {
    outline: [45, 40, 38, 255],
    dark: [78, 68, 62, 255],
    fill: [110, 96, 88, 255],
    light: [150, 132, 120, 255],
    speck: [190, 172, 158, 255],
  },
  arsenic_slag: {
    outline: [38, 48, 40, 255],
    dark: [64, 80, 66, 255],
    fill: [92, 112, 92, 255],
    light: [128, 150, 124, 255],
    speck: [170, 190, 160, 255],
  },
};

for (const [name, palette] of Object.entries(PALETTES)) {
  writePng(path.join(outDir, `${name}.png`), SIZE, SIZE, drawPile(palette));
  console.log('Generated', path.join(outDir, `${name}.png`));
}
