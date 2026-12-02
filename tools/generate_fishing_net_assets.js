/*
 * Generates the 19 fishing-net item models/textures and the TFC anvil,
 * assembly, heat and melting JSON files.
 * Run from the project root: node tools/generate_fishing_net_assets.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const assets = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora');
const data = path.join(root, 'src', 'main', 'resources', 'data', 'vaporeora');

const METALS = [
  { id: 'copper', tier: 1, forge: 648.0, weld: 864.0, melt: 1080.0, fluid: 'tfc:metal/copper', color: [184, 96, 57] },
  { id: 'bismuth_bronze', tier: 2, forge: 591.0, weld: 788.0, melt: 985.0, fluid: 'tfc:metal/bismuth_bronze', color: [65, 142, 79] },
  { id: 'bronze', tier: 2, forge: 570.0, weld: 760.0, melt: 950.0, fluid: 'tfc:metal/bronze', color: [150, 137, 46] },
  { id: 'black_bronze', tier: 2, forge: 642.0, weld: 856.0, melt: 1070.0, fluid: 'tfc:metal/black_bronze', color: [59, 38, 54] },
  { id: 'wrought_iron', tier: 3, forge: 921.0, weld: 1228.0, melt: 1535.0, fluid: 'tfc:metal/cast_iron', color: [152, 152, 151] },
  { id: 'steel', tier: 4, forge: 924.0, weld: 1232.0, melt: 1540.0, fluid: 'tfc:metal/steel', color: [95, 95, 95] },
  { id: 'black_steel', tier: 5, forge: 891.0, weld: 1188.0, melt: 1485.0, fluid: 'tfc:metal/black_steel', color: [17, 17, 17] },
  { id: 'blue_steel', tier: 6, forge: 924.0, weld: 1232.0, melt: 1540.0, fluid: 'tfc:metal/blue_steel', color: [45, 85, 150] },
  { id: 'red_steel', tier: 6, forge: 924.0, weld: 1232.0, melt: 1540.0, fluid: 'tfc:metal/red_steel', color: [112, 5, 3] },
];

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

function shade(color, factor) {
  return [
    Math.max(0, Math.min(255, Math.round(color[0] * factor))),
    Math.max(0, Math.min(255, Math.round(color[1] * factor))),
    Math.max(0, Math.min(255, Math.round(color[2] * factor))),
    255,
  ];
}

function drawNet(colors, withHandle) {
  const W = 16;
  const H = 16;
  const pixels = Buffer.alloc(W * H * 4);
  const set = (x, y, c) => {
    if (x < 0 || x >= W || y < 0 || y >= H) return;
    pixels.set(c, (y * W + x) * 4);
  };
  const ring = shade(colors, 1.0);
  const light = shade(colors, 1.3);
  const net = shade(colors, 0.7);
  const outline = [32, 26, 20, 255];
  const cx = 8;
  const cy = withHandle ? 6 : 8;
  const rx = 5.2;
  const ry = 4.2;

  // Hoop outline.
  for (let y = 0; y < H; y++) {
    for (let x = 0; x < W; x++) {
      const dx = (x + 0.5 - cx) / rx;
      const dy = (y + 0.5 - cy) / ry;
      const d = dx * dx + dy * dy;
      if (d <= 1.0 && d >= 0.62) {
        set(x, y, d >= 0.88 ? outline : (dx < 0 ? light : ring));
      }
    }
  }

  // Net crosshatch inside the hoop.
  for (let y = 0; y < H; y++) {
    for (let x = 0; x < W; x++) {
      const dx = (x + 0.5 - cx) / rx;
      const dy = (y + 0.5 - cy) / ry;
      if (dx * dx + dy * dy > 0.62) continue;
      if ((x + y) % 4 === 0 || (x - y + 32) % 4 === 0) set(x, y, net);
    }
  }

  // Handle and grip for the finished net.
  if (withHandle) {
    for (let y = 10; y <= 14; y++) {
      set(8, y, outline);
      set(9, y, outline);
      set(8, y, ring);
    }
    set(7, 14, outline);
    set(10, 14, outline);
    set(8, 14, light);
    set(9, 14, ring);
  }

  return pixels;
}

function writeItemModel(file, texture) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify({
    parent: 'minecraft:item/generated',
    textures: { layer0: texture },
  }, null, 2) + '\n');
}

function writeJson(file, value) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify(value, null, 2) + '\n');
}

// Wooden net.
writeItemModel(path.join(assets, 'models', 'item', 'wooden_fishing_net.json'), 'vaporeora:item/wooden_fishing_net');
writePng(path.join(assets, 'textures', 'item', 'wooden_fishing_net.png'), 16, 16, drawNet([150, 110, 62], true));

for (const metal of METALS) {
  const headModel = path.join(assets, 'models', 'item', 'metal', 'fishing_net_head', `${metal.id}.json`);
  const netModel = path.join(assets, 'models', 'item', 'metal', 'fishing_net', `${metal.id}.json`);
  writeItemModel(headModel, `vaporeora:item/metal/fishing_net_head/${metal.id}`);
  writeItemModel(netModel, `vaporeora:item/metal/fishing_net/${metal.id}`);
  writePng(
    path.join(assets, 'textures', 'item', 'metal', 'fishing_net_head', `${metal.id}.png`),
    16, 16, drawNet(metal.color, false)
  );
  writePng(
    path.join(assets, 'textures', 'item', 'metal', 'fishing_net', `${metal.id}.png`),
    16, 16, drawNet(metal.color, true)
  );

  writeJson(
    path.join(data, 'recipe', 'anvil', 'metal', 'fishing_net_head', `${metal.id}.json`),
    {
      type: 'tfc:anvil',
      apply_bonus: true,
      ingredient: { tag: `c:ingots/${metal.id}` },
      result: { count: 1, id: `vaporeora:metal/fishing_net_head/${metal.id}` },
      rules: ['punch_last', 'draw_not_last', 'bend_not_last'],
      tier: metal.tier,
    }
  );

  writeJson(
    path.join(data, 'recipe', 'crafting', 'metal', 'fishing_net', `${metal.id}.json`),
    {
      type: 'tfc:advanced_shaped_crafting',
      key: {
        S: { tag: 'c:rods/wooden' },
        X: { item: `vaporeora:metal/fishing_net_head/${metal.id}` },
      },
      pattern: ['X', 'S'],
      result: {
        modifiers: [{ type: 'tfc:copy_forging_bonus' }],
        stack: { count: 1, id: `vaporeora:metal/fishing_net/${metal.id}` },
      },
    }
  );

  writeJson(
    path.join(data, 'tfc', 'item_heat', metal.id, 'fishing_net_head.json'),
    {
      ingredient: [
        { item: `vaporeora:metal/fishing_net_head/${metal.id}` },
        { item: `vaporeora:metal/fishing_net/${metal.id}` },
      ],
      heat_capacity: 2.857143,
      forging_temperature: metal.forge,
      welding_temperature: metal.weld,
    }
  );

  writeJson(
    path.join(data, 'recipe', 'heating', 'metal', 'fishing_net_head', `${metal.id}.json`),
    {
      type: 'tfc:heating',
      ingredient: { item: `vaporeora:metal/fishing_net_head/${metal.id}` },
      result_fluid: { amount: 100, id: metal.fluid },
      temperature: metal.melt,
    }
  );
}

console.log('Generated fishing-net item assets and recipe data.');
