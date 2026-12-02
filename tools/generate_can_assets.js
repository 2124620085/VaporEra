/*
 * Generates the 3D placed models and textures for the five filled cans and
 * the empty can. These models are registered in TFC's
 * PlacedItemBlockEntityRenderer.MODELS, which is what Firmalife's jarbnet
 * uses to draw items on its shelves.
 *
 * Run from the project root:
 *   node tools/generate_can_assets.js
 *
 * Outputs:
 *   assets/vaporeora/textures/block/can/body.png
 *   assets/vaporeora/textures/block/can/lid.png
 *   assets/vaporeora/textures/block/can/label/{dairy,meat,vegetable,bread,fruit}.png
 *   assets/vaporeora/models/block/can/{empty,dairy,meat,vegetable,bread,fruit}.json
 *
 * Model footprint matches TFC's jar (x/z 1..6, y 0..6) so the cans sit in a
 * jarbnet slot exactly like a fruit preserve jar.
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const textureDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'block', 'can');
const modelDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'models', 'block', 'can');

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
  const png = Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]),
    chunk('IHDR', ihdr),
    chunk('IDAT', zlib.deflateSync(raw)),
    chunk('IEND', Buffer.alloc(0)),
  ]);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, png);
}

// ---------------------------------------------------------------- textures

const W = 16;
const H = 16;

const TIN_LIGHT = [210, 212, 216, 255];
const TIN = [182, 185, 190, 255];
const TIN_DARK = [146, 149, 155, 255];
const TIN_SHADOW = [112, 115, 121, 255];

function makeCanvas() {
  return Buffer.alloc(W * H * 4);
}

function setPixel(pixels, x, y, color) {
  if (x < 0 || y < 0 || x >= W || y >= H) return;
  const i = (y * W + x) * 4;
  pixels[i] = color[0];
  pixels[i + 1] = color[1];
  pixels[i + 2] = color[2];
  pixels[i + 3] = color[3];
}

function fill(pixels, color) {
  for (let y = 0; y < H; y++) {
    for (let x = 0; x < W; x++) {
      setPixel(pixels, x, y, color);
    }
  }
}

function rect(pixels, x, y, w, h, color) {
  for (let yy = y; yy < y + h; yy++) {
    for (let xx = x; xx < x + w; xx++) {
      setPixel(pixels, xx, yy, color);
    }
  }
}

function ring(pixels, cx, cy, radius, color) {
  for (let y = -radius; y <= radius; y++) {
    for (let x = -radius; x <= radius; x++) {
      const d = Math.sqrt(x * x + y * y);
      if (d >= radius - 0.8 && d <= radius + 0.1) {
        setPixel(pixels, cx + x, cy + y, color);
      }
    }
  }
}

function bodyTexture() {
  const pixels = makeCanvas();
  fill(pixels, TIN);
  // Cylinder shading: bright band on the left, dark band on the right.
  rect(pixels, 0, 0, 2, 16, TIN_LIGHT);
  rect(pixels, 2, 0, 2, 16, [196, 198, 202, 255]);
  rect(pixels, 13, 0, 2, 16, TIN_DARK);
  rect(pixels, 15, 0, 1, 16, TIN_SHADOW);
  // Rolled ribs near the top and bottom.
  rect(pixels, 0, 2, 16, 1, TIN_DARK);
  rect(pixels, 0, 3, 16, 1, TIN_LIGHT);
  rect(pixels, 0, 12, 16, 1, TIN_DARK);
  rect(pixels, 0, 13, 16, 1, TIN_LIGHT);
  rect(pixels, 0, 15, 16, 1, TIN_SHADOW);
  return pixels;
}

function lidTexture() {
  const pixels = makeCanvas();
  fill(pixels, TIN);
  rect(pixels, 0, 0, 16, 1, TIN_LIGHT);
  rect(pixels, 0, 15, 16, 1, TIN_SHADOW);
  ring(pixels, 8, 8, 6, TIN_DARK);
  ring(pixels, 8, 8, 5, TIN_LIGHT);
  ring(pixels, 8, 8, 3, TIN_DARK);
  // Pull tab.
  rect(pixels, 6, 7, 4, 2, TIN_DARK);
  rect(pixels, 6, 7, 4, 1, TIN_LIGHT);
  setPixel(pixels, 8, 8, TIN_SHADOW);
  return pixels;
}

const LABELS = {
  dairy: {
    paper: [233, 223, 196, 255],
    border: [181, 164, 128, 255],
    icon: [233, 193, 92, 255],
    iconLight: [246, 227, 155, 255],
    iconDark: [185, 143, 50, 255],
    shape: [
      '.XXXX.',
      'XX.XXX',
      'XXXXXX',
      'XXXX.X',
      '.XXXX.',
    ],
  },
  meat: {
    paper: [124, 47, 43, 255],
    border: [78, 26, 24, 255],
    icon: [217, 140, 134, 255],
    iconLight: [240, 201, 195, 255],
    iconDark: [163, 93, 88, 255],
    shape: [
      '.XXXX.',
      'XXXXXX',
      'XX.XXX',
      'XXXX.X',
      '.XXXX.',
    ],
  },
  vegetable: {
    paper: [85, 113, 58, 255],
    border: [53, 74, 34, 255],
    icon: [217, 130, 43, 255],
    iconLight: [127, 176, 74, 255],
    iconDark: [168, 95, 28, 255],
    shape: [
      '...X..',
      '..XX..',
      '.XXX..',
      '.XX...',
      '.X....',
    ],
  },
  bread: {
    paper: [201, 166, 107, 255],
    border: [141, 107, 63, 255],
    icon: [227, 188, 120, 255],
    iconLight: [244, 215, 158, 255],
    iconDark: [169, 116, 58, 255],
    shape: [
      '..XX..',
      '.XXXX.',
      'XXXXXX',
      'XXXXXX',
      '.XXXX.',
    ],
  },
  fruit: {
    paper: [182, 83, 47, 255],
    border: [122, 51, 27, 255],
    icon: [217, 67, 58, 255],
    iconLight: [240, 126, 112, 255],
    iconDark: [163, 45, 38, 255],
    shape: [
      '..X.X.',
      '.XXXX.',
      'XXXXXX',
      'XXXXXX',
      '.XXXX.',
    ],
  },
};

function labelTexture(def) {
  const pixels = makeCanvas();
  fill(pixels, def.paper);
  // The side faces map texture rows 4..12, so keep the frame inside that band.
  rect(pixels, 0, 4, 16, 1, def.border);
  rect(pixels, 0, 11, 16, 1, def.border);
  // Small corner marks make the label read as a printed wrapper.
  rect(pixels, 0, 5, 1, 6, def.border);
  rect(pixels, 15, 5, 1, 6, def.border);
  const shape = def.shape;
  const ox = 5;
  const oy = 5;
  for (let y = 0; y < shape.length; y++) {
    for (let x = 0; x < shape[y].length; x++) {
      if (shape[y][x] !== 'X') continue;
      setPixel(pixels, ox + x, oy + y, def.icon);
    }
  }
  // Simple top-left highlight and bottom shade for readability.
  if (shape.length > 0) {
    const first = shape[0].indexOf('X');
    if (first >= 0) setPixel(pixels, ox + first, oy, def.iconLight);
  }
  setPixel(pixels, ox + 2, oy + shape.length - 1, def.iconDark);
  return pixels;
}

// ------------------------------------------------------------------ models

const UV_FULL = [0, 0, 16, 16];
const UV_LABEL = [0, 4, 16, 12];

function faces(texture, uv = UV_FULL) {
  return {
    north: { uv, texture: '#' + texture },
    east: { uv, texture: '#' + texture },
    south: { uv, texture: '#' + texture },
    west: { uv, texture: '#' + texture },
    up: { uv, texture: '#' + texture },
    down: { uv, texture: '#' + texture },
  };
}

function labelFaces() {
  return {
    north: { uv: UV_LABEL, texture: '#label' },
    east: { uv: UV_LABEL, texture: '#label' },
    south: { uv: UV_LABEL, texture: '#label' },
    west: { uv: UV_LABEL, texture: '#label' },
    up: { uv: UV_FULL, texture: '#body' },
    down: { uv: UV_FULL, texture: '#body' },
  };
}

function canModel(name, hasLabel) {
  const textures = {
    particle: 'vaporeora:block/can/body',
    body: 'vaporeora:block/can/body',
    lid: 'vaporeora:block/can/lid',
  };
  if (hasLabel) {
    textures.label = 'vaporeora:block/can/label/' + name;
  }
  const elements = [
    // Rolled bottom rim.
    { from: [1, 0, 1], to: [6, 0.6, 6], faces: faces('body') },
    // Can wall.
    { from: [1, 0.6, 1], to: [6, 5.2, 6], faces: faces('body') },
    // Paper label, slightly proud of the wall.
    hasLabel
      ? { from: [0.9, 1.4, 0.9], to: [6.1, 4.4, 6.1], faces: labelFaces() }
      : null,
    // Rolled top rim.
    { from: [1, 5.2, 1], to: [6, 5.7, 6], faces: faces('body') },
    // Lid with the pull tab.
    { from: [1.4, 5.7, 1.4], to: [5.6, 6, 5.6], faces: faces('lid') },
  ].filter(Boolean);
  return { textures, elements };
}

// ------------------------------------------------------------------- write

writePng(path.join(textureDir, 'body.png'), W, H, bodyTexture());
writePng(path.join(textureDir, 'lid.png'), W, H, lidTexture());

const all = ['empty', 'dairy', 'meat', 'vegetable', 'bread', 'fruit'];
for (const name of all) {
  if (name !== 'empty') {
    writePng(path.join(textureDir, 'label', name + '.png'), W, H, labelTexture(LABELS[name]));
  }
  const model = canModel(name, name !== 'empty');
  const file = path.join(modelDir, name + '.json');
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(model, null, 2) + '\n');
}

console.log('Generated can textures and ' + all.length + ' models in ' + modelDir);
