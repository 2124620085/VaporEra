/*
 * Converts the Blockbench "roasting_furnace - Converted.json" model into
 * Minecraft Java block/item models and palette textures.
 *
 * LEGACY: generates the old V2 assets. Disabled unless ALLOW_LEGACY_FURNACE_GENERATOR=1.
 * Run (only if you really need the old model): ALLOW_LEGACY_FURNACE_GENERATOR=1 node tools/generate_roasting_furnace_model_v2_legacy.js
 *
 * Input : references/models/roasting_furnace-converted.json
 *         references/models/roasting_furnace-default.png
 * Output:
 *   assets/vaporeora/models/block/roasting_furnace.json        (unlit, 2 blocks tall)
 *   assets/vaporeora/models/block/roasting_furnace_lit.json    (lit)
 *   assets/vaporeora/models/block/roasting_furnace_top.json    (invisible marker)
 *   assets/vaporeora/models/item/roasting_furnace.json         (bottom half icon)
 *   assets/vaporeora/blockstates/roasting_furnace_top.json
 *   assets/vaporeora/textures/block/roasting_furnace_palette.png
 *   assets/vaporeora/textures/block/roasting_furnace_palette_lit.png
 *
 * The source model paints every face with a 0.5x0.5 UV swatch from a 16x3
 * color palette in the top-left of a 128x128 texture. The lit texture is the
 * original Blockbench texture; the unlit texture keeps every original color
 * except the six fire/ember swatches, which are dimmed.
 */
if (process.env.ALLOW_LEGACY_FURNACE_GENERATOR !== '1') {
  throw new Error('Legacy V2 generator disabled. Use tools/generate_roasting_furnace_model.js for the current V3 model.');
}

const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const res = path.join(root, 'src', 'main', 'resources');
const sourceFile = path.join(root, 'references', 'models', 'roasting_furnace-converted.json');
const textureSource = path.join(root, 'references', 'models', 'roasting_furnace-default.png');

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

function readPng(file) {
  const png = fs.readFileSync(file);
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

function canvas(width, height) {
  return { width, height, data: new Uint8Array(width * height * 4) };
}

function fillRect(img, x, y, w, h, color) {
  for (let yy = y; yy < y + h; yy++) {
    for (let xx = x; xx < x + w; xx++) {
      if (xx < 0 || yy < 0 || xx >= img.width || yy >= img.height) continue;
      const i = (yy * img.width + xx) * 4;
      img.data[i] = color[0];
      img.data[i + 1] = color[1];
      img.data[i + 2] = color[2];
      img.data[i + 3] = color[3] === undefined ? 255 : color[3];
    }
  }
}

function writeJson(file, value) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(value, null, 2) + '\n', 'utf8');
}

/* ------------------------------------------------------------------ */
/* Palette                                                            */
/* ------------------------------------------------------------------ */

// The uploaded Blockbench texture is the authoritative color source. Its
// 8x8 swatches sit at x*8, y*8 in the top-left 16x3 grid. The unlit variant
// only dims these fire/ember swatches; everything else is copied verbatim.
const BACKGROUND = [51, 55, 60, 255];
const UNLIT_GLOW_OVERRIDES = {
  '9,1': [45, 36, 32],   // hot coals
  '10,1': [50, 38, 32],  // glow spots / bright coals
  '10,2': [42, 30, 26],  // glow spill
  '11,1': [64, 40, 30],  // embers
  '12,1': [72, 46, 32],  // white-hot core
  '13,1': [58, 30, 22],  // firebox back glow
};

