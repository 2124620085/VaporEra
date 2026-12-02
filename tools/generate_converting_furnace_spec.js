/*
 * Generates the Blockbench modeling spec for the converting furnace.
 * Run: node tools/generate_converting_furnace_spec.js
 * Then: node "$HOME/.claude/skills/blockbench-modeler/scripts/bbctl.mjs" build references/models/converting_furnace.model.json
 *
 * The model is two blocks tall (y = 0..32), one block wide/deep (x/z = -8..8),
 * faces -Z. It is a horizontal converter: stone plinth, brick saddles, iron
 * barrel, front tuyeres, top mouth/flue, and a handwheel on the east end.
 */
const fs = require('fs');
const path = require('path');

const root = path.resolve(__dirname, '..');
const out = path.join(root, 'references', 'models', 'converting_furnace.model.json');

const COL = {
  stone: '#4a4a4a',
  stoneLight: '#666666',
  ironDark: '#33373c',
  iron: '#4a4f55',
  ironLight: '#6b7078',
  band: '#2a2d31',
  brickDark: '#5a2a22',
  brick: '#6e2f24',
  brickLight: '#7a3b2e',
  copper: '#b87333',
  copperLight: '#e0b93a',
  brass: '#c9a227',
  fire: '#ff8c00',
  fireHot: '#ffd166',
  fireDeep: '#ff6a00',
  soot: '#1a1a1a',
  ash: '#1f1f1f',
  glass: '#3a2420',
};

const bones = new Map();
function bone(name) {
  if (!bones.has(name)) bones.set(name, []);
  return bones.get(name);
}
function cube(boneName, name, x, y, z, w, h, d, color) {
  bone(boneName).push({
    name,
    origin: [x, y, z],
    size: [w, h, d],
    color,
  });
}

/* ------------------------------------------------------------------ */
/* Base                                                               */
/* ------------------------------------------------------------------ */
cube('Base', 'plinth', -8, 0, -8, 16, 2, 16, COL.stone);
cube('Base', 'plinth_trim', -8, 2, -8, 16, 1, 16, COL.stoneLight);
cube('Base', 'base_plate', -7, 3, -7, 14, 1, 14, COL.ironDark);

for (const [name, x, z] of [['fl', -8, -8], ['fr', 5, -8], ['bl', -8, 5], ['br', 5, 5]]) {
  cube('Base', `foot_${name}`, x, 3, z, 3, 2, 3, COL.ironDark);
  cube('Base', `foot_cap_${name}`, x + 0.5, 5, z + 0.5, 2, 1, 2, COL.ironLight);
  cube('Base', `foot_bolt_${name}`, x + 1, 5.9, z + 1, 0.6, 0.2, 0.6, COL.copperLight);
}
cube('Base', 'base_brace_front', -5, 3, -8, 10, 1, 1, COL.iron);
cube('Base', 'base_brace_back', -5, 3, 7, 10, 1, 1, COL.iron);
cube('Base', 'base_brace_left', -8, 3, -5, 1, 1, 10, COL.iron);
cube('Base', 'base_brace_right', 7, 3, -5, 1, 1, 10, COL.iron);

cube('Base', 'ash_door', -2, 0.2, -8.1, 4, 1.6, 0.4, COL.ironDark);
cube('Base', 'ash_handle', -0.5, 0.8, -8.4, 1, 0.5, 0.3, COL.brass);
cube('Base', 'ash_hinge_l', -2, 1.4, -8.35, 0.4, 0.4, 0.3, COL.brass);
cube('Base', 'ash_hinge_r', 1.6, 1.4, -8.35, 0.4, 0.4, 0.3, COL.brass);

