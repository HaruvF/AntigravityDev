import { working, max } from "./core.js";
import { day, totals } from "./analytics.js";
import { scoreDots } from "./goals.js";
function median(a) {
  if (!a.length) return;
  a.sort((a, b) => a - b);
  return (a[Math.floor(a.length / 2)] + a[Math.floor((a.length - 1) / 2)]) / 2;
}
export function compare(d, lookup, start, end, now = Date.now()) {
  const inside = (n) => n >= start && n < end;
  const history = d.history
    .filter((w) => inside(day(w.start)) && w.start <= now && !(w.end > now))
    .sort((a, b) => a.start - b.start);
  const logs = new Map();
  for (const l of d.logs)
    if (
      l.w > 0 &&
      inside(Date.parse(l.day) / 86400000) &&
      Date.parse(l.day) / 86400000 <= day(now)
    )
      logs.set(l.day, [...(logs.get(l.day) || []), l.w]);
  const body = median([...logs.values()].map(median)),
    factor = 7 / (end - start);
  const previous = new Map();
  for (const w of d.history)
    if (day(w.start) < start)
      for (const s of working(w)) {
        const e = max(s, d.formula);
        if (!e || s.t & 24) continue;
        const before = (suffix, v) => {
          const k = s.name + " · " + suffix;
          previous.set(k, Math.max(previous.get(k) || 0, v));
        };
        before("best", s.w);
        before("e1RM", e);
        if (s.r <= 12) before(s.r + "RM", s.w);
      }
  const m = new Map(),
    dates = new Map(),
    lifts = new Map(),
    sets = history.flatMap(working),
    rpe = sets.map((s) => s.rpe).filter((x) => x >= 1 && x <= 10);
  if (body) m.set("Body weight", body);
  if (history.length) m.set("Sessions / week", history.length * factor);
  if (rpe.length) m.set("Mean RPE", rpe.reduce((a, b) => a + b) / rpe.length);
  if (sets.length)
    m.set(
      "Failure %",
      (100 * sets.filter((s) => s.t & 32).length) / sets.length,
    );
  for (const w of history)
    for (const s of working(w)) {
      const e = max(s, d.formula);
      if (!e || s.t & 24) continue;
      function best(label, v) {
        const k = s.name + " · " + label;
        if (v > (m.get(k) || 0)) {
          m.set(k, v);
          dates.set(k, w.start);
        }
      }
      best("best", s.w);
      best("e1RM", e);
      if (body) best("relative", s.w / body);
      if (s.r <= 12) best(s.r + "RM", s.w);
      const n = s.name
        .toLowerCase()
        .replace(/[^a-z]+/g, " ")
        .trim()
        .replaceAll("barbell ", "")
        .replace(/ barbell$| medium grip$/, "");
      const i = [
        [
          "squat",
          "back squat",
          "full squat",
          "low bar squat",
          "high bar squat",
        ],
        ["bench press", "bench", "bench press powerlifting"],
        ["deadlift", "conventional deadlift", "sumo deadlift"],
      ].findIndex((a) => a.includes(n));
      if (i >= 0) lifts.set(s.name, i);
    }
  if (lifts.size === 3 && new Set(lifts.values()).size === 3) {
    const names = [...lifts.keys()].sort(),
      label = " · " + names.join(" + "),
      e = names.reduce((a, n) => a + m.get(n + " · e1RM"), 0);
    m.set("Estimated total" + label, e);
    const female =
      d.android?.equipment?.female ??
      (["Male", "Female"].includes(d.sex) ? d.sex === "Female" : null);
    const ordered = d.logs
      .filter((l) => l.w > 0 && Number.isFinite(l.w))
      .sort((a, b) => b.day.localeCompare(a.day));
    const weighIns = names.map(
      (n) =>
        ordered.find(
          (l) => Date.parse(l.day) / 86400000 <= day(dates.get(n + " · e1RM")),
        )?.w,
    );
    const scoreWeight = weighIns.every(Boolean)
      ? weighIns.reduce((a, b) => a + b) / 3
      : null;
    const dots = scoreDots(e, scoreWeight, female);
    if (dots) {
      m.set("DOTS est" + label, dots);
      const eq = d.android?.equipment?.equipped;
      const [a, b, c] = female
        ? eq
          ? [758.63878, 949.31382, 0.02435]
          : [610.32796, 1045.59282, 0.03048]
        : eq
          ? [1236.25115, 1449.21864, 0.01644]
          : [1199.72839, 1025.18162, 0.00921];
      const divisor = a - b * Math.exp(-c * scoreWeight);
      if (divisor > 0) m.set("IPF GL est" + label, (100 * e) / divisor);
    }
  }
  for (const [k, v] of Object.entries(
    totals(history, lookup, { start, end, factor }, now),
  ))
    if (v.total) m.set(k.replaceAll("_", " ") + " eq / week", v.total);
  return { m, dates, body, n: logs.size, previous };
}
export function preservation(a, b) {
  if (Math.min(a.n, b.n) < 3 || !(b.body < a.body * 0.985)) return;
  return [...b.m.keys()]
    .find(
      (k) =>
        k.endsWith(" · best") && Math.abs(b.m.get(k) / a.m.get(k) - 1) < 0.01,
    )
    ?.split(" · ")[0];
}
