import { day, clearEx, id, working } from "./core.js";
export const phases = {
  "Hard Cut": -500,
  Cut: -300,
  Maintain: 0,
  "Lean Bulk": 250,
  Bulk: 500,
};
export function energy(d, today, lookup = new Map()) {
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
  const lean = Math.round((w - Math.round((w * bf) / 10) / 10) * 10) / 10;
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
      const seconds = (t.end - t.start - (t.excludedMs || 0)) / 1000,
        sets = t.ex.flatMap((x) =>
          x.sets
            .filter((s) => s.done && s.w <= 500)
            .map(
              () =>
                lookup.get(x.name)?.met ??
                inferMet(x.name, x.group || lookup.get(x.name)?.group),
            ),
        );
      const mets = sets;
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
    target: Math.max(
      1200,
      maintenance + (d.customDelta ?? phases[d.phase] ?? 0),
    ),
  };
}
export function replacementSets(history, name, role = null) {
  for (const w of history) {
    const sets = w.ex
      .find((x) => x.name.toLowerCase() === name.toLowerCase())
      ?.sets.filter(
        (s) =>
          s.done &&
          (role == null ? !(s.t & 25) : (s.t & 95) === role) &&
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

export function estimateBodyFat({ w, height, waist, neck, hip }, sex) {
  if (!sex || !(w > 20 && height > 100 && waist > 30 && neck > 15)) return;
  const female = sex === "Female",
    circumference = +waist + (female ? +hip : 0) - neck;
  if (!(circumference > 1)) return;
  const lbs = w * 2.2046226218,
    inches = waist / 2.54;
  const army = female
    ? -9.15 - 0.015 * lbs + 1.27 * inches
    : -26.97 - 0.12 * lbs + 1.99 * inches;
  const density = female
    ? 1.29579 - 0.35004 * Math.log10(circumference) + 0.221 * Math.log10(height)
    : 1.0324 -
      0.19077 * Math.log10(circumference) +
      0.15456 * Math.log10(height);
  if (density <= 0) return;
  const round = (v) => Math.round(v * 10) / 10,
    clamp = (v) => round(Math.min(60, Math.max(3, v)));
  const a = clamp(army),
    n = clamp(495 / density - 450),
    bf = round((a + n) / 2),
    fat = round((w * bf) / 100);
  return { army: a, navy: n, bf, fat, lean: round(w - fat) };
}
function inferMet(name, group) {
  if (
    /squat|deadlift|clean|snatch|thruster|burpee|kettlebell swing/i.test(name)
  )
    return 6.2;
  if (
    /bench|row|pull[ -]up|pulldown|overhead press|lunge|leg press|dip/i.test(
      name,
    )
  )
    return 5.5;
  return (
    {
      CARDIO: 8.5,
      LEGS: 5.8,
      BACK: 5.2,
      CHEST: 5,
      CORE: 4,
      SHOULDERS: 4.5,
      ARMS: 3.8,
      FULL_BODY: 6,
    }[group] || 4.5
  );
}
export function weekReport(d, today, lookup, weight, steps) {
  const date = new Date(today + "T12:00:00"),
    count = ((date.getDay() + 6) % 7) + 1;
  date.setDate(date.getDate() + 1 - count);
  const from = day(date);
  date.setDate(date.getDate() + 7);
  const until = day(date);
  const workouts = d.history.filter(
    (w) => day(w.end) >= from && day(w.end) < until,
  );
  const mass = Math.max(40, Math.min(200, weight));
  let training = 0,
    prs = 0,
    volume = 0;
  for (const w of workouts) {
    const mets = [];
    for (const x of w.ex)
      for (const s of x.sets.filter((v) => v.done)) {
        mets.push(lookup.get(x.name)?.met ?? 5.2);
        if (s.pr?.length) prs++;
        if (!(s.t & 1)) volume += s.r * s.w;
      }
    const met = mets.length ? mets.reduce((a, b) => a + b) / mets.length : 5;
    training += Math.round(
      (met * mass * Math.max(300000, w.end - w.start - (w.excludedMs || 0))) /
        3600000,
    );
  }
  return {
    from,
    workouts: workouts.length,
    prs,
    volume,
    training: weight ? training : null,
    walk: weight ? Math.round((steps * 0.04 * mass) / 75) * count : null,
  };
}

// Same group and MET defaults as ExerciseDbLoader. Local identities always win.
export function onlineCatalog(items, existing) {
  const seen = new Set(existing.map((x) => x.name.trim().toLowerCase()));
  const groups = {
    CHEST: ["chest"],
    BACK: ["lats", "middle back", "lower back", "traps", "neck"],
    LEGS: [
      "quadriceps",
      "hamstrings",
      "glutes",
      "calves",
      "abductors",
      "adductors",
    ],
    SHOULDERS: ["shoulders"],
    ARMS: ["biceps", "triceps", "forearms"],
    CORE: ["abdominals"],
  };
  const title = (s) => s.charAt(0).toUpperCase() + s.slice(1);
  const out = [];
  for (const x of items) {
    const name = x.name?.trim(),
      key = name?.toLowerCase();
    if (!key || seen.has(key) || Object.hasOwn(Object.prototype, key)) continue;
    seen.add(key);
    const category = x.category?.toLowerCase(),
      primary = x.primaryMuscles?.[0] || "",
      equipment = x.equipment?.trim() || "bodyweight",
      compound = x.mechanic?.toLowerCase() === "compound";
    const group =
      category === "cardio"
        ? "CARDIO"
        : Object.keys(groups).find((g) =>
            groups[g].includes(primary.toLowerCase()),
          ) || "FULL_BODY";
    const met =
      category === "cardio"
        ? 8.5
        : category === "plyometrics"
          ? 7.5
          : ["olympic weightlifting", "strongman", "powerlifting"].includes(
                category,
              )
            ? 6.5
            : category === "stretching"
              ? 2.5
              : compound
                ? group === "LEGS"
                  ? 6
                  : ["barbell", "kettlebells", "dumbbell"].includes(equipment)
                    ? 5.8
                    : 5
                : group === "CORE"
                  ? 4
                  : equipment === "body only"
                    ? 4.8
                    : 3.8;
    out.push({
      name,
      group,
      primary: title(primary),
      secondary: (x.secondaryMuscles || []).slice(0, 4).map(title).join(", "),
      equipment,
      compound,
      met,
      instructions: (x.instructions || []).join("\n"),
    });
  }
  return out;
}
