export const stock = (d) =>
  d.plates ||
  d.android?.equipment?.plates ||
  "25:4,20:8,15:2,10:4,5:4,2.5:2,1.25:2";
export function inventory(d) {
  const map = new Map();
  for (const item of stock(d).split(",")) {
    const [kg, n] = item.split(":").map(Number);
    if (!(
      kg >= 0.001 &&
      kg <= 500 &&
      Number.isInteger(n) &&
      n >= 2 &&
      n <= 100
    ))
      throw Error("Invalid stock");
    map.set(kg, (map.get(kg) || 0) + Math.floor(n / 2));
  }
  return new Map([...map].sort((a, b) => b[0] - a[0]));
}
export function plates(d, target, current = [], nearest = false) {
  if (!Number.isFinite(target) || target <= 0 || target > 3000) return;
  const stock = inventory(d);
  for (const p of current) {
    if (!stock.get(p)) return;
    stock.set(p, stock.get(p) - 1);
  }
  let best;
  for (let keep = current.length; keep >= 0; keep--) {
    if (keep < current.length)
      stock.set(current[keep], stock.get(current[keep]) + 1);
    const inner = current.slice(0, keep),
      base = d.bar + 2 * inner.reduce((a, b) => a + b, 0),
      goal = (target - base) / 2;
    if (goal < -0.00005 && !nearest) continue;
    const sums = new Map([[0, []]]);
    for (const [p, n] of stock)
      for (const [sum, path] of [...sums])
        for (let i = 1; i <= n; i++) {
          const next = sum + i * Math.round(p * 1e6);
          if (next > (Math.max(0, goal) + (nearest ? p : 0.00005)) * 1e6) break;
          if (!sums.has(next) || sums.get(next).length > path.length + i)
            sums.set(next, [...path, ...Array(i).fill(p)]);
        }
    for (const add of sums.values()) {
      const total = base + 2 * add.reduce((a, b) => a + b, 0),
        diff = Math.abs(target - total),
        cost = add.length + current.length - keep;
      if (!nearest && diff > 0.0001) continue;
      if (
        !best ||
        diff < best.diff - 1e-8 ||
        (Math.abs(diff - best.diff) < 1e-8 &&
          (nearest ? total < best.total : cost < best.cost))
      )
        best = {
          cost,
          diff,
          total,
          side: [...inner, ...add],
          remove: current.slice(keep).reverse(),
          add,
        };
    }
  }
  return best;
}
export function barbell(x, lookup) {
  const kind = lookup.get(x.name)?.equipment;
  return (
    kind === "barbell" ||
    ((!kind || kind === "Custom") &&
      /barbell|^(bench press|squat|deadlift)$/i.test(x.name))
  );
}

export const presets = {
  Minimal: "40x5,75x2",
  Standard: "15x8,43x5,64x3,79x2,89x1",
  Extended: "12x8,30x6,46x5,60x3,73x2,84x1,91x1",
};
export const generated = (s) => !s.done && (s.t & 129) === 129;
export function barRamp(d, target, test = false) {
  if (!Number.isFinite(target) || target > 3000 || target <= d.bar) return [];
  const weights = [d.bar, 40, 60];
  for (let k = 80; k <= target - 20; k += 20) weights.push(k);
  if (target >= 90) {
    if (target < 100 && !test) weights.push(75);
    weights.push(target - (test || target >= 110 ? 10 : 7.5));
  }
  return [
    ...new Set(
      weights
        .filter((v) => v >= d.bar && v < target)
        .map((v) => plates(d, v, [], true)?.total),
    ),
  ]
    .filter(
      (v) =>
        v >= d.bar &&
        v < target - 0.001 &&
        (!test || v <= target - 5 || v === d.bar),
    )
    .sort((a, b) => a - b)
    .map((w, i) => {
      const r = [8, 5, 3, 2][i] || 1;
      return { w, r, t: 129, done: false, targetReps: r, manualTarget: true };
    });
}
export function warmup(d, x, spec, bar) {
  const target = x.sets.find((s) => !s.done && !(s.t & 1))?.w;
  if (
    !target ||
    target > 3000 ||
    spec.length > 150 ||
    spec.split(",").length > 12
  )
    return [];
  const floor = Math.max(
    0,
    ...x.sets
      .filter((s) => s.done || (s.t & 1 && !generated(s)))
      .map((s) => s.w),
  );
  const seen = new Set(),
    rows = [];
  for (const part of spec.split(",")) {
    const [pct, r, ...other] = part.split("x").map(Number);
    if (
      other.length ||
      !(pct >= 0 && pct < 100 && r >= 1 && r <= 20 && Number.isInteger(r))
    )
      return [];
    const raw = (pct * target) / 100,
      w = bar
        ? plates(d, raw, [], true)?.total
        : Math.round(raw / d.step) * d.step;
    if (w > floor + 0.001 && w < target - 0.001 && !seen.has(w)) {
      seen.add(w);
      rows.push({
        w,
        r,
        t: 129,
        done: false,
        targetReps: r,
        manualTarget: true,
      });
    }
  }
  if (bar && !floor && spec === presets.Standard) return barRamp(d, target);
  if (bar && rows.length)
    return [
      ...barRamp(d, target)
        .filter((v) => v.w <= 60 && v.w > floor)
        .map((v) => rows.find((y) => y.w === v.w) || v),
      ...rows.filter((v) => v.w > 60).sort((a, b) => a.w - b.w),
    ];
  return rows.sort((a, b) => a.w - b.w);
}
export function applyWarmup(x, rows) {
  const kept = x.sets.filter((s) => !generated(s)),
    i = kept.findIndex((s) => !s.done && !(s.t & 1));
  if (
    i < 0 ||
    kept.slice(i).some((s) => s.done) ||
    rows.some((s) => s.w >= kept[i].w)
  )
    return false;
  kept.splice(i, 0, ...rows);
  x.sets = kept;
  return true;
}
