/*
 * Converts the approved greenhouse cold tank Blockbench model into a
 * NeoForge OBJ block model, item model and 32x32 palette texture.
 *
 * Run from the project root:
 *   node tools/generate_cold_tank_model.js
 *
 * Input : references/models/greenhouse_midgame/greenhouse_cold_tank.bbmodel
 * Output:
 *   assets/vaporeora/models/block/cold_tank.obj
 *   assets/vaporeora/models/block/cold_tank.mtl
 *   assets/vaporeora/models/block/cold_tank.json
 *   assets/vaporeora/models/block/cold_tank_active.json
 *   assets/vaporeora/models/item/cold_tank.json
 *   assets/vaporeora/blockstates/cold_tank.json        (facing + lit)
 *   assets/vaporeora/textures/block/cold_tank_palette.png
 *
 * The source is a "free" Blockbench mesh (3- and 4-vertex faces, arches and
 * cylinders), which plain block JSON cannot represent, so it goes through
 * the same neoforge:obj path as the converting furnace. The .bbmodel embeds
 * its 32x32 palette; transparent palette cells are filled with the dominant
 * body color so distant mipmaps do not blend into transparency.
 *
 * The Blockbench model has its service side (tap, sight glass, drain) on +Z
 * and the wall flange on -Z. Java block models use -Z as north/front, so the
 * whole model is rotated 180 degrees around Y while converting.
 */
const fs = require('node:fs');
const path = require('node:path');
const zlib = require('node:zlib');

const root = path.resolve(__dirname, '..');
const assets = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora');
const sourceFile = path.join(root, 'references', 'models', 'greenhouse_midgame', 'greenhouse_cold_tank.bbmodel');
const modelName = 'cold_tank';
const paletteName = 'cold_tank_palette';
const modelPath = `vaporeora:models/block/${modelName}`;
const atlas = `vaporeora:block/${paletteName}`;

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

const source = JSON.parse(fs.readFileSync(sourceFile, 'utf8'));
const textureEntry = source.textures?.find(entry => entry.source?.startsWith('data:image/png;base64,'));
if (!textureEntry) {
  throw new Error('Missing embedded palette texture in the .bbmodel.');
}
const texture = readPng(Buffer.from(textureEntry.source.split(',')[1], 'base64'));
const uvWidth = source.resolution?.width ?? texture.width;
const uvHeight = source.resolution?.height ?? texture.height;
if (texture.width !== uvWidth || texture.height !== uvHeight) {
  throw new Error(`Texture is ${texture.width}x${texture.height}, expected ${uvWidth}x${uvHeight}.`);
}

// Fill transparent palette cells with the dominant body color so mipmaps at
// UV seams blend into the body instead of into transparency.
const colorCounts = new Map();
for (let i = 0; i < texture.data.length; i += 4) {
  if (texture.data[i + 3] === 0) continue;
  const key = (texture.data[i] << 16) | (texture.data[i + 1] << 8) | texture.data[i + 2];
  colorCounts.set(key, (colorCounts.get(key) ?? 0) + 1);
}
const dominant = [...colorCounts.entries()].sort((a, b) => b[1] - a[1])[0][0];
const fill = [(dominant >> 16) & 0xFF, (dominant >> 8) & 0xFF, dominant & 0xFF, 0xFF];
const palettePixels = new Uint8Array(texture.data.length);
for (let i = 0; i < texture.data.length; i += 4) {
  const transparent = texture.data[i + 3] === 0;
  palettePixels[i] = transparent ? fill[0] : texture.data[i];
  palettePixels[i + 1] = transparent ? fill[1] : texture.data[i + 1];
  palettePixels[i + 2] = transparent ? fill[2] : texture.data[i + 2];
  palettePixels[i + 3] = 255;
}
writePng(path.join(assets, 'textures', 'block', `${paletteName}.png`),
  texture.width, texture.height, palettePixels);

function rotate(point, pivot, angles = [0, 0, 0]) {
  const [rx, ry, rz] = angles.map(degrees => degrees * Math.PI / 180);
  let [x, y, z] = point.map((value, axis) => value - pivot[axis]);
  [x, y] = [x * Math.cos(rz) - y * Math.sin(rz), x * Math.sin(rz) + y * Math.cos(rz)];
  [x, z] = [x * Math.cos(ry) + z * Math.sin(ry), -x * Math.sin(ry) + z * Math.cos(ry)];
  [y, z] = [y * Math.cos(rx) - z * Math.sin(rx), y * Math.sin(rx) + z * Math.cos(rx)];
  return [x + pivot[0], y + pivot[1], z + pivot[2]];
}

// Blockbench +Z (service side) -> Java -Z (north/front).
function facingPoint(point) {
  return [-point[0], point[1], -point[2]];
}

const geometry = [`mtllib ${modelName}.mtl`, `o ${modelName}`, 'usemtl body'];
let nextIndex = 1;
let faceCount = 0;
let vertexCount = 0;

