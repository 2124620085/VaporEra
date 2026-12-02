/*
 * Converts the approved greenhouse mid-game Blockbench models into Java block
 * and item models plus 128x128 palette textures.
 *
 * Run from the project root:
 *   node tools/generate_greenhouse_models.js
 *
 * Source models:
 *   references/models/greenhouse_midgame/greenhouse_controller.bbmodel
 *   references/models/greenhouse_midgame/greenhouse_firebox.bbmodel
 *   references/models/greenhouse_midgame/greenhouse_cold_tank.bbmodel
 *   references/models/greenhouse_midgame/greenhouse_fertigation_tank.bbmodel
 *   references/models/greenhouse_midgame/greenhouse_port.bbmodel
 *
 * The firebox fire cubes (`fb_*`) are intentionally left out of the static
 * model. FireboxRenderer draws the animated burning window at runtime.
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const sourceDir = path.join(root, 'references', 'models', 'greenhouse_midgame');
const blockDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'models', 'block');
const itemDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'models', 'item');
const blockStateDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'blockstates');
const textureDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'block');

/* ------------------------------------------------------------------ */
/* PNG read/write                                                     */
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
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(Buffer.concat([typeBuf, data])), 0);
  return Buffer.concat([length, typeBuf, data, crc]);
}

function readPng(png) {
  const width = png.readUInt32BE(16);
  const height = png.readUInt32BE(20);
  if (png[24] !== 8 || png[25] !== 6 || png[28] !== 0) {
    throw new Error('Only 8-bit RGBA, non-interlaced PNGs are supported.');
  }

  const idat = [];
  for (let p = 8; p < png.length;) {
    const length = png.readUInt32BE(p);
    const type = png.toString('ascii', p + 4, p + 8);
    if (type === 'IDAT') idat.push(png.subarray(p + 8, p + 8 + length));
    p += 12 + length;
  }
  const raw = zlib.inflateSync(Buffer.concat(idat));

  const stride = width * 4;
  const data = new Uint8Array(width * height * 4);
  let offset = 0;
  let previous = Buffer.alloc(stride);

  for (let y = 0; y < height; y++) {
    const filter = raw[offset++];
    const row = raw.subarray(offset, offset + stride);
    offset += stride;
    const current = Buffer.alloc(stride);
    for (let x = 0; x < stride; x++) {
      const left = x >= 4 ? current[x - 4] : 0;
      const up = previous[x];
      const upLeft = x >= 4 ? previous[x - 4] : 0;
      let value = row[x];
      if (filter === 1) value = (value + left) & 0xFF;
      else if (filter === 2) value = (value + up) & 0xFF;
      else if (filter === 3) value = (value + ((left + up) >> 1)) & 0xFF;
      else if (filter === 4) {
        const pa = Math.abs(up - upLeft);
        const pb = Math.abs(left - upLeft);
        const pc = Math.abs(left + up - 2 * upLeft);
        const predictor = (pa <= pb && pa <= pc) ? left : (pb <= pc ? up : upLeft);
        value = (value + predictor) & 0xFF;
      }
      current[x] = value;
    }
    current.copy(data, y * stride);
    previous = current;
  }
  return { width, height, data };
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

function writeJson(file, value) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(value, null, 2) + '\n', 'utf8');
}

/* ------------------------------------------------------------------ */
/* Model conversion                                                   */
/* ------------------------------------------------------------------ */

const BACKGROUND = [58, 63, 68, 255];

function rounded(value) {
  return Number(value.toFixed(4));
}

function convertElement(element) {
  if (element.rotation && element.rotation.some(value => value !== 0)) {
    throw new Error(`Rotated cube "${element.name}" is not supported by this converter.`);
  }
  const faces = {};
  for (const [direction, face] of Object.entries(element.faces || {})) {
    if (!face.uv) continue;
    faces[direction] = {
      uv: face.uv.map(value => rounded(value / 8)),
      texture: '#0',
    };
  }
  return {
    from: [rounded(element.from[0] + 8), rounded(element.from[1]), rounded(element.from[2] + 8)],
    to: [rounded(element.to[0] + 8), rounded(element.to[1]), rounded(element.to[2] + 8)],
    faces,
  };
}

function loadModel(name) {
  const file = path.join(sourceDir, `${name}.bbmodel`);
  const model = JSON.parse(fs.readFileSync(file, 'utf8'));
  const textureEntry = model.textures.find(texture => texture.source && texture.source.startsWith('data:image/png;base64,'));
  if (!textureEntry) {
    throw new Error(`${name}: no embedded PNG texture.`);
  }
  const texture = readPng(Buffer.from(textureEntry.source.split(',')[1], 'base64'));
  return { model, texture };
}

function palettePixels(texture, transform) {
  const data = new Uint8Array(texture.data.length);
  for (let i = 0; i < data.length; i += 4) {
    if (texture.data[i + 3] === 0) {
      data[i] = BACKGROUND[0];
      data[i + 1] = BACKGROUND[1];
      data[i + 2] = BACKGROUND[2];
      data[i + 3] = BACKGROUND[3];
    } else {
      data[i] = texture.data[i];
      data[i + 1] = texture.data[i + 1];
      data[i + 2] = texture.data[i + 2];
      data[i + 3] = texture.data[i + 3];
    }
    if (transform) {
      const key = `${data[i]},${data[i + 1]},${data[i + 2]}`;
      const replacement = transform[key];
      if (replacement) {
        data[i] = replacement[0];
        data[i + 1] = replacement[1];
        data[i + 2] = replacement[2];
      }
    }
  }
  return data;
}

