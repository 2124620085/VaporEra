// Run from the project root: node tools/generate_converting_furnace_red.js [converting|smelting]
const fs = require('node:fs');
const path = require('node:path');

const furnaces = {
  converting: {
    source: 'blowing_converter_red_v2.bbmodel',
    center: 0,
    hotParts: ['mouth_bath'],
    guiScale: 0.22,
    guiOffset: -3.5,
  },
  smelting: {
    source: 'smelting_furnace_3x3_v2_red.bbmodel',
    center: 24,
    hotParts: ['tap_lip_throat', 'tap_spout_melt', 'slag_lip_throat', 'slag_spout_melt'],
    guiScale: 0.18,
    guiOffset: -3.5,
  },
};
const kind = process.argv[2] ?? 'converting';
if (!Object.hasOwn(furnaces, kind)) throw new Error(`Unknown furnace: ${kind}`);
const furnace = furnaces[kind];
const name = `${kind}_furnace`;
const root = path.resolve(__dirname, '..');
const source = path.join(root, 'references/models', furnace.source);
const assets = path.join(root, 'src/main/resources/assets/vaporeora');
const model = JSON.parse(fs.readFileSync(source, 'utf8'));
require('./enlarge_furnaces')(model, kind);
fs.writeFileSync(path.join(root, 'references/models', name + '_large.bbmodel'), JSON.stringify(model));
const [texture] = model.textures;
const atlas = `vaporeora:block/${name}_red`;
const modelPath = `vaporeora:models/block/${name}_red`;

function write(relative, content) {
  fs.writeFileSync(path.join(assets, relative), content);
}

function writeModel(relative, content) {
  write(relative, JSON.stringify(content, null, 2) + '\n');
}

// Vertices in Minecraft face order. A 0 means from and 1 means to on that axis.
const corners = {
  down:  [[0, 0, 1], [0, 0, 0], [1, 0, 0], [1, 0, 1]],
  up:    [[0, 1, 0], [0, 1, 1], [1, 1, 1], [1, 1, 0]],
  north: [[1, 1, 0], [1, 0, 0], [0, 0, 0], [0, 1, 0]],
  south: [[0, 1, 1], [0, 0, 1], [1, 0, 1], [1, 1, 1]],
  west:  [[0, 1, 0], [0, 0, 0], [0, 0, 1], [0, 1, 1]],
  east:  [[1, 1, 1], [1, 0, 1], [1, 0, 0], [1, 1, 0]],
};

function rotate(point, pivot, angles = [0, 0, 0]) {
  const [rx, ry, rz] = angles.map(degrees => degrees * Math.PI / 180);
  let [x, y, z] = point.map((value, axis) => value - pivot[axis]);
  [x, y] = [x * Math.cos(rz) - y * Math.sin(rz), x * Math.sin(rz) + y * Math.cos(rz)];
  [x, z] = [x * Math.cos(ry) + z * Math.sin(ry), -x * Math.sin(ry) + z * Math.cos(ry)];
  [y, z] = [y * Math.cos(rx) - z * Math.sin(rx), y * Math.sin(rx) + z * Math.cos(rx)];
  return [x + pivot[0], y + pivot[1], z + pivot[2]];
}

function blockCoordinates([x, y, z]) {
  // One block is 16 Blockbench units on every axis. Center on the furnace core.
  return [(x - furnace.center) / 16 + 0.5, y / 16, (z - furnace.center) / 16 + 0.5];
}

const geometry = [`mtllib ${name}_red.mtl`, `o ${name}`];
let nextIndex = 1;
let material = '';

function addFace(points, uv, nextMaterial) {
  if (nextMaterial !== material) {
    geometry.push(`usemtl ${nextMaterial}`);
    material = nextMaterial;
  }
  for (const point of points) {
    geometry.push(`v ${blockCoordinates(point).map(value => value.toFixed(7)).join(' ')}`);
  }
  for (const [u, v] of uv) {
    // Blockbench and NeoForge (without flip_v) both measure V from the top.
    geometry.push(`vt ${(u / texture.uv_width).toFixed(7)} ${(v / texture.uv_height).toFixed(7)}`);
  }
  geometry.push('f ' + points.map((_, offset) => `${nextIndex + offset}/${nextIndex + offset}`).join(' '));
  nextIndex += points.length;
}

