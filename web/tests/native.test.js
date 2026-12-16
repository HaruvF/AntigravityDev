import test from "node:test";
import assert from "node:assert/strict";
import { importCsv, liftTrend } from "../src/history.js";
import { phaseWeeks, initial, streak, trophies } from "../src/core.js";
import { energy, coachPlan } from "../src/native.js";
const csv =
  'workout_name,date,duration_min,exercise,muscle_group,set_number,reps,weight,unit,completed,rpe,tags,superset,notes\n"Push, A",2026-01-03 15:10,45,Bench Press,CHEST,1,5,220,lb,true,8,2,,"First, best"';
test("Android CSV load, unit conversion, duplicate detection and trends", () => {
  const history = importCsv(csv, []);
  assert.equal(history[0].name, "Push, A");
  assert.equal(history[0].ex[0].sets[0].w, 99.79);
  assert.equal(importCsv(csv, history).length, 0);
  assert.equal(
    liftTrend(history, "Bench Press", "Auto", 0, Date.now()).length,
    1,
  );
  history[0].ex[0].sets[0].t = 1;
  assert.equal(
    liftTrend(history, "Bench Press", "Auto", 0, Date.now()).length,
    0,
  );
  assert.throws(() => importCsv("bad input", []));
});
test("exercise targets use the last performance without mutating it", () => {
  const history = importCsv(csv, []);
  const x = history[0].ex[0];
  x.sets.push({ ...x.sets[0] }, { ...x.sets[0] });
  const p = coachPlan("Bench", [], history, 2.5);
  assert.equal(p.ex[0].sets[0].w, 102.29);
  assert.equal(x.sets[0].w, 99.79);
});
test("phase, streak and energy calculations", () => {
  const d = initial([]);
  d.logs = [
    { day: "2026-01-01", w: 81 },
    { day: "2026-01-08", w: 80, bf: 20, steps: 10000 },
  ];
  d.phase = "Cut";
  assert.equal(phaseWeeks(d), 1);
  assert.equal(energy(d, "2026-01-08").walk, 456);
  assert.equal(streak(importCsv(csv, []), 1, new Date("2026-01-07")), 1);
  assert.equal(trophies.length, 40);
});
