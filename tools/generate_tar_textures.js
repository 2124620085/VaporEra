/*
 * Generates the still/flowing textures for the wood tar fluid.
 * Run from the project root: node tools/generate_tar_textures.js
 *
 * The textures are grayscale; the fluid tint (dark brown) is applied by
 * IClientFluidTypeExtensions in ClientEvents.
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
    for (let x = 0; x < width; x++) {
      const src = (y * width + x) * 4;
      const dst = rowStart + 1 + x * 4;
      raw[dst] = pixels[src];
      raw[dst + 1] = pixels[src + 1];
      raw[dst + 2] = pixels[src + 2];
      raw[dst + 3] = pixels[src + 3];
    }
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

function makePixels(width, height, fn) {
  const data = new Uint8Array(width * height * 4);
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const i = (y * width + x) * 4;
      const value = fn(x, y);
      data[i] = value;
      data[i + 1] = value;
      data[i + 2] = value;
      data[i + 3] = 255;
    }
  }
  return data;
}

function hash(x, y) {
  let n = (x * 374761393 + y * 668265263) & 0xFFFFFFFF;
  n = (n ^ (n >>> 13)) >>> 0;
  n = (n * 1274126177) >>> 0;
  return (n ^ (n >>> 16)) & 0xFF;
}

// Still texture: dark, oily, with a few brighter bubbles.
const still = makePixels(16, 16, (x, y) => {
  const base = 165 + (hash(x >> 1, y >> 1) % 35);
  const bubble = (x === 4 && y === 6) || (x === 11 && y === 3) || (x === 7 && y === 12) ? 40 : 0;
  return Math.min(240, base + bubble);
});

// Flowing texture: diagonal ripples.
const flow = makePixels(16, 16, (x, y) => {
  const ripple = ((x + y * 2) % 8) < 4 ? 25 : 0;
  return Math.min(235, 155 + (hash(x, y) % 30) + ripple);
});

writePng(path.join(outDir, 'tar_still.png'), 16, 16, still);
writePng(path.join(outDir, 'tar_flow.png'), 16, 16, flow);

// Bucket item icon: a simple metal bucket filled with dark tar.
const bucket = new Uint8Array(16 * 16 * 4);
function put(x, y, r, g, b, a = 255) {
  if (x < 0 || y < 0 || x >= 16 || y >= 16) return;
  const i = (y * 16 + x) * 4;
  bucket[i] = r;
  bucket[i + 1] = g;
  bucket[i + 2] = b;
  bucket[i + 3] = a;
}
function fillRect(x0, y0, x1, y1, r, g, b, a = 255) {
  for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) put(x, y, r, g, b, a);
}
// handle
[[4, 3], [5, 2], [6, 1], [7, 1], [8, 1], [9, 1], [10, 2], [11, 3]].forEach(([x, y]) => put(x, y, 80, 80, 80));
// body
fillRect(3, 5, 12, 14, 170, 170, 170);
fillRect(3, 5, 12, 5, 220, 220, 220);
fillRect(4, 14, 11, 14, 110, 110, 110);
// tar fill
fillRect(4, 7, 11, 13, 38, 24, 12);
// outline
fillRect(3, 6, 3, 14, 70, 70, 70);
fillRect(12, 6, 12, 14, 70, 70, 70);

const itemDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'item', 'bucket');
writePng(path.join(itemDir, 'tar.png'), 16, 16, bucket);

console.log('Wrote tar_still.png, tar_flow.png and item/bucket/tar.png');
