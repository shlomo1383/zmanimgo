const { createCanvas } = require("canvas");
const fs = require("fs");
const path = require("path");

function drawIcon(size) {
  const canvas = createCanvas(size, size);
  const ctx = canvas.getContext("2d");
  const cx = size / 2, cy = size / 2;
  const R = size * 0.32;
  const rad = size * 0.22;

  ctx.fillStyle = "#1a3a6b";
  ctx.beginPath();
  ctx.moveTo(rad, 0);
  ctx.lineTo(size - rad, 0);
  ctx.quadraticCurveTo(size, 0, size, rad);
  ctx.lineTo(size, size - rad);
  ctx.quadraticCurveTo(size, size, size - rad, size);
  ctx.lineTo(rad, size);
  ctx.quadraticCurveTo(0, size, 0, size - rad);
  ctx.lineTo(0, rad);
  ctx.quadraticCurveTo(0, 0, rad, 0);
  ctx.closePath();
  ctx.fill();

  ctx.fillStyle = "#ffffff";
  ctx.beginPath();
  ctx.arc(cx, cy, R, 0, Math.PI * 2);
  ctx.fill();

  ctx.lineCap = "round";
  ctx.strokeStyle = "#1a3a6b";
  ctx.lineWidth = size * 0.05;
  for (let i = 0; i < 4; i++) {
    const angle = (i * Math.PI) / 2 - Math.PI / 2;
    ctx.beginPath();
    ctx.moveTo(cx + Math.cos(angle) * R * 0.76, cy + Math.sin(angle) * R * 0.76);
    ctx.lineTo(cx + Math.cos(angle) * R * 0.93, cy + Math.sin(angle) * R * 0.93);
    ctx.stroke();
  }

  ctx.strokeStyle = "#1a3a6b";
  ctx.lineWidth = size * 0.072;
  ctx.beginPath();
  ctx.moveTo(cx, cy);
  const hA = -Math.PI / 2 - Math.PI / 3;
  ctx.lineTo(cx + Math.cos(hA) * R * 0.52, cy + Math.sin(hA) * R * 0.52);
  ctx.stroke();

  ctx.strokeStyle = "#1AABF0";
  ctx.lineWidth = size * 0.048;
  ctx.beginPath();
  ctx.moveTo(cx, cy);
  const mA = -Math.PI / 2 + Math.PI / 6;
  ctx.lineTo(cx + Math.cos(mA) * R * 0.72, cy + Math.sin(mA) * R * 0.72);
  ctx.stroke();

  ctx.fillStyle = "#1AABF0";
  ctx.beginPath();
  ctx.arc(cx, cy, size * 0.04, 0, Math.PI * 2);
  ctx.fill();

  return canvas;
}

const base = "android/app/src/main/res";
const sizes = [
  { folder: "mipmap-mdpi",    size: 48  },
  { folder: "mipmap-hdpi",    size: 72  },
  { folder: "mipmap-xhdpi",   size: 96  },
  { folder: "mipmap-xxhdpi",  size: 144 },
  { folder: "mipmap-xxxhdpi", size: 192 },
];

for (const { folder, size } of sizes) {
  const canvas = drawIcon(size);
  const buf = canvas.toBuffer("image/png");
  const dir = path.join(base, folder);
  fs.writeFileSync(path.join(dir, "ic_launcher.png"), buf);
  fs.writeFileSync(path.join(dir, "ic_launcher_round.png"), buf);
  fs.writeFileSync(path.join(dir, "ic_launcher_foreground.png"), buf);
  console.log(`${folder} (${size}px) done`);
}
console.log("All icons generated!");

