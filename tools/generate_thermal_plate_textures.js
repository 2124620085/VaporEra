/*
 * Generates 16x16 item textures for the three thermal plates.
 * Run from the project root: node tools/generate_thermal_plate_textures.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const outDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'item');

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
    pixels.copy(raw, rowStart + 1, y * width * 4, (y + 1) * width * 4);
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

const W = 16;
const H = 16;

function makePlate(base, light, dark, rivet, stripe) {
  const pixels = Buffer.alloc(W * H * 4);
  const set = (x, y, color) => {
    const i = (y * W + x) * 4;
    pixels[i] = color[0];
    pixels[i + 1] = color[1];
    pixels[i + 2] = color[2];
    pixels[i + 3] = color[3];
  };
  const rect = (x, y, w, h, color) => {
    for (let yy = y; yy < y + h; yy++) {
      for (let xx = x; xx < x + w; xx++) {
        if (xx >= 0 && yy >= 0 && xx < W && yy < H) {
          set(xx, yy, color);
        }
      }
    }
  };

  // Plate body and border.
  rect(2, 2, 12, 12, base);
  rect(2, 2, 12, 1, light);
  rect(2, 13, 12, 1, dark);
  rect(2, 2, 1, 12, light);
  rect(13, 2, 1, 12, dark);

  // Center stripe.
  rect(7, 4, 2, 8, stripe);

  // Corner rivets.
  for (const [x, y] of [[4, 4], [11, 4], [4, 11], [11, 11]]) {
    rect(x, y, 1, 1, rivet);
  }

  // A few highlight/speckle pixels.
  set(5, 5, light);
  set(10, 10, light);
  set(9, 4, dark);
  set(4, 9, dark);

  return pixels;
}

const plates = {
  silver_thermal_plate: makePlate(
    [196, 202, 208, 255],
    [230, 236, 242, 255],
    [120, 126, 132, 255],
    [255, 255, 255, 255],
    [150, 158, 166, 255]
  ),
  copper_thermal_plate: makePlate(
    [190, 112, 54, 255],
    [226, 156, 92, 255],
    [112, 60, 24, 255],
    [244, 190, 120, 255],
    [150, 78, 34, 255]
  ),
  graphite_thermal_plate: makePlate(
    [52, 55, 60, 255],
    [86, 90, 96, 255],
    [22, 24, 27, 255],
    [170, 112, 62, 255],
    [120, 76, 42, 255]
  ),
};

for (const [name, pixels] of Object.entries(plates)) {
  const file = path.join(outDir, `${name}.png`);
  writePng(file, W, H, pixels);
  console.log(`Wrote ${file}`);
}
