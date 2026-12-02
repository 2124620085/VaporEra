import assert from 'node:assert/strict';
import { mkdirSync, writeFileSync } from 'node:fs';
import { resolve } from 'node:path';

// Blockbench review assets only. Units are pixels; the front is -Z and output is -X.
const out = resolve(process.argv[2] ?? 'references/models/bessemer_p4_preview');
const pivot = [24, 22, 24];
const pourAngle = 55;
const lip = [14, 46, 24];
const color = {
  iron: '#484e52', edge: '#687173', dark: '#2d3235', shell: '#596973',
  rim: '#414b54', brass: '#b7894f', brick: '#ac8a67', inlet: '#5f8d88',
};
const part = (name, origin = [0, 0, 0]) => ({ name, pivot: origin, cubes: [] });
function box(group, name, from, to, finish) {
  assert(to.every((v, i) => v > from[i]), name);
  group.cubes.push({ name, origin: from, to, color: color[finish] });
}

const base = part('Base');
const cage = part('Steel_Cage');
const consolePanel = part('Controller');
const bearings = part('Fixed_Bearings');
const services = part('Inlet_and_Blast');
const outlet = part('Outlet_Guide');
const vessel = part('Rotating_Vessel', pivot);
const frame = [base, cage, consolePanel, bearings, services, outlet];

for (const [ix, x] of [[0, 1], [1, 41]]) {
  for (const [iz, z] of [[0, 1], [1, 41]]) {
    const id = `${ix}${iz}`;
    box(base, `foot_${id}`, [x, 0, z], [x + 6, 3, z + 6], 'dark');
    box(cage, `upright_${id}`, [x + 1, 3, z + 1], [x + 5, 44, z + 5], 'iron');
    box(cage, `cap_${id}`, [x, 44, z], [x + 6, 48, z + 6], 'edge');
    box(cage, `collar_${id}`, [x + 0.5, 8, z + 0.5], [x + 5.5, 11, z + 5.5], 'edge');
  }
}
for (const [side, z] of [['front', 2], ['rear', 42]]) {
  box(base, `${side}_sill`, [7, 0.5, z], [41, 4, z + 4], 'iron');
  box(cage, `${side}_roof_beam`, [7, 44.5, z], [41, 47.5, z + 4], 'iron');
}
for (const [side, x] of [['outlet', 2], ['inlet', 42]]) {
  box(base, `${side}_sill`, [x, 0.5, 7], [x + 4, 4, 41], 'iron');
  box(cage, `${side}_roof_beam`, [x, 44.5, 7], [x + 4, 47.5, 41], 'iron');
}
box(cage, 'outlet_forward_knee', [2.5, 4, 7], [5.5, 12, 12], 'rim');
box(cage, 'outlet_rear_knee', [2.5, 4, 36], [5.5, 12, 41], 'rim');
box(cage, 'inlet_midrail', [42.4, 23, 6], [45.6, 27, 42], 'iron');
box(cage, 'rear_midrail', [6, 28, 42.4], [42, 32, 45.6], 'iron');

box(consolePanel, 'controller_body', [16, 0, 0], [32, 13, 15], 'iron');
box(consolePanel, 'controller_top', [16.5, 13, 1], [31.5, 15, 14], 'edge');
box(consolePanel, 'controller_face', [17, 2, -0.6], [31, 12, 0], 'dark');
box(consolePanel, 'nameplate', [20, 9, -1], [28, 10.5, -0.6], 'brass');
box(consolePanel, 'inspection_window', [20, 4.5, -0.85], [28, 8, -0.6], 'rim');
for (const x of [18, 29]) {
  for (const y of [3, 10]) {
    box(consolePanel, `fastener_${x}_${y}`, [x, y, -1.1], [x + 1, y + 1, -0.6], 'edge');
  }
}

