import { day, clearEx, id, working } from "./core.js";
export const phases = {
  "Hard Cut": -500,
  Cut: -300,
  Maintain: 0,
  "Lean Bulk": 250,
  Bulk: 500,
};
export function energy(d, today) {
  const measurement = (k) =>
    d.logs.reduce(
      (latest, l) =>
        l[k] && l.day <= today && (!latest || l.day > latest.day) ? l : latest,
      null,
    )?.[k];
  const w = measurement("w"),
    h = measurement("height"),
    bf = measurement("bf");
  const steps = d.logs.find((l) => l.day === today)?.steps || 0;
  const lean = w * (1 - bf / 100);
  if (!w || (!(lean > 20) && !(h && d.age && d.sex)))
    return { w, h, bf, steps };
  const weight = Math.max(35, w);
  const base = Math.round(
    1.15 *
      (lean > 20
        ? 370 + 21.6 * lean
        : 10 * weight + 6.25 * h - 5 * d.age + (d.sex === "Female" ? -161 : 5)),
  );
  const walk = Math.round(steps * weight * 0.00057);
  const training = d.history
    .filter((t) => day(t.start) === today)
    .reduce((sum, t) => {
      const seconds = (t.end - t.start) / 1000,
        sets = working(t);
      const mets = sets.map((s) =>
        /squat|deadlift/i.test(s.name)
          ? 6
          : /press|row/i.test(s.name)
            ? 5
            : 4.5,
      );
      const met = mets.length
        ? mets.reduce((a, b) => a + b) / mets.length
        : 4.5;
      return (
        sum +
        Math.round(
          (Math.max(2, met - 1) *
            weight *
            (seconds >= 300 && seconds <= 18000
              ? seconds
              : Math.max(1, sets.length) * 150)) /
            3600,
        )
      );
    }, 0);
  const maintenance = base + walk + training;
  return {
    w,
    h,
    bf,
    steps,
    base,
    walk,
    training,
    maintenance,
    target: Math.max(1200, maintenance + (phases[d.phase] || 0)),
  };
}
export function replacementSets(history, name, role = null) {
  for (const w of history) {
    const sets = w.ex
      .find((x) => x.name.toLowerCase() === name.toLowerCase())
      ?.sets.filter(
        (s) =>
          s.done &&
          (role == null ? !(s.t & 25) : (s.t & 31) === role) &&
          Number.isFinite(s.w) &&
          s.w >= 0 &&
          s.w <= 500 &&
          s.r > 0 &&
          (s.w === 0 || s.r <= 100),
      );
    if (sets?.length) return sets;
  }
  return [];
}
export function coachPlan(query, plans, history, targets = new Map()) {
  const terms = query
    .toLowerCase()
    .split(/[^a-z0-9]+/)
    .filter(
      (t) =>
        t.length > 2 &&
        ![
          "the",
          "for",
          "and",
          "with",
          "today",
          "workout",
          "plan",
          "build",
          "make",
          "give",
        ].includes(t),
    );
  const rank = (p) =>
    terms.reduce(
      (score, t) =>
        score +
        (p.name.toLowerCase().includes(t) ? 5 : 0) +
        p.ex.filter((x) => x.name.toLowerCase().includes(t)).length,
      0,
    );
  const best = [...plans].sort((a, b) => rank(b) - rank(a))[0];
  const source = best && rank(best) ? best : history[0] || best;
  if (!source) return null;
  const ex = clearEx(source.ex);
  // A named program stays intact. Only a draft from history can offer a new load.
  if (source !== best && !source.source && targets instanceof Map)
    for (const x of ex) {
      const t = targets.get(x.name);
      if (!t?.canApply) continue;
      const rows = x.sets.filter(
        (s) =>
          !(s.t & 5) && (s.t & 24) === t.variation && !!(s.t & 2) === t.top,
      );
      if (rows.length === t.sets.length)
        rows.forEach((s, i) => Object.assign(s, t.sets[i]));
    }
  return { id: id(), name: source.name, folder: "Coach", ex };
}
