import { preview } from "vite";
import { webkit, chromium } from "playwright";
import assert from "node:assert/strict";
import { mkdirSync } from "node:fs";
const server = await preview({
  base: "/AntigravityDev/",
  preview: { port: 4178, host: "127.0.0.1", strictPort: true },
});
try {
  for (const engine of [chromium, webkit]) {
    const browser = await engine.launch();
    const p = await browser.newPage({
      viewport: { width: 390, height: 844 },
      isMobile: true,
      hasTouch: true,
    });
    p.setDefaultTimeout(5200);
    const errors = [];
    p.on("pageerror", (e) => {
      errors.push(e);
      console.error(e.message);
    });
    p.on("dialog", (d) => d.accept());
    const tap = (name) =>
      p
        .getByRole("button", { name, exact: typeof name === "string" })
        .first()
        .click();
    const shot = async (n) => {
      if (process.env.TEMP) {
        mkdirSync(process.env.TEMP, { recursive: true });
        await p.screenshot({
          path: process.env.TEMP + "/" + engine.name() + "-" + n + ".png",
        });
      }
      assert(
        await p.evaluate(
          () => document.documentElement.scrollWidth <= innerWidth,
        ),
      );
    };
    try {
      await p.goto("http://127.0.0.1:4178/AntigravityDev/");
      await tap(/Workout Library/);
      await tap("Bodybuilding");
      await shot("library");
      await p.locator("section.training button.bare").first().click();
      await tap("Save to folder / schedule");
      await tap("Save to folder");
      await tap("Workout Calendar");
      await tap("Create Block");
      await p
        .getByRole("dialog")
        .getByRole("button", { name: /Powerbuilding/ })
        .click();
      for (const key of ["squat", "bench", "deadlift"])
        await p
          .getByLabel(new RegExp(key + " max", "i"))
          .fill(key === "squat" ? "140" : key === "bench" ? "100" : "160");
      await shot("setup");
      await tap("Review block");
      await shot("review");
      await tap("Schedule entire block");
      await shot("calendar");
      await tap("Schedule options");
      await p
        .locator("details.prescription")
        .first()
        .locator("summary")
        .click();
      await shot("preview");
      assert.match(
        await p.locator("details.prescription").first().innerText(),
        /107.5 kg/,
      );
      await p.waitForFunction(() => navigator.serviceWorker.controller, null, {
        timeout: 45000,
      });
      await p.context().setOffline(true);
      await p.reload();
      await tap("Schedule options");
      await p
        .getByRole("dialog")
        .getByRole("button", { name: "Start workout" })
        .click();
      await p.locator(".logger").first().waitFor();
      const times = await p
        .locator(".logger")
        .first()
        .locator(".setTime")
        .allTextContents();
      assert.equal(times[0].trim(), "01:30");
      assert.ok(times.some((v) => v.includes("05:00")));
      await p.locator(".setTime").first().click();
      await tap("+15s");
      await tap("Save");
      await shot("logger");
      await p.waitForTimeout(300);
      await p.reload();
      await p.locator(".setTime").first().waitFor();
      assert.match(await p.locator(".setTime").first().textContent(), /01:45/);
      assert.deepEqual(errors, []);
      console.log(
        engine.name(),
        "offline block preview, logger, recovery and library passed",
      );
    } catch (e) {
      console.error((await p.locator("body").innerText()).slice(-900));
      throw e;
    } finally {
      await browser.close();
    }
  }
} finally {
  await server.close();
}
