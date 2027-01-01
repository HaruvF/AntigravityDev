import { preview } from "vite";
import { chromium, webkit } from "playwright";
import assert from "node:assert/strict";
const root = process.env.BLOCK_FIXTURES;
if (!root)
  throw Error(
    "Set BLOCK_FIXTURES to the folder containing the three original program workbooks.",
  );
const server = await preview({
  base: "/AntigravityDev/",
  preview: { port: 4179, host: "127.0.0.1", strictPort: true },
});
try {
  for (const engine of [chromium, webkit]) {
    const browser = await engine.launch();
    try {
      for (const m of ["powerbuilding", "powerlifting", "bodybuilding"]) {
        const p = await browser.newPage();
        p.setDefaultTimeout(5000);
        p.on("pageerror", (e) => console.error(e.message));
        await p.goto("http://127.0.0.1:4179/AntigravityDev/");
        const tap = (name) =>
          p.getByRole("button", { name, exact: true }).click();
        await tap("Workout Calendar");
        await tap("Calendar options");
        await tap("Import training block");
        await p
          .locator("section.training input[type=file]")
          .setInputFiles(root + "/" + m + ".xlsx");
        await p
          .locator("section.training [role=alert], section.training form")
          .first()
          .waitFor();
        const text = await p.getByRole("dialog").innerText();
        console.log(engine.name(), m, text.slice(0, 120));
        assert.ok(text.toLowerCase().includes("review block"));
        await p.close();
      }
    } finally {
      await browser.close();
    }
  }
} finally {
  await server.close();
}
