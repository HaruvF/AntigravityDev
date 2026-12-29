import { preview } from "vite";
import { chromium } from "playwright";
import { initial, set, start } from "../src/core.js";
const srv = await preview({
    base: "/AntigravityDev/",
    preview: { host: "127.0.0.1", port: 4197, strictPort: true },
  }),
  b = await chromium.launch();
try {
  for (const n of [0, 250, 1250]) {
    const p = await b.newPage({
      viewport: { width: 390, height: 844 },
      serviceWorkers: "block",
    });
    p.on("pageerror", (e) => console.log("error", e.message));
    await p.addInitScript((n) => {
      const req = indexedDB.open("rpe11-training", 1);
      req.onupgradeneeded = () => {
        const store = req.result.createObjectStore("log");
      };
    }, n);
    const data = initial([]);
    data.sound = false;
    data.active = start({
      name: "Test",
      ex: [
        {
          name: "Barbell Bench Press - Medium Grip",
          sets: [set(100, 5), set(100, 5), set(100, 5)],
        },
      ],
    });
    await p.goto("http://127.0.0.1:4197/AntigravityDev/");
    await p.getByLabel("Workout Calendar").waitFor();
    await p.evaluate(
      ([n, data]) =>
        new Promise((ok) => {
          const r = indexedDB.open("rpe11-training", 1);
          r.onsuccess = () => {
            const tx = r.result.transaction("log", "readwrite");
            data.history = Array.from({ length: n }, (_, i) => {
              let t = Date.now() - (i + 1) * 1.4 * 86400000;
              return {
                id: "x" + i,
                name: "Day",
                start: t,
                end: t + 3600000,
                ex: [
                  "Barbell Bench Press - Medium Grip",
                  "Barbell Squat",
                  "Barbell Deadlift",
                  "Barbell Curl",
                  "Barbell Row",
                ].map((name, j) => ({
                  name,
                  sets: Array.from({ length: 4 }, (_, k) => ({
                    done: true,
                    t: 0,
                    w: 80 + (i % 6),
                    r: 6,
                    completedAt: t + (4 * j + k) * 120000,
                  })),
                })),
              };
            });
            tx.objectStore("log").put({ data, revision: 1 }, "current");
            tx.oncomplete = () => ok();
          };
        }),
      [n, data],
    );
    let result = [];
    for (let j = 0; j < 3; j++) {
      await p.reload();
      await p.getByLabel("Complete set 1", { exact: true }).first().waitFor();
      let times = await p.evaluate(async () => {
        const frame = () =>
          new Promise((r) =>
            requestAnimationFrame(() => requestAnimationFrame(r)),
          );
        await frame();
        const a = [performance.now()];
        for (let i = 0; i < 2; i++) {
          const btn = document.querySelector(
            '[aria-label="' + (i ? "Undo" : "Complete") + ' set 1"]',
          );
          const st = performance.now();
          btn.click();
          await frame();
          a.push(performance.now() - st);
          await new Promise((r) => setTimeout(r, 400));
        }
        return a.map(Math.round);
      });
      result.push(times);
    }
    console.log(n, JSON.stringify(result));
    await p.close();
  }
} finally {
  await b.close();
  srv.httpServer.close();
}
