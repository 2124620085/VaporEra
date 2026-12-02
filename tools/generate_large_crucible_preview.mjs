import { mkdirSync, writeFileSync } from 'node:fs';

const groups = [];
const brick = ['#ae8059', '#bb9064', '#a77953', '#c59b6c', '#b48963'];
const iron = '#39363a';
const edge = '#595255';
const dark = '#251f22';
const hot = '#e96720';
function group(name, pivot = [0, 0, 0]) {
  const cubes = [];
  groups.push({ name, pivot, cubes });
  return (name, x, y, z, width, height, depth, color) => {
    cubes.push({ name, origin: [x, y, z], size: [width, height, depth], color });
  };
}

const base = group('Foundation and firebox');
base('Footing', -24, 0, -24, 48, 3, 48, iron);
base('Stone apron', -23, 3, -23, 46, 2, 46, edge);
base('Back support', -21, 5, 11, 42, 10, 10, iron);
base('Left pier', -21, 5, -21, 10, 10, 31.9, edge);
base('Right pier', 11, 5, -21, 10, 10, 31.9, edge);
base('Firebrick edge', -10.9, 5.02, -20, 21.8, 1.98, 32, '#6c4a3b');
base('Dark hearth recess', -10.8, 7, -15, 21.6, 8, 4, dark);
base('Coal glow', -8.5, 7.1, -16.4, 17, 3.5, 1.3, hot);
for (let bar = 0; bar < 7; bar++) base('Grate bar', -9 + bar * 2.7, 7.01, -19.4, 1.2, 6.8, 1.3, iron);
base('Lintel', -22, 14, -22, 44, 3, 44, iron);

const shell = group('Refractory brick and straps');
shell('Refractory backing', -20.8, 17, -20.8, 41.6, 23, 41.6, '#655249');
for (let row = 0; row < 4; row++) {
  const level = 17.02 + row * 5.7;
  for (let side = 0; side < 4; side++) {
    const joints = row % 2 ? [-22, -16, -5, 6, 17, 22] : [-22, -11, 0, 11, 22];
    for (let joint = 0; joint < joints.length - 1; joint++) {
      const start = joints[joint] + 0.16;
      const span = joints[joint + 1] - start - 0.16;
      const color = brick[(row * 3 + side * 2 + joint) % brick.length];
      if (side < 2) shell('Facing brick', start, level, side === 0 ? -22 : 20.5, span, 5.41, 1.5, color);
      else {
        const innerStart = Math.max(-20.35, start);
        const innerEnd = Math.min(20.35, start + span);
        shell('Side brick', side === 2 ? -22 : 20.5, level, innerStart, 1.5, 5.41, innerEnd - innerStart, color);
      }
    }
  }
}
for (const level of [18, 32]) {
  shell('Front steel strap', -22.5, level, -22.7, 45, 1.5, 0.65, iron);
  shell('Rear steel strap', -22.5, level, 22.05, 45, 1.5, 0.65, iron);
  for (const x of [-22.7, 22.05]) shell('Side steel strap', x, level, -21.95, 0.65, 1.5, 43.9, iron);
}
for (const x of [-21, 18]) {
  shell('Front upright', x, 16, -23.3, 3, 22.5, 1.4, edge);
  for (const y of [19, 29, 36]) shell('Square rivet', x + 1, y, -23.8, 1, 1, 0.55, '#898084');
}

const mouth = group('Charging mouth and molten bath');
mouth('Deck left', -23, 39.9, -23, 7, 3.4, 46, iron);
mouth('Deck right', 16, 39.9, -23, 7, 3.4, 46, iron);
mouth('Deck front', -15.95, 39.9, -23, 31.9, 3.4, 7, iron);
mouth('Deck rear', -15.95, 39.9, 16, 31.9, 3.4, 7, iron);
mouth('Bath', -15.6, 40, -15.6, 31.2, 0.55, 31.2, '#dc5420');
for (const [x, z, width, depth] of [[-14,-13,8,2],[-5,-11,12,2],[4,-4,8,2],[-12,4,13,2],[2,9,10,2],[-15,-2,4,3]]) {
  mouth('Bath streak', x, 40.55, z, width, 0.14, depth, '#ffab3b');
}
mouth('Rim front', -17, 43.3, -17, 34, 1.5, 2, '#8e6050');
mouth('Rim back', -17, 43.3, 15, 34, 1.5, 2, '#8e6050');
mouth('Rim left', -17, 43.3, -14.95, 2, 1.5, 29.9, '#8e6050');
mouth('Rim right', 15, 43.3, -14.95, 2, 1.5, 29.9, '#8e6050');

const lid = group('Half-open charging lid', [0, 46, 14]);
lid('Sliding lid', -18, 44.9, 0.5, 36, 2.6, 17, edge);
lid('Lid dark rim', -18.3, 45, 0, 36.6, 1.25, 1, iron);
for (const x of [-12, 10]) lid('Lid stiffener', x, 47.5, 1.4, 2, 1, 14, iron);
lid('Handle post left', -4, 47.5, 3, 1.5, 2, 2, iron);
lid('Handle post right', 2.5, 47.5, 3, 1.5, 2, 2, iron);
lid('Handle grip', -4.25, 49.5, 2.9, 8.5, 1.2, 2.2, '#ad8657');

