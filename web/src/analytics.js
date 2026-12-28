import { muscles } from "./muscles.js";
// A local date ordinal avoids treating DST transitions as partial training days.
export function day(ms) {
  const d = new Date(ms);
  return Date.UTC(d.getFullYear(), d.getMonth(), d.getDate()) / 86400000;
}
export const iso = (n) => new Date(n * 86400000).toISOString().slice(0, 10);
export function period(key, today, rotation) {
  if (key === "ROTATION") return rotation;
  if (key === "WEEK") {
    const start = today - ((today + 3) % 7);
    return { start, end: start + 7, factor: 1 };
  }
  const avg = key === "28D AVG";
  return {
    start: today - (avg ? 27 : 6),
    end: today + 1,
    factor: avg ? 0.25 : 1,
  };
}
export function totals(history, lookup, range, now = Date.now()) {
  const map = {};
  if (!range) return map;
  const { start, end, factor } = range;
  for (const w of history) {
    const date = day(w.start);
    if (date < start || date >= end || w.start > now || w.end > now) continue;
    for (const x of w.ex) {
      const cat = lookup.get(x.name);
      for (const [region, weight] of Object.entries(
        muscles(x.name, cat?.primary || "", x.group || cat?.group || ""),
      )) {
        const m = (map[region] ??= {
          work: [],
          sessions: new Set(),
          days: new Set(),
          direct: 0,
          indirect: 0,
          total: 0,
          Frequency: 0,
          Direct: 0,
          failures: 0,
          warm: 0,
          miss: 0,
          rpe: [],
        });
        for (const s of x.sets) {
          if (!s.done) continue;
          if (s.t & 1) {
            m.warm++;
            continue;
          }
          if (!(s.r > 0 || s.duration > 0)) {
            m.miss++;
            continue;
          }
          m.work.push({ w, name: x.name, weight });
          m.sessions.add(w);
          m.days.add(date);
          if (weight >= 0.85) m.direct++;
          else m.indirect += weight;
          if (s.t & 32) m.failures++;
          if (s.rpe >= 1 && s.rpe <= 10) m.rpe.push(s.rpe);
          m.total += weight * factor;
          m.Direct = m.direct * factor;
          m.Frequency = m.sessions.size * factor;
        }
      }
    }
  }
  return map;
}