for (const element of model.elements) {
  if (element.export === false || element.visibility === false) continue;
  const surface = furnace.hotParts.includes(element.name) ? 'bath' : 'body';
  for (const [direction, face] of Object.entries(element.faces)) {
    if (face.texture == null) continue;
    if (face.texture !== 0) throw new Error(`Unexpected texture for ${element.name}`);
    if (element.type === 'cube') {
      if (face.rotation) throw new Error(`Unexpected face rotation for ${element.name}`);
      const [u0, v0, u1, v1] = face.uv;
      const points = corners[direction].map(corner => {
        const point = corner.map((high, axis) => (high ? element.to : element.from)[axis]);
        return rotate(point, element.origin, element.rotation);
      });
      addFace(points, [[u0, v0], [u0, v1], [u1, v1], [u1, v0]], surface);
    } else if (element.type === 'mesh') {
      if (face.vertices.length !== 4) throw new Error(`Expected a quad in ${element.name}`);
      const points = face.vertices.map(key => {
        const point = element.vertices[key].map((value, axis) => value + element.origin[axis]);
        return rotate(point, element.origin, element.rotation);
      });
      addFace(points, face.vertices.map(key => face.uv[key]), surface);
    } else {
      throw new Error(`Unsupported element ${element.type}`);
    }
  }
}

function materialLibrary(bathTint) {
  return `newmtl body\nKd 1 1 1\nmap_Kd ${atlas}\n\nnewmtl bath\nKd ${bathTint}\nmap_Kd ${atlas}\n`;
}

function blockModel(lit) {
  return {
    parent: 'minecraft:block/block',
    loader: 'neoforge:obj',
    model: `${modelPath}.obj`,
    ...(lit ? { mtl_override: `${modelPath}_lit.mtl` } : {}),
    automatic_culling: false,
    ambientocclusion: false,
    textures: { particle: atlas },
  };
}

write(`models/block/${name}_red.obj`, geometry.join('\n') + '\n');
write(`models/block/${name}_red.mtl`, materialLibrary('0.22 0.22 0.22'));
write(`models/block/${name}_red_lit.mtl`, materialLibrary('1 1 1'));
write(`textures/block/${name}_red.png`, Buffer.from(texture.source.split(',')[1], 'base64'));

writeModel(`models/block/${name}.json`, blockModel(false));
writeModel(`models/block/${name}_lit.json`, blockModel(true));
writeModel(`models/block/${name}_top.json`, { textures: { particle: atlas }, elements: [] });
writeModel(`models/item/${name}.json`, {
  ...blockModel(false),
  display: {
    gui: { rotation: [30, 225, 0], translation: [0, furnace.guiOffset, 0], scale: Array(3).fill(furnace.guiScale) },
    ground: { translation: [0, 0, 0], scale: [0.16, 0.16, 0.16] },
    fixed: { translation: [0, -2.4, 0], scale: [0.3, 0.3, 0.3] },
    firstperson_righthand: { rotation: [0, 45, 0], translation: [0, -2, 0], scale: [0.25, 0.25, 0.25] },
    firstperson_lefthand: { rotation: [0, 225, 0], translation: [0, -2, 0], scale: [0.25, 0.25, 0.25] },
    thirdperson_righthand: { rotation: [75, 45, 0], translation: [0, 2, -2], scale: [0.16, 0.16, 0.16] },
    thirdperson_lefthand: { rotation: [75, 45, 0], translation: [0, 2, -2], scale: [0.16, 0.16, 0.16] },
  },
});

console.log(`Generated ${nextIndex - 1} OBJ face vertices and two furnace materials.`);