function writePalette(file, lit) {
  const sourceImage = readPng(textureSource);
  if (sourceImage.width !== 128 || sourceImage.height !== 128)
  {
    throw new Error(`Expected a 128x128 texture, got ${sourceImage.width}x${sourceImage.height}`);
  }

  const img = canvas(128, 128);
  fillRect(img, 0, 0, 128, 128, BACKGROUND);
  for (let i = 0; i < sourceImage.data.length; i += 4)
  {
    if (sourceImage.data[i + 3] > 0)
    {
      img.data[i] = sourceImage.data[i];
      img.data[i + 1] = sourceImage.data[i + 1];
      img.data[i + 2] = sourceImage.data[i + 2];
      img.data[i + 3] = sourceImage.data[i + 3];
    }
  }

  if (!lit)
  {
    for (const [key, color] of Object.entries(UNLIT_GLOW_OVERRIDES))
    {
      const [x, y] = key.split(',').map(Number);
      fillRect(img, x * 8, y * 8, 8, 8, [...color, 255]);
    }
  }

  writePng(file, 128, 128, img.data);
}

/* ------------------------------------------------------------------ */
/* Model conversion                                                   */
/* ------------------------------------------------------------------ */

const source = JSON.parse(fs.readFileSync(sourceFile, 'utf8'));

function convertElement(element) {
  const result = {
    from: element.from,
    to: element.to,
  };
  if (element.rotation && element.rotation.angle)
  {
    result.rotation = {
      angle: element.rotation.angle,
      axis: element.rotation.axis,
      origin: element.rotation.origin,
    };
  }
  result.faces = {};
  for (const [direction, face] of Object.entries(element.faces))
  {
    result.faces[direction] = {
      uv: face.uv,
      texture: '#0',
    };
  }
  return result;
}

function fullElements() {
  return source.elements.map(convertElement);
}

// Item icons are clipped at y = 16 so a two-block-tall model still fits a
// normal 16x16 item slot without a custom display transform.
function itemElements() {
  return source.elements
    .filter(element => element.from[1] < 16)
    // Rotated wheel spokes sit above y = 16; dropping them avoids stray
    // geometry after the clip.
    .filter(element => !(element.rotation && element.rotation.angle))
    .map(element => {
      const converted = convertElement(element);
      converted.to = [
        converted.to[0],
        Math.min(converted.to[1], 16),
        converted.to[2],
      ];
      return converted;
    });
}

function blockModel(texture) {
  return {
    parent: 'minecraft:block/block',
    ambientocclusion: false,
    textures: {
      0: texture,
      particle: texture,
    },
    elements: fullElements(),
  };
}

const blockDir = path.join(res, 'assets', 'vaporeora', 'models', 'block');
const itemDir = path.join(res, 'assets', 'vaporeora', 'models', 'item');
const blockStateDir = path.join(res, 'assets', 'vaporeora', 'blockstates');
const textureDir = path.join(res, 'assets', 'vaporeora', 'textures', 'block');

writeJson(path.join(blockDir, 'roasting_furnace.json'), blockModel('vaporeora:block/roasting_furnace_palette'));
writeJson(path.join(blockDir, 'roasting_furnace_lit.json'), blockModel('vaporeora:block/roasting_furnace_palette_lit'));

writeJson(path.join(itemDir, 'roasting_furnace.json'), {
  parent: 'minecraft:block/block',
  ambientocclusion: false,
  textures: {
    0: 'vaporeora:block/roasting_furnace_palette',
    particle: 'vaporeora:block/roasting_furnace_palette',
  },
  elements: itemElements(),
});

// The top half is rendered by the bottom block's model. The marker block is
// invisible; it only reserves the upper block position.
writeJson(path.join(blockDir, 'roasting_furnace_top.json'), {
  textures: {
    particle: 'vaporeora:block/roasting_furnace_palette',
  },
  elements: [],
});

writeJson(path.join(blockStateDir, 'roasting_furnace_top.json'), {
  variants: {
    '': { model: 'vaporeora:block/roasting_furnace_top' },
  },
});

writePalette(path.join(textureDir, 'roasting_furnace_palette.png'), false);
writePalette(path.join(textureDir, 'roasting_furnace_palette_lit.png'), true);

console.log('Generated roasting furnace models and palette textures.');