cube('Base', 'nameplate', -4, 4, -7.3, 8, 2, 0.5, COL.brass);
for (const [x, y] of [[-3.6, 4.3], [3.2, 4.3], [-3.6, 5.3], [3.2, 5.3]]) {
  cube('Base', `nameplate_rivet_${x}_${y}`, x, y, -7.45, 0.4, 0.4, 0.2, COL.copperLight);
}
for (const [i, x] of [[0, -2.6], [1, -0.6], [2, 1.4]]) {
  cube('Base', `nameplate_text_${i}`, x, 4.7, -7.45, 1.5, 0.3, 0.1, COL.soot);
}

/* ------------------------------------------------------------------ */
/* Supports                                                           */
/* ------------------------------------------------------------------ */
for (const [side, x] of [['left', -6], ['right', 4]]) {
  cube('Supports', `saddle_${side}`, x, 6, -5, 2, 4, 10, COL.brick);
  cube('Supports', `saddle_${side}_plinth`, x - 0.5, 5.5, -5.5, 3, 0.5, 11, COL.ironDark);
  cube('Supports', `saddle_${side}_cap`, x - 0.5, 9, -5.5, 3, 1, 11, COL.ironLight);
  cube('Supports', `saddle_${side}_band`, x - 0.6, 7, -5.6, 3.2, 0.5, 11.2, COL.band);
  cube('Supports', `saddle_${side}_bolt_f`, x - 0.2, 9.2, -5.7, 0.5, 0.5, 0.4, COL.copperLight);
  cube('Supports', `saddle_${side}_bolt_b`, x - 0.2, 9.2, 5.3, 0.5, 0.5, 0.4, COL.copperLight);
}

/* ------------------------------------------------------------------ */
/* Barrel                                                             */
/* ------------------------------------------------------------------ */
cube('Barrel', 'barrel_main', -8, 11, -5, 16, 10, 10, COL.iron);
cube('Barrel', 'barrel_top', -7, 21, -4, 14, 1, 8, COL.ironLight);
cube('Barrel', 'barrel_bottom', -7, 10, -4, 14, 1, 8, COL.ironDark);
cube('Barrel', 'barrel_front', -7, 12, -6, 14, 8, 1, COL.iron);
cube('Barrel', 'barrel_back', -7, 12, 5, 14, 8, 1, COL.iron);
cube('Barrel', 'barrel_seam_top', -6, 19.4, -6.1, 12, 0.2, 0.2, COL.band);
cube('Barrel', 'barrel_seam_bottom', -6, 12.4, -6.1, 12, 0.2, 0.2, COL.band);

// Large octagonal end discs with copper trim rings.
cube('Barrel', 'end_cap_left', -8.8, 12, -4, 0.6, 8, 8, COL.ironDark);
cube('Barrel', 'end_cap_left_top', -8.7, 20, -3, 0.4, 1, 6, COL.ironDark);
cube('Barrel', 'end_cap_left_bottom', -8.7, 11, -3, 0.4, 1, 6, COL.ironDark);
cube('Barrel', 'end_ring_left_top', -9.0, 20, -4, 0.2, 1, 8, COL.copper);
cube('Barrel', 'end_ring_left_bottom', -9.0, 11, -4, 0.2, 1, 8, COL.copper);
cube('Barrel', 'end_ring_left_front', -9.0, 12, -5, 0.2, 8, 1, COL.copper);
cube('Barrel', 'end_ring_left_back', -9.0, 12, 4, 0.2, 8, 1, COL.copper);
cube('Barrel', 'end_cap_right', 8.2, 12, -4, 0.6, 8, 8, COL.ironDark);
cube('Barrel', 'end_cap_right_top', 8.3, 20, -3, 0.4, 1, 6, COL.ironDark);
cube('Barrel', 'end_cap_right_bottom', 8.3, 11, -3, 0.4, 1, 6, COL.ironDark);
cube('Barrel', 'end_ring_right_top', 8.8, 20, -4, 0.2, 1, 8, COL.copper);
cube('Barrel', 'end_ring_right_bottom', 8.8, 11, -4, 0.2, 1, 8, COL.copper);
cube('Barrel', 'end_ring_right_front', 8.8, 12, -5, 0.2, 8, 1, COL.copper);
cube('Barrel', 'end_ring_right_back', 8.8, 12, 4, 0.2, 8, 1, COL.copper);

