import test from "node:test";
import assert from "node:assert/strict";
import { plates, applyWarmup, warmup, presets } from "../src/loading.js";
import { duration } from "../src/duration.js";
import { repTarget } from "../src/progression.js";
import {
  initial,
  clearEx,
  phaseWeeks,
  trophies,
  unlock,
  profile,
  day,
} from "../src/core.js";
import { backup, restore } from "../src/backup.js";
import fs from "node:fs";
const d = { bar: 20, plates: "20:6,10:2,5:2,0.25:2" };
test("inside order and exact inventory", () => {
  assert.deepEqual(plates(d, 110, [20, 20]).add, [5]);
  const result = plates(d, 110, [20, 20, 20]);
  assert.deepEqual(result.remove, [20]);
  assert.deepEqual(result.add, [5]);
  assert.deepEqual(plates(d, 30, [20, 5]).remove, [5, 20]);
  assert.equal(plates(d, 21), undefined);
  assert.equal(plates(d, 100, [5, 5]), undefined);
  assert.deepEqual(plates({ ...d, bar: 15 }, 15.5).add, [0.25]);
  assert.deepEqual(
    plates(
      { bar: 45 / 2.2046226218, plates: 25 / 2.2046226218 + ":2" },
      95 / 2.2046226218,
    ).side,
    [25 / 2.2046226218],
  );
});
test("manual warmups and completed work survive applying and clearing", () => {
  const manual = { t: 1, w: 40, r: 8 },
    done = { t: 1, w: 60, r: 5, done: true },
    top = { t: 2, w: 140, r: 5 };
  const x = { sets: [manual, done, top] };
  const ramp = warmup({ ...d, plates: undefined }, x, presets.Standard, true);
  assert.deepEqual(
    ramp.map((s) => s.w),
    [90, 110, 125],
  );
  assert.ok(applyWarmup(x, ramp));
  assert.equal(x.sets.at(-1), top);
  assert.equal(clearEx([x])[0].sets[2].t, 1);
  assert.ok(applyWarmup(x, []));
  assert.deepEqual(x.sets, [manual, done, top]);
  assert.deepEqual(warmup(d, x, "105x1", true), []);
});
const history = (i, min = 60) => ({
  source: "1",
  start: i * 86400000,
  end: i * 86400000 + min * 60000,
  ex: [{ name: "Squat", sets: [{ w: 100, r: 7, t: 0, done: true }] }],
});
test("PR engine checks exact variation, programmed work and stronger sets", () => {
  const x = { name: "Squat", sets: [{ t: 0, w: 100, r: 8 }] };
  const log = { history: [history(1)], active: { ex: [x] } };
  assert.equal(repTarget(log, x), 8);
  x.sets[0].t = 8;
  assert.equal(repTarget(log, x), undefined);
  x.sets[0].t = 1;
  assert.equal(repTarget(log, x), undefined);
  x.sets[0].t = 0;
  x.notes = "5-7";
  assert.equal(repTarget(log, x), undefined);
  x.notes = "";
  x.sets.push({ w: 110, r: 8, t: 0, done: true });
  assert.equal(repTarget(log, x), undefined);
});
test("same-template duration excludes outliers and sparse histories", () => {
  const plan = { id: "1", ex: history(1).ex };
  const h = [history(1), history(2, 65), history(3, 70), history(4, 220)];
  assert.equal(duration(plan, h), "≈ 60–70 min");
  assert.equal(duration(plan, h.slice(0, 2)), undefined);
  assert.equal(duration({ ...plan, id: "2" }, h), undefined);
});
test("phase weeks, current week and earned date integrity", () => {
  const data = initial([]);
  data.goal = 1;
  data.history = [{ ...history(1), start: Date.now() - 7 * 86400000 }];
  data.logs = [
    { day: "2026-01-02", w: 90 },
    { day: "2026-01-16", w: 90 },
  ];
  assert.equal(phaseWeeks(data), 0);
  const awards = unlock(data, profile(data.history, data.formula));
  assert.ok(!awards.includes("Weekly Protocol I"));
  const earned = { ...data.unlocks };
  assert.deepEqual(unlock(data, profile(data.history, data.formula)), []);
  data.history = [];
  unlock(data, profile([], data.formula));
  assert.deepEqual(data.unlocks, earned);
});
test("catalog and manifest map every ID and require dedicated artwork for all four themes", () => {
  const catalog = JSON.parse(fs.readFileSync("../ACHIEVEMENT_CATALOG.json")),
    manifest = JSON.parse(fs.readFileSync("../ACHIEVEMENT_ASSETS.json"));
  assert.deepEqual(
    catalog.map((x) => x.id),
    trophies.map((t) => t[4]),
  );
  assert.equal(new Set(catalog.map((x) => x.id)).size, 40);
  const assets = Object.values(manifest).flatMap((x) => Object.values(x));
  assert.equal(assets.length, 160);
  assert.equal(assets.filter((x) => x.available).length, 160);
  for (const x of assets)
    assert.equal(
      fs.existsSync("../app/src/main/assets/achievements/" + x.path),
      x.available,
    );
});
test("portable independent cues, warmups and next notes", () => {
  const state = {
    ...initial([]),
    cues: { Squat: "Rack 12" },
    warm: { Squat: "40x5" },
    nextNotes: { A: "Repeat" },
    plates: d.plates,
  };
  const r = restore(JSON.parse(backup(state)));
  assert.deepEqual(r.cues, state.cues);
  assert.equal(r.cues["Front Squat"], undefined);
  assert.deepEqual(r.nextNotes, state.nextNotes);
  assert.deepEqual(r.warm, state.warm);
  assert.deepEqual(restore(JSON.parse(backup(initial([])))).history, []);
});
