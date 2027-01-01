import { plates } from "./loading.js";
import {
  key,
  observe,
  working,
  max,
  assisted,
  missed,
  units,
  day,
} from "./core.js";
const DAY = 86400000;
const special =
  /\b(deload|de-load|maintenance|recovery|technique|amrap|drops? ?sets?|tempo|speed work|fixed|test day|1rm)\b|%|\d+\s*[x×]\s*\d+(?!\d|\s*[-–—])/i;
export function repRange(notes = "") {
  const m =
    /(?:^|[^\d.])(\d{1,2})\s*[-–—]\s*(\d{1,2})(?!\d|\s*(?:kg|lb|s\b|sec|min|%))/i.exec(
      notes,
    );
  if (
    m &&
    /\b(rpe|rir|rest|tempo|pause|seconds?|minutes?)\s*[:=]?\s*$/i.test(
      notes.slice(0, m.index + 1),
    )
  )
    return null;
  return m && +m[1] >= 1 && +m[2] > +m[1] && +m[2] <= 30
    ? [+m[1], +m[2]]
    : null;
}
const mean = (xs) => xs.reduce((a, b) => a + b, 0) / xs.length;
function sample(w, x, rows, order, body, volume, formula) {
  const top = rows.filter((s) => s.t & 2);
  const main = top.length ? top : rows.filter((s) => !(s.t & 4));
  if (
    !main.length ||
    special.test(w.name + " " + (x.notes || "")) ||
    main.some(
      (s) =>
        !Number.isFinite(s.w) ||
        s.w < 0 ||
        s.w > 500 ||
        s.r < 0 ||
        s.r > 100 ||
        s.w !== main[0].w ||
        (s.duration || s.durationSeconds) > 0,
    )
  )
    return null;
  const range = repRange(x.notes),
    fixed = !range && !!w.source;
  const gaps = main
    .slice(1)
    .map((s, i) => s.completedAt - main[i].completedAt)
    .filter((t) => t >= 10000 && t <= 1800000);
  const reps = main.map((s) => s.r);
  return {
    substituted: !!(x.original || x.originalExercise || x.splitPart),
    time: w.start,
    main,
    body,
    volume,
    order,
    range,
    fixed,
    reps,
    weight: main[0].w,
    spacing: gaps.length ? mean(gaps) : null,
    total: reps.reduce((a, b) => a + b),
    miss: main.some((s) => missed(s) || (range && s.r < range[0])),
    roles: rows.map((s) => s.t & 6),
    supportMiss: rows.some((s) => !main.includes(s) && (missed(s) || s.t & 32)),
    failure: main.some((s) => s.t & 32),
    effort: main.every((s) => s.rpe >= 5 && s.rpe <= 10)
      ? mean(main.map((s) => s.rpe))
      : null,
    estimate: Math.max(
      ...main.map((s) => max({ ...s, name: x.name }, formula)),
    ),
    structure: JSON.stringify([
      rows.map((s) => s.t & 6),
      range,
      fixed,
      fixed ? main.map((s) => s.targetReps) : null,
    ]),
  };
}
export function load(name, w, d, kind, h) {
  const step = d.step,
    assist = assisted(name);
  if (!(w > 0 && step > 0 && step <= Math.max(5, w * 0.15))) return null;
  const next = Math.round((w + (assist ? -step : step)) * 1000) / 1000;
  if (next < 0) return null;
  if (
    !assist &&
    !/dumbbell|smith|machine|cable|kettlebell/i.test(name) &&
    (kind === "barbell" ||
      /barbell|^(bench|bench press|squat|deadlift)$/i.test(name))
  ) {
    if (!plates(d, next)) return null;
  } else {
    const known = h
      .map((x) => x.weight)
      .filter((n) => (assist ? n < w : n > w))
      .sort((x, y) => Math.abs(x - w) - Math.abs(y - w))[0];
    if (known != null)
      return Math.abs(known - w) <= Math.max(5, w * 0.15) ? known : null;
  }
  return next;
}
export function attempt(rows, time, band) {
  const first = rows[0]?.intent;
  if (
    !first ||
    first.rule !== "READY" ||
    !(first.step > 0) ||
    !first.batch ||
    rows.some((s) => {
      const p = s.intent;
      return (
        !p ||
        p.batch !== first.batch ||
        p.rule !== first.rule ||
        p.step !== first.step ||
        !Number.isFinite(p.sourceTime) ||
        p.row !== String(s.id) ||
        p.sourceTime >= time ||
        p.name !== first.name ||
        p.band !== band ||
        p.count !== rows.length ||
        p.role !== (s.t & 95) ||
        p.load !== s.w ||
        s.w > 500 ||
        s.r > 100 ||
        p.reps !== s.targetReps ||
        !s.done ||
        s.duration ||
        s.t & 1
      );
    })
  )
    return null;
  return { step: first.step, hit: rows.every((s) => !missed(s)) };
}
function evaluate(name, h, d, kind, interrupted, evidence) {
  const [a, b, c] = h,
    assist = assisted(name),
    cut = /cut/i.test(d.phase),
    last = h.at(-1);
  const down = (x, y) =>
    x.miss ||
    (assist ? x.weight > y.weight : x.weight < y.weight) ||
    (x.weight === y.weight &&
      (x.total < y.total ||
        x.reps.at(-1) < y.reps.at(-1) ||
        Math.min(...x.reps) < Math.min(...y.reps) ||
        Math.max(...x.reps) < Math.max(...y.reps)));
  const easier = (x, y) =>
    x.effort != null && y.effort != null && y.effort - x.effort >= 0.5;
  const falling = down(a, b),
    worse = c && falling && down(b, c),
    rising = c && easier(b, a) && easier(c, b);
  const late = a.reps.at(-1) + 2 <= b.reps.at(-1) && a.reps[0] >= b.reps[0];
  const context =
    Math.abs(a.order - b.order) > 1 ||
    (a.spacing && b.spacing && a.spacing < b.spacing * 0.75);
  const losing =
    a.time - last.time >= 7 * DAY &&
    a.body &&
    last.body &&
    a.body <= last.body * 0.99;
  const gain =
    !falling &&
    (a.total > b.total ||
      a.reps.at(-1) > b.reps.at(-1) ||
      easier(a, b) ||
      (a.weight !== b.weight && a.total >= b.total) ||
      (b.estimate > 0 && a.estimate > b.estimate * 1.015));
  const gap = h.slice(1).some((y, i) => h[i].time - y.time > 21 * DAY);
  const inconsistent = h
    .slice(1, 3)
    .some(
      (y, i) =>
        h[i].time - y.time > 21 * DAY ||
        Math.abs(h[i].total - y.total) > Math.max(3, y.total * 0.5) ||
        Math.abs(h[i].weight - y.weight) > Math.max(5, y.weight * 0.15),
    );
  const uncertain = interrupted || inconsistent || a.supportMiss;
  const steady = h.every(
    (x) =>
      x.weight === a.weight &&
      !x.miss &&
      Math.abs(x.total - a.total) <= 1 &&
      !easier(a, x) &&
      !easier(x, a) &&
      Math.abs(x.order - a.order) <= 1,
  );
  const risk =
    worse &&
    (rising || late || a.volume > b.volume * 1.2 || (b.miss && a.miss));
  const cap = a.range?.[1],
    success = cap && a.reps.every((r) => r >= cap);
  const backed =
    c &&
    a.time - b.time <= 21 * DAY &&
    b.time - c.time <= 21 * DAY &&
    b.weight === a.weight &&
    c.weight === a.weight &&
    !b.miss &&
    !c.miss &&
    b.reps.every((r) => r >= (a.range?.[0] || 1)) &&
    a.total >= b.total &&
    b.total >= c.total;
  const repeated =
    a.failure &&
    b.failure &&
    backed &&
    a.total > c.total &&
    [a, b].every((x) => x.main.every((s) => s.targetReps != null));
  const candidate =
    success &&
    backed &&
    !falling &&
    !context &&
    !rising &&
    !uncertain &&
    (!a.failure || repeated) &&
    (!cut || gain || b.reps.every((r) => r >= cap))
      ? load(name, a.weight, d, kind, h)
      : null;
  const attributable = evidence.filter(
    (x) => !x.substituted && x.main[0].intent?.name === name,
  );
  const matching = attributable
    .map((x) => attempt(x.main, x.time, a.range?.join("-") || ""))
    .filter(
      (p) =>
        p &&
        candidate != null &&
        Math.abs(p.step - Math.abs(candidate - a.weight)) < 0.001,
    );
  const hits = matching.filter((p) => p.hit).length;
  const cautious = matching.length >= 3 && hits * 2 < matching.length;
  let next = cautious ? null : candidate;
  if (cautious) {
    const smaller = attributable
      .map((x) => attempt(x.main, x.time, a.range?.join("-") || ""))
      .filter((p) => p?.hit && p.step < matching[0].step - 0.001)
      .sort((a, b) => a.step - b.step)[0];
    if (smaller) {
      const target = a.weight + (assist ? -smaller.step : smaller.step);
      if (
        target >= 0 &&
        (kind === "barbell" || /barbell/i.test(name)
          ? plates(d, target)
          : evidence.some((x) => Math.abs(x.weight - target) < 0.001))
      )
        next = target;
    }
  }
  const plateau =
    h.length >= 4 &&
    a.time - last.time >= 14 * DAY &&
    steady &&
    !gap &&
    !a.fixed &&
    !gain &&
    !cut &&
    !losing &&
    !context &&
    !uncertain &&
    h.every((x) => x.total >= a.total && x.reps.at(-1) >= a.reps.at(-1));
  const status =
    context && falling
      ? "TEMPORARY"
      : risk ||
          (rising &&
            !gain &&
            a.weight === b.weight &&
            a.volume > b.volume * 1.2)
        ? "FATIGUE"
        : worse
          ? "DECLINING"
          : falling
            ? "TEMPORARY"
            : next != null
              ? "READY"
              : gain
                ? "IMPROVING"
                : plateau
                  ? "PLATEAU"
                  : "MAINTAINING";
  const ready = status === "READY",
    add =
      !a.fixed &&
      !a.failure &&
      !rising &&
      !uncertain &&
      !context &&
      !success &&
      ["IMPROVING", "MAINTAINING"].includes(status) &&
      !losing &&
      !cut &&
      (a.range != null ||
        (Math.min(...a.reps) >= 3 &&
          Math.max(...a.reps) < 15 &&
          a.effort != null &&
          a.effort < 9.5));
  const kg = ready ? next : a.weight;
  const sets = a.reps.map((r, i) => ({
    w: kg,
    r: ready
      ? a.range[0]
      : add && i === a.reps.lastIndexOf(Math.min(...a.reps))
        ? r + 1
        : r,
  }));
  const weight =
    kg === 0 && !assist
      ? "BW"
      : units(kg, d.unit) + " " + d.unit + (assist ? " assistance" : "");
  const label =
    {
      FATIGUE: "Consider a lighter session or one fewer set.",
      DECLINING: "Repeated decline. Allow more rest before reducing load.",
      TEMPORARY: "Repeat the planned target with full rest.",
      READY:
        "Next: " +
        weight +
        " × " +
        sets[0].r +
        (sets.length === 1
          ? " (one set)"
          : " across " + sets.length + " sets."),
      PLATEAU: "Possible plateau across " + h.length + " comparable sessions.",
    }[status] ||
    (losing && steady
      ? "Strength maintained while body weight decreased."
      : add
        ? weight + " × " + sets.map((s) => s.r).join(", ")
        : a.fixed
          ? "Keep the programmed target."
          : "Maintain " + weight + " and repeat the target.");
  const reason = ready
    ? "All sets reached " +
      cap +
      " reps." +
      (a.failure ? " Confirm after repeated successful failure sets." : "")
    : uncertain
      ? "Confirm the target after another comparable session."
      : context
        ? "Order or time between sets changed."
        : rising
          ? "Effort rose across comparable sessions."
          : a.miss
            ? "The last session missed prescribed reps."
            : a.failure
              ? "Failure recorded. Keep load steady."
              : losing && steady
                ? "Relative strength improved at similar absolute load."
                : gain
                  ? "Performance improved across comparable sets."
                  : "Based on " + h.length + " comparable sessions.";
  return {
    name,
    sets,
    label,
    status,
    reason: matching.length
      ? "Completed " +
        hits +
        " of " +
        matching.length +
        " comparable targets after a " +
        units(matching[0].step, d.unit) +
        " " +
        d.unit +
        " step." +
        (cautious
          ? next == null
            ? " Repeat before increasing."
            : " Use the smaller proven step."
          : "")
      : reason,
    equipmentStep: d.step,
    canApply: ready || add,
    variation: a.main[0].t & 24,
    top: !!(a.main[0].t & 2),
    prior: a.weight,
    roles: a.roles,
    range: a.range,
    time: a.time,
    priority: ready || worse ? 90 : add ? 65 : 40,
  };
}
export function recommendations(d, lookup = new Map(), now = Date.now()) {
  const by = new Map(),
    logs = (d.logs || [])
      .filter((l) => Number.isFinite(l.w) && l.w > 0)
      .sort((a, b) => b.day.localeCompare(a.day));
  for (const w of [...d.history].sort((a, b) => b.start - a.start)) {
    if (
      w.end == null ||
      w.end > now ||
      w.start > now ||
      now - w.start > 120 * DAY
    )
      continue;
    const body = logs.find(
      (l) => l.day <= day(w.start) && l.day >= day(w.start - 21 * DAY),
    )?.w;
    const volume = w.ex.reduce(
      (n, x) => n + x.sets.filter((s) => s.done && !(s.t & 1)).length,
      0,
    );
    w.ex.forEach((x, i) => {
      const rows = x.sets.filter((s) => s.done && !(s.t & 1));
      if (!rows.length) return;
      const list = by.get(x.name) || [];
      if (list.length >= 32) return;
      const variation = (list[0]?.main[0]?.t ?? rows[0].t) & 24;
      const matching = rows.filter((s) => (s.t & 24) === variation);
      if (!matching.length) return;
      list.push(sample(w, x, matching, i, body, volume, d.formula));
      by.set(x.name, list);
    });
  }
  const result = [];
  for (const [name, list] of by) {
    if (!list[0] || now - list[0].time > 28 * DAY) continue;
    const h = list.filter((x) => x?.structure === list[0].structure);
    if (h.length >= 2)
      result.push(
        evaluate(
          name,
          h.slice(0, 6),
          d,
          lookup.get(name)?.equipment,
          list[1]?.structure !== list[0].structure ||
            now - list[0].time > 14 * DAY,
          h,
        ),
      );
  }
  if (
    result.filter((x) => ["FATIGUE", "DECLINING"].includes(x.status)).length >=
    2
  )
    for (const x of result)
      if (
        x.status === "DECLINING" &&
        result.some(
          (y) =>
            x !== y &&
            ["DECLINING", "FATIGUE"].includes(y.status) &&
            Math.abs(x.time - y.time) <= 7 * DAY,
        )
      ) {
        x.status = "FATIGUE";
        x.label = "Several lifts are down. Consider a lighter session.";
      }
  return new Map(
    result.sort((a, b) => b.priority - a.priority).map((x) => [x.name, x]),
  );
}
export function targetFor(w, x, t) {
  if (
    !t ||
    x.original ||
    special.test(w.name + " " + (x.notes || "")) ||
    (w.source && !repRange(x.notes))
  )
    return null;
  const rows = x.sets.filter(
    (s) => !(s.t & 5) && (s.t & 24) === t.variation && !!(s.t & 2) === t.top,
  );
  const roles = x.sets
    .filter((s) => !(s.t & 1) && (s.t & 24) === t.variation)
    .map((s) => s.t & 6);
  if (
    !rows.length ||
    String(roles) !== String(t.roles) ||
    (repRange(x.notes) && String(repRange(x.notes)) !== String(t.range)) ||
    x.sets.some((s) => s.done && (missed(s) || s.t & 32))
  )
    return null;
  if (
    t.canApply &&
    (rows.length !== t.sets.length ||
      rows.some(
        (s) =>
          s.done ||
          s.manualTarget !== false ||
          s.rpe != null ||
          s.t & 32 ||
          (s.w && Math.abs(s.w - t.prior) > 0.001),
      ))
  )
    return null;
  return { ...t, rows };
}
export function applyRecommendation(w, x, t) {
  const valid = targetFor(w, x, t);
  if (!valid?.canApply) return false;
  const batch = crypto.randomUUID();
  valid.rows.forEach((s, i) =>
    Object.assign(s, t.sets[i], {
      intent: {
        batch,
        row: String((s.id ??= crypto.randomUUID())),
        name: x.name,
        load: t.sets[i].w,
        reps: t.sets[i].r,
        role: s.t & 95,
        count: t.sets.length,
        step: Math.abs(t.sets[i].w - t.prior),
        rule: t.status,
        equipmentStep: t.equipmentStep,
        band: t.range?.join("-") || "",
        sourceTime: t.time,
      },
      targetReps: t.sets[i].r,
      manualTarget: true,
    }),
  );
  return true;
}

