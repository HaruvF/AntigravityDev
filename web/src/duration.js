function median(a) {
  if (!a.length) return 0;
  a.sort((x, y) => x - y);
  return (a[Math.floor(a.length / 2)] + a[Math.floor((a.length - 1) / 2)]) / 2;
}
export function duration(plan, history) {
  if (!plan?.id) return;
  const planned = plan.ex.flatMap((x) => x.sets),
    work = planned.filter((s) => !(s.t & 1)).length,
    warm = planned.length - work;
  if (!work) return;
  const names = JSON.stringify(plan.ex.map((x) => x.name).sort());
  const samples = [];
  for (const w of history
    .filter((w) => w.source === plan.id)
    .sort((a, b) => b.start - a.start)) {
    const elapsed = (w.end - w.start - (w.excludedMs||0)) / 60000;
    if (!(elapsed >= 5 && elapsed <= 300) || w.end > Date.now()) continue;
    const done = w.ex.flatMap((x) =>
      x.sets
        .filter((s) => s.done && (s.r > 0 || s.duration > 0))
        .map((s) => ({ ...s, name: x.name })),
    );
    if (JSON.stringify([...new Set(done.map((s) => s.name))].sort()) !== names)
      continue;
    const diff = work - done.filter((s) => !(s.t & 1)).length,
      ramp = warm - done.filter((s) => s.t & 1).length;
    if (Math.abs(diff) > work * 0.25 || Math.abs(ramp) > Math.max(3, warm))
      continue;
    const timed = done
      .filter((s) => s.completedAt >= w.start && s.completedAt <= w.end)
      .sort((a, b) => a.completedAt - b.completedAt);
    const gaps = timed
      .slice(1)
      .map((s, i) => ({
        gap: (s.completedAt - timed[i].completedAt) / 60000,
        same: s.name === timed[i].name,
        warm: s.t & 1,
      }));
    if (
      gaps.some((x) => x.gap > (x.same ? 15 : 25)) ||
      w.end - timed.at(-1)?.completedAt > 1200000
    )
      continue;
    const gap = (n) =>
      median(
        gaps
          .filter((x) => x.same && x.warm === n && x.gap > 0)
          .map((x) => x.gap),
      );
    samples.push(
      elapsed +
        Math.min(
          0.2 * elapsed,
          Math.max(-0.2 * elapsed, diff * gap(0) + ramp * gap(1)),
        ),
    );
    if (samples.length === 12) break;
  }
  const center = median(samples),
    mad = median(samples.map((x) => Math.abs(x - center)));
  const clean = samples.filter(
    (x) => Math.abs(x - center) <= Math.max(10, 3 * mad),
  );
  if (clean.length < 3) return;
  const i = Math.floor(clean.length / 5),
    low = Math.floor(clean[i] / 5) * 5,
    high = Math.ceil(clean.at(-1 - i) / 5) * 5;
  return "≈ " + low + (high === low ? "" : "–" + high) + " min";
}
