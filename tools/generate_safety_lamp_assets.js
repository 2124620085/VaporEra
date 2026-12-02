/*
 * Generates the safety lamp block textures and the four colour models.
 * Run from the project root: node tools/generate_safety_lamp_assets.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const blockDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'block');
const modelDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'models', 'block');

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

const IRON = [82, 84, 90, 255];
const IRON_LIGHT = [128, 132, 140, 255];
const IRON_DARK = [42, 44, 50, 255];
const COPPER = [180, 110, 60, 255];
const COPPER_LIGHT = [220, 150, 90, 255];
const GLASS_DARK = [38, 32, 28, 255];

function frameTexture() {
  const c = canvas();
  c.rect(0, 0, 16, 16, IRON);
  c.rect(0, 0, 16, 1, IRON_LIGHT);
  c.rect(0, 15, 16, 1, IRON_DARK);
  c.rect(0, 0, 1, 16, IRON_LIGHT);
  c.rect(15, 0, 1, 16, IRON_DARK);
  c.rect(2, 2, 2, 2, COPPER);
  c.rect(12, 2, 2, 2, COPPER_LIGHT);
  c.rect(2, 12, 2, 2, COPPER_LIGHT);
  c.rect(12, 12, 2, 2, COPPER);
  c.rect(7, 0, 2, 16, IRON_DARK);
  return c;
}

function glassTexture(color, light) {
  const c = canvas();
  c.rect(0, 0, 16, 16, color);
  c.rect(1, 1, 14, 14, light);
  c.rect(2, 2, 12, 12, color);
  c.rect(0, 0, 16, 1, GLASS_DARK);
  c.rect(0, 15, 16, 1, GLASS_DARK);
  c.rect(0, 0, 1, 16, GLASS_DARK);
  c.rect(15, 0, 1, 16, GLASS_DARK);
  c.rect(7, 1, 2, 14, GLASS_DARK);
  c.rect(1, 7, 14, 2, GLASS_DARK);
  return c;
}

function modelJson(glass) {
  return {
    textures: {
      particle: 'vaporeora:block/safety_lamp_frame',
      frame: 'vaporeora:block/safety_lamp_frame',
      glass: `vaporeora:block/safety_lamp_${glass}`,
    },
    elements: [
      {
        from: [4, 0, 4], to: [12, 2, 12],
        faces: {
          north: { uv: [0, 0, 16, 16], texture: '#frame' },
          east: { uv: [0, 0, 16, 16], texture: '#frame' },
          south: { uv: [0, 0, 16, 16], texture: '#frame' },
          west: { uv: [0, 0, 16, 16], texture: '#frame' },
          up: { uv: [0, 0, 16, 16], texture: '#frame' },
          down: { uv: [0, 0, 16, 16], texture: '#frame' },
        },
      },
      {
        from: [5, 2, 5], to: [11, 10, 11],
        faces: {
          north: { uv: [0, 0, 16, 16], texture: '#glass' },
          east: { uv: [0, 0, 16, 16], texture: '#glass' },
          south: { uv: [0, 0, 16, 16], texture: '#glass' },
          west: { uv: [0, 0, 16, 16], texture: '#glass' },
          up: { uv: [0, 0, 16, 16], texture: '#glass' },
          down: { uv: [0, 0, 16, 16], texture: '#glass' },
        },
      },
      {
        from: [3, 10, 3], to: [13, 12, 13],
        faces: {
          north: { uv: [0, 0, 16, 16], texture: '#frame' },
          east: { uv: [0, 0, 16, 16], texture: '#frame' },
          south: { uv: [0, 0, 16, 16], texture: '#frame' },
          west: { uv: [0, 0, 16, 16], texture: '#frame' },
          up: { uv: [0, 0, 16, 16], texture: '#frame' },
          down: { uv: [0, 0, 16, 16], texture: '#frame' },
        },
      },
      {
        from: [7, 12, 7], to: [9, 15, 9],
        faces: {
          north: { uv: [0, 0, 16, 16], texture: '#frame' },
          east: { uv: [0, 0, 16, 16], texture: '#frame' },
          south: { uv: [0, 0, 16, 16], texture: '#frame' },
          west: { uv: [0, 0, 16, 16], texture: '#frame' },
          up: { uv: [0, 0, 16, 16], texture: '#frame' },
          down: { uv: [0, 0, 16, 16], texture: '#frame' },
        },
      },
    ],
  };
}

const variants = {
  safe: { color: [74, 172, 82, 255], light: [146, 236, 132, 255] },
  thin: { color: [204, 184, 64, 255], light: [248, 232, 132, 255] },
  low: { color: [220, 132, 48, 255], light: [255, 188, 96, 255] },
  anoxic: { color: [204, 56, 48, 255], light: [255, 128, 104, 255] },
};

writePng(path.join(blockDir, 'safety_lamp_frame.png'), 16, 16, frameTexture().pixels);
for (const [name, colors] of Object.entries(variants)) {
  writePng(path.join(blockDir, `safety_lamp_${name}.png`), 16, 16,
    glassTexture(colors.color, colors.light).pixels);
  fs.writeFileSync(path.join(modelDir, `safety_lamp_${name}.json`),
    JSON.stringify(modelJson(name), null, 2) + '\n');
}
console.log('Wrote safety lamp textures and models');
