import { mkdirSync, readFileSync } from "node:fs";
import { preview } from "vite";
import { chromium } from "playwright";
import { initial, start, set, day, trophies } from "../src/core.js";
import assert from "node:assert/strict";
const directory = process.env.SHOTS || "../app/build/phase3/after";
mkdirSync(directory, { recursive: true });
const server = await preview({
  base: "/AntigravityDev/",
  preview: { port: 4193, host: "127.0.0.1", strictPort: true },
});
const browser = await chromium.launch();
try {
  for (const scene of [
    "abyss",
    "achievements",
    "achievements-light",
    "achievements-abyss",
    "achievements-cyber",
    "heatmap",
    "detail",
    "comparison",
    "rotation",
    "calendar",
    "rest",
    "profile",
    "no-goals",
    "scheduled",
    "unscheduled",
    "folder",
    "active",
    "timer",
    "collapsed",
    "alternate",
    "light",
    "small",
    "desktop",
    "large-font",
  ]) {
    const p = await browser.newPage({
      viewport: {
        width: scene === "small" ? 320 : scene === "desktop" ? 1200 : 390,
        height: 844,
      },
      serviceWorkers: "block",
    });
    const errors = [];
    p.on("pageerror", (e) => errors.push(e.message));
    const now = Date.now(),
      names = [
        "Barbell Bench Press - Medium Grip",
        "Barbell Squat",
        "Barbell Deadlift",
      ];
    const ex = (name, w) => ({
      name,
      sets: [
        set(40, 8, 1),
        set(60, 8, 1),
        set(Math.max(0, w - 30), 5),
        set(w, 3),
        set(w - 20, 3, 4),
        set(Math.max(0, w - 30), 5),
      ],
    });
    const plans = ["Heavy Back", "Heavy Legs", "Heavy Push"].map((name, i) => ({
      name,
      id: "" + i,
      folder: "Heavy",
      ex: [
        ex(names[1], 140),
        ex("Hack Squat", 100),
        ex("Dumbbell Romanian Deadlift", 40),
        ex("Back Extensions", 20),
      ],
    }));
    const d = initial(plans);
    d.theme =
      scene === "light"
        ? "Pastel Pop"
        : scene === "alternate"
          ? "Cyberpunk"
          : "Forge";
    if (scene === "abyss") d.theme = "Abyssal Metal";
    d.name = "Demo Athlete";
    d.titleId = "cnt_250";
    d.medals = ["wk_streak_12", "cnt_250", "bench_100"].map(
      (id) => trophies.find((t) => t[4] === id)[0],
    );
    if (scene.startsWith("achievements-"))
      d.theme = {
        "achievements-light": "Pastel Pop",
        "achievements-abyss": "Abyssal Metal",
        "achievements-cyber": "Cyberpunk",
      }[scene];
    d.folders = ["Heavy", "Default", "Hypertrophy"];
    d.pinned = names;
    d.logs = [
      { day: day(now), w: 91, bf: 18.2, h: 180 },
      { day: day(now - 30 * 86400000), w: 92.8 },
    ];
    d.history = [
      {
        id: "old",
        name: "Heavy Legs",
        source: "1",
        start: now - 4 * 86400000,
        end: now - 4 * 86400000 + 3600000,
        ex: names.map((name, i) => ex(name, [90, 140, 150][i])),
      },
    ];
    for (const x of d.history[0].ex) for (const s of x.sets) s.done = true;
    d.android = {
      equipment: { female: false },
      personal: {
        lift_goals:
          scene === "no-goals"
            ? {}
            : { months: 1, "1.kg.0": "120", "1.kg.1": "180", "1.kg.2": "220" },
      },
    };
    for (const [t] of trophies
      .filter((t) => ["wk_streak_12", "cnt_250", "bench_100"].includes(t[4]))
      .concat(trophies)
      .slice(0, 3))
      d.unlocks[t] = now;
    if (["calendar", "rest", "rotation"].includes(scene)) {
      d.rotation = {
        rules: [
          {
            from: day(now),
            pos: 2,
            repeat: true,
            paused: false,
            holds: [],
            days: ["1", "2", null, "0", "1", null, "2", "0", null],
          },
        ],
        skip: [],
        preference: "",
      };
    } else if (scene !== "unscheduled") d.schedule[day(now)] = "1";
    if (
      [
        "active",
        "timer",
        "collapsed",
        "small",
        "desktop",
        "large-font",
      ].includes(scene)
    ) {
      d.active = start(plans[1]);
      d.active.name = "Hypertrophy Legs";
      d.active.start = now - 765000;
      d.active.ex[0].sets.forEach(
        (s, i) => (s.done = i < (scene === "collapsed" ? 6 : 3)),
      );
      if (scene === "timer") {
        d.active.until = now + 103000;
        d.active.timerId = "s";
        d.active.ex[0].sets[2].timerId = "s";
      }
    }
    await p.addInitScript((data) => {
      const r = indexedDB.open("rpe11-training", 1);
      r.onupgradeneeded = () =>
        r.result.createObjectStore("log").put({ data, revision: 1 }, "current");
    }, d);
    await p.goto("http://127.0.0.1:4193/AntigravityDev/");
    p.setDefaultTimeout(3500);
    const tap = (name) =>
      p.getByRole("button", { name, exact: true }).first().click();
    await p.getByLabel("Open menu").first().waitFor();
    if (["rotation", "calendar"].includes(scene)) {
      await tap("Workout Calendar");
      if (scene === "rotation") await tap("Manage rotation");
    }
    if (scene === "rest") await p.getByText("REST DAY").waitFor();
    if (
      scene.startsWith("achievements") ||
      ["heatmap", "detail", "comparison"].includes(scene)
    ) {
      await tap("Open menu");
      await p
        .getByRole("button", {
          name:
            scene === "comparison"
              ? /^History/
              : scene.startsWith("achievements")
                ? /^Achievements/
                : /^Body Overview/,
        })
        .first()
        .click();
      if (scene === "comparison") await tap("Compare periods");
      if (scene === "detail")
        await p
          .getByRole("button", { name: /^Triceps/ })
          .first()
          .click();
    }
    if (
      ["profile", "abyss", "no-goals", "alternate", "light"].includes(scene)
    ) {
      await tap("Open menu");
      await tap("Profile");
    }
    if (scene === "folder" && !(await p.locator(".plan").count()))
      await tap("Toggle Heavy");
    if (scene === "large-font")
      await p.addStyleTag({
        content:
          "html{font-size:22px!important} .logger *{font-size:1rem!important}",
      });
    await p.evaluate(() => document.fonts.ready);
    await p.waitForTimeout(360);
    if (scene.startsWith("achievements")) {
      // Force every lazily rendered row into this full-page test capture.
      const art = await p.locator(".collectionGrid img").evaluateAll(async imgs =>
        Promise.all(imgs.map(async img => {
          img.loading = "eager";
          await img.decode();
          return [img.dataset.award, img.src, img.naturalWidth];
        })),
      );
      assert.equal(new Set(art.map(([id]) => id)).size, trophies.length);
      for (const [id, url, width] of art) {
        const theme = d.theme.toLowerCase().replaceAll(" ", "-");
        assert.ok([350, 512].includes(width));
        const file = new URL(url).pathname.split("/").pop();
        assert.ok(readFileSync("dist/assets/" + file).equals(
          readFileSync("../app/src/main/assets/achievements/" + theme + "/" + id + ".png"),
        ), theme + "/" + id);
      }
    }
    // Decode profile medals before the capture and natural-width assertions.
    await p.locator(".medals img").evaluateAll((els) =>
      Promise.all(els.map((img) => { img.loading = "eager"; return img.decode(); })),
    );
    await p.screenshot({
      path: directory + "/" + scene + ".png",
      fullPage: [
        "profile",
        "abyss",
        "alternate",
        "light",
        "achievements",
        "achievements-light",
        "achievements-abyss",
        "achievements-cyber",
        "calendar",
      ].includes(scene),
    });
    console.log(
      scene,
      await p.evaluate(() => document.documentElement.scrollWidth - innerWidth),
      errors,
    );
    assert.equal(
      await p.evaluate(() => document.documentElement.scrollWidth - innerWidth),
      0,
    );
    assert.deepEqual(errors, []);
    if (scene === "heatmap")
      assert.ok(
        await p
          .locator(".choices")
          .evaluateAll((rows) =>
            rows.every((row) =>
              [...row.children].every(
                (b) => b.clientWidth + 1 >= b.scrollWidth,
              ),
            ),
          ),
      );
    if (scene === "rotation") {
      await tap("+ Rest");
      await tap("Save rotation");
      await tap("Manage rotation");
      assert.equal(await p.locator(".dayRow").count(), 10);
      await tap("Pause");
      await tap("Manage rotation");
      await tap("Resume");
    }
    if (["profile", "abyss", "alternate", "light"].includes(scene)) {
      const urls = await p
        .locator(".medals img")
        .evaluateAll((els) => els.map((i) => [350, 512].includes(i.naturalWidth) && i.src));
      assert.equal(urls.length, 3);
      assert.ok(
        urls.every(
          (url) =>
            url &&
            d.medals.some((n) =>
              url.includes(trophies.find((t) => t[0] === n)[4]),
            ),
        ),
      );
    }
    const first = p.locator(".logger").first();
    if (scene.startsWith("achievements")) {
      await p
        .getByLabel("Sort achievements")
        .selectOption({ label: "Date acquired" });
      await p
        .getByLabel("Filter achievements")
        .selectOption({ label: "Unlocked" });
      assert.equal(await p.locator(".collectionGrid button").count(), 3);
      await p
        .getByLabel("Filter achievements")
        .selectOption({ label: "Locked" });
      assert.equal(await p.locator(".collectionGrid button").count(), 37);
    }
    if (scene === "abyss") {
      const beforeTheme = await p
        .locator(".medals img")
        .first()
        .getAttribute("src");
      await tap("Edit athlete");
      await p
        .locator(".sheet input[type=file]")
        .setInputFiles("../app/src/main/assets/achievements/forge/cnt_250.png");
      await p.getByText("Remove photo").waitFor();
      await tap("Close");
      const original = await p.locator(".identity img").getAttribute("src");
      assert.ok(original.startsWith("data:image/jpeg;"));
      await tap("Open menu");
      await tap("Settings");
      await tap("Pastel Pop");
      await tap("Open menu");
      await tap("Profile");
      assert.equal(
        await p.locator(".identity img").getAttribute("src"),
        original,
      );
      assert.ok(
        (await p.locator(".medals img").first().getAttribute("src")).includes(
          "wk_streak_12",
        ),
      );
      assert.notEqual(
        await p.locator(".medals img").first().getAttribute("src"),
        beforeTheme,
      );
      await p.locator(".medals button").first().click();
      await tap("Equip title");
      assert.equal(
        await p.locator(".identity strong").textContent(),
        "Unbreakable Discipline",
      );
      await p.locator(".medals button").first().click();
      await tap("Remove title");
      assert.equal(await p.locator(".identity strong").count(), 0);
    }
    if (scene === "comparison") {
      await tap("28D");
      await p.getByText(/previous equal period/i).waitFor();
    }
    if (scene === "calendar") {
      await p.locator(".days button.today").click();
      await p.getByText(/Rotation · Rest/).waitFor();
    }
    if (scene === "detail") {
      await p.locator("summary").first().click();
      await p
        .locator(".muscleInfo p")
        .filter({ hasText: "Heavy Legs" })
        .waitFor();
      await tap("Set weekly target");
      await p.locator(".muscleInfo input").fill("12");
      await tap("Save target");
      await tap("Close");
      await tap("28D AVG");
      await tap("Frequency");
      await p
        .getByText(/partial history/)
        .first()
        .waitFor();
    }
    if (scene === "profile") {
      assert.equal(await p.locator(".record3 progress").count(), 3);
      assert.equal(await p.locator(".medals img").count(), 3);
      await p.locator(".record3").first().click();
      await p.getByText(/Est. 1RM/).waitFor();
      await tap("Close");
      await tap("Edit trophies");
      await p.locator(".sheet input[type=checkbox]:checked").first().uncheck();
      await tap("Close");
      assert.equal(await p.locator(".medals img").count(), 2);
    }
    if (scene === "no-goals")
      assert.equal(await p.locator(".record3 progress").count(), 0);
    if (scene === "scheduled") {
      await tap("Workout Calendar");
      await p.locator(".days").waitFor();
      await tap("Overload Coach");
      await tap("Overload Coach");
      await tap("Start workout");
      await first.waitFor();
      await tap("Workout options");
      p.once("dialog", (dialog) => dialog.dismiss());
      await tap("Discard workout");
      await tap("Close");
      await first.waitFor();
    }
    if (scene === "unscheduled") {
      await tap("Template");
      await p.getByPlaceholder("Workout title").fill("Trial");
      await tap("Add exercise");
      await p.getByRole("searchbox").fill("barbell squat");
      await p.locator(".exercise").first().click();
      await p.locator(".sheet .primary").click();
      await tap("Save");
      await p.locator(".plan").filter({ hasText: "Trial" }).waitFor();
    }
    if (scene === "folder") {
      await tap("Routine options");
      await tap("Move to folder");
      await p.locator(".sheet").getByText("Default", { exact: true }).click();
      await p.locator(".plan").filter({ hasText: "Heavy Back" }).waitFor();
      await tap("Routine options");
      p.once("dialog", (dialog) => dialog.accept());
      await tap("Delete template");
      assert.equal(await p.locator(".plan").count(), 0);
      await tap("Folder options");
      p.once("dialog", (dialog) => dialog.accept("Heavy days"));
      await tap("Rename");
      await p.getByLabel("Toggle Heavy days").waitFor();
    }
    if (scene === "timer") {
      await tap("Pause timer");
      const prior = await p.locator(".rest strong").innerText();
      await tap("−30s");
      assert.notEqual(await p.locator(".rest strong").innerText(), prior);
      await tap("+30s");
      assert.equal(await p.locator(".rest strong").innerText(), prior);
      await tap("Resume timer");
      await p.locator(".addset").last().scrollIntoViewIfNeeded();
      assert.ok((await p.locator(".rest").boundingBox()).y < 844);
      await tap("Skip");
    }
    if (scene === "active") {
      await tap("Exercise options");
      await p.getByText(/Plate calculator ·/).click();
      await p
        .getByText(/Final ·/)
        .first()
        .waitFor();
      await p.getByText("Permanent exercise cue").click();
      await p.getByPlaceholder("Rack height, grip or setup").fill("Safety 7");
      await tap("Close");
      await first.getByText("Cue · Safety 7").waitFor();
      await tap("Exercise options");
      await p.getByText("Build warmup sets", { exact: true }).click();
      await tap("Standard");
      await tap("Apply");
      assert.equal(await first.locator(".num").count(), 7);
      await tap("Exercise options");
      await p.getByText("Build warmup sets", { exact: true }).click();
      await tap("Remove generated warmups");
      assert.equal(await first.locator(".num").count(), 6);
      await tap("Undo set 1");
      await tap("Complete set 1");
      await tap("Set 4 details");
      await p.locator(".sheet select").selectOption({ label: "9 · 1 RIR" });
      await tap("Done");
      await first.locator(".prior3").nth(3).click();
      assert.match(await first.locator(".num").nth(3).innerText(), /@9/);
      const field = first.getByLabel("Weight 4", { exact: true });
      await field.fill("137.5");
      assert.equal(await field.inputValue(), "137.5");
      assert.ok(await first.locator(".prior3").nth(3).isDisabled());
      await tap("Set 5 details");
      await tap("Drop set");
      await tap("Failure");
      await tap("Done");
      assert.match(await first.locator(".num").nth(4).innerText(), /D/);
      await tap("Set 6 details");
      await tap("Remove set");
      assert.equal(await first.locator(".num").count(), 5);
    }
    if (scene === "collapsed") {
      await tap("Expand exercise");
      await first.locator(".setrow.labels").waitFor();
      await p.waitForTimeout(450);
      await tap("Undo set 1");
      await tap("Complete set 1");
      await first.locator(".recap3").waitFor();
      await first.locator(".recap3").click();
      await first.locator(".addset").click();
      await first.getByLabel("Complete set 7", { exact: true }).waitFor();
    }
    assert.deepEqual(errors, []);
    await p.close();
  }
} finally {
  await browser.close();
  server.httpServer.close();
}
