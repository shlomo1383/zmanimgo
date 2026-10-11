import fs from "fs";
const path = "src/components/zmanim/ZmanimHeader.jsx";
let content = fs.readFileSync(path, "utf8");

const pattern = /<h1 className="font-display font-bold text-white" style=\{\{ fontSize: 19, letterSpacing: 0\.5 \}\} dir="ltr">Zmanim <span style=\{\{ opacity: 0\.6, fontWeight: 400 \}\}>-<\/span> <span dir="rtl" style=\{\{ unicodeBidi: "isolate" \}\}>זמנים<\/span><\/h1>/;

const replacement = `<h1 className="font-display font-bold text-white" style={{ fontSize: 19, letterSpacing: 0.5 }}>Zmanim</h1>`;

if (!pattern.test(content)) {
  console.error("Pattern not found - no changes made.");
  process.exit(1);
}

content = content.replace(pattern, replacement);
fs.writeFileSync(path, content, "utf8");
console.log("Header reverted.");
