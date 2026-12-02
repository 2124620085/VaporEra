/*
 * Generates the smelting furnace block/item/GUI textures.
 * Run from the project root: node tools/generate_smelting_assets.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const texRoot = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures');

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

function canvas(width, height) {
  return { width, height, pixels: Buffer.alloc(width * height * 4) };
}

function setPixel(c, x, y, color) {
  if (x < 0 || y < 0 || x >= c.width || y >= c.height) return;
  const i = (y * c.width + x) * 4;
  c.pixels[i] = color[0];
  c.pixels[i + 1] = color[1];
  c.pixels[i + 2] = color[2];
  c.pixels[i + 3] = color[3] === undefined ? 255 : color[3];
}

function rect(c, x, y, w, h, color) {
  for (let yy = y; yy < y + h; yy++) {
    for (let xx = x; xx < x + w; xx++) {
      setPixel(c, xx, yy, color);
    }
  }
}

function noise(c, x, y, w, h, base, dark, light, seed) {
  for (let yy = y; yy < y + h; yy++) {
    for (let xx = x; xx < x + w; xx++) {
      const n = (xx * 7 + yy * 13 + seed) % 23;
      setPixel(c, xx, yy, n === 0 ? dark : n === 5 ? light : base);
    }
  }
}

const STONE = [58, 53, 48, 255];
const STONE_DARK = [44, 40, 36, 255];
const STONE_LIGHT = [74, 68, 61, 255];
const COPPER = [176, 122, 58, 255];
const COPPER_LIGHT = [216, 168, 96, 255];
const COPPER_DARK = [120, 80, 36, 255];
const VENT_DARK = [28, 22, 18, 255];
const FIRE = [255, 140, 40, 255];
const FIRE_LIGHT = [255, 214, 120, 255];

function blockTexture(lit) {
  const c = canvas(16, 16);
  noise(c, 0, 0, 16, 16, STONE, STONE_DARK, STONE_LIGHT, 11);

  // Brick joints.
  rect(c, 0, 5, 16, 1, STONE_DARK);
  rect(c, 0, 10, 16, 1, STONE_DARK);
  rect(c, 8, 0, 1, 5, STONE_DARK);
  rect(c, 4, 6, 1, 4, STONE_DARK);
  rect(c, 12, 11, 1, 5, STONE_DARK);

  // Copper band and vent mouth.
  rect(c, 0, 12, 16, 2, COPPER);
  rect(c, 0, 12, 16, 1, COPPER_LIGHT);
  rect(c, 0, 14, 16, 1, COPPER_DARK);
  rect(c, 5, 6, 6, 4, VENT_DARK);

  if (lit) {
    rect(c, 6, 7, 4, 2, FIRE);
    rect(c, 7, 7, 2, 1, FIRE_LIGHT);
    rect(c, 0, 12, 16, 1, [232, 184, 112, 255]);
  }

  // Bolts.
  setPixel(c, 2, 13, COPPER_LIGHT);
  setPixel(c, 13, 13, COPPER_LIGHT);
  return c;
}

function slagTexture() {
  const c = canvas(16, 16);
  // Transparent background; an irregular dark lump with copper flecks.
  for (let y = 3; y < 14; y++) {
    for (let x = 3; x < 14; x++) {
      const dx = x - 8;
      const dy = y - 8;
      const d = dx * dx + dy * dy;
      if (d < 24 || (d < 36 && ((x + y) % 3 !== 0))) {
        const n = (x * 5 + y * 9) % 7;
        setPixel(c, x, y, n === 0 ? [38, 34, 32, 255] : n === 1 ? [96, 82, 68, 255] : [64, 58, 52, 255]);
      }
    }
  }
  // Glowing metal flecks.
  setPixel(c, 6, 6, [214, 142, 58, 255]);
  setPixel(c, 9, 8, [176, 112, 44, 255]);
  setPixel(c, 7, 11, [232, 168, 82, 255]);
  setPixel(c, 11, 10, [140, 90, 40, 255]);
  // Highlight edge.
  setPixel(c, 5, 5, [150, 136, 118, 255]);
  setPixel(c, 10, 4, [120, 108, 94, 255]);
  return c;
}

function guiTexture() {
  const c = canvas(176, 176);
  const BASE = [58, 53, 48, 255];
  const BASE_DARK = [48, 44, 40, 255];
  const BASE_LIGHT = [68, 62, 56, 255];
  const HEADER = [74, 66, 58, 255];
  const HEADER_DARK = [62, 55, 48, 255];
  const HEADER_LIGHT = [86, 77, 67, 255];
  const INVENTORY = [51, 46, 42, 255];
  const INVENTORY_DARK = [43, 39, 35, 255];
  const INVENTORY_LIGHT = [60, 54, 49, 255];
  const DARK = [28, 25, 22, 255];
  const INNER = [90, 81, 72, 255];
  const RECESS = [36, 31, 27, 255];

  noise(c, 0, 0, 176, 176, BASE, BASE_DARK, BASE_LIGHT, 0);

  // Outer frame.
  rect(c, 0, 0, 176, 1, DARK);
  rect(c, 0, 175, 176, 1, DARK);
  rect(c, 0, 0, 1, 176, DARK);
  rect(c, 175, 0, 1, 176, DARK);
  rect(c, 1, 1, 174, 1, INNER);
  rect(c, 1, 174, 174, 1, INNER);
  rect(c, 1, 1, 1, 174, INNER);
  rect(c, 174, 1, 1, 174, INNER);

  // Header.
  noise(c, 2, 2, 172, 12, HEADER, HEADER_DARK, HEADER_LIGHT, 3);
  rect(c, 2, 13, 172, 1, COPPER);
  rect(c, 2, 14, 172, 1, DARK);
  setPixel(c, 4, 4, COPPER_LIGHT);
  setPixel(c, 5, 5, COPPER_DARK);
  setPixel(c, 170, 4, COPPER_LIGHT);
  setPixel(c, 171, 5, COPPER_DARK);

  function slotFrame(x, y) {
    // Vanilla draws the 18x18 slot sprite at (x - 1, y - 1).
    rect(c, x - 2, y - 2, 22, 22, COPPER);
    rect(c, x - 1, y - 1, 18, 18, RECESS);
    rect(c, x - 1, y - 1, 18, 1, INNER);
    rect(c, x - 1, y - 1, 1, 18, INNER);
    setPixel(c, x - 2, y - 2, COPPER_LIGHT);
    setPixel(c, x + 17, y - 2, COPPER_DARK);
    setPixel(c, x - 2, y + 17, COPPER_DARK);
    setPixel(c, x + 17, y + 17, COPPER_LIGHT);
  }

  // Inputs: ore, reductant, flux.
  slotFrame(26, 18);
  slotFrame(26, 40);
  slotFrame(26, 62);
  // Outputs: metal/item, slag.
  slotFrame(110, 18);
  slotFrame(110, 40);

  // Progress track.
  rect(c, 53, 44, 48, 8, COPPER);
  rect(c, 54, 45, 46, 1, COPPER_LIGHT);
  rect(c, 55, 45, 44, 5, RECESS);

  // Temperature bar.
  rect(c, 141, 15, 11, 50, COPPER);
  rect(c, 142, 16, 1, 48, COPPER_LIGHT);
  rect(c, 143, 17, 7, 46, RECESS);
  rect(c, 145, 19, 5, 44, [48, 30, 24, 255]);

  // Player inventory panel.
  rect(c, 4, 90, 169, 1, COPPER);
  rect(c, 4, 90, 1, 85, DARK);
  rect(c, 171, 90, 1, 85, DARK);
  rect(c, 4, 174, 169, 1, DARK);
  noise(c, 5, 91, 166, 83, INVENTORY, INVENTORY_DARK, INVENTORY_LIGHT, 7);
  rect(c, 8, 147, 160, 1, HEADER);
  setPixel(c, 6, 92, COPPER_LIGHT);
  setPixel(c, 168, 92, COPPER_LIGHT);
  setPixel(c, 6, 172, COPPER_DARK);
  setPixel(c, 168, 172, COPPER_DARK);
  return c;
}

function save(name, texture) {
  const file = path.join(texRoot, name);
  writePng(file, texture.width, texture.height, texture.pixels);
  console.log('Generated ' + file);
}

save(path.join('block', 'smelting_furnace.png'), blockTexture(false));
save(path.join('block', 'smelting_furnace_lit.png'), blockTexture(true));
save(path.join('item', 'smelter_slag.png'), slagTexture());
save(path.join('gui', 'smelting_furnace.png'), guiTexture());
