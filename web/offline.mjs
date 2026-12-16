import fs from "node:fs";
import { createHash } from "node:crypto";
fs.writeFileSync("dist/.nojekyll", "");
const files = fs
  .readdirSync("dist", { recursive: true })
  .filter(
    (f) =>
      fs.statSync("dist/" + f).isFile() && f !== "sw.js" && f !== ".nojekyll",
  )
  .map((f) => "./" + f.replaceAll("\\", "/"));
const hash = createHash("sha256");
for (const f of files.sort())
  hash.update(f).update(fs.readFileSync("dist/" + f));
fs.writeFileSync(
  "dist/sw.js",
  'const version="rpe11-' +
    hash.digest("hex").slice(0, 16) +
    '",files=' +
    JSON.stringify(files) +
    ";\n" +
    fs.readFileSync("worker.js", "utf8"),
);
