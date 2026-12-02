/*
 * Generates the animated burning-window texture used by FireboxRenderer.
 *
 * Run from the project root:
 *   node tools/generate_firebox_window_texture.js
 *
 * Output:
 *   assets/vaporeora/textures/block/firebox_fire.png   (16x128, 8 frames)
 *
 * FireboxRenderer cycles the V coordinate manually; no .mcmeta is needed.
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const textureDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'block');

const WIDTH = 16;
const FRAME = 16;
const FRAMES = 8;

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

const CORE = [255, 209, 102];
const BRIGHT = [255, 140, 0];
const ORANGE = [255, 106, 0];
const EMBER = [194, 43, 0];

const pixels = new Uint8Array(WIDTH * FRAME * FRAMES * 4);

for (let frame = 0; frame < FRAMES; frame++) {
  const frameY = frame * FRAME;
  for (let x = 0; x < WIDTH; x++) {
    const wave = Math.abs(Math.sin((x + frame * 1.7) * 0.55));
    const flicker = Math.abs(Math.sin((x * 1.7 - frame * 1.1) * 0.9));
    const height = Math.min(15, 4 + Math.round(5 * wave + 3 * flicker));
    const top = 15 - height;

    for (let y = 15; y >= top; y--) {
      const depth = 15 - y;
      let color;
      if (depth < 2) color = CORE;
      else if (depth < 5) color = BRIGHT;
      else if (depth < 8) color = ORANGE;
      else color = EMBER;

      // Taper the flame tips: the highest pixel is less likely at the edges.
      if (y === top && x > 0 && x < WIDTH - 1) {
        const hash = (x * 37 + frame * 19) & 7;
        if (hash === 0) continue;
      }

      const index = ((frameY + y) * WIDTH + x) * 4;
      pixels[index] = color[0];
      pixels[index + 1] = color[1];
      pixels[index + 2] = color[2];
      pixels[index + 3] = 255;
    }
  }

  // A few floating embers above the main flame.
  for (let i = 0; i < 4; i++) {
    const x = (frame * 5 + i * 3) % WIDTH;
    const y = 1 + ((frame * 7 + i * 5) % 8);
    const index = ((frameY + y) * WIDTH + x) * 4;
    pixels[index] = CORE[0];
    pixels[index + 1] = CORE[1];
    pixels[index + 2] = CORE[2];
    pixels[index + 3] = 255;
  }
}

const file = path.join(textureDir, 'firebox_fire.png');
writePng(file, WIDTH, FRAME * FRAMES, pixels);
console.log(`Generated ${file} (${WIDTH}x${FRAME * FRAMES}, ${FRAMES} frames).`);
