import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { initial, day, start } from "../src/core.js";
import {
  recommendations,
  applyRecommendation,
  repRange,
} from "../src/progression.js";
import { coachPlan } from "../src/native.js";
const DAY = 86400000;
const rows = readFileSync(
  new URL("../../app/src/test/resources/progression.csv", import.meta.url),
  "utf8",
)
  .trim()
  .split("\n")
  .slice(1);
for (const line of rows) {
  const [
    id,
    name,
    notes,
    distribution,
    rpe,
    t,
    target,
    gap,
    weight,
    status,
    next,
    reps,
  ] = line.split(",");
  test("adaptive " + id, () => {
    const d = initial([]);
    d.history = distribution
      .split(";")
      .map((r, i) => {
        const time = (i + 1) * gap * DAY;
        return {
          name: "A",
          start: time,
          end: time + 1,
          ex: [
            {
              name,
              notes,
              sets: [...r].map((c) => ({
                r: +c,
                w: +weight,
                t: +t,
                rpe: +rpe || null,
                targetReps: +target,
                done: true,
              })),
            },
          ],
        };
      })
      .reverse();
    if (id === "limited") d.android = { equipment: { plates: "20:4" } };
    if (id === "micro") {
      d.android = { equipment: { plates: "20:4,0.5:2" } };
      d.step = 1;
    }
    if (id === "cut") {
      d.phase = "Cut";
      d.logs = [
        { day: day(7 * DAY), w: 85 },
        { day: day(28 * DAY), w: 82 },
      ];
    }
    const now = d.history[0].start + 1;
    const targets = recommendations(d, new Map(), now),
      result = targets.get(name);
    assert.equal(result?.status ?? "INSUFFICIENT", status);
    if (!result) return;
    assert.equal(result.sets[0].w, +next);
    assert.equal(result.sets.map((s) => s.r).join(""), reps);
    if (id === "cut") assert.match(result.label, /body weight/);
    if (id === "upper") {
      const w = start(d.history[0]),
        x = w.ex[0];
      x.sets[1].manualTarget = true;
      assert.equal(applyRecommendation(w, x, result), false);
      assert.equal(x.sets[0].w, 100);
      x.sets[1].manualTarget = false;
      assert.equal(applyRecommendation(w, x, result), true);
      assert.equal(x.sets[0].w, 102.5);
      assert.equal(
        coachPlan("Bench", [], d.history, targets).ex[0].sets[0].w,
        102.5,
      );
      d.history[0].ex[0].sets[0].r = 4;
      assert.equal(
        recommendations(d, new Map(), now).get(name).status,
        "TEMPORARY",
      );
      d.history.shift();
      assert.equal(recommendations(d, new Map(), now).get(name).sets[0].w, 100);
      d.history[0].ex[0].sets.forEach((s) => (s.t = 8));
      assert.equal(recommendations(d, new Map(), now).has(name), false);
    }
  });
}

test("top sets stay separate and changes to instructions protect the plan", () => {
  assert.equal(repRange("RPE 7-9"), null);
  assert.equal(repRange("rest 2-3 min"), null);
  const d = initial([]);
  d.history = [3, 2, 1].map((i) => ({
    name: "Push",
    start: i * DAY,
    end: i * DAY + 1,
    ex: [
      {
        name: "Bench",
        notes: "5-8",
        sets: [1, 2, 4].map((t) => ({
          t,
          w: t === 2 ? 100 : 70,
          r: 8,
          targetReps: 5,
          done: true,
        })),
      },
    ],
  }));
  const pick = () => recommendations(d, new Map(), 4 * DAY).get("Bench");
  const t = pick();
  assert.equal(t.status, "READY");
  const w = start(d.history[0]),
    x = w.ex[0];
  x.notes = "8-12";
  assert.equal(applyRecommendation(w, x, t), false);
  x.notes = "5-8";
  assert.ok(applyRecommendation(w, x, t));
  assert.deepEqual(
    x.sets.map((s) => s.w),
    [70, 102.5, 70],
  );
  d.history[0].ex[0].sets[2].r = 2;
  assert.equal(pick().canApply, false);
});