function writePalette(name, texture, transform) {
  writePng(path.join(textureDir, `${name}.png`), texture.width, texture.height,
    palettePixels(texture, transform));
}

function blockModel(elements, textureName) {
  return {
    parent: 'minecraft:block/block',
    ambientocclusion: false,
    textures: {
      0: `vaporeora:block/${textureName}`,
      particle: `vaporeora:block/${textureName}`,
    },
    elements,
  };
}

function facingVariants(model, extra) {
  const variants = {};
  for (const [facing, y] of [['north', 0], ['south', 180], ['west', 270], ['east', 90]]) {
    const key = extra ? `facing=${facing},${extra}` : `facing=${facing}`;
    const variant = { model };
    if (y !== 0) variant.y = y;
    variants[key] = variant;
  }
  return variants;
}

/* controller: formed uses the original palette, unformed swaps screen/lights */
{
  const { model, texture } = loadModel('greenhouse_controller');
  const elements = model.elements.map(convertElement);
  const off = {
    '107,143,58': [43, 26, 20],
    '63,90,35': [23, 23, 23],
    '255,209,102': [111, 119, 128],
  };
  writePalette('greenhouse_controller_palette', texture, off);
  writePalette('greenhouse_controller_palette_formed', texture, null);
  writeJson(path.join(blockDir, 'greenhouse_controller.json'),
    blockModel(elements, 'greenhouse_controller_palette'));
  writeJson(path.join(blockDir, 'greenhouse_controller_formed.json'),
    blockModel(elements, 'greenhouse_controller_palette_formed'));
  writeJson(path.join(itemDir, 'greenhouse_controller.json'),
    { parent: 'vaporeora:block/greenhouse_controller_formed' });

  const variants = {};
  for (const formed of [false, true]) {
    const modelId = formed
      ? 'vaporeora:block/greenhouse_controller_formed'
      : 'vaporeora:block/greenhouse_controller';
    Object.assign(variants, facingVariants(modelId, `formed=${formed}`));
  }
  writeJson(path.join(blockStateDir, 'greenhouse_controller.json'), { variants });
}

/* firebox: static geometry only, FireboxRenderer adds the animated window */
{
  const { model, texture } = loadModel('greenhouse_firebox');
  const elements = model.elements
    .filter(element => !element.name.startsWith('fb_'))
    .map(convertElement);
  writePalette('firebox_palette', texture, null);
  writeJson(path.join(blockDir, 'firebox.json'), blockModel(elements, 'firebox_palette'));
  writeJson(path.join(blockDir, 'firebox_lit.json'), blockModel(elements, 'firebox_palette'));
  writeJson(path.join(itemDir, 'firebox.json'), { parent: 'vaporeora:block/firebox' });

  const variants = {};
  for (const lit of [false, true]) {
    Object.assign(variants, facingVariants(
      `vaporeora:block/firebox${lit ? '_lit' : ''}`, `lit=${lit}`));
  }
  writeJson(path.join(blockStateDir, 'firebox.json'), { variants });
}

/* cold tank: same geometry for idle and active, active particles come from the block */
{
  const { model, texture } = loadModel('greenhouse_cold_tank');
  const elements = model.elements.map(convertElement);
  writePalette('cold_tank_palette', texture, null);
  writeJson(path.join(blockDir, 'cold_tank.json'), blockModel(elements, 'cold_tank_palette'));
  writeJson(path.join(blockDir, 'cold_tank_active.json'), blockModel(elements, 'cold_tank_palette'));
  writeJson(path.join(itemDir, 'cold_tank.json'), { parent: 'vaporeora:block/cold_tank' });

  const variants = {};
  for (const active of [false, true]) {
    Object.assign(variants, facingVariants(
      `vaporeora:block/cold_tank${active ? '_active' : ''}`, `lit=${active}`));
  }
  writeJson(path.join(blockStateDir, 'cold_tank.json'), { variants });
}

/* fertigation tank: four-sided windows, no facing state */
{
  const { model, texture } = loadModel('greenhouse_fertigation_tank');
  const elements = model.elements.map(convertElement);
  writePalette('fertigation_tank_palette', texture, null);
  writeJson(path.join(blockDir, 'fertigation_tank.json'),
    blockModel(elements, 'fertigation_tank_palette'));
  writeJson(path.join(itemDir, 'fertigation_tank.json'), { parent: 'vaporeora:block/fertigation_tank' });
  writeJson(path.join(blockStateDir, 'fertigation_tank.json'),
    { variants: { '': { model: 'vaporeora:block/fertigation_tank' } } });
}

/* wall port: symmetric four-way flange, no facing state */
{
  const { model, texture } = loadModel('greenhouse_port');
  const elements = model.elements.map(convertElement);
  writePalette('greenhouse_port_palette', texture, null);
  writeJson(path.join(blockDir, 'greenhouse_port.json'),
    blockModel(elements, 'greenhouse_port_palette'));
  writeJson(path.join(itemDir, 'greenhouse_port.json'), { parent: 'vaporeora:block/greenhouse_port' });
  writeJson(path.join(blockStateDir, 'greenhouse_port.json'),
    { variants: { '': { model: 'vaporeora:block/greenhouse_port' } } });
}

console.log('Generated greenhouse mid-game models, blockstates and palette textures.');
