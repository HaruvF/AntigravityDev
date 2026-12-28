import { iso } from "./analytics.js";
export const ordinal = (k) => Date.parse(k) / 86400000;
export const empty = () => ({ rules: [], skip: [], preference: "" });
export const rule = (r, k) => r?.rules.findLast((c) => c.from <= k);
const elapsed = (c, k) =>
  ordinal(k) - ordinal(c.from) - c.holds.filter((d) => d < k).length;
export function index(c, k) {
  if (!c?.days.length || k < c.from) return;
  const n = c.paused ? 0 : elapsed(c, k);
  if (!c.repeat && n >= c.days.length) return;
  return (c.pos + n) % c.days.length;
}
export function at(r, k) {
  const c = rule(r, k);
  if (!c || c.paused || r.skip.includes(k)) return;
  return c.days[index(c, k)];
}
export function change(r, c) {
  return { ...r, rules: [...r.rules.filter((old) => old.from < c.from), c] };
}
export function shift(r, k) {
  return {
    ...r,
    rules: r.rules.map((c) =>
      c === rule(r, k) ? { ...c, holds: [...new Set([...c.holds, k])] } : c,
    ),
  };
}
export function closed(r, today) {
  for (let i = (r?.rules.length || 0) - 1; i >= 0; i--) {
    const c = r.rules[i];
    if (c.paused || c.from >= today || !c.days.length) continue;
    const next = r.rules[i + 1]?.from;
    const n = Math.min(
      Math.floor(
        elapsed(c, next && next < today ? next : today) / c.days.length,
      ),
      c.repeat ? Infinity : 1,
    );
    if (n < 1) continue;
    const start = ordinal(c.from);
    let end = start + n * c.days.length;
    for (const k of [...c.holds].sort()) if (ordinal(k) < end) end++;
    return { start, end, factor: 7 / (end - start) };
  }
}
export function planned(d, k) {
  return d.plans.find((p) => p.id === (d.schedule[k] ?? at(d.rotation, k)));
}
export function nextPlan(d, today) {
  for (let i = 1; i <= 365; i++) {
    const k = iso(ordinal(today) + i),
      p = planned(d, k);
    if (p) return "Next: " + p.name + " · " + (i === 1 ? "Tomorrow" : k);
  }
}
