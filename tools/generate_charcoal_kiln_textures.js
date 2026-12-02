/*
 * Generates the 16x16 front textures for the charcoal kiln core.
 * Run from the project root: node tools/generate_charcoal_kiln_textures.js
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const outDir = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'block');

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

const SIZE = 16;
const pixels = Buffer.alloc(SIZE * SIZE * 4);

const MORTAR = [64, 43, 34, 255];
const BRICK = [124, 72, 50, 255];
const BRICK_DARK = [98, 55, 38, 255];
const BRICK_LIGHT = [148, 90, 62, 255];
const SOOT = [32, 27, 24, 255];
const ARCH = [72, 61, 52, 255];
const DOOR = [16, 13, 12, 255];
const COPPER = [176, 122, 58, 255];
const COPPER_LIGHT = [216, 168, 96, 255];
const COPPER_DARK = [120, 80, 36, 255];

function setPixel(x, y, color) {
  if (x < 0 || y < 0 || x >= SIZE || y >= SIZE) return;
  const i = (y * SIZE + x) * 4;
  pixels[i] = color[0];
  pixels[i + 1] = color[1];
  pixels[i + 2] = color[2];
  pixels[i + 3] = color[3] === undefined ? 255 : color[3];
}

function rect(x, y, w, h, color) {
  for (let yy = y; yy < y + h; yy++) {
    for (let xx = x; xx < x + w; xx++) {
      setPixel(xx, yy, color);
    }
  }
}

function brickBackground() {
  rect(0, 0, SIZE, SIZE, MORTAR);
  // Four 3px brick rows with 1px mortar between them.
  const rows = [0, 4, 8, 12];
  rows.forEach((y, row) => {
    const offset = row % 2 === 0 ? 0 : 4;
    for (let x = -8; x < SIZE + 8; x += 8) {
      const bx = x + offset;
      rect(bx, y, 7, 3, BRICK);
      rect(bx, y, 7, 1, BRICK_LIGHT);
      rect(bx, y + 2, 7, 1, BRICK_DARK);
    }
  });
}

function drawDoor(lit) {
  // Stepped arch: wide at the bottom, narrowing at the top. Each row gets a
  // 1px stone rim, a 1px soot line, then the dark opening.
  const rows = [
    { y: 4, left: 7, right: 8 },
    { y: 5, left: 6, right: 9 },
  ];
  for (let y = 6; y < SIZE; y++) {
    rows.push({ y, left: 5, right: 10 });
  }

  for (const row of rows) {
    rect(row.left - 2, row.y, row.right - row.left + 5, 1, ARCH);
    rect(row.left - 1, row.y, row.right - row.left + 3, 1, SOOT);
    rect(row.left, row.y, row.right - row.left + 1, 1, DOOR);
  }

  if (!lit) {
    // A cold, dark opening with a faint inner edge.
    rect(6, 13, 4, 2, [24, 20, 18, 255]);
    return;
  }

  // Burning door: ember gradient from the bottom.
  const ember = [
    [120, 38, 12, 255],
    [190, 62, 16, 255],
    [232, 112, 28, 255],
    [255, 176, 56, 255],
  ];
  rect(5, 11, 6, 5, ember[1]);
  rect(5, 13, 6, 3, ember[2]);
  rect(5, 15, 6, 1, ember[3]);
  setPixel(7, 14, ember[3]);
  setPixel(9, 13, ember[3]);
  setPixel(6, 11, ember[0]);
  setPixel(10, 11, ember[0]);
  setPixel(6, 5, ember[0]);
  setPixel(9, 5, ember[0]);
}

function drawCopperBand() {
  rect(0, 1, SIZE, 1, COPPER);
  rect(0, 0, SIZE, 1, COPPER_LIGHT);
  setPixel(2, 1, COPPER_DARK);
  setPixel(8, 1, COPPER_DARK);
  setPixel(13, 1, COPPER_DARK);
}

function generate(fullFrontFile, lit, doorFile) {
  // Full front texture: only the unlit version is used, by the item icon.
  if (fullFrontFile) {
    pixels.fill(0);
    brickBackground();
    drawCopperBand();
    drawDoor(lit);
    writePng(fullFrontFile, SIZE, SIZE, pixels);
    console.log('Generated ' + fullFrontFile);
  }

  // Door overlay: transparent background, placed on top of the core's brick
  // base model so the core can follow vanilla bricks or TFC fire bricks.
  pixels.fill(0);
  drawCopperBand();
  drawDoor(lit);
  writePng(doorFile, SIZE, SIZE, pixels);
  console.log('Generated ' + doorFile);
}

generate(path.join(outDir, 'charcoal_kiln_front.png'), false,
  path.join(outDir, 'charcoal_kiln_door.png'));
generate(null, true, path.join(outDir, 'charcoal_kiln_door_lit.png'));
