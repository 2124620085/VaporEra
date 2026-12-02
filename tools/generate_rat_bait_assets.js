/*
 * Generates the rat bait station block texture/model/blockstate/item model,
 * the poison bait item icon, and the rat poison effect icon.
 *
 * Run from the project root: node tools/generate_rat_bait_assets.js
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

const rgba = (hex, a = 255) => [
  (hex >> 16) & 0xFF,
  (hex >> 8) & 0xFF,
  hex & 0xFF,
  a,
];

const PALETTE = {
  wood: { base: 0x6B4B2E, dark: 0x533923, light: 0x7E5A36, seed: 11 },
  copper: { base: 0xB87333, dark: 0x8C5A2B, light: 0xD08A48, seed: 23 },
  poison: { base: 0x6B7F3A, dark: 0x4C5A2A, light: 0x8FA24F, seed: 37 },
  dark: { base: 0x2E2418, dark: 0x1F180F, light: 0x3B2E1E, seed: 53 },
};

function fillQuadrant(pixels, size, x0, y0, palette) {
  let state = palette.seed >>> 0;
  const rnd = () => {
    state = (state * 1664525 + 1013904223) >>> 0;
    return state / 4294967296;
  };
  for (let y = 0; y < 16; y++) {
    for (let x = 0; x < 16; x++) {
      const roll = rnd();
      const color = roll < 0.14 ? palette.dark : (roll > 0.86 ? palette.light : palette.base);
      const px = x0 + x;
      const py = y0 + y;
      pixels.set(rgba(color), (py * size + px) * 4);
    }
  }
}

function drawBlockTexture() {
  const size = 32;
  const pixels = Buffer.alloc(size * size * 4);
  fillQuadrant(pixels, size, 0, 0, PALETTE.wood);
  fillQuadrant(pixels, size, 16, 0, PALETTE.copper);
  fillQuadrant(pixels, size, 0, 16, PALETTE.poison);
  fillQuadrant(pixels, size, 16, 16, PALETTE.dark);

  // Wood plank seams.
  for (const y of [3, 7, 11, 15]) {
    for (let x = 0; x < 16; x++) {
      pixels.set(rgba(PALETTE.wood.dark), ((y) * size + x) * 4);
    }
  }
  // Copper rivets.
  for (const [x, y] of [[2, 2], [13, 2], [2, 13], [13, 13]]) {
    pixels.set(rgba(PALETTE.copper.light), ((y) * size + (16 + x)) * 4);
    pixels.set(rgba(PALETTE.copper.dark), ((y + 1) * size + (16 + x)) * 4);
  }
  // Poison pellets.
  for (let y = 18; y < 30; y += 4) {
    for (let x = 2; x < 14; x += 4) {
      pixels.set(rgba(PALETTE.poison.light), (y * size + x) * 4);
      pixels.set(rgba(PALETTE.poison.dark), ((y + 1) * size + x + 1) * 4);
    }
  }

  writePng(path.join(assets, 'textures', 'block', 'rat_bait_station.png'), size, size, pixels);
}

function drawBaitIcon() {
  const size = 16;
  const pixels = Buffer.alloc(size * size * 4);
  const set = (x, y, color) => {
    if (x >= 0 && x < size && y >= 0 && y < size) {
      pixels.set(rgba(color), (y * size + x) * 4);
    }
  };
  const rect = (x0, y0, x1, y1, color) => {
    for (let y = y0; y <= y1; y++) {
      for (let x = x0; x <= x1; x++) set(x, y, color);
    }
  };

  // Wooden dish.
  rect(3, 12, 12, 13, 0x6B4B2E);
  rect(4, 14, 11, 14, 0x533923);
  rect(3, 12, 12, 12, 0x7E5A36);

  // Poison pellets.
  for (const [x, y] of [[5, 8], [8, 7], [10, 9], [6, 10]]) {
    rect(x, y, x + 1, y + 1, 0x6B7F3A);
    set(x, y, 0x8FA24F);
    set(x + 1, y + 1, 0x4C5A2A);
  }

  writePng(path.join(assets, 'textures', 'item', 'poison_bait.png'), size, size, pixels);
}

function faceSet(uv) {
  const face = { uv, texture: '#0' };
  return {
    down: { ...face },
    up: { ...face },
    north: { ...face },
    south: { ...face },
    west: { ...face },
    east: { ...face },
  };
}

function blockModel() {
  const texture = 'vaporeora:block/rat_bait_station';
  return {
    credit: 'Generated by tools/generate_rat_bait_assets.js',
    texture_size: [32, 32],
    textures: {
      0: texture,
      particle: texture,
    },
    elements: [
      {
        from: [2, 0, 2],
        to: [14, 8, 14],
        faces: faceSet([0, 0, 8, 8]),
      },
      {
        from: [1, 8, 1],
        to: [15, 10, 15],
        faces: faceSet([8, 0, 16, 8]),
      },
    ],
  };
}

function filledBlockModel() {
  const model = blockModel();
  model.elements.push({
    from: [5, 10, 5],
    to: [11, 12, 11],
    faces: faceSet([0, 8, 8, 16]),
  });
  return model;
}

function writeJson(file, value) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(value, null, 2) + '\n');
}

drawBlockTexture();
drawBaitIcon();

writeJson(path.join(assets, 'models', 'block', 'rat_bait_station.json'), blockModel());
writeJson(path.join(assets, 'models', 'block', 'rat_bait_station_filled.json'), filledBlockModel());
writeJson(path.join(assets, 'models', 'item', 'rat_bait_station.json'), {
  parent: 'vaporeora:block/rat_bait_station',
});
writeJson(path.join(assets, 'models', 'item', 'poison_bait.json'), {
  parent: 'item/generated',
  textures: {
    layer0: 'vaporeora:item/poison_bait',
  },
});
writeJson(path.join(assets, 'blockstates', 'rat_bait_station.json'), {
  variants: {
    'filled=false': { model: 'vaporeora:block/rat_bait_station' },
    'filled=true': { model: 'vaporeora:block/rat_bait_station_filled' },
  },
});

const arsenicIcon = path.join(assets, 'textures', 'mob_effect', 'arsenic_poisoning.png');
const ratPoisonIcon = path.join(assets, 'textures', 'mob_effect', 'rat_poison.png');
if (fs.existsSync(arsenicIcon)) {
  fs.copyFileSync(arsenicIcon, ratPoisonIcon);
}

console.log('Generated rat bait station + poison bait assets.');