function round(value) {
  if (Object.is(value, -0)) return 0;
  return Math.round(value * 1e7) / 1e7;
}

function blockCoordinates(point) {
  // One block is 16 Blockbench units on every axis; the model is centred on
  // x=0 / z=0, so shift the centre to the middle of the block.
  return [point[0] / 16 + 0.5, point[1] / 16, point[2] / 16 + 0.5];
}

function addFace(points, uvs) {
  for (const point of points) {
    geometry.push(`v ${blockCoordinates(point).map(round).join(' ')}`);
  }
  for (const [u, v] of uvs) {
    // Blockbench and NeoForge (without flip_v) both measure V from the top.
    geometry.push(`vt ${round(u / uvWidth)} ${round(v / uvHeight)}`);
  }
  geometry.push('f ' + points.map((_, offset) => `${nextIndex + offset}/${nextIndex + offset}`).join(' '));
  nextIndex += points.length;
  vertexCount += points.length;
  faceCount += 1;
}

for (const element of source.elements) {
  if (element.export === false || element.visibility === false) continue;
  if (element.type !== 'mesh') {
    throw new Error(`Unsupported element type "${element.type}" in ${element.name}.`);
  }
  const origin = element.origin ?? [0, 0, 0];
  for (const [faceKey, face] of Object.entries(element.faces)) {
    if (face.texture == null) continue;
    if (face.texture !== 0) {
      throw new Error(`Unexpected texture ${face.texture} in ${element.name}/${faceKey}.`);
    }
    if (!Array.isArray(face.vertices) || face.vertices.length < 3) {
      throw new Error(`Degenerate face ${faceKey} in ${element.name}.`);
    }
    const points = face.vertices.map(key => {
      const vertex = element.vertices[key];
      if (!vertex) throw new Error(`Missing vertex ${key} in ${element.name}.`);
      const local = vertex.map((value, axis) => value + origin[axis]);
      return facingPoint(rotate(local, origin, element.rotation));
    });
    const uvs = face.vertices.map(key => {
      const uv = face.uv?.[key];
      if (!uv) throw new Error(`Missing UV ${key} in ${element.name}/${faceKey}.`);
      return uv;
    });
    addFace(points, uvs);
  }
}

fs.mkdirSync(path.join(assets, 'models', 'block'), { recursive: true });
fs.writeFileSync(path.join(assets, 'models', 'block', `${modelName}.obj`), geometry.join('\n') + '\n');
fs.writeFileSync(path.join(assets, 'models', 'block', `${modelName}.mtl`),
  `newmtl body\nKd 1 1 1\nmap_Kd ${atlas}\n`);

function blockModel() {
  return {
    parent: 'minecraft:block/block',
    loader: 'neoforge:obj',
    model: `${modelPath}.obj`,
    automatic_culling: false,
    ambientocclusion: false,
    textures: { particle: atlas },
  };
}

writeJson(path.join(assets, 'models', 'block', `${modelName}.json`), blockModel());
writeJson(path.join(assets, 'models', 'block', `${modelName}_active.json`), blockModel());

// Vanilla block/block display transforms; the model is one block tall.
writeJson(path.join(assets, 'models', 'item', `${modelName}.json`), {
  ...blockModel(),
  display: {
    gui: { rotation: [30, 225, 0], translation: [0, 0, 0], scale: [0.625, 0.625, 0.625] },
    ground: { rotation: [0, 0, 0], translation: [0, 3, 0], scale: [0.25, 0.25, 0.25] },
    fixed: { rotation: [0, 0, 0], translation: [0, 0, 0], scale: [0.5, 0.5, 0.5] },
    thirdperson_righthand: { rotation: [75, 45, 0], translation: [0, 2.5, 0], scale: [0.375, 0.375, 0.375] },
    thirdperson_lefthand: { rotation: [75, 45, 0], translation: [0, 2.5, 0], scale: [0.375, 0.375, 0.375] },
    firstperson_righthand: { rotation: [0, 45, 0], translation: [0, 0, 0], scale: [0.4, 0.4, 0.4] },
    firstperson_lefthand: { rotation: [0, 45, 0], translation: [0, 0, 0], scale: [0.4, 0.4, 0.4] },
  },
});

// Facing semantics match the block: front (-Z, service side) faces the player.
const variants = {};
for (const lit of [false, true]) {
  for (const facing of ['north', 'south', 'west', 'east']) {
    const variant = { model: `vaporeora:block/${modelName}${lit ? '_active' : ''}` };
    if (facing === 'east') variant.y = 90;
    else if (facing === 'south') variant.y = 180;
    else if (facing === 'west') variant.y = 270;
    variants[`facing=${facing},lit=${lit}`] = variant;
  }
}
writeJson(path.join(assets, 'blockstates', `${modelName}.json`), { variants });

console.log(`Generated ${faceCount} OBJ faces (${vertexCount} vertices) from ${source.elements.length} elements.`);
