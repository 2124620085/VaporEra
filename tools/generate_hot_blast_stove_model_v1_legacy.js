/*
 * LEGACY: generates the old V1 hot blast stove assets.
 * Disabled unless ALLOW_LEGACY_STOVE_GENERATOR=1.
 *
 * Converts the Blockbench hot_blast_stove.bbmodel into Minecraft Java block
 * and item models, plus lit/unlit palette textures.
 *
 * Run from the project root: node tools/generate_hot_blast_stove_model.js
 *
 * Input : references/models/hot_blast_stove.bbmodel
 * Output:
 *   assets/vaporeora/models/block/hot_blast_stove.json      (unlit)
 *   assets/vaporeora/models/block/hot_blast_stove_lit.json  (lit)
 *   assets/vaporeora/models/item/hot_blast_stove.json
 *   assets/vaporeora/blockstates/hot_blast_stove.json       (facing + lit)
 *   assets/vaporeora/textures/block/hot_blast_stove_palette.png
 *   assets/vaporeora/textures/block/hot_blast_stove_palette_lit.png
 *
 * The .bbmodel embeds its 128x128 palette texture. The lit model uses that
 * texture unchanged; the unlit model replaces the fire swatches with dark
 * ash/soot colors. Transparent palette cells are filled with the body color
 * so distant mipmaps do not blend into transparency.
 */
if (process.env.ALLOW_LEGACY_STOVE_GENERATOR !== '1') {
  throw new Error('Legacy V1 stove generator disabled. Use tools/generate_hot_blast_stove_model.js for the current V2 model.');
}