for (const [end, z, hubFrom, hubTo] of [['front', 5, 8, 12.25], ['rear', 40, 35.75, 40]]) {
  box(bearings, `${end}_bridge`, [5.5, 20.4, z], [42.5, 23.6, z + 3], 'rim');
  // Bearing rings have an actual hole around the square trunnion shaft.
  box(bearings, `${end}_seat_left`, [20.75, 19, hubFrom], [22.55, 25, hubTo], 'edge');
  box(bearings, `${end}_seat_right`, [25.45, 19, hubFrom], [27.25, 25, hubTo], 'edge');
  box(bearings, `${end}_seat_top`, [22.55, 23.45, hubFrom], [25.45, 25, hubTo], 'brass');
  box(bearings, `${end}_seat_bottom`, [22.55, 19, hubFrom], [25.45, 20.55, hubTo], 'brass');
}

box(services, 'charge_flange', [42, 9, 20], [48, 18, 28], 'rim');
box(services, 'charge_port', [47.5, 10.5, 21.5], [48.5, 16.5, 26.5], 'inlet');
box(services, 'charge_pipe_lower', [38.5, 11, 22], [42, 15, 26], 'dark');
box(services, 'charge_pipe_riser', [36, 12, 22.4], [39, 32, 25.6], 'iron');
box(services, 'charge_pipe_collar', [35.5, 19, 21.9], [39.5, 21, 26.1], 'brass');
box(services, 'charge_pipe_cap', [34.5, 32, 21.5], [39.5, 35, 26.5], 'rim');
box(services, 'blast_box_rear', [18, 4, 37], [30, 13, 44], 'dark');
box(services, 'blast_flange', [20, 6, 44], [28, 11, 48], 'edge');
box(services, 'blast_riser', [21, 12, 38], [27, 17, 42], 'iron');
box(services, 'blast_insulation', [20.5, 16, 37.5], [27.5, 18, 42.5], 'brick');

box(outlet, 'guide_support', [3, 4, 20], [10, 11, 28], 'dark');
box(outlet, 'guide_floor', [0, 11, 20], [10, 13, 28], 'brick');
box(outlet, 'guide_lining_front', [0, 13, 20], [10, 16, 21.4], 'rim');
box(outlet, 'guide_lining_back', [0, 13, 26.6], [10, 16, 28], 'rim');
box(outlet, 'guide_mouth', [0, 9, 21.4], [2, 11, 26.6], 'edge');

function band(name, y0, y1, width, bevel, finish, hollow = false) {
  const lo = 24 - width / 2;
  const hi = 24 + width / 2;
  const add = (id, x0, z0, x1, z1) => box(vessel, `${name}_${id}`, [x0, y0, z0], [x1, y1, z1], finish);
  if (hollow) {
    const wall = 1.1;
    const cornerInset = 0.5;
    const corners = [[lo + cornerInset, lo + bevel], [hi - bevel, hi - cornerInset]];
    add('west', lo, lo + bevel, lo + wall, hi - bevel);
    add('east', hi - wall, lo + bevel, hi, hi - bevel);
    add('front', lo + bevel, lo, hi - bevel, lo + wall);
    add('rear', lo + bevel, hi - wall, hi - bevel, hi);
    for (const [ix, [x0, x1]] of corners.entries()) {
      for (const [iz, [z0, z1]] of corners.entries()) {
        add(`corner_${ix}_${iz}`, x0, z0, x1, z1);
      }
    }
  } else {
    add('core', lo + bevel, lo, hi - bevel, hi);
    add('west', lo, lo + bevel, lo + bevel, hi - bevel);
    add('east', hi - bevel, lo + bevel, hi, hi - bevel);
  }
}
band('heel', 17, 19, 10, 2, 'rim');
band('lower_belly', 19, 21, 12, 2, 'shell');
band('trunnion_band', 21, 23, 14, 2, 'rim');
band('belly', 23, 32, 13.5, 2, 'shell');
band('shoulder', 32, 36, 12, 2, 'shell');
band('upper_shoulder', 36, 40, 10.5, 1.75, 'shell');
band('neck', 40, 43, 9, 1.5, 'rim', true);
band('lining', 43, 45.2, 10, 1.5, 'brick', true);
band('mouth', 45.2, 47, 11, 1.7, 'rim', true);
box(vessel, 'pour_lip', [14, 44.6, 21.9], [18.5, 46, 26.1], 'rim');
box(vessel, 'lip_refractory', [14.8, 46, 22.4], [18.45, 46.45, 25.6], 'brick');
for (const [end, z0, z1] of [['front', 10, 17], ['rear', 31, 38]]) {
  box(vessel, `${end}_axle`, [23.1, 21.1, z0], [24.9, 22.9, z1], 'brass');
}
for (const x of [19, 21, 26, 28]) {
  box(vessel, `front_rivet_${x}`, [x, 25, 16.85], [x + 0.75, 26, 17.25], 'edge');
}

