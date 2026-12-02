/*
 * Converts the approved Blockbench retort models into Minecraft Java block
 * models plus palette textures.
 *
 * Run from the project root: node tools/generate_retort_model.js
 *
 * Input:
 *   references/models/retort.bbmodel
 *   references/models/retort_broken.bbmodel
 * Output:
 *   assets/vaporeora/models/block/retort.json          (cold)
 *   assets/vaporeora/models/block/retort_lit.json      (burner glowing)
 *   assets/vaporeora/models/block/retort_broken.json   (after a burst)
 *   assets/vaporeora/models/item/retort.json
 *   assets/vaporeora/blockstates/retort.json
 *   assets/vaporeora/textures/block/retort_palette.png
 *   assets/vaporeora/textures/block/retort_palette_lit.png
 *   assets/vaporeora/textures/block/retort_broken_palette.png
 *
 * Cubes are coloured through a 128x128 palette texture. Only one element
 * rotation axis is allowed by the Java model format; the current models only
 * use single-axis 22.5/45 degree rotations.
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const res = path.join(root, 'src', 'main', 'resources');
const baseFile = path.join(root, 'references', 'models', 'retort.bbmodel');
const brokenFile = path.join(root, 'references', 'models', 'retort_broken.bbmodel');

/* ------------------------------------------------------------------ */
/* PNG read/write                                                     */
/* ------------------------------------------------------------------ */

const CRC_TABLE = (() => {
  const table = new Uint32Array(256);
  for (let n = 0; n < 256; n++)
  {
    let c = n;
    for (let k = 0; k < 8; k++)
    {
      c = (c & 1) ? (0xEDB88320 ^ (c >>> 1)) : (c >>> 1);
    }
    table[n] = c >>> 0;
  }
  return table;
})();

function crc32(buf) {
  let c = 0xFFFFFFFF;
  for (let i = 0; i < buf.length; i++)
  {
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

function loadModel(file) {
  const model = JSON.parse(fs.readFileSync(file, 'utf8'));
  const textureEntry = model.textures.find(texture => texture.source && texture.source.startsWith('data:image/png;base64,'));
  if (!textureEntry)
  {
    throw new Error(`${path.basename(file)} has no embedded PNG texture.`);
  }
  const texture = readPng(Buffer.from(textureEntry.source.split(',')[1], 'base64'));
  if (texture.width !== 128 || texture.height !== 128)
  {
    throw new Error(`Expected a 128x128 texture, got ${texture.width}x${texture.height}`);
  }
  return { model, texture };
}

function convertElement(element) {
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

  // blockbench-modeler builds models around x=0, z=0, while Java block models
  // are anchored at their north-west-bottom corner (0..16). Y is already 0..16.
  const offset = 8;
  const converted = {
    from: [element.from[0] + offset, element.from[1], element.from[2] + offset],
    to: [element.to[0] + offset, element.to[1], element.to[2] + offset],
    faces,
  };

  if (element.rotation && element.rotation.some(value => value !== 0))
  {
    const axis = element.rotation.findIndex(value => value !== 0);
    if (element.rotation.filter(value => value !== 0).length > 1)
    {
      throw new Error(`Cube "${element.name}" rotates around more than one axis; the Java format only supports one.`);
    }
    if (!element.origin)
    {
      throw new Error(`Rotated cube "${element.name}" has no pivot.`);
    }
    const angle = element.rotation[axis];
    if (![-45, -22.5, 0, 22.5, 45].includes(angle))
    {
      throw new Error(`Cube "${element.name}" has rotation ${angle}, which is not a multiple of 22.5.`);
    }
    converted.rotation = {
      origin: [element.origin[0] + offset, element.origin[1], element.origin[2] + offset],
      axis: ['x', 'y', 'z'][axis],
      angle,
      rescale: false,
    };
  }

  return converted;
}

function palettePixels(texture, fill, fireToAsh) {
  const data = new Uint8Array(texture.data.length);
  for (let i = 0; i < data.length; i += 4)
  {
    if (texture.data[i + 3] === 0)
    {
      data[i] = fill[0];
      data[i + 1] = fill[1];
      data[i + 2] = fill[2];
      data[i + 3] = 255;
      continue;
    }
    data[i] = texture.data[i];
    data[i + 1] = texture.data[i + 1];
    data[i + 2] = texture.data[i + 2];
    data[i + 3] = texture.data[i + 3];
    if (fireToAsh)
    {
      const key = `${data[i]},${data[i + 1]},${data[i + 2]}`;
      const ash = fireToAsh[key];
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

function blockModel(texture, elements) {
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

const base = loadModel(baseFile);
const broken = loadModel(brokenFile);

const baseElements = base.model.elements.map(convertElement);
const brokenElements = broken.model.elements.map(convertElement);

const blockDir = path.join(res, 'assets', 'vaporeora', 'models', 'block');
const itemDir = path.join(res, 'assets', 'vaporeora', 'models', 'item');
const blockStateDir = path.join(res, 'assets', 'vaporeora', 'blockstates');
const textureDir = path.join(res, 'assets', 'vaporeora', 'textures', 'block');

writeJson(path.join(blockDir, 'retort.json'),
  blockModel('vaporeora:block/retort_palette', baseElements));
writeJson(path.join(blockDir, 'retort_lit.json'),
  blockModel('vaporeora:block/retort_palette_lit', baseElements));
writeJson(path.join(blockDir, 'retort_broken.json'),
  blockModel('vaporeora:block/retort_broken_palette', brokenElements));

writeJson(path.join(itemDir, 'retort.json'), {
  parent: 'vaporeora:block/retort',
});

const variants = {};
for (const [facing, yRotation] of [['north', 0], ['east', 90], ['south', 180], ['west', 270]])
{
  for (const broken of [false, true])
  {
    for (const lit of [false, true])
    {
      const variant = {
        model: `vaporeora:block/${broken ? 'retort_broken' : (lit ? 'retort_lit' : 'retort')}`,
      };
      if (yRotation !== 0)
      {
        variant.y = yRotation;
      }
      variants[`facing=${facing},broken=${broken},lit=${lit}`] = variant;
    }
  }
}
writeJson(path.join(blockStateDir, 'retort.json'), { variants });

const FIRE_TO_ASH = {
  '255,138,61': [52, 42, 37],
};

writePng(path.join(textureDir, 'retort_palette.png'), 128, 128,
  palettePixels(base.texture, [90, 100, 108], FIRE_TO_ASH));
writePng(path.join(textureDir, 'retort_palette_lit.png'), 128, 128,
  palettePixels(base.texture, [90, 100, 108], null));
writePng(path.join(textureDir, 'retort_broken_palette.png'), 128, 128,
  palettePixels(broken.texture, [43, 47, 50], null));

console.log(`Generated retort models (${baseElements.length} cold/lit elements, ${brokenElements.length} broken elements) and palette textures.`);
