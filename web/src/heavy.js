import { plates } from "./loading.js";

// One comparable exposure per segment. Keep history and the percentage curve immutable.
export function heavyTarget(d, b, s, r, { rows, phase, role, lifts, link }) {
  const matches = (day, row) =>
    !day.finish?.length &&
    phase(b, day) !== "Deload" &&
    row.stage < 4 &&
    !day.swaps?.[row.order] &&
    row.key === lifts[row.base] &&
    row.percent &&
    /^[2-5]$/.test(row.reps) &&
    [0, 2].includes(role(row)) &&
    /heavy|triples/i.test(row.role) &&
    !/volume|tech|taper|deload|peak|test/i.test(row.role + " " + row.session);
  if (
    b.adaptive === "Fixed" ||
    b.lockedLifts.includes(r.base) ||
    s.locked ||
    d.history.some((w) => w.id === link(b, s)) ||
    !matches(s, r)
  )
    return;
  const previous = b.plan.slots
    .slice()
    .reverse()
    .find(
      (v) =>
        v.date < s.date &&
        rows(b, v).some(
          (y) =>
            y.key === r.key &&
            y.role === r.role &&
            y.reps === r.reps &&
            y.sets === r.sets &&
            role(y) === role(r) &&
            matches(v, y),
        ),
    );
  if (!previous) return;
  const evidence = link(b, previous),
    work = d.history.find((w) => w.id === evidence && w.end);
  const old = rows(b, previous).find(
    (y) => y.key === r.key && y.role === r.role,
  );
  const x = work?.ex.find(
    (x) => x.name === r.key && !x.original && !x.originalExercise,
  );
  if (!x || /partial|short rom|reduced rom|half rep/i.test(x.notes || ""))
    return;
  const sets = x.sets.filter((v) => !(v.t & 1) && v.rx?.order === old.order);
  if (
    sets.length !== r.sets ||
    sets.some(
      (v) =>
        !v.done ||
        (v.t & 95) !== role(r) ||
        !(v.w > 0 && v.w <= 500) ||
        v.rx.variation !== r.key,
    )
  )
    return;
  const best = sets.reduce((a, v) =>
      a.w > v.w || (a.w === v.w && a.r >= v.r) ? a : v,
    ),
    current = s.weights[r.order],
    reps = Number(r.reps);
  const missed = sets.some((v) => v.w < v.rx.plannedKg - 0.001 || v.r < reps),
    hard = sets.some(
      (v) =>
        v.t & 32 || v.rpe >= Math.min(9.5, 12 - (parseFloat(old.rir) || 0)),
    );
  if (
    best.w > Math.max(...sets.map((v) => v.rx.plannedKg)) * 1.35 ||
    sets.some((v) => !(v.rx.plannedKg > 0))
  )
    return;
  const m = b.plan.maxes[r.base],
    step = m.step / (m.unit === "lb" ? 2.20462262 : 1);
  let loads = sets.map((v) => v.w);
  if (missed || hard)
    loads = sets.map(
      (v) => Math.min(v.rx.plannedKg, v.w) - (v.r < reps ? step : 0),
    );
  else if (
    best.r > reps &&
    sets.some((v) => v.rx.plannedKg < best.w) &&
    best.w >= current
  )
    loads.fill(best.w);
  else if (new Set(loads).size > 1) {
    const i = loads.findIndex((w) => w < best.w);
    loads[i] = Math.min(best.w, loads[i] + step);
  } else if (best.w <= Math.max(...sets.map((v) => v.rx.plannedKg))) {
    if (best.w + step < current && !sets.some((v) => v.rx.detail)) return;
    loads[0] += step;
  }
  loads = loads.map((v) => plates(d, v, [], true)?.total);
  if (
    loads.every((v) => Math.abs(v - current) < 0.001) ||
    loads.some((v) => !v || v < d.bar || v > 500)
  )
    return;
  return {
    token: s.token,
    order: r.order,
    loads,
    reps,
    evidence,
    reason: missed
      ? "Matched completed work"
      : hard
        ? "Hold after high effort"
        : "Best " + best.w + " kg × " + best.r,
    accepted: true,
  };
}
export const label = (t) => t.loads.join(" / ") + " kg × " + t.reps;
