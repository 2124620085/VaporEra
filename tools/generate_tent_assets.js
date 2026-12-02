/*
 * Generates the canvas and tent-door textures (16x16).
 * Run from the project root: node tools/generate_tent_assets.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const blockDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'block');

const CRC_TABLE = (() => {
  const table = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) c = (c & 1) ? (0xEDB88320 ^ (c >>> 1)) : (c >>> 1);
    table[n] = c >>> 0;
  }
  return table;
})();

function crc32(buf) {
  let c = 0xFFFFFFFF;
  for (let i = 0; i < buf.length; i++) c = CRC_TABLE[(c ^ buf[i]) & 0xFF] ^ (c >>> 8);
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

function canvas() {
  const pixels = Buffer.alloc(16 * 16 * 4);
  const set = (x, y, c) => {
    if (x < 0 || x >= 16 || y < 0 || y >= 16) return;
    pixels.set(c, (y * 16 + x) * 4);
  };
  const rect = (x, y, w, h, c) => {
    for (let yy = y; yy < y + h; yy++) for (let xx = x; xx < x + w; xx++) set(xx, yy, c);
  };
  return { pixels, set, rect };
}

const CANVAS = [198, 176, 132, 255];
const CANVAS_LIGHT = [224, 206, 166, 255];
const CANVAS_DARK = [150, 128, 92, 255];
const STITCH = [112, 92, 62, 255];
const ROPE = [206, 178, 112, 255];

function canvasTexture() {
  const c = canvas();
  c.rect(0, 0, 16, 16, CANVAS);
  for (let y = 1; y < 16; y += 4) c.rect(0, y, 16, 1, CANVAS_DARK);
  for (let x = 1; x < 16; x += 4) c.rect(x, 0, 1, 16, CANVAS_LIGHT);
  c.rect(0, 0, 16, 1, CANVAS_DARK);
  c.rect(0, 15, 16, 1, CANVAS_DARK);
  c.rect(0, 0, 1, 16, CANVAS_DARK);
  c.rect(15, 0, 1, 16, CANVAS_DARK);
  return c;
}

function doorTexture() {
  const c = canvasTexture();
  c.rect(7, 0, 2, 16, CANVAS_DARK);
  c.rect(8, 0, 1, 16, STITCH);
  c.rect(7, 4, 2, 1, ROPE);
  c.rect(7, 11, 2, 1, ROPE);
  return c;
}

writePng(path.join(blockDir, 'tent_canvas.png'), 16, 16, canvasTexture().pixels);
writePng(path.join(blockDir, 'tent_door.png'), 16, 16, doorTexture().pixels);
console.log('Wrote tent_canvas.png and tent_door.png');
