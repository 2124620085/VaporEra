const fs = require('fs');
const path = require('path');

/*
 * Converts the reviewed Blockbench P4 model into Java block models and palette
 * textures. The frame and vessel are baked as "additional" models and drawn by
 * BessemerConverterRenderer at the controller block, so their elements may span
 * the whole 48x48x48 machine canvas instead of a single 16x16x16 block.
 *
 * Run from the project root: node tools/generate_bessemer_p4_model.js
 */

const root = path.resolve(__dirname, '..');
const sourceDir = path.join(root, 'references', 'models', 'bessemer_p4_review_v1');
const resources = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora');
const faceNames = ['north', 'south', 'east', 'west', 'up', 'down'];

function readJson(file) {
  return JSON.parse(fs.readFileSync(file, 'utf8'));
}

function writeJson(file, value) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, `${JSON.stringify(value, null, 2)}\n`);
}

function convert(part, expectedElements) {
  const source = path.join(sourceDir, `bessemer_p4_${part}.bbmodel`);
  const model = readJson(source);
  const texture = model.textures?.[0];
  if (!model.elements || model.elements.length !== expectedElements) {
    throw new Error(`${part}: expected ${expectedElements} elements, got ${model.elements?.length}`);
  }
  if (!texture?.source?.startsWith('data:image/png;base64,')) {
    throw new Error(`${part}: missing embedded PNG texture`);
  }

  const textureName = `bessemer_${part}_palette`;
  const texturePath = path.join(resources, 'textures', 'block', `${textureName}.png`);
  fs.mkdirSync(path.dirname(texturePath), { recursive: true });
  fs.writeFileSync(texturePath, Buffer.from(texture.source.split(',')[1], 'base64'));

  const elements = model.elements.map((element) => {
    if (element.rotation && element.rotation.some((value) => value !== 0)) {
      throw new Error(`${part}/${element.name}: rotated elements must be baked before conversion`);
    }
    const faces = {};
    for (const faceName of faceNames) {
      const face = element.faces?.[faceName];
      if (!face) {
        continue;
      }
      if (!Array.isArray(face.uv) || face.uv.length !== 4) {
        throw new Error(`${part}/${element.name}/${faceName}: missing UVs`);
      }
      faces[faceName] = {
        uv: face.uv.map((value) => Math.round((value / 8) * 1000) / 1000),
        texture: '#palette',
        // The BER applies its own face-direction shade; avoid double shading.
        shade: false,
      };
    }
    // Vanilla block elements are limited to -16..32. Author the machine at
    // half scale in the JSON (fits comfortably) and let the BER scale it back
    // up by 2 when drawing.
    return {
      from: element.from.map((value) => value / 2),
      to: element.to.map((value) => value / 2),
      faces,
    };
  });

  const modelJson = {
    parent: 'minecraft:block/block',
    ambientocclusion: false,
    textures: {
      particle: `vaporeora:block/${textureName}`,
      palette: `vaporeora:block/${textureName}`,
    },
    elements,
  };
  writeJson(path.join(resources, 'models', 'block', `bessemer_${part}.json`), modelJson);
  if (part === 'vessel') {
    const relativeToCenter = (coords) => coords.map((value) => value * 2 - 16);
    const placedElements = elements.map((element) => ({
      ...element,
      from: relativeToCenter(element.from),
      to: relativeToCenter(element.to),
    }));
    if (placedElements.some(({from, to}) => [...from, ...to].some((value) => value < -16 || value > 32))) {
      throw new Error('Centered vessel exceeds vanilla block model bounds');
    }
    writeJson(path.join(resources, 'models', 'block', 'bessemer_converter_vessel.json'), {
      ...modelJson,
      elements: placedElements,
    });
  }
  return { part, elements: elements.length, texture: texturePath };
}

const results = [convert('frame', 62), convert('vessel', 50)];
console.log(JSON.stringify(results, null, 2));
