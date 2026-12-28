import rules from "../../app/src/main/resources/movements.json" with { type: "json" };
const patterns = rules.map(([family, movement, muscle, type, re]) => ({
  family,
  movement,
  muscle,
  type,
  re: new RegExp("(^| )(" + re + ")( |$)"),
}));
export const words = (name) =>
  name
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, " ")
    .trim()
    .replace(/\bdb\b/g, "dumbbell")
    .replace(/\bbb\b/g, "barbell")
    .replace(/\brdl\b/g, "romanian deadlift")
    .replace(/\bohp\b/g, "overhead press")
    .replace(/\bkb\b/g, "kettlebell");
export function classify(x) {
  const n = words(x.name),
    tokens = new Set(n.split(" ")),
    pick = (list, other = "") =>
      list.split(" ").find((t) => tokens.has(t)) || other;
  const rule = patterns.find((p) => p.re.test(n));
  const family = rule?.family || "unknown",
    movement = rule?.movement || "";
  const grip = pick(
    "close narrow wide medium neutral reverse hammer",
    "standard",
  );
  const primary = (
    x.primary ||
    x.primaryMuscle ||
    rule?.muscle ||
    x.group ||
    ""
  ).toLowerCase();
  const equipment = pick(
    "smith dumbbell kettlebell machine cable barbell band",
    x.equipment?.toLowerCase() || "",
  );
  const angle = pick(
    "incline decline floor",
    movement === "horizontal press" ? "flat" : "",
  );
  const variation = pick(
    "front hack box paused pause deficit rack sumo reverse chains bands band powerlifting partial pin board pushdown",
  );
  return {
    family,
    movement,
    primary,
    secondary: x.secondary || x.secondaryMuscles || "",
    equipment,
    angle,
    grip,
    stance: pick("sumo conventional staggered"),
    unilateral: /\b(single|one|alternating)\b/.test(n),
    compound: rule?.type
      ? rule.type === "compound"
      : (x.compound ?? x.isCompound),
    variation,
    alias: n,
  };
}
const weights = {
  family: 30,
  movement: 25,
  muscle: 20,
  mechanics: 10,
  equipment: 5,
  history: 10,
};
export function recommended(list, source, last) {
  const a = classify(source),
    seen = new Set([a.alias.split(" ").sort().join(" ")]);
  return list
    .map((x) => {
      const b = classify(x),
        same = b.movement === a.movement && !!a.movement;
      if (
        a.movement
          ? !same || a.compound !== b.compound
          : !source.group || source.group !== x.group
      )
        return null;
      const muscle =
        a.primary === b.primary
          ? 1
          : a.family === b.family
            ? 0.8
            : a.primary && b.secondary.toLowerCase().includes(a.primary)
              ? 0.65
              : 0.5;
      const mechanics =
        (a.angle === b.angle ? 0.5 : 0) +
        (a.stance === b.stance ? 0.05 : 0) +
        (a.grip === b.grip ? 0.1 : 0) +
        (a.unilateral === b.unilateral ? 0.15 : 0) +
        (a.variation === b.variation ? 0.2 : 0);
      const score =
        weights.family * (a.family === b.family && !!a.movement) +
        weights.movement * same +
        weights.muscle * muscle +
        weights.mechanics * mechanics +
        weights.equipment * (a.equipment === b.equipment) +
        weights.history * last.has(x.name) -
        (["bands", "chains", "band"].includes(b.variation) &&
        a.variation !== b.variation
          ? 12
          : 0);
      return { x, score, key: b.alias.split(" ").sort().join(" ") };
    })
    .filter(Boolean)
    .sort((a, b) => b.score - a.score || a.x.name.localeCompare(b.x.name))
    .filter(({ key }) => !seen.has(key) && seen.add(key))
    .slice(0, 7)
    .map((r) => r.x);
}
