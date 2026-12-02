const fs = require('node:fs');
const path = require('node:path');

const source = process.argv[2];
if (!source) throw new Error('Usage: node tools/import_carcass_poses.js <carcass_pose/assets>');
const target = path.resolve(__dirname, '../src/main/resources/assets/vaporeora/carcass_poses');
const boundsFile = path.resolve(__dirname, '../src/main/resources/carcass_pose_bounds.json');
const models = new Map();
const bounds = {};

for (const file of fs.readdirSync(source).filter(name => /^[a-z0-9_]+\.json$/.test(name)).sort()) {
  const data = JSON.parse(fs.readFileSync(path.join(source, file), 'utf8'));
  const layers = (data.layers ?? [data]).map(({ lying, textureSource, tint = 0xffffff }) => {
    const match = /^assets\/(tfc|minecraft)\/(textures\/[a-z0-9_./]+\.png)$/.exec(textureSource);
    if (!match || !lying?.positions?.length || lying.positions.length % 18 !== 0
        || lying.uvs?.length !== lying.positions.length * 2 / 3
        || !lying.positions.every(Number.isFinite) || !lying.uvs.every(Number.isFinite)
        || !Number.isInteger(tint) || tint < 0 || tint > 0xffffff) {
      throw new Error(`Invalid lying pose layer in ${file}`);
    }
    // Recover the four original vertices of each triangulated ModelPart face.
    const positions = [];
    const uvs = [];
    for (let face = 0; face < lying.positions.length / 18; face++) {
      for (const corner of [0, 1, 2, 5]) {
        const vertex = face * 6 + corner;
        positions.push(...lying.positions.slice(vertex * 3, vertex * 3 + 3));
        uvs.push(...lying.uvs.slice(vertex * 2, vertex * 2 + 2));
      }
    }
    return { texture: `${match[1]}:${match[2]}`, tint, positions, uvs };
  });
  if (!layers.length) throw new Error(`Empty model in ${file}`);
  const standingHeight = Math.max(...(data.layers ?? [data]).flatMap(layer =>
    layer.standing.positions.filter((_, index) => index % 3 === 1)));
  const min = [Infinity, Infinity, Infinity];
  const max = [-Infinity, -Infinity, -Infinity];
  for (const { positions } of layers) {
    positions.forEach((value, i) => {
      min[i % 3] = Math.min(min[i % 3], value);
      max[i % 3] = Math.max(max[i % 3], value);
    });
  }
  models.set(file, { layers, min, max });
  if (standingHeight <= 0 || !Number.isFinite(standingHeight)) throw new Error(`Invalid standing height in ${file}`);
  bounds[file.slice(0, -5)] = [...min, ...max, standingHeight];
}

if (!models.size) throw new Error('No exported poses found');
fs.mkdirSync(target, { recursive: true });
for (const [file, model] of models) fs.writeFileSync(path.join(target, file), JSON.stringify(model) + '\n');
fs.writeFileSync(boundsFile, JSON.stringify(bounds, null, 2) + '\n');
console.log(`Imported ${models.size} lying poses into ${target}`);
