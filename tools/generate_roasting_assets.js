/*
 * Generates placeholder textures and item models for the roasting chain.
 * Run from the project root: node tools/generate_roasting_assets.js
 *
 * Recipe JSON is maintained separately under src/main/resources/data/vaporeora.
 * Replace the PNG files under src/main/resources/assets/vaporeora/textures/
 * with your own art when ready.
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const res = path.join(root, 'src', 'main', 'resources');

function ensureDir(file) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
}

function writeJson(file, value) {
  ensureDir(file);
  fs.writeFileSync(file, JSON.stringify(value, null, 2) + '\n', 'utf8');
}

/* ------------------------------------------------------------------ */
/* Minimal PNG writer (RGBA, no dependencies)                         */
/* ------------------------------------------------------------------ */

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
  const crcInput = Buffer.concat([typeBuf, data]);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(crcInput), 0);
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

  ensureDir(file);
  fs.writeFileSync(file, png);
}

function canvas(width = 16, height = 16) {
  return { width, height, data: new Uint8Array(width * height * 4) };
}

function setPixel(img, x, y, color) {
  if (x < 0 || y < 0 || x >= img.width || y >= img.height) return;
  const i = (y * img.width + x) * 4;
  img.data[i] = color[0];
  img.data[i + 1] = color[1];
  img.data[i + 2] = color[2];
  img.data[i + 3] = color[3] === undefined ? 255 : color[3];
}

function rect(img, x, y, w, h, color) {
  for (let yy = y; yy < y + h; yy++) {
    for (let xx = x; xx < x + w; xx++) {
      setPixel(img, xx, yy, color);
    }
  }
}

/* ------------------------------------------------------------------ */
/* Item models                                                        */
/* ------------------------------------------------------------------ */

for (const [file, texture] of [
  ['copper_matte', 'vaporeora:item/copper_matte'],
  ['powder/bismite', 'vaporeora:item/powder/bismite'],
  ['powder/zinc_bloom', 'vaporeora:item/powder/zinc_bloom'],
]) {
  writeJson(path.join(res, 'assets', 'vaporeora', 'models', 'item', `${file}.json`), {
    parent: 'minecraft:item/generated',
    textures: { layer0: texture },
  });
}

/* ------------------------------------------------------------------ */
/* Placeholder item textures                                          */
/* ------------------------------------------------------------------ */

function drawPowder(base, dark, light) {
  const img = canvas();
  // A small pile of powder with a few scattered grains.
  rect(img, 3, 10, 10, 3, [...dark, 255]);
  rect(img, 4, 9, 8, 3, [...base, 255]);
  rect(img, 5, 8, 6, 2, [...base, 255]);
  rect(img, 6, 7, 4, 2, [...light, 255]);
  for (const [x, y] of [[2, 6], [12, 6], [4, 5], [10, 4], [13, 9]]) {
    setPixel(img, x, y, [...light, 255]);
    setPixel(img, x + 1, y, [...base, 255]);
  }
  return img;
}

const bismite = drawPowder([210, 195, 140], [145, 130, 90], [240, 230, 185]);
writePng(path.join(res, 'assets', 'vaporeora', 'textures', 'item', 'powder', 'bismite.png'), 16, 16, bismite.data);

const zincBloom = drawPowder([195, 202, 208], [135, 142, 150], [235, 242, 248]);
writePng(path.join(res, 'assets', 'vaporeora', 'textures', 'item', 'powder', 'zinc_bloom.png'), 16, 16, zincBloom.data);

function drawMatte() {
  const img = canvas();
  const base = [92, 72, 58, 255];
  const dark = [55, 42, 34, 255];
  const light = [150, 105, 72, 255];
  for (const [x, y, w, h] of [[3, 5, 5, 5], [9, 4, 4, 4], [6, 10, 6, 4], [11, 10, 3, 3]]) {
    rect(img, x - 1, y - 1, w + 2, h + 2, dark);
    rect(img, x, y, w, h, base);
    setPixel(img, x, y, light);
    setPixel(img, x + 1, y, light);
  }
  return img;
}

const matte = drawMatte();
writePng(path.join(res, 'assets', 'vaporeora', 'textures', 'item', 'copper_matte.png'), 16, 16, matte.data);

console.log('Generated placeholder textures and item models.');
