/*
 * Generates assets for the specialized liquid fertilizers:
 *   - item/{fish,feather,potassium}_fertilizer_bucket_overlay.png
 *   - models/item/bucket/{fish,feather,potassium}_fertilizer.json
 *   - models/block/fluid/{fish,feather,potassium}_fertilizer.json
 *   - blockstates/{fish,feather,potassium}_fertilizer.json
 * The in-world still/flow textures are reused from the existing liquid
 * fertilizer; each fluid type gets its own client tint.
 * Run from the project root: node tools/generate_liquid_fertilizer_assets.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const assets = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora');
const texItem = path.join(assets, 'textures', 'item');
const models = path.join(assets, 'models');
const blockstates = path.join(assets, 'blockstates');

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

function canvas(w = 16, h = 16) {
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

function writeJson(file, data) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(data, null, 2) + '\n');
}

function bucketOverlay(file, fill, light) {
  const c = canvas();
  c.rect(5, 6, 6, 6, fill);
  c.rect(6, 6, 2, 1, light);
  c.rect(5, 11, 6, 1, fill);
  writePng(path.join(texItem, `${file}_bucket_overlay.png`), 16, 16, c.pixels);
}

const FLUIDS = {
  fish_fertilizer: {
    fill: [124, 74, 38, 255],
    light: [166, 108, 60, 255],
  },
  feather_fertilizer: {
    fill: [198, 176, 90, 255],
    light: [228, 210, 140, 255],
  },
  manure_fertilizer: {
    fill: [106, 74, 40, 255],
    light: [148, 110, 66, 255],
  },
  mixed_fertilizer: {
    fill: [78, 140, 122, 255],
    light: [118, 180, 160, 255],
  },
  potassium_fertilizer: {
    fill: [176, 158, 210, 255],
    light: [212, 200, 236, 255],
  },
  nitrogen_solution: {
    fill: [110, 170, 120, 255],
    light: [160, 220, 170, 255],
  },
  phosphorus_solution: {
    fill: [190, 120, 60, 255],
    light: [235, 170, 100, 255],
  },
  potassium_solution: {
    fill: [200, 190, 235, 255],
    light: [235, 228, 255, 255],
  },
};

for (const [id, palette] of Object.entries(FLUIDS)) {
  bucketOverlay(id, palette.fill, palette.light);

  writeJson(path.join(models, 'item', 'bucket', `${id}.json`), {
    parent: 'minecraft:item/generated',
    textures: {
      layer0: 'minecraft:item/bucket',
      layer1: `vaporeora:item/${id}_bucket_overlay`,
    },
  });

  writeJson(path.join(models, 'block', 'fluid', `${id}.json`), {
    textures: {
      particle: 'vaporeora:block/liquid_fertilizer_still',
      flow: 'vaporeora:block/liquid_fertilizer_flow',
    },
  });

  writeJson(path.join(blockstates, `${id}.json`), {
    variants: {
      '': {
        model: `vaporeora:block/fluid/${id}`,
      },
    },
  });
}

console.log('Generated specialized liquid fertilizer assets.');
