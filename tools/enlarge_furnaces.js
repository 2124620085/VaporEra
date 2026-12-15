// Derive editable large variants from the original embedded-texture projects.
const { createHash } = require('node:crypto');
module.exports = function enlarge(model, kind) {
  const originals = [...model.elements];
  const named = name => originals.find(e => e.name === name);
  function move(e, dy) {
    for (const p of [e.from, e.to, e.origin]) if (p) p[1] += dy;
  }
  function copy(src, name, dy = 0, from, to) {
    const e = structuredClone(src);
    e.name = name;
    e.uuid = createHash('sha256').update(src.uuid + name).digest('hex').slice(0,32)
      .replace(/(.{8})(.{4}).(.{3}).(.{3})(.{12})/, '$1-$2-5$3-a$4-$5');
    model.outliner.find(g => g.children.includes(src.uuid)).children.push(e.uuid);
    if (from) { e.from = from; e.to = to; e.origin = [...from]; }
    move(e, dy);
    model.elements.push(e);
    return e;
  }
  if (kind === 'converting') {
    // Lift the complete drive assembly together so the mesh caps stay concentric.
    for (const e of originals) move(e, /^(port_flue|flue_damper)/.test(e.name) ? 16 : 6);
    const pier = named('pier_0');
    for (let x = -24; x < 24; x += 8) for (let z = -24; z < 24; z += 16)
      copy(pier, `pad_${x}_${z}`, 0, [x,0,z], [x+8,3,z+16]);
    for (const x of [-18,10]) for (const z of [-16,0])
      copy(pier, `plinth_${x}_${z}`, 0, [x,3,z], [x+8,6,z+16]);
    const stack = named('stack');
    for (let i=1; i<=10; i++) copy(stack, `flue_${i}`, i);
    for (const y of [37,44]) copy(stack, `flue_collar_${y}`, 0, [-3,y,-4], [3,y+1,4]);
    copy(pier,'receiver_support',0,[-4,3,-13],[4,9,-8]);
    for (const x of [-20,18]) for (const z of [-18,16])
      copy(named('pinion'), `anchor_${x}_${z}`,0,[x,3,z],[x+2,4,z+2]);
  } else {
    // Insert a tiled shaft section at the existing seam and extend the access ladder.
    for (const e of originals) {
      if (e.name.startsWith('tap_spout')) e.from[2] += 1;
      if (e.name.startsWith('ladder_')) {
        if (e.from[1] >= 36) move(e,20);
        else if (e.name.includes('rail') && e.to[1] === 36) {
          copy(e, e.name+'_extension',16);
          copy(e, e.name+'_cap',32).to[1] = 56;
        } else if (e.name === 'ladder_rung_15') {
          for (let i=1; i<=10; i++) copy(e,'extra_rung_'+i,2*i);
        } else if (e.name === 'ladder_stay_1') copy(e,'extra_stay',16);
      } else if (e.from[1] >= 30) move(e,20);
      else if (e.to[1] === 30 && e.name.startsWith('shaft_')) {
        copy(e,e.name+'_extension',16);
        copy(e,e.name+'_cap',32).to[1] = 50;
      } else if (e.name.startsWith('shaft_band_1_')) {
        for (const dy of [10,20]) copy(e,e.name+'_'+dy,dy);
      }
    }
  }
  // Use existing atlas patches and group ownership for the service hardware.
  if (kind === 'converting') {
    const steel = named('roller_axle_00');
    for (const x of [-17, 11]) {
      for (const z of [-15, 9]) {
        copy(steel, 'bed_plate_'+x+'_'+z, 0, [x,6,z], [x+6,6.6,z+6]);
        for (const dx of [1,4]) copy(named('pinion'), 'bed_bolt_'+x+'_'+z+'_'+dx, 0,
          [x+dx,6.6,z+2.5],[x+dx+1,7.4,z+3.5]);
      }
    }
    // Drive shaft, bearing and stepped pedestal under the exposed pinion.
    copy(steel,'drive_shaft',0,[18.5,12.25,9.25],[22,13.75,10.75]);
    copy(named('pier_0'),'gear_foot',0,[18,3,7],[23,5,13]);
    copy(steel,'gear_stand',0,[19,5,8],[21,11,12]);
    copy(named('pinion'),'bearing',0,[18.8,11,8.25],[21.4,15,11.75]);
    for (const x of [-2.35,1.6]) for (const z of [-4,3.5])
      copy(steel,'flue_tie_'+x+'_'+z,0,[x,38,z],[x+.75,44,z+.5]);
  } else {
    const rail = named('rail_n_post0');
    // Widen the ladder and leave a ten-unit passage for a 9.6-unit player.
    for (const e of model.elements) {
      if (/^ladder_rail_[ab]/.test(e.name)) {
        const dz = e.name.startsWith('ladder_rail_a') ? -1.5 : 1.5;
        for (const p of [e.from,e.to,e.origin]) p[2]+=dz;
        if (e.from[1]===56) e.to[1]=64;
      } else if (/^(ladder_rung_|extra_rung_)/.test(e.name)) {
        e.from[2]=20.5; e.to[2]=27.5;
      } else if (/^rail_w_a_/.test(e.name) && e.to[2]===20) {
        e.to[2]=19; if(e.from[2]===19)e.from[2]=18;
      } else if (/^rail_w_b_/.test(e.name) && e.from[2]===28) {
        e.from[2]=29; if(e.to[2]===29)e.to[2]=30;
      }
    }
    for (const z of [20,27.5]) copy(rail,'grab_'+z,0,[6,63,z===20?19:z],[7.9,63.9,z===20?20.5:29]);
    for (const z of [18,29]) copy(rail,'gate_post_'+z,0,[7.1,58,z+.1],[8.5,59,z+.9]);
    for (const x of [15,32]) for (const z of [12,35]) {
      for (const y of [30.5,40.5,50.5])
        copy(named('shaft_band_1_n_s1'),'rib_'+x+'_'+z+'_'+y,0,[x,y,z],[x+1,y===50.5?57:y+9,z+1]);
      for (const y of [30,40,50]) copy(rail,'cleat_'+x+'_'+z+'_'+y,0,
        [x-.5,y-.75,z-.25],[x+1.5,y+.75,z+1.25]);
      for (let i=0;i<3;i++) {
        const end=z===12?11-i:37+i;
        copy(rail,'knee_'+x+'_'+z+'_'+i,0,[x,54+i,z===12?end:35],[x+1,55+i,z===12?13:end]);
      }
    }
  }
  model.name = kind + '_furnace_large';
  if (new Set(model.elements.map(e=>e.uuid)).size !== model.elements.length) throw Error('Duplicate part ID');
  return model;
};
