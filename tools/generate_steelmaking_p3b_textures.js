/*
 * Generates 16x16 item textures for P3b steelmaking linings and additives.
 * Run from the project root: node tools/generate_steelmaking_p3b_textures.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const itemDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'item');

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

function writePng(file, pixels) {
  const W = 16, H = 16;
  const raw = Buffer.alloc((W * 4 + 1) * H);
  for (let y = 0; y < H; y++) {
    const rowStart = y * (W * 4 + 1);
    raw[rowStart] = 0;
    pixels.copy(raw, rowStart + 1, y * W * 4, (y + 1) * W * 4);
  }
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(W, 0);
  ihdr.writeUInt32BE(H, 4);
  ihdr[8] = 8; ihdr[9] = 6;
  const png = Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]),
    chunk('IHDR', ihdr),
    chunk('IDAT', zlib.deflateSync(raw)),
    chunk('IEND', Buffer.alloc(0)),
  ]);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, png);
  console.log('Wrote', file);
}

function canvas() {
  const pixels = Buffer.alloc(16 * 16 * 4);
  const set = (x, y, col) => {
    if (x < 0 || y < 0 || x >= 16 || y >= 16) return;
    const i = (y * 16 + x) * 4;
    pixels[i] = col[0]; pixels[i + 1] = col[1]; pixels[i + 2] = col[2];
    pixels[i + 3] = col[3] === undefined ? 255 : col[3];
  };
  const rect = (x, y, w, h, col) => {
    for (let yy = y; yy < y + h; yy++)
      for (let xx = x; xx < x + w; xx++) set(xx, yy, col);
  };
  return { pixels, set, rect };
}

function makeLining(name, dark, mid, light, accent) {
  const { pixels, set, rect } = canvas();
  // Curved refractory brick ring / tile icon
  rect(2, 3, 12, 10, dark);
  rect(3, 4, 10, 8, mid);
  rect(3, 4, 10, 2, light);
  rect(3, 4, 2, 8, light);
  // Brick mortar lines
  rect(3, 7, 10, 1, dark);
  set(7, 4, dark); set(7, 5, dark); set(7, 6, dark);
  set(5, 8, dark); set(5, 9, dark); set(5, 10, dark); set(5, 11, dark);
  set(10, 8, dark); set(10, 9, dark); set(10, 10, dark); set(10, 11, dark);
  // Center accent band
  rect(5, 6, 6, 3, accent);
  rect(6, 7, 4, 1, light);
  writePng(path.join(itemDir, name + '.png'), pixels);
}

function makePowder(name, dark, mid, light, spark) {
  const { pixels, set, rect } = canvas();
  const rows = [
    [9, 12, 3], [8, 13, 4], [7, 14, 6],
    [6, 14, 8], [6, 14, 9], [7, 13, 7],
  ];
  for (let r = 0; r < rows.length; r++) {
    const [x, w, h] = rows[r];
    const y = 10 + r;
    rect(x, y, w, Math.min(h, 2), r < 2 ? light : mid);
    rect(x, y + 1, w, 1, r < 2 ? mid : dark);
    set(x, y, dark);
    set(x + w - 1, y, dark);
  }
  rect(5, 15, 7, 1, dark);
  if (spark) {
    set(5, 5, spark); set(10, 4, spark); set(8, 7, light);
  }
  writePng(path.join(itemDir, name + '.png'), pixels);
}

function makeAlloyChunk(name, dark, mid, light, highlight) {
  const { pixels, set, rect } = canvas();
  rect(3, 5, 10, 7, dark);
  rect(4, 6, 8, 5, mid);
  rect(4, 6, 8, 2, light);
  rect(5, 4, 6, 2, light);
  rect(4, 11, 7, 2, dark);
  set(5, 6, highlight); set(6, 6, highlight); set(5, 7, highlight);
  set(9, 8, dark); set(10, 9, dark);
  set(7, 9, highlight);
  writePng(path.join(itemDir, name + '.png'), pixels);
}

makeLining('acid_converter_lining', [92, 64, 42], [156, 112, 74], [204, 158, 112], [224, 198, 150]);
makeLining('basic_converter_lining', [68, 76, 82], [134, 146, 154], [188, 198, 204], [164, 214, 178]);
makeLining('magnesia_carbon_lining', [26, 28, 32], [58, 62, 70], [104, 110, 120], [186, 138, 78]);

makePowder('converter_flux', [78, 84, 72], [154, 166, 138], [214, 224, 196], [240, 248, 220]);
makePowder('industrial_dephosphorizer', [62, 84, 104], [116, 162, 198], [186, 226, 248], [230, 248, 255]);
makePowder('converter_desulfurizer', [106, 88, 34], [192, 164, 64], [238, 216, 120], [255, 244, 180]);

makeAlloyChunk('ferrosilicon', [48, 56, 66], [96, 112, 128], [154, 176, 196], [220, 236, 248]);
makeAlloyChunk('ferromanganese', [66, 52, 68], [124, 98, 128], [176, 148, 182], [232, 212, 238]);
