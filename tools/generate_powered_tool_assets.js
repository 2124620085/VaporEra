/*
 * Generates placeholder 16x16 item icons and handheld models for the
 * jackhammer and chainsaw. Run from the project root:
 *   node tools/generate_powered_tool_assets.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const assets = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora');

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

function chunk(type, payload) {
  const typeBuf = Buffer.from(type, 'ascii');
  const length = Buffer.alloc(4);
  length.writeUInt32BE(payload.length, 0);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(Buffer.concat([typeBuf, payload])), 0);
  return Buffer.concat([length, typeBuf, payload, crc]);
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

function rgb(r, g, b) {
  return [r, g, b, 255];
}

function shade(color, factor) {
  return [
    Math.max(0, Math.min(255, Math.round(color[0] * factor))),
    Math.max(0, Math.min(255, Math.round(color[1] * factor))),
    Math.max(0, Math.min(255, Math.round(color[2] * factor))),
    255,
  ];
}

function canvas() {
  const W = 16;
  const H = 16;
  const pixels = Buffer.alloc(W * H * 4);
  return {
    pixels,
    set(x, y, color) {
      if (x < 0 || x >= W || y < 0 || y >= H) return;
      pixels.set(color, (y * W + x) * 4);
    },
    fill(x0, y0, x1, y1, color) {
      for (let y = y0; y <= y1; y++) {
        for (let x = x0; x <= x1; x++) this.set(x, y, color);
      }
    },
  };
}

const OUTLINE = rgb(28, 22, 18);
const WOOD = rgb(126, 86, 50);
const WOOD_LIGHT = rgb(157, 112, 66);
const BRASS = rgb(201, 162, 39);
const BRASS_LIGHT = rgb(235, 199, 92);
const STEEL = rgb(105, 105, 105);
const STEEL_LIGHT = rgb(150, 150, 150);
const RED_STEEL = rgb(122, 28, 24);
const RED_STEEL_LIGHT = rgb(168, 48, 38);

function drawJackhammer() {
  const c = canvas();

  // Top handle.
  c.fill(6, 1, 9, 1, OUTLINE);
  c.fill(6, 2, 9, 4, WOOD);
  c.fill(6, 2, 6, 4, WOOD_LIGHT);
  c.set(5, 3, OUTLINE);
  c.set(10, 3, OUTLINE);
  c.fill(5, 4, 10, 4, OUTLINE);

  // Brass engine body.
  c.fill(5, 5, 10, 9, OUTLINE);
  c.fill(6, 5, 9, 8, BRASS);
  c.fill(6, 5, 6, 8, BRASS_LIGHT);
  c.fill(7, 6, 8, 6, OUTLINE);
  c.set(7, 7, BRASS_LIGHT);
  c.set(8, 7, BRASS_LIGHT);

  // Steel shaft.
  c.fill(7, 9, 8, 11, OUTLINE);
  c.fill(7, 9, 7, 10, STEEL_LIGHT);
  c.set(8, 10, STEEL);

  // Red steel bit.
  c.fill(5, 12, 10, 12, OUTLINE);
  c.fill(6, 12, 9, 14, RED_STEEL);
  c.fill(6, 12, 6, 14, RED_STEEL_LIGHT);
  c.fill(7, 15, 8, 15, OUTLINE);
  c.set(7, 14, RED_STEEL_LIGHT);

  return c.pixels;
}

function drawChainsaw() {
  const c = canvas();

  // Guide bar and teeth.
  c.fill(1, 6, 11, 10, OUTLINE);
  c.fill(2, 7, 10, 9, STEEL);
  c.fill(2, 7, 10, 7, STEEL_LIGHT);
  for (let x = 2; x <= 10; x += 2) {
    c.set(x, 5, OUTLINE);
    c.set(x + 1, 10, OUTLINE);
  }

  // Engine body.
  c.fill(9, 4, 13, 11, OUTLINE);
  c.fill(10, 5, 12, 10, BRASS);
  c.fill(10, 5, 10, 10, BRASS_LIGHT);
  c.fill(11, 7, 12, 8, RED_STEEL);

  // Top handle.
  c.fill(10, 1, 14, 1, OUTLINE);
  c.fill(10, 2, 10, 3, WOOD);
  c.fill(14, 2, 14, 3, WOOD);
  c.fill(10, 3, 14, 3, OUTLINE);

  // Fuel cap / vent.
  c.set(12, 6, OUTLINE);
  c.set(12, 9, OUTLINE);

  return c.pixels;
}

function writeItemModel(name) {
  const file = path.join(assets, 'models', 'item', `${name}.json`);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify({
    parent: 'minecraft:item/handheld',
    textures: { layer0: `vaporeora:item/${name}` },
  }, null, 2) + '\n');
}

writeItemModel('jackhammer');
writePng(path.join(assets, 'textures', 'item', 'jackhammer.png'), 16, 16, drawJackhammer());

writeItemModel('chainsaw');
writePng(path.join(assets, 'textures', 'item', 'chainsaw.png'), 16, 16, drawChainsaw());

function drawJackhammerHead() {
  const c = canvas();
  c.fill(4, 2, 11, 4, OUTLINE);
  c.fill(5, 2, 10, 3, BRASS);
  c.fill(5, 2, 5, 3, BRASS_LIGHT);
  c.fill(6, 4, 9, 6, OUTLINE);
  c.fill(7, 4, 8, 13, RED_STEEL);
  c.fill(7, 4, 7, 13, RED_STEEL_LIGHT);
  c.fill(6, 14, 9, 15, OUTLINE);
  c.set(7, 14, RED_STEEL_LIGHT);
  return c.pixels;
}

function drawChainsawHead() {
  const c = canvas();
  c.fill(2, 6, 12, 9, OUTLINE);
  c.fill(3, 7, 11, 8, STEEL);
  c.fill(3, 7, 11, 7, STEEL_LIGHT);
  for (let x = 3; x <= 11; x += 2) {
    c.set(x, 5, OUTLINE);
    c.set(x + 1, 10, OUTLINE);
  }
  c.fill(10, 4, 13, 11, OUTLINE);
  c.fill(11, 5, 12, 10, BRASS);
  c.fill(11, 7, 12, 8, RED_STEEL);
  return c.pixels;
}

function writeHeadItem(name) {
  const file = path.join(assets, 'models', 'item', `${name}.json`);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify({
    parent: 'minecraft:item/generated',
    textures: { layer0: `vaporeora:item/${name}` },
  }, null, 2) + '\n');
  writePng(path.join(assets, 'textures', 'item', `${name}.png`), 16, 16,
    name === 'jackhammer_head' ? drawJackhammerHead() : drawChainsawHead());
}

writeHeadItem('jackhammer_head');
writeHeadItem('chainsaw_head');

function drawHeadlessJackhammer() {
  const c = canvas();
  c.fill(6, 1, 9, 1, OUTLINE);
  c.fill(6, 2, 9, 4, WOOD);
  c.fill(6, 2, 6, 4, WOOD_LIGHT);
  c.set(5, 3, OUTLINE);
  c.set(10, 3, OUTLINE);
  c.fill(5, 4, 10, 4, OUTLINE);

  c.fill(5, 5, 10, 9, OUTLINE);
  c.fill(6, 5, 9, 8, BRASS);
  c.fill(6, 5, 6, 8, BRASS_LIGHT);
  c.fill(7, 6, 8, 6, OUTLINE);
  c.set(7, 7, BRASS_LIGHT);
  c.set(8, 7, BRASS_LIGHT);

  // Empty collar where the head used to be.
  c.fill(6, 10, 9, 11, OUTLINE);
  c.fill(7, 10, 8, 11, rgb(45, 45, 45));
  return c.pixels;
}

function drawHeadlessChainsaw() {
  const c = canvas();
  c.fill(9, 4, 13, 11, OUTLINE);
  c.fill(10, 5, 12, 10, BRASS);
  c.fill(10, 5, 10, 10, BRASS_LIGHT);
  c.fill(11, 7, 12, 8, RED_STEEL);

  c.fill(10, 1, 14, 1, OUTLINE);
  c.fill(10, 2, 10, 3, WOOD);
  c.fill(14, 2, 14, 3, WOOD);
  c.fill(10, 3, 14, 3, OUTLINE);

  // Empty mounting socket where the bar used to be.
  c.fill(7, 7, 9, 9, OUTLINE);
  c.fill(8, 8, 8, 8, rgb(45, 45, 45));
  return c.pixels;
}

function writeHeadlessItem(name, pixels) {
  const file = path.join(assets, 'models', 'item', `${name}.json`);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify({
    parent: 'minecraft:item/generated',
    textures: { layer0: `vaporeora:item/${name}` },
  }, null, 2) + '\n');
  writePng(path.join(assets, 'textures', 'item', `${name}.png`), 16, 16, pixels);
}

writeHeadlessItem('headless_jackhammer', drawHeadlessJackhammer());
writeHeadlessItem('headless_chainsaw', drawHeadlessChainsaw());

function drawOilFiller() {
  const c = canvas();
  const darkMetal = rgb(58, 62, 66);
  const tar = rgb(62, 42, 20);
  const tarLight = rgb(96, 66, 28);

  c.fill(0, 0, 15, 15, darkMetal);
  c.fill(1, 1, 14, 14, STEEL);
  c.fill(1, 1, 14, 1, STEEL_LIGHT);

  // Central tar tank with a sight glass.
  c.fill(5, 3, 10, 13, OUTLINE);
  c.fill(6, 4, 9, 12, tar);
  c.fill(6, 4, 9, 5, tarLight);
  c.fill(6, 12, 6, 12, STEEL_LIGHT);

  // Brass cap and fittings.
  c.fill(6, 1, 9, 2, BRASS);
  c.fill(6, 1, 6, 2, BRASS_LIGHT);
  c.set(11, 6, OUTLINE);
  c.set(12, 6, BRASS);
  c.set(3, 10, OUTLINE);
  c.set(2, 10, BRASS);

  // Red steel band and corner bolts.
  c.fill(2, 14, 13, 14, RED_STEEL);
  for (const [x, y] of [[2, 2], [13, 2], [2, 13], [13, 13]]) c.set(x, y, OUTLINE);

  return c.pixels;
}

const blockModel = {
  parent: 'minecraft:block/cube_all',
  textures: { all: 'vaporeora:block/oil_filler' },
};
fs.mkdirSync(path.join(assets, 'models', 'block'), { recursive: true });
fs.writeFileSync(path.join(assets, 'models', 'block', 'oil_filler.json'), JSON.stringify(blockModel, null, 2) + '\n');
fs.writeFileSync(path.join(assets, 'models', 'item', 'oil_filler.json'), JSON.stringify({ parent: 'vaporeora:block/oil_filler' }, null, 2) + '\n');
fs.mkdirSync(path.join(assets, 'blockstates'), { recursive: true });
fs.writeFileSync(path.join(assets, 'blockstates', 'oil_filler.json'), JSON.stringify({
  variants: { '': { model: 'vaporeora:block/oil_filler' } },
}, null, 2) + '\n');
writePng(path.join(assets, 'textures', 'block', 'oil_filler.png'), 16, 16, drawOilFiller());

console.log('Generated powered-tool icons, models and oil-filler assets.');
