/*
 * Crops an 8-bit RGBA, non-interlaced PNG.
 * Usage: node tools/crop_png.js <source.png> <output.png> <x> <y> <width> <height>
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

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

function readRgba(file) {
  const png = fs.readFileSync(file);
  const width = png.readUInt32BE(16);
  const height = png.readUInt32BE(20);
  if (png[24] !== 8 || png[25] !== 6 || png[28] !== 0) {
    throw new Error('Only 8-bit RGBA non-interlaced PNGs are supported.');
  }

  const idat = [];
  for (let p = 8; p < png.length;) {
    const length = png.readUInt32BE(p);
    const type = png.toString('ascii', p + 4, p + 8);
    if (type === 'IDAT') idat.push(png.subarray(p + 8, p + 8 + length));
    p += 12 + length;
  }
  const raw = zlib.inflateSync(Buffer.concat(idat));

  const stride = width * 4;
  const data = Buffer.alloc(width * height * 4);
  let offset = 0;
  let previous = Buffer.alloc(stride);

  for (let y = 0; y < height; y++) {
    const filter = raw[offset++];
    const row = raw.subarray(offset, offset + stride);
    offset += stride;
    const current = Buffer.alloc(stride);

    for (let x = 0; x < stride; x++) {
      const left = x >= 4 ? current[x - 4] : 0;
      const up = previous[x];
      const upLeft = x >= 4 ? previous[x - 4] : 0;
      let value = row[x];
      if (filter === 1) value = (value + left) & 0xFF;
      else if (filter === 2) value = (value + up) & 0xFF;
      else if (filter === 3) value = (value + ((left + up) >> 1)) & 0xFF;
      else if (filter === 4) {
        const pa = Math.abs(up - upLeft);
        const pb = Math.abs(left - upLeft);
        const pc = Math.abs(left + up - 2 * upLeft);
        const predictor = (pa <= pb && pa <= pc) ? left : (pb <= pc ? up : upLeft);
        value = (value + predictor) & 0xFF;
      }
      current[x] = value;
    }

    current.copy(data, y * stride);
    previous = current;
  }

  return { width, height, data };
}

function writeRgba(file, width, height, data) {
  const raw = Buffer.alloc((width * 4 + 1) * height);
  for (let y = 0; y < height; y++) {
    const rowStart = y * (width * 4 + 1);
    raw[rowStart] = 0;
    data.copy(raw, rowStart + 1, y * width * 4, (y + 1) * width * 4);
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

  fs.mkdirSync(path.dirname(path.resolve(file)), { recursive: true });
  fs.writeFileSync(file, png);
}

const [source, output, xs, ys, ws, hs] = process.argv.slice(2);
if (!source || !output) {
  console.error('Usage: node tools/crop_png.js <source.png> <output.png> <x> <y> <width> <height>');
  process.exit(1);
}

const x = Number(xs || 0);
const y = Number(ys || 0);
const { width, height, data } = readRgba(source);
const cropWidth = Number(ws || width);
const cropHeight = Number(hs || height);

const cropped = Buffer.alloc(cropWidth * cropHeight * 4);
for (let cy = 0; cy < cropHeight; cy++) {
  for (let cx = 0; cx < cropWidth; cx++) {
    const src = ((y + cy) * width + (x + cx)) * 4;
    const dst = (cy * cropWidth + cx) * 4;
    data.copy(cropped, dst, src, src + 4);
  }
}

writeRgba(output, cropWidth, cropHeight, cropped);
console.log(`Cropped ${cropWidth}x${cropHeight} -> ${output}`);
