/*
 * Recolors a 16x16 item PNG by luminance through a named color ramp while
 * keeping the source silhouette, shading and alpha channel.
 *
 * Source art used for the wootz items (2026-11-29):
 *   - TFC 4.2.16 assets/tfc/textures/item/metal/ingot/steel.png
 *     -> assets/vaporeora/textures/item/wootz_master_alloy.png
 *   - Minecraft 1.21.1 assets/minecraft/textures/item/netherite_scrap.png
 *     -> assets/vaporeora/textures/item/wootz_fragment.png
 *
 * Usage (from the project root):
 *   node tools/recolor_item_texture.js <source.png> <output.png> [ramp] [brightness]
 *
 * ramps: wootz (default), wootz-blue, wootz-neutral
 * brightness: multiplies the normalized luminance before the ramp lookup
 *   (default 1). Use 1.4 when the source art is much darker than the other
 *   icon so both items read as the same alloy; highlights clamp at the top.
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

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

function paeth(a, b, c) {
  const p = a + b - c;
  const pa = Math.abs(p - a);
  const pb = Math.abs(p - b);
  const pc = Math.abs(p - c);
  return (pa <= pb && pa <= pc) ? a : (pb <= pc ? b : c);
}

/*
 * Decodes a non-interlaced PNG into an RGBA buffer. Supports the formats the
 * vanilla and TFC item atlases use: RGBA8, RGB8, grayscale, gray+alpha and
 * paletted images (bit depths 1/2/4/8).
 */
function readPng(file) {
  const png = fs.readFileSync(file);
  const width = png.readUInt32BE(16);
  const height = png.readUInt32BE(20);
  const depth = png[24];
  const colorType = png[25];
  const interlace = png[28];
  if (interlace !== 0) {
    throw new Error('Only non-interlaced PNGs are supported.');
  }
  const channels = { 0: 1, 2: 3, 3: 1, 4: 2, 6: 4 }[colorType];
  if (!channels) {
    throw new Error('Unsupported PNG color type: ' + colorType);
  }

  let palette = null;
  let transparency = null;
  const idat = [];
  for (let p = 8; p < png.length;) {
    const length = png.readUInt32BE(p);
    const type = png.toString('ascii', p + 4, p + 8);
    const data = png.subarray(p + 8, p + 8 + length);
    if (type === 'IDAT') idat.push(data);
    else if (type === 'PLTE') palette = Buffer.from(data);
    else if (type === 'tRNS') transparency = Buffer.from(data);
    p += 12 + length;
  }
  const raw = zlib.inflateSync(Buffer.concat(idat));

  const bitsPerPixel = channels * depth;
  const stride = Math.ceil(width * bitsPerPixel / 8);
  const bpp = Math.max(1, Math.ceil(bitsPerPixel / 8));
  const out = Buffer.alloc(width * height * 4);
  let offset = 0;
  let previous = Buffer.alloc(stride);

  const sample = (row, x) => {
    if (depth === 8) return row[x];
    const bitPos = x * depth;
    const byte = row[bitPos >> 3];
    const shift = 8 - depth - (bitPos & 7);
    return (byte >> shift) & ((1 << depth) - 1);
  };

  for (let y = 0; y < height; y++) {
    const filter = raw[offset++];
    const row = raw.subarray(offset, offset + stride);
    offset += stride;
    const current = Buffer.alloc(stride);
    for (let x = 0; x < stride; x++) {
      const left = x >= bpp ? current[x - bpp] : 0;
      const up = previous[x];
      const upLeft = x >= bpp ? previous[x - bpp] : 0;
      let value = row[x];
      if (filter === 1) value = (value + left) & 0xFF;
      else if (filter === 2) value = (value + up) & 0xFF;
      else if (filter === 3) value = (value + ((left + up) >> 1)) & 0xFF;
      else if (filter === 4) value = (value + paeth(left, up, upLeft)) & 0xFF;
      current[x] = value;
    }

    for (let x = 0; x < width; x++) {
      const o = (y * width + x) * 4;
      if (colorType === 6) {
        out[o] = sample(current, x * 4);
        out[o + 1] = sample(current, x * 4 + 1);
        out[o + 2] = sample(current, x * 4 + 2);
        out[o + 3] = sample(current, x * 4 + 3);
      } else if (colorType === 2) {
        out[o] = sample(current, x * 3);
        out[o + 1] = sample(current, x * 3 + 1);
        out[o + 2] = sample(current, x * 3 + 2);
        out[o + 3] = 255;
      } else if (colorType === 0) {
        const v = sample(current, x);
        out[o] = out[o + 1] = out[o + 2] = depth === 8 ? v : Math.round(v * 255 / ((1 << depth) - 1));
        out[o + 3] = 255;
      } else if (colorType === 4) {
        out[o] = out[o + 1] = out[o + 2] = sample(current, x * 2);
        out[o + 3] = sample(current, x * 2 + 1);
      } else {
        const index = sample(current, x);
        out[o] = palette[index * 3];
        out[o + 1] = palette[index * 3 + 1];
        out[o + 2] = palette[index * 3 + 2];
        out[o + 3] = transparency && index < transparency.length ? transparency[index] : 255;
      }
    }
    previous = current;
  }
  return { width, height, data: out };
}