// Iron hoops around the barrel.
for (const [i, x] of [[0, -5], [1, -0.25], [2, 4.5]]) {
  cube('Barrel', `hoop_${i}`, x, 10.5, -6.1, 0.5, 11, 11.6, COL.band);
  for (const y of [10, 15, 21]) {
    cube('Barrel', `hoop_${i}_rivet_${y}`, x + 0.1, y, -6.4, 0.3, 0.4, 0.3, COL.copperLight);
  }
}

// Front sight glass with a copper frame and a hot glow.
cube('Barrel', 'window_frame_t', -2, 18, -6.2, 4, 0.5, 0.3, COL.copper);
cube('Barrel', 'window_frame_b', -2, 15, -6.2, 4, 0.5, 0.3, COL.copper);
cube('Barrel', 'window_frame_l', -2, 15.5, -6.2, 0.5, 2.5, 0.3, COL.copper);
cube('Barrel', 'window_frame_r', 1.5, 15.5, -6.2, 0.5, 2.5, 0.3, COL.copper);
cube('Barrel', 'window_glass', -1.5, 15.6, -6.08, 3, 2.4, 0.1, COL.glass);
cube('Barrel', 'window_glow', -1.2, 15.9, -6.18, 2.4, 1.8, 0.1, COL.fireHot);

// Small pressure gauge on the front right.
cube('Barrel', 'gauge_face', 3.6, 16, -6.2, 2, 2, 0.3, COL.brass);
cube('Barrel', 'gauge_dial', 3.9, 16.3, -6.25, 1.4, 1.4, 0.1, COL.ironDark);
cube('Barrel', 'gauge_needle_v', 4.45, 16.4, -6.3, 0.25, 1, 0.1, COL.copperLight);
cube('Barrel', 'gauge_needle_h', 4.05, 16.75, -6.3, 1, 0.2, 0.1, COL.copperLight);
cube('Barrel', 'gauge_rim_t', 3.5, 18, -6.25, 2.2, 0.2, 0.2, COL.copper);
cube('Barrel', 'gauge_rim_b', 3.5, 15.8, -6.25, 2.2, 0.2, 0.2, COL.copper);

// Top straps outside the mouth.
cube('Barrel', 'top_strap_l', -6.6, 21.8, -4, 0.8, 0.6, 8, COL.band);
cube('Barrel', 'top_strap_r', 5.8, 21.8, -4, 0.8, 0.6, 8, COL.band);

/* ------------------------------------------------------------------ */
/* Tuyeres / air manifold                                             */
/* ------------------------------------------------------------------ */
for (const [i, x] of [[0, -5], [1, -2], [2, 1], [3, 4]]) {
  cube('Tuyeres', `tuyere_${i}_base`, x - 1, 12, -6.3, 2, 2, 0.4, COL.copper);
  cube('Tuyeres', `tuyere_${i}_neck`, x - 0.6, 12.4, -6.9, 1.2, 1.2, 0.6, COL.copperLight);
  cube('Tuyeres', `tuyere_${i}_glow`, x - 0.4, 12.6, -7.0, 0.8, 0.8, 0.2, COL.fire);
}
cube('Tuyeres', 'air_manifold', -5.6, 10.6, -6.5, 11.2, 1, 0.8, COL.copper);
cube('Tuyeres', 'air_elbow_l', -6.0, 10.2, -6.5, 1, 1.8, 0.8, COL.copper);
cube('Tuyeres', 'air_elbow_r', 5.0, 10.2, -6.5, 1, 1.8, 0.8, COL.copper);
cube('Tuyeres', 'air_valve', 5.4, 11.2, -6.9, 1.2, 1.2, 0.3, COL.brass);
cube('Tuyeres', 'air_valve_hub', 5.8, 11.6, -7.05, 0.4, 0.4, 0.2, COL.ironDark);
cube('Tuyeres', 'air_bracket_l', -5.5, 10.8, -6.1, 0.6, 0.6, 0.6, COL.ironDark);
cube('Tuyeres', 'air_bracket_r', 4.9, 10.8, -6.1, 0.6, 0.6, 0.6, COL.ironDark);