const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const res = path.join(root, 'src', 'main', 'resources');
const sourceFile = path.join(root, 'references', 'models', 'hot_blast_stove.bbmodel');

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
  if (png[24] !== 8 || png[25] !== 6 || png[28] !== 0)
  {
    throw new Error('Only 8-bit RGBA, non-interlaced PNGs are supported.');
  }

  const idat = [];
  for (let p = 8; p < png.length;)
  {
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

  for (let y = 0; y < height; y++)
  {
    const filter = raw[offset++];
    const row = raw.subarray(offset, offset + stride);
    offset += stride;
    const current = Buffer.alloc(stride);
    for (let x = 0; x < stride; x++)
    {
      const left = x >= 4 ? current[x - 4] : 0;
      const up = previous[x];
      const upLeft = x >= 4 ? previous[x - 4] : 0;
      let value = row[x];
      if (filter === 1) value = (value + left) & 0xFF;
      else if (filter === 2) value = (value + up) & 0xFF;
      else if (filter === 3) value = (value + ((left + up) >> 1)) & 0xFF;
      else if (filter === 4)
      {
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
  for (let y = 0; y < height; y++)
  {
    const rowStart = y * (width * 4 + 1);
    raw[rowStart] = 0;
    for (let x = 0; x < width; x++)
    {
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
/* Model + texture                                                    */
/* ------------------------------------------------------------------ */

const model = JSON.parse(fs.readFileSync(sourceFile, 'utf8'));
const textureEntry = model.textures.find(texture => texture.source && texture.source.startsWith('data:image/png;base64,'));
if (!textureEntry)
{
  throw new Error('The .bbmodel has no embedded PNG texture.');
}

const sourceTexture = readPng(Buffer.from(textureEntry.source.split(',')[1], 'base64'));
if (sourceTexture.width !== 128 || sourceTexture.height !== 128)
{
  throw new Error(`Expected a 128x128 texture, got ${sourceTexture.width}x${sourceTexture.height}`);
}

const BACKGROUND = [51, 55, 60, 255];
const FIRE_TO_ASH = {
  '255,106,0': [42, 26, 22],
  '255,140,0': [42, 26, 22],
  '255,179,71': [58, 36, 32],
  '255,209,102': [58, 36, 32],
  '194,43,0': [31, 31, 31],
  '122,31,0': [31, 31, 31],
};

function palettePixels(lit) {
  const data = new Uint8Array(sourceTexture.data.length);
  for (let i = 0; i < data.length; i += 4)
  {
    if (sourceTexture.data[i + 3] === 0)
    {
      data[i] = BACKGROUND[0];
      data[i + 1] = BACKGROUND[1];
      data[i + 2] = BACKGROUND[2];
      data[i + 3] = BACKGROUND[3];
    }
    else
    {
      data[i] = sourceTexture.data[i];
      data[i + 1] = sourceTexture.data[i + 1];
      data[i + 2] = sourceTexture.data[i + 2];
      data[i + 3] = sourceTexture.data[i + 3];
    }
    if (!lit)
    {
      const key = `${data[i]},${data[i + 1]},${data[i + 2]}`;
      const ash = FIRE_TO_ASH[key];
      if (ash)
      {
        data[i] = ash[0];
        data[i + 1] = ash[1];
        data[i + 2] = ash[2];
      }
    }
  }
  return data;
}

function convertElement(element) {
  if (element.rotation && element.rotation.some(value => value !== 0))
  {
    throw new Error(`Rotated cube "${element.name}" is not supported by this converter.`);
  }
  for (let axis = 0; axis < 3; axis++)
  {
    if (!(element.to[axis] > element.from[axis]))
    {
      throw new Error(`Cube "${element.name}" has a zero-size axis.`);
    }
  }

  const faces = {};
  for (const [direction, face] of Object.entries(element.faces))
  {
    faces[direction] = {
      uv: face.uv.map(value => value / 8),
      texture: '#0',
    };
  }

  // blockbench-modeler builds models around x=0, z=0 (values -8..8), while a
  // Java block model is anchored at its north-west-bottom corner (0..16).
  // Shift x and z by half a block; y is already 0..16.
  const offset = 8;
  return {
    from: [element.from[0] + offset, element.from[1], element.from[2] + offset],
    to: [element.to[0] + offset, element.to[1], element.to[2] + offset],
    faces,
  };
}

const elements = model.elements.map(convertElement);
const blockDir = path.join(res, 'assets', 'vaporeora', 'models', 'block');
const itemDir = path.join(res, 'assets', 'vaporeora', 'models', 'item');
const blockStateDir = path.join(res, 'assets', 'vaporeora', 'blockstates');
const textureDir = path.join(res, 'assets', 'vaporeora', 'textures', 'block');

function blockModel(texture) {
  return {
    parent: 'minecraft:block/block',
    ambientocclusion: false,
    textures: {
      0: texture,
      particle: texture,
    },
    elements,
  };
}

writeJson(path.join(blockDir, 'hot_blast_stove.json'), blockModel('vaporeora:block/hot_blast_stove_palette'));
writeJson(path.join(blockDir, 'hot_blast_stove_lit.json'), blockModel('vaporeora:block/hot_blast_stove_palette_lit'));

writeJson(path.join(itemDir, 'hot_blast_stove.json'), {
  parent: 'minecraft:block/block',
  ambientocclusion: false,
  textures: {
    0: 'vaporeora:block/hot_blast_stove_palette',
    particle: 'vaporeora:block/hot_blast_stove_palette',
  },
  elements,
});

const variants = {};
for (const lit of [false, true])
{
  for (const [facing, y] of [['north', 0], ['south', 180], ['west', 270], ['east', 90]])
  {
    const variant = { model: `vaporeora:block/hot_blast_stove${lit ? '_lit' : ''}` };
    if (y !== 0) variant.y = y;
    variants[`facing=${facing},lit=${lit}`] = variant;
  }
}
writeJson(path.join(blockStateDir, 'hot_blast_stove.json'), { variants });

writePng(path.join(textureDir, 'hot_blast_stove_palette.png'), 128, 128, palettePixels(false));
writePng(path.join(textureDir, 'hot_blast_stove_palette_lit.png'), 128, 128, palettePixels(true));

console.log(`Generated hot blast stove models (${elements.length} elements) and palette textures.`);
