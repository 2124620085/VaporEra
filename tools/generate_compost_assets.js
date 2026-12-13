/*
 * Generates compost item assets:
 *   - six 16x16 compost item textures and their item models
 * Run from the project root: node tools/generate_compost_assets.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const itemDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'item');
const modelDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'models', 'item');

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

function canvas(w, h) {
  const pixels = Buffer.alloc(w * h * 4);
  const set = (x, y, c) => {
    if (x < 0 || x >= w || y < 0 || y >= h) return;
    pixels.set(c, (y * w + x) * 4);
  };
  const rect = (x, y, rw, rh, c) => {
    for (let yy = y; yy < y + rh; yy++) for (let xx = x; xx < x + rw; xx++) set(xx, yy, c);
  };
  return { pixels, set, rect };
}

const OUTLINE = [48, 34, 24, 255];
const T = [0, 0, 0, 0];

function drawMound(c, base, light, dark) {
  const rows = [
    [6, 8, 4],
    [5, 9, 6],
    [4, 10, 8],
    [3, 11, 10],
    [3, 12, 10],
    [4, 13, 8],
  ];
  for (const [x, y, w] of rows) c.rect(x, y, w, 1, OUTLINE);
  c.rect(6, 9, 4, 4, base);
  c.rect(5, 10, 6, 3, base);
  c.rect(4, 11, 8, 1, base);
  c.rect(7, 9, 2, 1, light);
  c.rect(6, 10, 1, 1, light);
  c.rect(9, 11, 1, 1, light);
  c.rect(5, 12, 1, 1, dark);
  c.rect(10, 12, 1, 1, dark);
  c.rect(8, 12, 1, 1, dark);
}

function drawSprout(c) {
  c.rect(8, 6, 1, 3, [70, 110, 50, 255]);
  c.rect(6, 6, 2, 1, [100, 150, 70, 255]);
  c.rect(9, 7, 2, 1, [100, 150, 70, 255]);
}

function drawFishBone(c) {
  c.rect(9, 7, 4, 1, [210, 190, 150, 255]);
  c.set(13, 6, [210, 190, 150, 255]);
  c.set(13, 8, [210, 190, 150, 255]);
  c.set(9, 6, [210, 190, 150, 255]);
  c.set(9, 8, [210, 190, 150, 255]);
}

function drawFeather(c) {
  c.rect(9, 5, 1, 5, [230, 226, 210, 255]);
  c.set(8, 6, [245, 242, 232, 255]);
  c.set(10, 6, [245, 242, 232, 255]);
  c.set(8, 7, [245, 242, 232, 255]);
  c.set(10, 8, [245, 242, 232, 255]);
}

function drawMixed(c) {
  c.set(6, 10, [200, 90, 70, 255]);
  c.set(8, 11, [90, 150, 70, 255]);
  c.set(10, 10, [90, 120, 190, 255]);
  c.set(7, 12, [210, 180, 70, 255]);
}

function drawFlies(c) {
  c.set(4, 6, [30, 30, 30, 255]);
  c.set(11, 5, [30, 30, 30, 255]);
  c.set(12, 8, [30, 30, 30, 255]);
}

function drawItem(file, painter) {
  const c = canvas(16, 16);
  painter(c);
  writePng(path.join(itemDir, `${file}.png`), 16, 16, c.pixels);
  fs.mkdirSync(modelDir, { recursive: true });
  fs.writeFileSync(path.join(modelDir, `${file}.json`), JSON.stringify({
    parent: 'minecraft:item/generated',
    textures: { layer0: `vaporeora:item/${file}` },
  }, null, 2) + '\n');
}

drawItem('cured_compost', c => {
  drawMound(c, [120, 86, 50, 255], [154, 112, 66, 255], [78, 54, 30, 255]);
  drawSprout(c);
});
drawItem('fish_compost', c => {
  drawMound(c, [110, 78, 52, 255], [146, 108, 70, 255], [72, 48, 30, 255]);
  drawFishBone(c);
});
drawItem('feather_compost', c => {
  drawMound(c, [130, 110, 80, 255], [166, 144, 108, 255], [88, 72, 50, 255]);
  drawFeather(c);
});
drawItem('manure_compost', c => {
  drawMound(c, [80, 58, 36, 255], [116, 88, 54, 255], [52, 36, 22, 255]);
});
drawItem('mixed_compost', c => {
  drawMound(c, [110, 86, 54, 255], [150, 120, 76, 255], [76, 56, 32, 255]);
  drawMixed(c);
});
drawItem('rotten_compost', c => {
  drawMound(c, [70, 78, 50, 255], [104, 112, 70, 255], [42, 48, 30, 255]);
  drawFlies(c);
});

console.log('Generated compost item textures and item models.');
