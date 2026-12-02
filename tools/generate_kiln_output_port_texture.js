/*
 * Generates the 16x16 textures for the charcoal kiln output port.
 * Two variants: active (amber indicator) and passive (dark indicator).
 *
 * Run from the project root: node tools/generate_kiln_output_port_texture.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const outDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'block');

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

const IRON = [76, 79, 84, 255];
const IRON_DARK = [46, 48, 51, 255];
const IRON_LIGHT = [106, 110, 116, 255];
const COPPER = [176, 106, 52, 255];
const COPPER_DARK = [110, 63, 30, 255];
const COPPER_LIGHT = [216, 150, 86, 255];
const GRATE = [20, 21, 23, 255];
const SLOT = [9, 10, 11, 255];

function setPixel(x, y, color) {
  if (x < 0 || y < 0 || x >= SIZE || y >= SIZE) return;
  const i = (y * SIZE + x) * 4;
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

function generate(active, file) {
  pixels.fill(0);

  // Iron plate with a raised outer edge.
  rect(0, 0, SIZE, SIZE, IRON);
  rect(0, 0, SIZE, 1, IRON_LIGHT);
  rect(0, SIZE - 1, SIZE, 1, IRON_DARK);
  rect(0, 0, 1, SIZE, IRON_LIGHT);
  rect(SIZE - 1, 0, 1, SIZE, IRON_DARK);

  // Copper pipe coupling around the central grate.
  rect(3, 3, 10, 10, COPPER_DARK);
  rect(4, 4, 8, 8, COPPER);
  rect(5, 5, 6, 6, GRATE);
  rect(6, 6, 4, 4, SLOT);

  // Three horizontal openings with copper separators.
  rect(6, 6, 4, 1, SLOT);
  rect(6, 8, 4, 1, COPPER_DARK);
  rect(6, 10, 4, 1, SLOT);

  // Corner rivets (the top-right corner is reserved for the indicator).
  setPixel(1, 1, COPPER_LIGHT);
  setPixel(1, 14, COPPER_DARK);
  setPixel(14, 14, COPPER_DARK);

  // Status indicator in the top-right corner.
  const light = active ? [255, 180, 60, 255] : [58, 60, 64, 255];
  const glow = active ? [255, 224, 138, 255] : [85, 88, 94, 255];
  rect(12, 1, 2, 2, light);
  setPixel(12, 1, glow);

  writePng(file, SIZE, SIZE, pixels);
  console.log('Generated ' + file);
}

generate(true, path.join(outDir, 'kiln_output_port.png'));
generate(false, path.join(outDir, 'kiln_output_port_off.png'));