export function repTarget(d, x, cache) {
  const s = x.sets.find((s) => !s.done);
  if (!s || s.rpe != null || s.t & 101 || !(s.w > 0) || assisted(x.name))
    return;
  const notes = [d.active.notes, x.notes].join(" ");
  if (special.test(notes) || /\b(rpe|rir)\b/i.test(notes)) return;
  const range = repRange(notes),
    index = cache ? structuredClone(cache.index) : new Map(),
    name = key(x.name);
  let best = cache?.exact.get(JSON.stringify([x.name, s.t & 24, s.w])) || 0;
  for (const w of [...(cache ? [] : d.history)]
    .sort((a, b) => a.start - b.start)
    .concat(d.active)) {
    for (const row of working(w)
      .filter((r) => key(r.name) === name)
      .sort(
        (a, b) => (a.completedAt ?? Infinity) - (b.completedAt ?? Infinity),
      )) {
      const k = name + "|" + (row.t & 24);
      const prior = index.get(k)?.lastLoad;
      observe(index, row, d.formula);
      if (
        row.name === x.name &&
        Math.abs(row.w - s.w) < 0.0001 &&
        !((row.t ^ s.t) & 24) &&
        row.r <= 100 &&
        row.w <= 500 &&
        (!prior || row.w - prior <= 100) &&
        max(row, d.formula)
      )
        best = Math.max(best, row.r);
    }
  }
  const n = best + 1;
  if (
    !best ||
    n > 12 ||
    (range
      ? n < range[0] || n > range[1]
      : n > s.r || (s.targetReps > 0 && n > s.targetReps))
  )
    return;
  if (
    observe(
      index,
      { ...s, name: x.name, r: n, done: true },
      d.formula,
    ).includes(n + "RM")
  )
    return n;
}