function writePng(file, width, height, data) {
  const raw = Buffer.alloc((width * 4 + 1) * height);
  for (let y = 0; y < height; y++) {
    const rowStart = y * (width * 4 + 1);
    raw[rowStart] = 0;
    data.copy(raw, rowStart + 1, y * width * 4, (y + 1) * width * 4);
  }

  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(width, 0);
  ihdr.writeUInt32BE(height, 4);
  ihdr[8] = 8;
  ihdr[9] = 6;

  const png = Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]),
    chunk('IHDR', ihdr),
    chunk('IDAT', zlib.deflateSync(raw, { level: 9 })),
    chunk('IEND', Buffer.alloc(0)),
  ]);

  fs.mkdirSync(path.dirname(path.resolve(file)), { recursive: true });
  fs.writeFileSync(file, png);
}

/* Color ramps: shadow -> midtone -> highlight, dark to light. */
const RAMPS = {
  // Dark watered steel with a faint gold sheen: cold blue-black shadow,
  // warm silvery band highlights. Matches the documented fluid color
  // ("深黑金色 / 暗钢色") of the wootz master alloy.
  wootz: [
    [10, 11, 14],
    [26, 28, 34],
    [47, 50, 56],
    [78, 78, 76],
    [121, 115, 100],
    [176, 164, 136],
    [235, 226, 203],
  ],
  // Cool blue steel, closer to TFC blue steel.
  'wootz-blue': [
    [8, 10, 14],
    [22, 28, 38],
    [40, 53, 68],
    [68, 86, 104],
    [110, 131, 151],
    [166, 186, 204],
    [230, 241, 250],
  ],
  // Neutral charcoal / silver.
  'wootz-neutral': [
    [10, 10, 11],
    [27, 27, 29],
    [50, 50, 52],
    [82, 82, 83],
    [122, 121, 118],
    [176, 174, 168],
    [234, 232, 226],
  ],
};

function mix(a, b, t) {
  return [
    Math.round(a[0] + (b[0] - a[0]) * t),
    Math.round(a[1] + (b[1] - a[1]) * t),
    Math.round(a[2] + (b[2] - a[2]) * t),
  ];
}

function rampAt(ramp, t) {
  const scaled = Math.max(0, Math.min(1, t)) * (ramp.length - 1);
  const index = Math.min(ramp.length - 2, Math.floor(scaled));
  return mix(ramp[index], ramp[index + 1], scaled - index);
}

const source = process.argv[2];
const output = process.argv[3];
const rampName = process.argv[4] || 'wootz';
const brightness = parseFloat(process.argv[5] || '1');
const ramp = RAMPS[rampName];
if (!source || !output || !ramp || !(brightness > 0)) {
  console.error('Usage: node tools/recolor_item_texture.js <source.png> <output.png> [wootz|wootz-blue|wootz-neutral] [brightness]');
  process.exit(1);
}

const { width, height, data } = readPng(source);

/*
 * Normalize against the opaque pixels so both a dark scrap icon and a bright
 * ingot icon use the full ramp; relative shading inside the icon is kept.
 */
let min = 255;
let max = 0;
const luminance = new Float32Array(width * height);
for (let p = 0; p < width * height; p++) {
  const o = p * 4;
  if (data[o + 3] === 0) {
    luminance[p] = -1;
    continue;
  }
  const l = 0.299 * data[o] + 0.587 * data[o + 1] + 0.114 * data[o + 2];
  luminance[p] = l;
  if (l < min) min = l;
  if (l > max) max = l;
}
const span = Math.max(1, max - min);

for (let p = 0; p < width * height; p++) {
  if (luminance[p] < 0) continue;
  const o = p * 4;
  const [r, g, b] = rampAt(ramp, ((luminance[p] - min) / span) * brightness);
  data[o] = r;
  data[o + 1] = g;
  data[o + 2] = b;
}

writePng(output, width, height, data);
console.log(`Recolored ${path.basename(source)} -> ${output} (ramp=${rampName}, brightness=${brightness})`);