const fixed = frame.flatMap((group) => group.cubes);
const rad = (a) => a * Math.PI / 180;
function rotate([x, y, z], a) {
  const c = Math.cos(rad(a));
  const s = Math.sin(rad(a));
  const dx = x - pivot[0];
  const dy = y - pivot[1];
  return [pivot[0] + c * dx - s * dy, pivot[1] + s * dx + c * dy, z];
}
function corners(cube) {
  const [x, y] = cube.origin;
  const [xx, yy] = cube.to;
  return [[x, y], [xx, y], [xx, yy], [x, yy]];
}
function overlaps(a, b, angle) {
  if (Math.min(a.to[2], b.to[2]) - Math.max(a.origin[2], b.origin[2]) <= 1e-6) return false;
  const moving = corners(a).map(([x, y]) => rotate([x, y, 0], angle));
  const fixedCorners = corners(b);
  const c = Math.cos(rad(angle));
  const s = Math.sin(rad(angle));
  return [[1, 0], [0, 1], [c, s], [-s, c]].every(([x, y]) => {
    const m = moving.map(([px, py]) => px * x + py * y);
    const f = fixedCorners.map(([px, py]) => px * x + py * y);
    return Math.min(Math.max(...m), Math.max(...f)) - Math.max(Math.min(...m), Math.min(...f)) > 1e-6;
  });
}
function bounds(points) {
  const axes = [0, 1, 2].map((i) => points.map((p) => p[i]));
  return [...axes.map((a) => Math.min(...a)), ...axes.map((a) => Math.max(...a))];
}
const sweep = [];
for (let step = 0; step <= pourAngle * 4; step++) {
  const angle = step / 4;
  for (const cube of vessel.cubes) {
    for (const support of fixed) {
      assert(!overlaps(cube, support, angle), `${angle} deg: ${cube.name} intersects ${support.name}`);
    }
    for (const [x, y] of corners(cube)) {
      for (const z of [cube.origin[2], cube.to[2]]) sweep.push(rotate([x, y, z], angle));
    }
  }
}
const round = (x) => Math.round(x * 1000) / 1000;
const tiltedLip = rotate(lip, pourAngle);
assert(tiltedLip[0] < 0, 'Pour lip must clear the outlet-side outer face');
const meta = {
  units: '16 px/block', front: '-Z', output: '-X', pivot,
  rotation_axis: '+Z', pour_angle_deg: pourAngle, lip,
  tilted_lip: tiltedLip.map(round), sweep_bounds: bounds(sweep).map(round),
  checked_interval_deg: 0.25,
  frame_cubes: fixed.length, vessel_cubes: vessel.cubes.length,
};
mkdirSync(out, { recursive: true });
function write(name, data) {
  writeFileSync(resolve(out, name), `${JSON.stringify(data, null, 2)}\n`);
}
function spec(suffix, bones) {
  const name = `bessemer_p4_${suffix}`;
  const reviewGroups = bones.map((group) => ({
    ...group,
    cubes: group.cubes.map(({ origin, to, ...cube }) => ({
      ...cube, origin, size: to.map((end, axis) => end - origin[axis]),
    })),
  }));
  write(`${name}.model.json`, { name, format: 'free', texture_size: [128, 128], bones: reviewGroups });
}
spec('frame', frame);
spec('vessel', [vessel]);
spec('assembly', [...frame, vessel]);
// Pose just the temporary preview. Individual cube transforms survive the bridge.
for (const angle of [27.5, pourAngle]) {
  const posed = { ...vessel, cubes: vessel.cubes.map((cube) => ({ ...cube, pivot, rotation: [0, 0, angle] })) };
  spec(`pose_${angle === pourAngle ? '55' : 'mid'}`, [...frame, posed]);
}
write('bessemer_p4_geometry.json', meta);
console.log(JSON.stringify(meta));
