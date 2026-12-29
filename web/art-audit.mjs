import { chromium } from "playwright";
import fs from "node:fs";
import { createHash } from "node:crypto";
import { fileURLToPath } from "node:url";
const root = fileURLToPath(new URL("../", import.meta.url)),
  dir = root + "app/src/main/assets/achievements/";
const entries = JSON.parse(fs.readFileSync(root + "ACHIEVEMENT_CATALOG.json"));
const themes = ["cyberpunk", "pastel-pop", "forge", "abyssal-metal"];
const expected = new Set(),
  errors = [],
  missing = [],
  hashes = new Map(),
  manifest = {};
const browser = await chromium.launch();
try {
  const p = await browser.newPage();
  for (const { id } of entries) {
    if (manifest[id]) errors.push("Duplicate assignment " + id);
    manifest[id] = {};
    for (const theme of themes) {
      const path = theme + "/" + id + ".png";
      expected.add(path);
      const exists = fs.existsSync(dir + path);
      manifest[id][theme] = { path, available: exists };
      if (!exists) {
        missing.push(path);
        continue;
      }
      const data = fs.readFileSync(dir + path);
      const hash = createHash("sha256").update(data).digest("hex");
      if (hashes.has(hash))
        errors.push("Duplicate artwork " + path + " and " + hashes.get(hash));
      hashes.set(hash, path);
      if (data.length < 8 || data.readUInt32BE(0) !== 0x89504e47)
        errors.push("Bad PNG " + path);
      const issue = await p.evaluate(
        async (src) => {
          const img = new Image();
          img.src = src;
          try {
            await img.decode();
          } catch {
            return "Invalid image";
          }
          if (img.width !== img.height) return "Not square";
          const c = document.createElement("canvas");
          const size = img.width;
          c.width = c.height = size;
          const g = c.getContext("2d");
          g.drawImage(img, 0, 0);
          const rgba = g.getImageData(0, 0, size, size).data;
          let visible = 0;
          for (let pixel = 0; pixel < size * size; pixel++) {
            const alpha = rgba[pixel * 4 + 3];
            if (!alpha) continue;
            const x = pixel % size;
            if (pixel < size || pixel >= size * (size - 1) || x === 0 || x === size - 1)
              return "Artwork touches the canvas edge";
            if (alpha > 100) visible++;
          }
          if (visible < size * size * 0.01) return "Empty artwork";
        },
        "data:image/png;base64," + data.toString("base64"),
      );
      if (issue) errors.push(issue + " " + path);
    }
  }
} finally {
  await browser.close();
}
for (const f of fs.readdirSync(dir, { recursive: true }))
  if (fs.statSync(dir + f).isFile() && !expected.has(f))
    errors.push("Unused file or incorrect filename " + f);
const output = JSON.stringify(manifest, null, 2) + "\n";
const file = root + "ACHIEVEMENT_ASSETS.json";
const summary =
  expected.size -
  missing.length +
  " of " +
  expected.size +
  " dedicated PNGs present. " +
  missing.length +
  " missing.";
const report =
  "# Achievement artwork\n\n" +
  summary +
  "\n\nUse app/src/main/assets/achievements/{theme}/{stable_id}.png. Supply transparent square lossless PNGs at 512 × 512, optically centered with 5–8% clear edges. Keep text and labels outside the art. Existing 350 × 350 originals are retained. Refresh with node web/art-audit.mjs --write from the repository root. The default check permits documented gaps. Use --strict for complete coverage.\n\n## Coverage by theme\n\n" +
  themes.map(theme => {
    const count = entries.filter(({ id }) => manifest[id][theme].available).length;
    return `- ${theme} — ${count}/${entries.length}`;
  }).join("\n") +
  "\n\n## Missing variants\n\n" +
  (missing.length ? missing.map((x) => "- " + x).join("\n") : "None.") +
  "\n";
if (process.argv.includes("--write") && !errors.length) {
  fs.writeFileSync(file, output);
  fs.writeFileSync(root + "ARTWORK_COVERAGE.md", report);
} else if (!fs.existsSync(file) || fs.readFileSync(file, "utf8") !== output)
  errors.push("Stale or invalid asset assignments");
console.log(summary);
if (errors.length || (process.argv.includes("--strict") && missing.length)) {
  console.error(errors);
  process.exitCode = 1;
}