/* ------------------------------------------------------------------ */
/* Mouth                                                              */
/* ------------------------------------------------------------------ */
cube('Mouth', 'mouth_rim_front', -5, 22, -4, 10, 1, 0.8, COL.brickLight);
cube('Mouth', 'mouth_rim_back', -5, 22, 3.2, 10, 1, 0.8, COL.brickLight);
cube('Mouth', 'mouth_rim_left', -5, 22, -3.2, 0.8, 1, 6.4, COL.brickLight);
cube('Mouth', 'mouth_rim_right', 4.2, 22, -3.2, 0.8, 1, 6.4, COL.brickLight);
cube('Mouth', 'mouth_inner', -4.2, 21.6, -3.2, 8.4, 0.5, 6.4, COL.soot);
cube('Mouth', 'mouth_fire', -3.5, 22.12, -2.5, 7, 0.3, 5, COL.fireDeep);
cube('Mouth', 'mouth_fire_hot', -2.5, 22.42, -1.5, 5, 0.15, 3, COL.fireHot);
cube('Mouth', 'mouth_lid', -5, 23.2, 0, 10, 0.4, 4, COL.ironDark);
cube('Mouth', 'mouth_lid_hinge', -5, 23.0, 3.6, 10, 0.4, 0.4, COL.brass);
cube('Mouth', 'mouth_lid_handle', -1, 23.6, 1.5, 2, 0.4, 0.4, COL.brass);
cube('Mouth', 'mouth_lug_l', -5.8, 21, -0.5, 0.8, 2, 1, COL.ironLight);
cube('Mouth', 'mouth_lug_r', 5, 21, -0.5, 0.8, 2, 1, COL.ironLight);

/* ------------------------------------------------------------------ */
/* Flue                                                               */
/* ------------------------------------------------------------------ */
cube('Flue', 'flue_neck', -3, 23, 4, 6, 5, 2.5, COL.brick);
cube('Flue', 'flue_band', -3.3, 25, 3.7, 6.6, 0.5, 3.1, COL.copper);
cube('Flue', 'flue_flange', -3.5, 28, 3.5, 7, 1, 3.5, COL.ironLight);
cube('Flue', 'flue_lid', -3, 29, 4, 6, 0.4, 2.5, COL.ironDark);
cube('Flue', 'flue_lid_bolt_l', -2.4, 29.4, 4.3, 0.4, 0.2, 0.4, COL.copperLight);
cube('Flue', 'flue_lid_bolt_r', 2.0, 29.4, 4.3, 0.4, 0.2, 0.4, COL.copperLight);
cube('Flue', 'flue_bolt_l', -3.2, 28.2, 3.3, 0.4, 0.4, 0.4, COL.copperLight);
cube('Flue', 'flue_bolt_r', 2.8, 28.2, 3.3, 0.4, 0.4, 0.4, COL.copperLight);

