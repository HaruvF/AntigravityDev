import { preview } from "vite";
import { webkit, chromium } from "playwright";
import assert from "node:assert/strict";
import { zipSync, strToU8 } from "fflate";
const server = process.env.PUBLIC_URL
  ? null
  : await preview({
      base: "/AntigravityDev/",
      preview: { host: "127.0.0.1", port: 4173, strictPort: true },
    });
try {
  for (const engine of [webkit, chromium]) {
    const browser = await engine.launch();
    try {
      const ctx = await browser.newContext({
        viewport: { width: 390, height: 844 },
        isMobile: true,
        hasTouch: true,
      });
      const p = await ctx.newPage(),
        errors = [];
      p.setDefaultTimeout(6500);
      p.on("pageerror", (e) => {
        errors.push(e);
        console.error(e);
      });
      p.on("dialog", (d) => d.accept());
      const tap = (name) =>
        p.getByRole("button", { name, exact: true }).first().click();
      const visible = (s) => p.getByText(s, { exact: true }).first().waitFor();
      await p.goto(
        process.env.PUBLIC_URL || "http://127.0.0.1:4173/AntigravityDev/",
      );
      await visible("Tap to assign templates to dates");
      await p.evaluate(() => document.fonts.ready);
      if (process.env.TEMP)
        await p.screenshot({
          path: process.env.TEMP + "/rpe-" + engine.name() + ".png",
        });
      for (const w of [320, 390]) {
        await p.setViewportSize({ width: w, height: 844 });
        assert(
          await p.evaluate(
            () => document.documentElement.scrollWidth <= innerWidth,
          ),
        );
      }
      await tap("Workout");
      await tap("Launch");
      await tap("Add exercise");
      await p.getByRole("searchbox").fill("barbell bench press medium");
      await p.locator(".exercise").first().click();
      await p.locator(".sheet input[type=number]").fill("100");
      await tap("Add to workout");
      await tap("Complete set 1");
      await p.waitForTimeout(300);
      if (await p.evaluate(() => !!navigator.serviceWorker)) {
        await p.waitForFunction(
          () => !!navigator.serviceWorker.controller,
          null,
          { timeout: 90000 },
        );
        await ctx.setOffline(true);
        console.log(engine.name(), "offline");
      }
      await p.reload();
      await p.getByLabel("Undo set 1").waitFor();
      await tap("Skip");
      await tap("Hide suggestion");
      await tap("Complete set 2");
      await tap("Backoff");
      await tap("−25%");
      await tap("Fill backoffs · 75 kg");
      assert.equal(
        await p.getByRole("button", { name: "Backoff", exact: true }).count(),
        0,
      );
      assert.equal(await p.getByLabel("Weight 4").inputValue(), "75");
      await tap("Complete set 3");
      await tap("Complete set 4");
      await tap("Expand exercise");
      await p.getByLabel("Undo set 4").waitFor();
      await tap("Collapse exercise");
      await tap("Skip");
      await tap("Finish");
      await tap("Save workout");
      while (await p.getByText("Continue", { exact: true }).isVisible())
        await tap("Continue");
      await tap("Open menu");
      await tap("Profile");
      await visible("100 kg × 5");
      await tap("Open menu");
      await tap("Exercises");
      await p.getByRole("searchbox").fill("barbell bench press medium");
      await p.locator(".exercise").first().click();
      await p.waitForFunction(
        () => document.querySelector(".demo")?.naturalWidth > 0,
      );
      await visible("Form cues");
      await tap("Open menu");
      await tap("Body Overview");
      await p
        .locator("input[type=file]")
        .evaluate((el) => (el.click = () => {}));
      await tap("Import Apple Health ZIP or XML");
      await p.locator("input[type=file]").setInputFiles({
        name: "export.zip",
        mimeType: "application/zip",
        buffer: Buffer.from(
          zipSync({
            "apple_health_export/export.xml": strToU8(
              '<Record type="HKQuantityTypeIdentifierBodyMass" unit="kg" value="81" startDate="2026-01-01 11:00:00"/>',
            ),
          }),
        ),
      });
      await visible("81 kg");

      await tap("Open menu");
      await tap("Settings");
      await tap("Purple");
      assert.equal(
        await p
          .locator(".shell")
          .evaluate((el) =>
            getComputedStyle(el).getPropertyValue("--a").trim(),
          ),
        "#c391ff",
      );
      await tap("Forge");
      await p.waitForTimeout(300);
      await p.reload();
      await p.locator(".shell[data-theme=Forge]").waitFor();
      if (process.env.TEMP)
        await p.screenshot({
          path: process.env.TEMP + "/forge-" + engine.name() + ".png",
        });
      await tap("Toggle Powerlifting");
      await tap("Manage exercises");
      const exerciseNames = p.locator(".logger .ename");
      const first = await exerciseNames.first().textContent();
      await exerciseNames.first().dispatchEvent("pointerdown");
      await p.getByText("Move to position", { exact: true }).waitFor();
      await p.locator(".sheet .secondary").nth(1).click();
      assert.equal(await exerciseNames.nth(1).textContent(), first);
      await tap("Cancel edit");
      await tap("Workout");
      await tap("Launch");
      await tap("Add exercise");
      await p.getByRole("searchbox").fill("barbell squat");
      await p.locator(".exercise").first().click();
      await tap("Add to workout");
      await tap("Exercise options");
      await tap("Replace exercise (today only)");
      await p.getByRole("searchbox").fill("leg curl");
      await p.locator(".exercise").first().click();
      await p.locator(".sheet .primary").click();
      assert.match(await exerciseNames.first().textContent(), /leg curl/i);
      await tap("Discard workout");
      await tap("Open menu");
      await tap("Coach Chat");
      await p.getByPlaceholder("Ask Coach...").fill("heavy bench");
      await tap("Send");
      await visible("Heavy Bench Power Day");
      await tap("Open menu");
      await tap("History");
      await tap("Workout Log");
      await visible("Custom Session");
      await tap("Open menu");
      await tap("Achievements");
      await visible("100 kg Bench Club");
      assert.deepEqual(errors, []);
      console.log(engine.name(), "passed");
    } finally {
      await browser.close();
    }
  }
} finally {
  server?.httpServer.close();
}