const flue = group('Rear exhaust flue');
flue('Rear masonry boss', 6, 29, 21.96, 15, 15, 8, '#977459');
flue('Flue riser', 8, 43.95, 21, 11, 19, 9, iron);
flue('Soot collar', 7.2, 51, 20.3, 12.6, 2, 10.4, edge);
flue('Chimney crown', 6.5, 62.9, 19.5, 14, 2, 12, edge);
flue('Cap post left', 7.6, 64.9, 21, 1.5, 2, 8, iron);
flue('Cap post right', 18, 64.9, 21, 1.5, 2, 8, iron);
flue('Rain cap', 6.5, 66.9, 19.5, 14, 1.7, 12, iron);

const tap = group('Tap and catch trough');
tap('Tap casting', -5, 23.98, -26, 10, 7.02, 4.2, iron);
tap('Refractory throat', -3.5, 25.3, -27.3, 7, 4.4, 1.4, '#8e6050');
tap('Dark tap hole', -2.3, 26.1, -27.5, 4.6, 2.5, 0.3, dark);
tap('Trough base', -4, 24, -37, 8, 1.5, 11.3, iron);
tap('Trough left wall', -4, 25.5, -37, 1, 2, 10, edge);
tap('Trough right wall', 3, 25.5, -37, 1, 2, 10, edge);
tap('Gold metal stream', -0.9, 25.5, -36.8, 1.8, 0.65, 9.1, hot);
tap('Falling stream', -0.9, 12, -37.3, 1.8, 13.4, 0.42, '#fc8427');
tap('Trough bracket', -2, 20, -28, 4, 4, 6, iron);
for (const x of [-8.5, 5.5]) {
  for (const z of [-42.8, -29.8]) {
    tap('Raised basin foot', x - 0.3, 0, z - 0.3, 3.6, 1.3, 3.6, iron);
    tap('Raised basin leg', x, 1.3, z, 3, 6.7, 3, edge);
  }
}
tap('Raised basin floor', -9, 8, -44, 18, 2, 19, iron);
for (const x of [-9, 7]) tap('Raised basin side', x, 10, -44, 2, 4, 19, edge);
tap('Raised basin back', -6.95, 10, -27, 13.9, 4, 2, edge);
tap('Raised basin front', -6.95, 10, -44, 13.9, 4, 2, edge);
tap('Caught metal', -6.9, 11.55, -41.95, 13.8, 0.5, 14.9, '#cc441f');

const consolePlate = group('Side service controls');
consolePlate('Panel', 21.9, 24, -13, 2.2, 8, 10, iron);
consolePlate('Brass bezel', 24.1, 27.9, -11.5, 0.7, 2.6, 5.8, '#ac855b');
consolePlate('Gauge face', 24.8, 28.25, -11.05, 0.3, 1.9, 4.9, dark);
consolePlate('Amber warning lamp', 24.15, 25, -8, 0.8, 1.4, 1.4, '#efa433');
consolePlate('Tap valve stem', 24, 26, -11, 2.4, 1.2, 1.2, '#986247');
consolePlate('Tap handle', 26.2, 25, -11.3, 0.9, 3.1, 1.8, '#9b482d');

const air = group('Protruding air intake', [21, 9, -13]);
air('Inlet mounting plate', 21, 5.6, -19.2, 1.4, 7.8, 12.4, iron);
air('Inlet duct', 22.4, 6.4, -18.4, 5.2, 6.2, 10.8, edge);
air('Recessed intake backing', 27.6, 7, -17.6, 0.65, 5, 9.2, dark);
for (const y of [6.2, 12]) air('Inlet rim horizontal', 27.55, y, -18.7, 2.1, 0.8, 11.4, iron);
for (const z of [-18.7, -8.1]) air('Inlet rim vertical', 27.55, 7, z, 2.1, 5, 0.8, iron);
for (const z of [-16.7, -14.45, -12.2, -9.95]) air('Inlet grille bar', 28.85, 7, z, 0.65, 5, 0.65, '#898084');

const heater = group('Protruding heat inlet', [21, 9, 1.5]);
heater('Heat mounting plate', 21, 5.35, -4.25, 1.6, 8.7, 11.5, iron);
heater('Heat throat body', 22.6, 6.1, -3.5, 6.7, 7.2, 10, edge);
heater('Recessed heat backing', 29.3, 7.2, -2.4, 0.65, 5, 7.8, dark);
heater('Heat inside lower glow', 29.96, 7.45, -1.65, 0.3, 1.2, 6.3, '#ae4525');
for (const y of [6.1, 12.2]) heater('Heat rim horizontal', 29.3, y, -3.5, 2.4, 1.1, 10, '#a77953');
for (const z of [-3.5, 5.4]) heater('Heat rim vertical', 29.3, 7.2, z, 2.4, 5, 1.1, '#a77953');

const output = 'blockbench-workspace/specs';
mkdirSync(output, { recursive: true });
writeFileSync(`${output}/large_crucible_v4.model.json`, JSON.stringify({
  name: 'large_crucible_v4', format: 'free', texture_size: [128, 128],
  default_color: iron, bones: [{ name: 'Root', pivot: [0, 0, 0], children: groups }],
}, null, 2) + '\n', { flag: process.argv.includes('--replace-spec') ? 'w' : 'wx' });