/* ------------------------------------------------------------------ */
/* Handwheel / gear on the east end                                   */
/* ------------------------------------------------------------------ */
cube('Wheel', 'wheel_shaft', 8.4, 15, -0.5, 0.6, 2, 1, COL.brass);
cube('Wheel', 'wheel_hub', 8.8, 15, -1, 0.6, 2, 2, COL.brass);
cube('Wheel', 'wheel_hub_face', 9.0, 15.25, -1.2, 0.3, 1.5, 2.4, COL.copperLight);
cube('Wheel', 'wheel_hub_cap', 9.3, 15.7, -0.5, 0.2, 0.6, 1, COL.ironDark);
for (const [i, y] of [[0, 15.2], [1, 16.8]]) {
  cube('Wheel', `wheel_hub_bolt_${i}`, 9.05, y, -1.35, 0.15, 0.3, 0.3, COL.band);
  cube('Wheel', `wheel_hub_bolt_${i}_b`, 9.05, y, 1.05, 0.15, 0.3, 0.3, COL.band);
}
cube('Wheel', 'wheel_ring_top', 8.8, 20, -3, 0.4, 1, 6, COL.brass);
cube('Wheel', 'wheel_ring_bottom', 8.8, 11, -3, 0.4, 1, 6, COL.brass);
cube('Wheel', 'wheel_ring_front', 8.8, 13, -5, 0.4, 6, 1, COL.brass);
cube('Wheel', 'wheel_ring_back', 8.8, 13, 4, 0.4, 6, 1, COL.brass);
for (const [i, y, z] of [[0, 19, -4], [1, 19, 3], [2, 12, -4], [3, 12, 3]]) {
  cube('Wheel', `wheel_ring_corner_${i}`, 8.8, y, z, 0.4, 1, 1, COL.brass);
}
cube('Wheel', 'wheel_spoke_h', 8.9, 15.5, -4, 0.2, 1, 8, COL.copperLight);
cube('Wheel', 'wheel_spoke_v', 8.9, 12, -0.5, 0.2, 8, 1, COL.copperLight);
const diagonals = [
  [17, -2], [18, -3], [19, -4],
  [14, -2], [13, -3], [12, -4],
  [17, 2], [18, 3], [19, 4],
  [14, 2], [13, 3], [12, 4],
];
for (const [i, [y, z]] of diagonals.entries()) {
  cube('Wheel', `wheel_diag_${i}`, 8.9, y, z, 0.2, 0.8, 0.8, COL.copperLight);
}
for (const [i, y, z] of [
  [0, 21, -0.5], [1, 10.2, -0.5], [2, 15.5, -6], [3, 15.5, 5],
  [4, 19.5, -5.5], [5, 19.5, 4.5], [6, 11.5, -5.5], [7, 11.5, 4.5],
]) {
  cube('Wheel', `wheel_tooth_${i}`, 8.8, y, z, 0.4, 0.8, 0.8, COL.band);
}

/* ------------------------------------------------------------------ */
/* Details                                                            */
/* ------------------------------------------------------------------ */
cube('Details', 'rear_hatch', -3, 14, 6, 6, 4, 0.4, COL.ironDark);
cube('Details', 'rear_hatch_handle', -1, 15.5, 6.3, 2, 0.5, 0.3, COL.brass);
cube('Details', 'rear_hatch_hinge_t', -3, 17.8, 6.25, 6, 0.3, 0.3, COL.brass);
cube('Details', 'rear_hatch_hinge_b', -3, 14.1, 6.25, 6, 0.3, 0.3, COL.brass);
cube('Details', 'warning_plate', 4, 3.2, -7.6, 2, 0.4, 0.2, COL.copperLight);

const spec = {
  name: 'converting_furnace',
  format: 'free',
  texture_size: [128, 128],
  default_color: COL.iron,
  bones: [
    {
      name: 'Root',
      pivot: [0, 0, 0],
      children: [
        'Base', 'Supports', 'Barrel', 'Tuyeres', 'Mouth', 'Flue', 'Wheel', 'Details',
      ].map(name => ({ name, pivot: [0, 0, 0], cubes: bones.get(name) || [] })),
    },
  ],
};

fs.mkdirSync(path.dirname(out), { recursive: true });
fs.writeFileSync(out, JSON.stringify(spec, null, 2) + '\n', 'utf8');
const count = [...bones.values()].reduce((sum, list) => sum + list.length, 0);
console.log('Generated ' + out + ' with ' + count + ' cubes.');
