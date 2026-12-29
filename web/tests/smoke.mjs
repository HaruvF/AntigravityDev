import { preview } from "vite";
import { initial, start, set } from "../src/core.js";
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
      await p.getByLabel("Workout Calendar").waitFor();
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
      await tap("Empty workout");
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
      await visible("Best: 100 kg × 5");
      await tap("Edit lifts");
      await tap("Lift goals");
      await p.getByLabel("Goal 1", { exact: true }).fill("140");
      await tap("Save goals");
      await visible("71%");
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
      const panels = new Set();
      for (const color of ["White", "Cyan", "Pink", "Yellow", "Purple"]) {
        await tap(color);
        panels.add(
          await p
            .locator(".box")
            .first()
            .evaluate((el) => getComputedStyle(el).backgroundColor),
        );
      }
      assert.equal(panels.size, 5);
      await tap("Forge");
      await p.waitForTimeout(300);
      await p.reload();
      await p.locator(".shell[data-theme=Forge]").waitFor();
      if (process.env.TEMP)
        await p.screenshot({
          path: process.env.TEMP + "/forge-" + engine.name() + ".png",
        });
      await tap("Toggle Powerlifting");
      await tap("Routine options");
      await tap("Edit template & exercises");
      const exerciseNames = p.locator(".logger .ename");
      const first = await exerciseNames.first().textContent();
      const touch = engine === chromium ? await ctx.newCDPSession(p) : null;
      async function dragFirst(cancel = false) {
        const handle = exerciseNames.first();
        await handle.evaluate((el) => el.scrollIntoView({ block: "center" }));
        const b = await handle.boundingBox();
        const x = b.x + b.width / 2,
          y = b.y + b.height / 2;
        const dispatch = (type, points) =>
          touch.send("Input.dispatchTouchEvent", { type, touchPoints: points });
        if (touch) await dispatch("touchStart", [{ x, y }]);
        else {
          await p.mouse.move(x, y);
          await p.mouse.down();
        }
        await p.locator(".order-row.held").waitFor();
        assert.equal(
          await p.locator(".order-row").count(),
          await exerciseNames.count(),
        );
        if (touch) {
          await dispatch("touchMove", [{ x, y: y + 62 }]);
          await dispatch(cancel ? "touchCancel" : "touchEnd", []);
        } else {
          await p.mouse.move(x, y + 62, { steps: 5 });
          if (cancel) await p.keyboard.press("Escape");
          await p.mouse.up();
        }
        await p.locator(".order-board").waitFor({ state: "hidden" });
      }
      await dragFirst(true);
      assert.equal(await exerciseNames.first().textContent(), first);
      await dragFirst();
      assert.equal(await exerciseNames.nth(1).textContent(), first);
      await tap("Cancel edit");
      await tap("Empty workout");
      await tap("Launch");
      await tap("Add exercise");
      await p.getByRole("searchbox").fill("barbell squat");
      await p.locator(".exercise").first().click();
      await tap("Add to workout");
      await tap("Exercise options");
      await tap("Replace exercise (today only)");
      await p.getByRole("searchbox").fill("barbell bench press medium");
      await p.locator(".exercise").first().click();
      await p.locator(".sheet .primary").click();
      await tap("Exercise options");
      await tap("Replace exercise (today only)");
      const recommended = await p
        .locator(".exercise b")
        .evaluateAll((xs) => xs.slice(0, 7).map((x) => x.textContent));
      assert.ok(
        recommended.includes("Dumbbell Bench Press"),
        recommended.join(", "),
      );
      await p
        .getByText("Dumbbell Bench Press", { exact: true })
        .first()
        .click();
      await p.locator(".sheet .primary").click();
      await p.waitForTimeout(300);
      await p.reload();
      await visible("Dumbbell Bench Press");
      assert.equal(
        await p.getByLabel("Weight 1", { exact: true }).first().inputValue(),
        "0",
      );
      await tap("Exercise options");
      await tap("Replace exercise (today only)");
      await p.getByRole("searchbox").fill("leg curl");
      await p.locator(".exercise").first().click();
      await p.locator(".sheet .primary").click();
      assert.match(await exerciseNames.first().textContent(), /leg curl/i);
      for (const i of [1, 2, 3]) await tap("Complete set " + i);
      await tap("Expand exercise");
      await tap("Add exercise");
      await p.getByRole("searchbox").fill("barbell squat");
      await p.locator(".exercise").first().click();
      await tap("Add to workout");
      const legCurl = await exerciseNames.first().textContent();
      await dragFirst();
      assert.equal(await exerciseNames.nth(1).textContent(), legCurl);
      await p.getByLabel("Expand exercise").waitFor();
      assert.equal(
        await p.locator(".logger").first().locator(".setrow.labels").count(),
        1,
      );
      assert.equal(
        await p.locator(".logger").nth(1).locator(".setrow.labels").count(),
        0,
      );
      await p.waitForTimeout(300);
      await p.reload();
      await p.getByLabel("Expand exercise").waitFor();
      assert.equal(await exerciseNames.nth(1).textContent(), legCurl);
      await tap("Workout options");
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
      const badge = p.locator('.collectionGrid img[data-award="bench_100"]');
      await badge.scrollIntoViewIfNeeded();
      const artwork = await badge.evaluate(async img => {
        await img.decode();
        return [img.naturalWidth, img.src];
      });
      assert.equal(artwork[0], 512);
      await badge.click();
      const detailArt = p.locator(".sheet img").first();
      await detailArt.evaluate(img => img.decode());
      assert.equal(await detailArt.getAttribute("src").then(src => new URL(src, p.url()).href), artwork[1]);
      await tap("Close");
      // Restore a separate ongoing session. Exercise the actual picker, not just its ranking helper.
      const bench = "Barbell Bench Press - Medium Grip",
        dumbbell = "Dumbbell Bench Press";
      const exercise = (name, kg, reps) => ({
        name,
        notes: "3x5-8",
        sets: reps.map((r) => set(kg, r)),
      });
      const data = initial([]);
      data.history = [
        [8, 8, 8],
        [7, 6, 6],
        [6, 5, 5],
      ].map((reps, i) => {
        const when = Date.now() - (1 + 3 * i) * 86400000;
        const ex = [
          exercise(bench, 100, reps),
          exercise(dumbbell, 42.5, [8, 8, 8]),
        ];
        ex.forEach((x) =>
          x.sets.forEach((s) =>
            Object.assign(s, { done: true, targetReps: 5, rpe: 10 }),
          ),
        );
        return {
          id: String(i),
          name: "Push",
          start: when,
          end: when + 10000,
          ex,
        };
      });
      data.active = start({
        name: "Current",
        ex: [
          exercise("Barbell Squat", 140, [5]),
          exercise(bench, 100, [5, 5, 5]),
        ],
      });
      await tap("Open menu");
      await tap("Settings");
      const input = p.locator("input[type=file]");
      await input.evaluate((el) => (el.click = () => {}));
      await tap("Restore Android or web JSON");
      await input.setInputFiles({
        name: "session.json",
        mimeType: "application/json",
        buffer: Buffer.from(JSON.stringify(data)),
      });
      await exerciseNames.nth(1).filter({ hasText: bench }).waitFor();
      const slot = p.locator(".logger").nth(1);
      await slot.getByRole("button", { name: "Apply", exact: true }).click();
      assert.equal(
        await slot.getByLabel("Weight 1", { exact: true }).inputValue(),
        "102.5",
      );
      await slot.getByLabel("Complete set 1", { exact: true }).click();
      await slot.getByLabel("Exercise options").click();
      await tap("Replace exercise (today only)");
      await p.getByText(dumbbell, { exact: true }).first().click();
      await p.locator(".sheet .primary").click();
      await p.waitForTimeout(300);
      await p.reload();
      await exerciseNames.nth(2).filter({ hasText: dumbbell }).waitFor();
      assert.deepEqual(
        (await exerciseNames.allTextContents()).map((n) =>
          n.replace("⠿", "").trim(),
        ),
        ["Barbell Squat", bench, dumbbell],
      );
      const replaced = p.locator(".logger").nth(2);
      assert.equal(
        await replaced.getByLabel("Weight 1", { exact: true }).inputValue(),
        "42.5",
      );
      assert.equal(
        await replaced.getByLabel("Reps 1", { exact: true }).inputValue(),
        "8",
      );
      assert.equal(
        await replaced.getByText("RPE 10", { exact: true }).count(),
        0,
      );
      assert.deepEqual(errors, []);
      console.log(engine.name(), "passed");
    } finally {
      await browser.close();
    }
  }
} finally {
  server?.httpServer.close();
}
