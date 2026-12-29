import { mkdirSync, writeFileSync } from "node:fs";
import { preview } from "vite";
import { chromium } from "playwright";
import { initial, start, set } from "../src/core.js";
import assert from "node:assert/strict";
const dir = process.env.SHOTS || "../app/build/phase6";
mkdirSync(dir, { recursive: true });
const server = await preview({
  base: "/AntigravityDev/",
  preview: { port: 4194, host: "127.0.0.1", strictPort: true },
});
const browser = await chromium.launch();
try {
  for (const scene of [
    "Cyberpunk",
    "Pastel Pop",
    "Forge",
    "Abyssal Metal",
    "long",
    "no-pr",
    "superset",
    "timed",
  ]) {
    const p = await browser.newPage({
      viewport: { width: 390, height: 844 },
      serviceWorkers: "block",
    });
    p.setDefaultTimeout(5000);
    p.on("pageerror", (e) => console.error(e));
    const d = initial([]),
      now = Date.now();
    d.theme = scene[0].toUpperCase() === scene[0] ? scene : "Forge";
    d.sound = false;
    const names = [
      "Barbell Bench Press - Medium Grip",
      "Barbell Row",
      "Lat Pulldown",
      "Cable Crunch",
    ];
    if (scene === "long")
      names.push(
        ...Array.from(
          { length: 11 },
          (_, i) => "Extra long custom lift label with variant and grip " + i,
        ),
      );
    d.active = start({
      name:
        scene === "long"
          ? "Heavy upper body · a very long custom workout name with several variations"
          : "Heavy Upper",
      ex: names.map((name, i) => ({ name, sets: [set(100 - i * 5, 5)] })),
    });
    d.active.start = now - 3660000;
    if (scene !== "no-pr" && scene !== "timed")
      d.history = [
        {
          id: "prev",
          name: "Upper",
          start: now - 86400000,
          end: now - 86000000,
          ex: [{ name: names[0], sets: [{ ...set(95, 5), done: true }] }],
        },
      ];
    d.active.ex.forEach((x) => {
      x.sets[0].done = true;
      if (scene === "superset") x.link = "a";
      if (scene === "timed")
        Object.assign(x.sets[0], { duration: 60, r: 0, w: 0 });
    });
    await p.addInitScript((data) => {
      const r = indexedDB.open("rpe11-training", 1);
      r.onupgradeneeded = () =>
        r.result.createObjectStore("log").put({ data, revision: 1 }, "current");
    }, d);
    await p.goto("http://127.0.0.1:4194/AntigravityDev/");
    const tap = (name) =>
      p.getByRole("button", { name, exact: true }).first().click();
    await p.getByLabel("Open menu").first().waitFor();
    await p.context().setOffline(true);
    if (scene === "superset") {
      await tap("Expand exercise");
      await tap("Duplicate last");
      await tap("Set 2 details");
      await tap("Remove set");
      await tap("Undo deleted set");
      await p.getByLabel("Weight 2", { exact: true }).first().fill("1000");
      await tap("Complete set 2");
      await p.getByText("Keep & log").waitFor();
      await tap("Edit");
      await p.getByLabel("Weight 2", { exact: true }).first().fill("100");
      await tap("Complete set 2");
    }
    await tap("Finish");
    await tap("Save workout");
    while (await p.getByText("Continue", { exact: true }).isVisible())
      await tap("Continue");
    await tap("Share summary");
    const link = p.getByText("Download PNG", { exact: true });
    await link.waitFor();
    const bytes = Buffer.from(
      (await link.getAttribute("href")).split(",")[1],
      "base64",
    );
    assert.equal(bytes.readUInt32BE(16), 1080);
    assert.equal(bytes.readUInt32BE(20), 1350);
    writeFileSync(dir + "/" + scene + ".png", bytes);
    await p.screenshot({
      path: dir + "/" + scene + "-screen.png",
      fullPage: true,
    });
    if (scene === "long") {
      await tap("All pages");
      await tap("Next");
      await link.waitFor();
    }
    if (scene === "Forge") {
      await tap("Resume workout");
      await p.getByText("Finish", { exact: true }).waitFor();
      await p.waitForTimeout(350);
      await p.context().setOffline(false);
      await p.reload();
      await tap("Finish");
      await tap("Save workout");
      await p.getByText("Resume workout", { exact: true }).waitFor();
      await p.waitForTimeout(250);
      const state = await p.evaluate(
        () =>
          new Promise((ok) => {
            const r = indexedDB.open("rpe11-training", 1);
            r.onsuccess = () => {
              const q = r.result
                .transaction("log")
                .objectStore("log")
                .get("current");
              q.onsuccess = () => ok(q.result.data.history);
            };
          }),
      );
      assert.equal(state.length, 2);
      assert.equal(state[0].id, d.active.id);
    }
    await p.close();
    console.log(scene);
  }
} finally {
  await browser.close();
  server.httpServer.close();
}
