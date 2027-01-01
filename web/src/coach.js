import { day, working, max, missed, fraction, id, set } from "./core.js";
import { lifts, plus } from "./blocks.js";
import { plates } from "./loading.js";
import { recommended } from "./taxonomy.js";

export const prompts = [
  "How can I improve my bench?",
  "Which muscles did I miss this week?",
  "Check my calories & protein",
  "Next session targets",
];

// Handle questions before routine search. Keep drafts separate from calendar assignments.
export function coachReply(q, d, today, bio, lookup, last, show) {
  const text = q.toLowerCase(),
    previous = d.chat?.at(-1);
  const liftOf = (s) => s?.toLowerCase().match(/bench|squat|deadlift/)?.[0];
  const lift =
    liftOf(q) ||
    d.chat
      ?.slice(-8)
      .reverse()
      .map((c) => liftOf(c.q))
      .find(Boolean);
  const name = lifts[lift],
    reply = (line, quick = []) => ({ advice: [line], quick });
  if (/calor|protein|kcal|steps|macros|tdee|\bbmr\b/.test(text)) {
    const lines = [
      bio.target
        ? bio.target + " kcal target · " + bio.maintenance + " kcal maintenance"
        : "Add body measurements in Profile for energy targets.",
    ];
    if (bio.w)
      lines.push(
        "Protein · " +
          Math.min(260, Math.max(100, Math.round(bio.w * 2))) +
          " g per day",
      );
    if (bio.steps) lines.push(bio.steps + " steps today");
    return { advice: lines };
  }
  if (
    /next (target|session|workout|weight|load)|progression|overload|\btarget\b/.test(
      text,
    ) &&
    !text.includes("build")
  )
    return;
  if (
    /missed muscles|lagging|weak muscles|miss.*week|least trained/.test(text)
  ) {
    const monday = plus(
      today,
      -((new Date(today + "T12:00:00").getDay() + 6) % 7),
    );
    const trained = new Set(
      d.history
        .filter((w) => day(w.start) >= monday && day(w.start) <= today)
        .flatMap((w) => working(w).map((s) => lookup.get(s.name)?.group)),
    );
    const absent = [
      "LEGS",
      "CHEST",
      "BACK",
      "SHOULDERS",
      "ARMS",
      "CORE",
    ].filter((g) => !trained.has(g));
    return reply(
      absent.length
        ? "No direct working sets logged since Monday for " + absent.join(", ")
        : "All six major groups have recorded work this week.",
      absent.slice(0, 3).map((g) => "Build a " + g.toLowerCase() + " workout"),
    );
  }
  if (/deload|recovery|periodization|taper|bracing|frequency/.test(text))
    return reply(
      /bracing/.test(text)
        ? "Brace around your torso before the rep and reset between reps."
        : /frequency/.test(text)
          ? "Check Body Overview → Frequency for separate training days. Spread comparable work across the rotation."
          : "Compare several sessions before changing loads. During a taper, reduce accessory work and retain brief technique practice. Check Calendar for planned lighter days.",
    );
  if (lift && /alternative|swap|replace|accessor/.test(text)) {
    const choices = recommended(
      [...lookup.values()],
      lookup.get(name) || { name },
      last,
    );
    return reply(
      choices
        .slice(0, 4)
        .map((x) => x.name)
        .join(" · ") || "No matching variations found.",
    );
  }
  if (
    lift &&
    /stuck|sticking|lockout|off (the )?(floor|chest)|bottom|weak point/.test(
      text,
    )
  ) {
    const tips = {
      bench: [
        "Pause on the chest and keep your upper back tight.",
        "Try close-grip bench for lockout.",
      ],
      squat: [
        "Use paused squats and maintain your brace out of the bottom.",
        "Keep the bar over midfoot as you stand.",
      ],
      deadlift: [
        "Pull the slack out before pushing the floor away.",
        "Practise paused pulls below the knee.",
      ],
    };
    return reply(tips[lift][/lockout/.test(text) ? 1 : 0], [
      "Build a " + lift + " workout",
      "Alternatives for " + lift,
    ]);
  }
  if (
    lift &&
    /improve|stronger|increase/.test(text) &&
    !/workout|build/.test(text)
  )
    return reply("Focus your " + lift + " on a 1RM or rep strength?", [
      "1RM",
      "Rep strength",
      "Sticking point",
    ]);
  const best = () =>
    d.history.reduce(
      (n, w) =>
        working(w).reduce(
          (a, s) =>
            s.name === name && !(s.t & 88) && !missed(s)
              ? Math.max(a, max(s, d.formula))
              : a,
          n,
        ),
      0,
    );
  const load = (f) => {
    const target = estimate * f;
    return target >= d.bar ? plates(d, target, [], true)?.total || 0 : 0;
  };
  const estimate = lift ? best() : 0;
  if (
    /warm[ -]?up|rpe|%|prilepin|1rm|1 rm|rep strength|my (squat|bench|deadlift)/.test(
      text,
    ) &&
    !/workout|build|session/.test(text)
  ) {
    if (!lift)
      return reply(
        "Choose a lift to use your own history.",
        Object.keys(lifts).map((l) => l + " " + q),
      );
    if (!estimate)
      return reply("Log a qualifying set of " + name + " to calculate loads.");
    const intro = name + " · estimated 1RM " + show(estimate);
    if (/warm[ -]?up/.test(text))
      return {
        advice: [
          intro,
          [...new Set([d.bar, ...[0.3, 0.45, 0.6, 0.75, 0.85].map(load)])]
            .filter((v) => v > 0 && v < estimate)
            .map(show)
            .join(" → "),
        ],
      };
    const reps = Number(
        text.match(/(\d+)\s*reps?/)?.[1] || (/rep strength/.test(text) ? 6 : 1),
      ),
      effort = Number(text.match(/rpe\s*(\d+(?:\.5)?)/)?.[1] || 8);
    if (reps < 1 || reps > 10 || effort < 6 || effort > 10)
      return reply("Use 1–10 reps and RPE 6–10 for a load estimate.");
    const w = load(fraction(reps, effort));
    return {
      advice: [
        intro,
        w
          ? show(w) + " × " + reps + " at RPE " + effort + " · estimate"
          : "No compatible load found.",
      ],
      quick: [
        "Build a " + lift + " peaking workout",
        "Warm-up ramp for " + lift,
      ],
    };
  }
  const modify =
    /make it heavier|higher volume|more reps|more volume|lower rep/.test(text);
  const group = text
    .match(/\b(chest|legs|back|shoulders|arms|core)\b/)?.[1]
    ?.toUpperCase();
  if (!modify && !/build|peak|hypertrophy|high volume/.test(text)) return;
  const heavy = /heavier|powerlift|peak|1rm|lower rep/.test(text);
  const source = modify
    ? d.chat
        ?.slice()
        .reverse()
        .find((c) => c.p)
        ?.p.ex.map((x) => x.name)
    : null;
  const first = liftOf(q) ? name : undefined;
  const region = group || lookup.get(first)?.group;
  const choices = [...lookup.values()]
    .filter((x) => x.group === region)
    .sort(
      (a, b) =>
        Number(last.has(b.name)) - Number(last.has(a.name)) ||
        Number(b.compound) - Number(a.compound),
    );
  const names =
    source ||
    [...new Set([first, ...choices.map((x) => x.name)].filter(Boolean))].slice(
      0,
      4,
    );
  if (!names.length) return;
  const ex = names.map((n, i) => {
    const prior = last
      .get(n)
      ?.sets.find((s) => s.done && !(s.t & 89) && !missed(s));
    const rows =
      heavy && i === 0
        ? [
            [0.9, 1],
            [0.82, 3],
            [0.82, 3],
          ]
        : Array.from({ length: 3 }, () => [0.7, 10]);
    return {
      name: n,
      group: lookup.get(n)?.group,
      sets: rows.map(([f, r]) =>
        set(n === name && estimate ? load(f) : prior?.r >= r ? prior.w : 0, r),
      ),
    };
  });
  return {
    p: {
      id: id(),
      name:
        (first || region || previous?.p?.name || names[0]) +
        (heavy ? " · Power" : " · Volume"),
      folder: "Coach",
      ex,
    },
    advice: [
      "Review loads before starting. Unavailable targets are left blank.",
    ],
    quick: ["Make it heavier", "More volume"],
  };
}
