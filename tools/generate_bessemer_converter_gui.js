/*
 * Generates the P3b Bessemer converter GUI background (256x220).
 * Run from the project root: node tools/generate_bessemer_converter_gui.js
 *
 * The screen draws the Fe-C diagram, tanks, progress bar, lining durability
 * bar, slot badges and buttons in code; this texture provides the steel panel,
 * recesses and slot frames.
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = path.resolve(__dirname, '..');
const outFile = path.join(root, 'src', 'main', 'resources', 'assets', 'vaporeora', 'textures', 'gui', 'bessemer_converter.png');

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

const W = 300;
const H = 220;
const BLOW_X = 149;
const TAP_X = 199;
const BUTTON_Y = 108;
const CARB_BTN_X = 221;
const CARB_BTN_Y = 172;
const c = { width: W, height: H, pixels: Buffer.alloc(W * H * 4) };

function setPixel(x, y, color) {
  if (x < 0 || y < 0 || x >= c.width || y >= c.height) return;
  const i = (y * c.width + x) * 4;
  c.pixels[i] = color[0];
  c.pixels[i + 1] = color[1];
  c.pixels[i + 2] = color[2];
  c.pixels[i + 3] = color[3] === undefined ? 255 : color[3];
}

function rect(x, y, w, h, color) {
  for (let yy = y; yy < y + h; yy++) {
    for (let xx = x; xx < x + w; xx++) {
      setPixel(xx, yy, color);
    }
  }
}

function noise(x, y, w, h, base, dark, light, seed) {
  for (let yy = y; yy < y + h; yy++) {
    for (let xx = x; xx < x + w; xx++) {
      const n = (xx * 7 + yy * 13 + seed) % 29;
      setPixel(xx, yy, n === 0 ? dark : n === 5 ? light : base);
    }
  }
}

const STEEL = [58, 61, 64, 255];
const STEEL_DARK = [42, 45, 48, 255];
const STEEL_LIGHT = [76, 80, 84, 255];
const HEADER = [66, 61, 54, 255];
const HEADER_DARK = [50, 46, 40, 255];
const HEADER_LIGHT = [84, 78, 68, 255];
const DARK = [24, 22, 20, 255];
const INNER = [92, 86, 76, 255];
const RECESS = [34, 30, 27, 255];
const PANEL = [40, 37, 34, 255];
const PANEL_LIGHT = [52, 48, 44, 255];
const COPPER = [176, 122, 58, 255];
const COPPER_LIGHT = [224, 176, 104, 255];

function slotFrame(x, y) {
  rect(x - 1, y - 1, 18, 18, DARK);
  rect(x, y, 16, 16, RECESS);
  rect(x, y, 16, 1, [48, 43, 38, 255]);
  rect(x, y, 1, 16, [48, 43, 38, 255]);
  setPixel(x + 15, y + 15, [58, 52, 46, 255]);
}

function recess(x, y, w, h) {
  rect(x - 1, y - 1, w + 2, h + 2, DARK);
  rect(x, y, w, h, RECESS);
  rect(x, y, w, 1, [48, 43, 38, 255]);
  rect(x, y, 1, h, [48, 43, 38, 255]);
}

// Panel.
noise(0, 0, W, H, STEEL, STEEL_DARK, STEEL_LIGHT, 0);
rect(0, 0, W, 1, DARK);
rect(0, H - 1, W, 1, DARK);
rect(0, 0, 1, H, DARK);
rect(W - 1, 0, 1, H, DARK);
rect(1, 1, W - 2, 1, INNER);
rect(1, H - 2, W - 2, 1, INNER);
rect(1, 1, 1, H - 2, INNER);
rect(W - 2, 1, 1, H - 2, INNER);

// Header.
noise(2, 2, W - 4, 12, HEADER, HEADER_DARK, HEADER_LIGHT, 3);
rect(2, 13, W - 4, 1, COPPER);
rect(2, 14, W - 4, 1, DARK);
setPixel(4, 4, COPPER_LIGHT);
setPixel(5, 5, [120, 80, 36, 255]);
setPixel(W - 6, 4, COPPER_LIGHT);
setPixel(W - 5, 5, [120, 80, 36, 255]);

// Left diagram panel.
recess(6, 16, 136, 114);
noise(7, 17, 134, 112, PANEL, [34, 31, 28, 255], PANEL_LIGHT, 11);
rect(6, 16, 136, 1, COPPER);
rect(6, 129, 136, 1, DARK);

// Right statistics panel.
recess(146, 16, 104, 114);
noise(147, 17, 102, 112, PANEL, [34, 31, 28, 255], PANEL_LIGHT, 17);
rect(146, 16, 104, 1, COPPER);
rect(146, 129, 104, 1, DARK);
rect(144, 17, 1, 112, DARK);

// Top 5 slots: P, S, Si, Mn, Slag.
for (const sx of [150, 168, 186, 204, 222]) {
  slotFrame(sx, 20);
}

// Input / output tank recesses.
recess(148, 42, 10, 50);
recess(240, 42, 10, 50);

// Blow progress recess.
recess(162, 101, 70, 4);

// Button recesses (the screen paints the buttons over these).
rect(BLOW_X - 1, BUTTON_Y - 1, 50, 16, DARK);
rect(BLOW_X, BUTTON_Y, 48, 14, [46, 42, 37, 255]);
rect(TAP_X - 1, BUTTON_Y - 1, 50, 16, DARK);
rect(TAP_X, BUTTON_Y, 48, 14, [46, 42, 37, 255]);

// Bottom-left lining sub-panel.
recess(6, 133, 35, 84);
noise(7, 134, 33, 82, PANEL, [34, 31, 28, 255], PANEL_LIGHT, 23);
rect(6, 133, 35, 1, COPPER);
slotFrame(15, 148);
recess(10, 170, 26, 4);

// Player inventory panel.
rect(43, 132, 172, 87, DARK);
rect(44, 133, 170, 85, [48, 44, 40, 255]);
for (let row = 0; row < 3; row++) {
  for (let col = 0; col < 9; col++) {
    slotFrame(47 + col * 18, 144 + row * 18);
  }
}
for (let col = 0; col < 9; col++) {
  slotFrame(47 + col * 18, 202);
}

// Bottom-right carburizer sub-panel.
recess(217, 133, 33, 84);
noise(218, 134, 31, 82, PANEL, [34, 31, 28, 255], PANEL_LIGHT, 29);
rect(217, 133, 33, 1, COPPER);
slotFrame(226, 148);
rect(CARB_BTN_X - 1, CARB_BTN_Y - 1, 28, 16, DARK);
rect(CARB_BTN_X, CARB_BTN_Y, 26, 14, [46, 42, 37, 255]);

// P5/P5b right-hand alloy sub-panel: a mode cycle button, three ingot slots,
// an alloy button and room for up to four ratio bars drawn by the screen.
recess(252, 16, 44, 201);
noise(253, 17, 42, 199, PANEL, [34, 31, 28, 255], PANEL_LIGHT, 31);
rect(252, 16, 44, 1, COPPER);
rect(253, 17, 42, 14, DARK);
rect(254, 18, 40, 12, [46, 42, 37, 255]);
slotFrame(256, 34);
slotFrame(276, 34);
slotFrame(256, 54);
rect(255, 77, 38, 16, DARK);
rect(256, 78, 36, 14, [46, 42, 37, 255]);

writePng(outFile, c.width, c.height, c.pixels);
console.log('Wrote', outFile);
