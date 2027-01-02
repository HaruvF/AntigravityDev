<script setup>
import {
  recommendations,
  targetFor,
  applyRecommendation,
} from "./progression.js";
import { max } from "./core.js";
import { summary as bioSummary, readGoals, saveGoals } from "./goals.js";
import { useExerciseOrder } from "./order.js";
import { colors, cyberPalette } from "./palette.js";
import { computed, ref, watch, nextTick, onMounted, toRaw } from "vue";
import {
  Dumbbell,
  CalendarDays,
  Settings2,
  Plus,
  ChevronLeft,
  ChevronRight,
  Ellipsis,
  Play,
  BookOpen,
  UserRound,
  Check,
  X,
  Search,
  Timer,
  History,
  Trophy,
  Folder,
  FolderPlus,
  Menu,
  Trash2,
  ChevronUp,
  ChevronDown,
  Sparkles,
  MessagesSquare,
  Download,
  Upload,
  Share2,
  Pause,
  Repeat2,
  Activity,
  Info,
  SquarePen,
  Medal,
  HeartPulse,
} from "@lucide/vue";
import {
  initial,
  copy,
  day,
  id,
  fmtTime,
  units,
  kg,
  names,
  set,
  plan,
  start,
  completed,
  working,
  volume,
  profile,
  refreshRecords,
  prescribe,
  useGhost,
  references,
  key,
  trophies,
  equippedTitle,
  unlock,
  clearEx,
  templateEx,
} from "./core";
import { save, verifyBackup, localBackup } from "./storage";
const verified = ref("");
localBackup(true)
  .then((raw) => {
    if (raw) verified.value = "Verified local backup";
  })
  .catch(() => {});
async function checkpoint() {
  try {
    const stamp = await verifyBackup(backup(d.value), restore);
    verified.value = "Verified local backup · " + stamp;
  } catch {
    verified.value = "Verification failed. Previous local backup retained.";
    message(verified.value);
  }
}
async function exportVerified() {
  const data = await localBackup();
  if (!data) return message("No verified backup yet.");
  const link = document.createElement("a");
  link.href = URL.createObjectURL(
    new Blob([data], { type: "application/json" }),
  );
  link.download = "RPE11-verified.json";
  link.click();
  setTimeout(() => URL.revokeObjectURL(link.href), 60000);
}
import { backup, restore, csv } from "./backup";
import catalog from "./catalog.json";
import presets from "./presets.json";
import { onlineCatalog } from "./native.js";
const syncing = ref(false);
async function syncExercises() {
  if (syncing.value) return;
  syncing.value = true;
  const controller = new AbortController(),
    timeout = setTimeout(() => controller.abort(), 15000);
  try {
    const response = await fetch(
      "https://raw.githubusercontent.com/yuhonas/free-exercise-db/main/dist/exercises.json",
      {
        signal: controller.signal,
        credentials: "omit",
        referrerPolicy: "no-referrer",
      },
    );
    if (!response.ok) throw Error();
    const entries = onlineCatalog(await response.json(), data.value);
    if (entries.length)
      d.value.synced = [...(d.value.synced || []), ...entries];
    message(
      entries.length
        ? entries.length + " new exercises saved offline"
        : "Exercise list up to date",
    );
  } catch {
    message("Sync unavailable. Your local exercises are unchanged.");
  } finally {
    clearTimeout(timeout);
    syncing.value = false;
  }
}
const cues = ref({});

import Effects from "./Effects.vue";
import { tones } from "./effects.json";
import {
  estimateBodyFat,
  weekReport,
  energy,
  coachPlan,
  phases,
  replacementSets,
} from "./native";
import { importCsv, liftTrend } from "./history";
import { phaseWeeks, streak } from "./core";
import TrainingPanel from "./TrainingPanel.vue";
import WorkoutPreview from "./WorkoutPreview.vue";
import * as B from "./blocks.js";
import { csvBlock } from "./blockFiles.js";
import RotationEditor from "./RotationEditor.vue";
import { at, planned, nextPlan } from "./rotation.js";
import ComparePeriods from "./ComparePeriods.vue";
import MusclePanel from "./MusclePanel.vue";
import { repTarget } from "./progression.js";
import { duration } from "./duration.js";
import WarmupTool from "./WarmupTool.vue";
import PlateTool from "./PlateTool.vue";
import { barbell } from "./loading.js";
import { searchCatalog, nextInGroup, roundRest } from "./session.js";
import SessionCard from "./SessionCard.vue";
import Collection from "./Collection.vue";
import catalogAwards from "../../ACHIEVEMENT_CATALOG.json";
import Anatomy from "./Anatomy.vue";
const props = defineProps(["saved"]);
const d = ref(props.saved || initial(copy(presets)));
const historyVersion = ref(0);
watch(
  () => d.value.history,
  () => historyVersion.value++,
  { deep: true },
);
const lifetime = computed(() => {
  void historyVersion.value;
  const index = new Map(),
    exact = new Map();
  refreshRecords(
    { history: toRaw(d.value.history), formula: d.value.formula },
    index,
    exact,
  );
  return { index, exact };
});
if (d.value.active) rateActive();
else void lifetime.value;
function rateActive() {
  const state = d.value;
  if (state.active && state.history[0]?.start > state.active.start)
    return refreshRecords(state);
  refreshRecords(
    { active: state.active, history: [], formula: state.formula },
    structuredClone(lifetime.value.index),
  );
}
watch(
  () => d.value.formula,
  () => refreshRecords(d.value),
);
const tab = ref("Train"),
  editing = ref(null),
  page = ref(""),
  modal = ref(""),
  previousPage = ref(""),
  planView = ref(null);
const workout = computed(() => editing.value || d.value.active),
  active = computed(() => !!d.value.active && !editing.value);
const now = ref(Date.now()),
  toast = ref(""),
  failure = ref(""),
  offline = ref(false),
  text = ref(""),
  group = ref("All"),
  folder = ref("All"),
  week = ref(0),
  sort = ref("Rarity");
const chosen = ref(),
  focus = ref(),
  currentSet = ref(),
  target = ref(),
  info = ref(),
  adding = ref(false),
  swap = ref(false),
  selection = ref(null),
  summary = ref(),
  fresh = ref([]),
  alias = ref(""),
  custom = ref(""),
  newGroup = ref("CHEST"),
  compound = ref(true);
const top = ref(0),
  back = ref(false),
  warm = ref(false),
  rebuild = ref(false),
  record = ref({}),
  fileInput = ref(),
  fileType = ref(""),
  reading = ref(false),
  filter = ref(""),
  count = ref(35),
  saving = ref(false);
const lift = ref(""),
  range = ref(d.value.recordsWindow ?? 30),
  liftSearch = ref("");
const performed = computed(() =>
  [...new Set(allSets.value.map((s) => s.name))]
    .sort()
    .filter((n) => n.toLowerCase().includes(liftSearch.value.toLowerCase())),
);
const trend = computed(() =>
  liftTrend(
    d.value.history,
    lift.value || performed.value[0],
    d.value.formula,
    range.value,
    new Date(today.value + "T23:59:59").getTime(),
  ),
);
const peak = computed(
  () => trend.value.slice().sort((a, b) => b.estimate - a.estimate)[0],
);
const nav = [
  ["Profile", UserRound, "Profile"],
  ["Train", Dumbbell, "Workout"],
  ["Coach", MessagesSquare, "Coach Chat"],
  ["History", History, "History"],
  ["Body", HeartPulse, "Body Overview"],
  ["Library", BookOpen, "Exercises"],
  ["Achievements", Trophy, "Achievements"],
  ["Settings", Settings2, "Settings"],
];
const drawer = ref(false),
  calendar = ref(false),
  effects = ref(),
  opened = ref([]),
  month = ref(0),
  draft = ref(""),
  question = ref(""),
  view = ref("Overview");
const theme = computed(
  () =>
    ({ Redline: "Cyberpunk", Hellfire: "Abyssal Metal" })[d.value.theme] ||
    d.value.theme,
);
const logo = computed(
  () =>
    "./" +
    ({ "Pastel Pop": "pastel", "Abyssal Metal": "metal", Forge: "metal" }[
      theme.value
    ] || "cyberpunk") +
    ".webp",
);
const title = computed(() =>
  page.value === "settings"
    ? "Settings"
    : nav.find(([k]) => k === tab.value)?.[2],
);
const bio = computed(() => energy(d.value, today.value, lookup.value));
const first = computed(() => {
  const t = new Date(today.value + "T12:00:00");
  t.setDate(1);
  t.setMonth(t.getMonth() + month.value);
  return t;
});
const dates = computed(() => {
  const t = new Date(first.value);
  const offset = (t.getDay() + 6) % 7;
  const days = new Date(t.getFullYear(), t.getMonth() + 1, 0).getDate();
  return Array.from({ length: offset + days }, (_, i) =>
    i < offset
      ? null
      : day(new Date(t.getFullYear(), t.getMonth(), i - offset + 1)),
  );
});
const folders = computed(() => [
  ...new Set([
    ...(d.value.folders || []),
    ...d.value.plans.map((p) => p.folder || "Uncategorized"),
  ]),
]);
const routines = (f) =>
  d.value.plans.filter((p) => (p.folder || "Uncategorized") === f);
function reorderFolder(f, n) {
  const list = folders.value.slice();
  move(list, list.indexOf(f), n);
  d.value.folders = list;
}
function reorderPlan(p, n) {
  const list = routines(p.folder),
    other = list[list.indexOf(p) + n];
  if (!other) return;
  const a = d.value.plans,
    i = a.indexOf(p),
    j = a.indexOf(other);
  [a[i], a[j]] = [a[j], a[i]];
}
function renameFolder(f) {
  const n = prompt("Rename folder", f)?.trim();
  if (!n || n === f) return;
  if (folders.value.includes(n)) return message("Choose a unique name.");
  d.value.folders = folders.value.map((x) => (x === f ? n : x));
  for (const p of routines(f)) p.folder = n;
  opened.value = opened.value.map((x) => (x === f ? n : x));
}
function erase(f) {
  if (!confirm("Delete folder " + f + "? Routines will move to Uncategorized."))
    return;
  d.value.folders = folders.value.filter((x) => x !== f);
  for (const p of routines(f)) p.folder = "Uncategorized";
}
function toggle(f) {
  opened.value = opened.value.includes(f)
    ? opened.value.filter((x) => x !== f)
    : [...opened.value, f];
}
function createFolder() {
  const f = draft.value.trim();
  if (!f || folders.value.includes(f))
    return message("Choose a unique folder name.");
  d.value.folders = [...folders.value, f];
  opened.value.push(f);
  modal.value = "";
}
let hold;
function long(p) {
  clearTimeout(hold);
  hold = setTimeout(() => {
    planView.value = p;
    modal.value = "move";
  }, 550);
}
function cancel() {
  clearTimeout(hold);
}
watch(
  () => page.value,
  (next) => {
    if (next === "details" && !Object.keys(cues.value).length)
      import("./cues.json")
        .then((m) => (cues.value = m.default))
        .catch(() => message("Exercise cues unavailable."));
  },
);
import { coachReply, prompts } from "./coach.js";
function ask() {
  const q = question.value.trim();
  if (!q) return;
  const answer = coachReply(
    q,
    d.value,
    today.value,
    bio.value,
    lookup.value,
    last.value,
    show,
  );
  if (answer) {
    d.value.chat ??= [];
    d.value.chat.push({ q, ...answer });
    question.value = "";
    nextTick(() => window.scrollTo(0, document.body.scrollHeight));
    return;
  }
  const questionOnly =
    /\b(next target|next session|next workout|target|progression|overload|next weight|next load)\b/i.test(
      q,
    ) && !/\bbuild\b/i.test(q);
  const p = questionOnly
    ? null
    : coachPlan(q, d.value.plans, d.value.history, targets.value);
  d.value.chat ??= [];
  const requested = [...targets.value.values()].filter((t) =>
    q.toLowerCase().includes(t.name.toLowerCase()),
  );
  const terms = q
    .toLowerCase()
    .split(/\W+/)
    .filter(
      (t) =>
        t.length > 2 &&
        ![
          "what",
          "the",
          "for",
          "next",
          "target",
          "session",
          "workout",
          "lift",
          "load",
          "weight",
          "overload",
          "progression",
          "should",
        ].includes(t),
    );
  const matching = requested.length
    ? requested
    : [...targets.value.values()].filter((t) =>
        terms.every((term) => t.name.toLowerCase().includes(term)),
      );
  const rows = questionOnly
    ? matching.slice(0, 4)
    : p?.ex.map((x) => targets.value.get(x.name)).filter(Boolean) || [];
  const advice = rows.map((t) => t.name + " · " + t.label + " " + t.reason);
  const plannedWork = d.value.active?.ex.some((x) => x.sets.some((s) => s.rx))
    ? d.value.active
    : todayPlan.value;
  if (questionOnly && plannedWork?.ex.some((x) => x.sets.some((s) => s.rx))) {
    const lines = plannedWork.ex.flatMap((x) => [
      ...new Set(
        x.sets
          .filter((s) => !s.done && !(s.t & 1) && s.rx)
          .map(
            (s) =>
              x.name +
              " · " +
              (s.w ? show(s.w) + " × " : "") +
              s.r +
              " · " +
              s.rx.text,
          ),
      ),
    ]);
    advice.splice(0, advice.length, ...lines);
  }
  if (questionOnly && !advice.length)
    advice.push("Log comparable sessions to see next targets.");
  d.value.chat.push({ q, p, advice });
  question.value = "";
  nextTick(() => window.scrollTo(0, document.body.scrollHeight));
}
function navigate(k) {
  drawer.value = false;
  if (k === "Settings") {
    page.value = "settings";
    return;
  }
  go(k);
}
function backFromEditor() {
  if (page.value === "details") {
    page.value = previousPage.value;
    return;
  }
  if (adding.value) {
    adding.value = false;
    swap.value = false;
    page.value = "";
    return;
  }
  if (confirm("Discard changes to this routine?")) go("Train");
}
function startNamed() {
  launch();
  d.value.active.name = draft.value.trim() || "Custom Session";
}
const earned = computed(() =>
  achieved.value.filter(([n]) => d.value.unlocks[n]),
);

const titleAward = computed(() =>
  earned.value.find((t) => t[4] === d.value.titleId),
);
const avatar = ref();
async function chooseAvatar(e) {
  const file = e.target.files[0];
  if (!file) return;
  try {
    const img = await createImageBitmap(file);
    const size = Math.min(img.width, img.height);
    const canvas = document.createElement("canvas");
    canvas.width = canvas.height = Math.min(size, 512);
    canvas
      .getContext("2d")
      .drawImage(
        img,
        (img.width - size) / 2,
        (img.height - size) / 2,
        size,
        size,
        0,
        0,
        canvas.width,
        canvas.height,
      );
    img.close();
    d.value.photo = canvas.toDataURL("image/jpeg", 0.92);
  } catch {
    message("Couldn’t open that photo.");
  }
  e.target.value = "";
}
const artFiles = import.meta.glob(
  "../../app/src/main/assets/achievements/*/*.png",
  {
    eager: true,
    query: "?url",
    import: "default",
  },
);
function artwork(t, i = trophies.indexOf(t)) {
  const key = theme.value.toLowerCase().replaceAll(" ", "-");
  return (
    artFiles[`../../app/src/main/assets/achievements/${key}/${t[4]}.png`] ||
    baseUrl + "medal_" + t[2].toLowerCase() + "_" + (i % 3) + ".svg"
  );
}
const meta = Object.fromEntries(catalogAwards.map((t) => [t.id, t]));
function progress(t) {
  const spec = meta[t[4]],
    target = spec.threshold === "weeklyGoal" ? d.value.goal : spec.threshold;
  const n = t[5](d.value, stats.value),
    unit = spec.category === "Strength" || t[4].startsWith("vol_");
  const fmt = (x) => (unit ? show(x) : x.toLocaleString());
  return {
    current: fmt(n),
    left: fmt(Math.max(0, target - n)),
    ratio: n / target,
  };
}
function feature(t) {
  const names = showcase.value.map((a) => a[0]);
  if (names.includes(t[0])) d.value.medals = names.filter((n) => n !== t[0]);
  else if (names.length < 3) d.value.medals = [...names, t[0]];
  else {
    d.value.medals = names;
    modal.value = "medals";
    return;
  }
  modal.value = "";
}
const medal = ref(null),
  showcase = computed(() => {
    const pins = (d.value.medals || [])
      .map((n) => earned.value.find((t) => t[0] === n))
      .filter(Boolean);
    return (pins.length ? pins : earned.value).slice(0, 3);
  });
const baseUrl = import.meta.env.BASE_URL;
const big = ["Bench press", "Deadlift", "Squat"];
const data = computed(() =>
    [...d.value.custom, ...catalog, ...(d.value.synced || [])].map((x) =>
      d.value.aliases?.[x.name] != null
        ? { ...x, aliases: d.value.aliases[x.name] }
        : x,
    ),
  ),
  lookup = computed(() => new Map(data.value.map((x) => [x.name, x])));
const groups = [...new Set(catalog.map((x) => x.group))].sort();

const estimate = computed(() =>
  estimateBodyFat(
    { ...record.value, w: kg(record.value?.w || 0, d.value.unit) },
    d.value.sex,
  ),
);
const weeklyReport = computed(() =>
  weekReport(d.value, today.value, lookup.value, bio.value.w, bio.value.steps),
);
function sampleWorkouts(rows) {
  d.value.history = [...d.value.history, ...rows].sort((a, b) => b.end - a.end);
  refreshRecords(d.value);
  message("Added " + rows.length + " workouts");
}
const stats = computed(() => profile(d.value.history, d.value.formula));
const allSets = computed(() => d.value.history.flatMap(working));
const last = computed(() => {
  const m = new Map();
  for (const w of d.value.history)
    for (const x of w.ex) if (!m.has(x.name)) m.set(x.name, x);
  return m;
});
const priorSessions = computed(() => {
  const byName = new Map();
  for (const session of d.value.history)
    for (const ex of session.ex) {
      const k = ex.name.trim().toLowerCase();
      if (!byName.has(k)) byName.set(k, []);
      const list = byName.get(k);
      if (list.length < 32) list.push({ ex: [ex] });
    }
  return byName;
});
const comparisons = computed(
  () =>
    new Map(
      (workout.value?.ex || []).map((x) => [
        x,
        references(
          priorSessions.value.get(x.name.trim().toLowerCase()) || [],
          x,
        ),
      ]),
    ),
);
const prior = (x, i) => comparisons.value.get(x)?.[i];
const sessionSets = computed(
  () => workout.value?.ex.flatMap((x) => x.sets) || [],
);
const logged = computed(() => sessionSets.value.filter((s) => s.done).length);
function lastWork(name) {
  return last.value
    .get(name)
    ?.sets.find((s) => s.done && !(s.t & 1) && s.r > 0);
}
const searches = computed(() => {
  const list = searchCatalog(data.value, text.value, group.value);
  return swap.value
    ? replacements(
        list,
        workout.value,
        focus.value,
        lookup.value,
        last.value,
        !text.value.trim() && group.value === "All",
      )
    : list;
});
watch([text, group], () => (count.value = 35));
const recent = computed(() =>
  d.value.history.filter((w) =>
    [w.name, ...w.ex.map((x) => x.name)]
      .join(" ")
      .toLowerCase()
      .includes(filter.value.toLowerCase()),
  ),
);
const today = computed(() => day(now.value));
const days = computed(() =>
  Array.from({ length: 7 }, (_, i) => {
    const a = new Date(today.value + "T12:00:00");
    a.setDate(a.getDate() + i - ((a.getDay() + 6) % 7) + week.value * 7);
    return day(a);
  }),
);
const trained = computed(
  () => new Set(d.value.history.map((w) => day(w.start))),
);
const weekCount = computed(
  () => d.value.history.filter((w) => days.value.includes(day(w.start))).length,
);
const weekly = computed(() =>
  Array.from({ length: 6 }, (_, i) => {
    const a = new Date(today.value + "T12:00:00");
    a.setDate(a.getDate() - ((a.getDay() + 6) % 7) - 7 * (5 - i));
    const k = day(a);
    return { label: date(k), value: stats.value.weekly[k] || 0 };
  }),
);
const chartMax = computed(() =>
  Math.max(...weekly.value.map((x) => x.value), 1),
);
watch(
  () => [historyVersion.value, d.value.logs, d.value.goal, d.value.phase],
  () => unlock(d.value, stats.value),
  { deep: true },
);
const achieved = computed(() =>
  trophies.slice().sort((a, b) => {
    const date = (x) => d.value.unlocks[x[0]] || 0,
      rank = (x) => ["Bronze", "Silver", "Gold", "Platinum"].indexOf(x[2]);
    return sort.value === "Date acquired"
      ? date(b) - date(a)
      : Number(!!date(b)) - Number(!!date(a)) || rank(b) - rank(a);
  }),
);
function date(v) {
  return new Date(
    typeof v === "string" ? v + "T12:00:00" : v,
  ).toLocaleDateString("en", { month: "short", day: "numeric" });
}
const weight = (n) => units(n, d.value.unit),
  show = (v) => weight(v).toLocaleString("en-US") + " " + d.value.unit,
  load = (v) => kg(+v, d.value.unit);
const remaining = computed(
  () =>
    d.value.active?.pause ||
    Math.max(0, Math.ceil(((d.value.active?.until || 0) - now.value) / 1000)),
);
const elapsed = computed(() =>
  fmtTime(
    Math.max(
      0,
      Math.floor(
        (now.value -
          (d.value.active?.start || now.value) -
          (d.value.active?.excludedMs || 0)) /
          1000,
      ),
    ),
  ),
);
const message = (() => {
  let timer;
  return (s) => {
    toast.value = s;
    clearTimeout(timer);
    timer = setTimeout(() => (toast.value = ""), 3200);
  };
})();
let queue = Promise.resolve();

let persisted = 0,
  queued = 0;
watch(
  () => {
    const { history, ...state } = d.value;
    return [historyVersion.value, state];
  },
  ([version, state]) => {
    const snapshot = copy(version !== persisted ? d.value : state);
    const job = ++queued;
    saving.value = true;
    queue = queue
      .then(() => save(snapshot))
      .then(() => {
        persisted = version;
        if (job === queued) saving.value = false;
      })
      .catch((e) => {
        failure.value =
          "Save failed. Export a backup before closing. " + e.message;
      });
  },
  { deep: true },
);
function go(t) {
  page.value = "";
  tab.value = t;
  if (t === "History") view.value = "Overview";
  modal.value = "";
  editing.value = null;
  adding.value = false;
  swap.value = false;
  group.value = "All";
  text.value = "";
  window.scrollTo(0, 0);
}
function openPlan(p) {
  planView.value = p;
  modal.value = "plan";
}
function launch(p, assignment) {
  if (
    typeof assignment === "string" &&
    d.value.history.some((w) => w.id === assignment)
  )
    return message("Already logged");
  if (d.value.active)
    return message("Finish or discard your current workout first.");
  go("Train");
  d.value.active = start(p);
  if (p?.blockId) {
    d.value.active.ex = copy(p.ex);
    delete d.value.active.source;
    if (assignment) d.value.active.blockId = p.blockId;
  }
  if (typeof assignment === "string") d.value.active.id = assignment;

  if (p?.id && d.value.nextNotes?.[p.id]) {
    d.value.active.reminder = d.value.nextNotes[p.id];
    delete d.value.nextNotes[p.id];
  }
  cue("workout");
  now.value = Date.now();
  navigator.storage?.persist?.().catch(() => {});
}
function edit(p) {
  go("Train");
  editing.value = copy(
    p || {
      id: id(),
      name: "",
      ex: [],
      folder: folder.value === "All" ? "My plans" : folder.value,
    },
  );
}
function savePlan() {
  const p = editing.value;
  if (
    !p.name.trim() ||
    !p.ex.length ||
    p.ex.some((x) => !x.sets.length || x.sets.some((s) => !s.r))
  )
    return message("Add a title, exercises and reps for every set.");
  p.folder = p.folder.trim() || "My plans";
  const i = d.value.plans.findIndex((t) => t.id === p.id);
  if (i === -1) d.value.plans.unshift(p);
  else d.value.plans[i] = p;
  opened.value = [p.folder];
  folder.value = p.folder;
  go("Train");
  message("Routine saved");
}
function removePlan() {
  if (!confirm("Delete this routine? Completed workouts will stay in History."))
    return;
  d.value.plans = d.value.plans.filter((x) => x.id !== planView.value.id);
  for (const [k, v] of Object.entries(d.value.schedule))
    if (v === planView.value.id) delete d.value.schedule[k];
  folder.value = "All";
  modal.value = "";
}
function move(arr, i, dir) {
  if (i + dir >= 0 && i + dir < arr.length)
    arr.splice(i + dir, 0, arr.splice(i, 1)[0]);
}
function schedule(dateKey) {
  selection.value = dateKey;
  modal.value = "schedule";
}
const training = ref(),
  selectedDate = ref(""),
  calendarTools = ref(false);
const block = computed(() => B.running(d.value));
const agenda = computed(
  () =>
    new Map(
      [...new Set([...dates.value.filter(Boolean), today.value])].map((k) => [
        k,
        B.agenda(d.value, k),
      ]),
    ),
);
const todayEntry = computed(() => agenda.value.get(today.value));
const currentSlot = computed(
  () =>
    block.value?.plan.slots.find((s) => s.date >= today.value) ||
    block.value?.plan.slots.at(-1),
);
const blockWork = computed(
  () =>
    block.value?.plan.slots.filter(
      (s) => !B.restRow(B.rows(block.value, s)[0]),
    ) || [],
);
const blockCount = computed(
  () =>
    blockWork.value.filter((s) =>
      d.value.history.some((w) => w.id === B.link(block.value, s)),
    ).length,
);
const todayPlan = computed(() =>
  todayEntry.value.block && !todayEntry.value.rest
    ? B.resolve(d.value, block.value, todayEntry.value.s)
    : todayEntry.value.template,
);
function inspectDate(k) {
  selectedDate.value = k;
  training.value.inspect(k);
}
function calendarCopy(previous) {
  const t = first.value;
  const base = selectedDate.value || today.value;
  const start = previous
    ? day(new Date(t.getFullYear(), t.getMonth() - 1, 1))
    : B.plus(base, -((new Date(base + "T12:00:00").getDay() + 6) % 7));
  const dest = previous ? day(t) : B.plus(start, 7);
  const count = previous
    ? Math.min(
        (Date.parse(dest) - Date.parse(start)) / 86400000,
        new Date(t.getFullYear(), t.getMonth() + 1, 0).getDate(),
      )
    : 7;
  if (!confirm("Copy manual workouts from " + start + " to " + dest + "?"))
    return;
  try {
    B.copyCalendar(d.value, start, dest, count);
    message("Schedule copied");
  } catch (e) {
    message(e.message);
  }
}
function marker(a, k) {
  if (!a) return "";
  return [
    a.sessions.length ? "✓" : "",
    a.live
      ? "▶"
      : a.rest
        ? "Rest"
        : a.pending
          ? k < today.value
            ? "○"
            : "●"
          : "",
    a.block && B.phase(a.b, a.s) === "Deload" ? "D" : "",
  ]
    .filter(Boolean)
    .join(" ");
}
function setRest(x, s) {
  focus.value = x;
  currentSet.value = s;
  draft.value = B.effectiveRest(d.value, x, s);
  modal.value = "setRest";
}
function setOffer(x, s) {
  for (const v of x.sets)
    if (
      v.rx?.order === s.rx.order &&
      !v.done &&
      !v.manualTarget &&
      v.rx.suggestion
    ) {
      v.w = v.rx.suggestion;
      v.r = v.targetReps = v.rx.offerReps;
      v.rx.plannedKg = v.w;
      v.rx.suggestion = null;
    }
}
function attempt(x) {
  const advice = B.attemptAdvice(d.value, x);
  if (!advice?.target) return;
  if (advice.pending) {
    advice.pending.w = advice.target;
    advice.pending.manualTarget = true;
  } else
    x.sets.push(
      prescribe({
        w: advice.target,
        r: 1,
        t: 2,
        rx: {
          ...advice.last.rx,
          order: "test" + advice.number,
          plannedKg: advice.target,
          text: "Optional single · 1 rep",
        },
      }),
    );
  x.expanded = true;
  x.manualOpen = true;
}
function dismissChange(a) {
  if (a.heavy && block.value?.id === a.blockId)
    block.value.adjustments.push({
      ...copy(a),
      heavy: { ...a.heavy, accepted: false },
      reason: "Dismissed · " + a.reason,
    });
  a.dismissed = true;
}
function approve(a) {
  try {
    const b = block.value;
    B.check(
      b?.id === a.blockId && b.status === "active" && b.adaptive !== "Fixed",
      "Block paused, fixed or archived",
    );
    B.adjust(
      d.value,
      b,
      a.applied
        ? {
            ...a,
            before: a.after,
            after: a.before,
            heavy: a.heavy ? { ...a.heavy, accepted: false } : undefined,
            reason: "Undo · " + a.reason,
          }
        : a,
      today.value,
    );
    a.applied = !a.applied;
    a.dismissed = !a.applied;
  } catch (e) {
    message(e.message);
  }
}
function scheduled(k) {
  return planned(d.value, k);
}
function pick(replacing = false) {
  swap.value = replacing;
  adding.value = true;
  modal.value = "";
  page.value = "picker";
  text.value = "";
  group.value = "All";
  window.scrollTo(0, 0);
}
function details(name) {
  info.value = lookup.value.get(name) || { name };
  previousPage.value = page.value;
  page.value = "details";
  modal.value = "";
  window.scrollTo(0, 0);
}
function create() {
  const name = custom.value.trim();
  if (
    !name ||
    data.value.some((x) => x.name.toLowerCase() === name.toLowerCase())
  )
    return message("Enter a unique name.");
  const entry = {
    name,
    group: newGroup.value,
    aliases: alias.value.trim(),
    equipment: "Custom",
    compound: compound.value,
  };
  d.value.custom.unshift(entry);
  custom.value = "";
  alias.value = "";
  modal.value = "";
  if (adding.value) setup(entry);
  else details(name);
}
const suggested = computed(() =>
  swap.value && chosen.value
    ? replacementSets(d.value.history, chosen.value.name)
    : last.value.get(chosen.value?.name)?.sets.filter((s) => !(s.t & 1)) || [],
);
const proposed = computed(() => {
  if (!chosen.value) return [];
  const h = load(top.value);
  if (
    swap.value &&
    active.value &&
    !warm.value &&
    top.value !== "" &&
    h >= 0 &&
    h <= 5000
  ) {
    const slots = new Map();
    const manual = weight(suggested.value[0]?.w || 0) !== +top.value;
    return focus.value.sets
      .filter((s) => !s.done && !(s.rx && s.t & 128 && s.t & 1))
      .map((s) => {
        const role = s.t & 95;
        if (manual) return { w: role & 5 ? 0 : h, r: s.r, t: role };
        const prior = replacementSets(d.value.history, chosen.value.name, role);
        const index = slots.get(role) || 0;
        slots.set(role, index + 1);
        const pick = prior[index] || prior.at(-1);
        return { w: pick?.w ?? 0, r: pick?.r ?? s.r, t: role };
      });
  }
  if (!Number.isFinite(h) || h < 0 || h > 5000 || top.value === "") return [];
  if (
    !warm.value &&
    suggested.value.length &&
    weight(suggested.value[0].w) === +top.value
  )
    return clearEx([{ sets: suggested.value }])[0].sets;
  try {
    return plan(
      h,
      chosen.value.compound ? 5 : 8,
      /barbell/i.test(chosen.value.equipment) ? d.value.bar : 0,
      d.value.step,
      warm.value,
      back.value,
      drop.value,
      d.value,
    );
  } catch {
    return [];
  }
});
function setup(x, existing = false) {
  chosen.value = x;
  rebuild.value = existing;
  warm.value = existing;
  back.value = false;
  drop.value = 15;
  top.value = weight(
    (existing ? focus.value.sets.find((s) => !(s.t & 1)) : suggested.value[0])
      ?.w || 0,
  );
  modal.value = "setup";
}
function apply() {
  const item = { name: chosen.value.name, sets: copy(proposed.value) };
  if (active.value)
    item.sets = item.sets.map((s) => ({
      ...prescribe(s),
      manualTarget:
        rebuild.value || warm.value || (suggested.value[0]?.w ?? 0) !== s.w,
    }));
  const destination = rebuild.value ? focus.value : item;
  if (rebuild.value) focus.value.sets = item.sets;
  else if (swap.value) {
    if (!replacePending(workout.value, focus.value, item, active.value))
      return message("Exercise changed. Reopen the picker.");
    if (active.value)
      training.value.offer(
        focus.value.original?.name ||
          focus.value.originalExercise ||
          focus.value.name,
        chosen.value,
      );
  } else workout.value.ex.push(item);
  modal.value = "";
  adding.value = false;
  swap.value = false;
  page.value = "";
  tab.value = "Train";
  nextTick(() =>
    document
      .getElementById("e" + workout.value.ex.indexOf(destination))
      ?.scrollIntoView({ block: "center" }),
  );
}
function menu(x) {
  focus.value = x;
  modal.value = "exercise";
}
const swipe = ref(null);
function swipeEnd(e, s) {
  const end = e.changedTouches[0];
  if (
    swipe.value &&
    swipe.value.clientX - end.clientX > 65 &&
    Math.abs(end.clientY - swipe.value.clientY) < 35 &&
    !s.done
  )
    tag(s);
  swipe.value = null;
}
function tag(s) {
  focus.value = workout.value.ex.find((x) => x.sets.includes(s));
  currentSet.value = s;
  modal.value = "tags";
}
function toggleTag(bit) {
  const s = currentSet.value;
  s.t &= ~128;
  s.manualTarget = true;
  if (bit < 8 || bit === 64) {
    const previous = s.t & 64 ? 64 : s.t & 7;
    s.t = (s.t & ~71) | (previous === bit ? 0 : bit === 64 ? 68 : bit);
  } else s.t ^= bit;
  if (!s.done && bit === 2 && s.t & 2 && !s.r) s.r = 5;
  if (s.done) rateActive();
}
const warning = ref(null);
function suspicious(x, s, i) {
  const prev = prior(x, i);
  return (
    !s.done &&
    (s.w > 500 ||
      (prev?.w > 0 && s.w - prev.w > 100 && !/assist/i.test(x.name)))
  );
}
const changedWeight = ref();
function remainingTargets(x) {
  const s = changedWeight.value,
    i = x.sets.indexOf(s);
  if (i < 0 || s.done || s.t & 95 || !(s.w > 0 && s.w <= 500)) return [];
  return x.sets
    .slice(i + 1)
    .filter(
      (v) =>
        !v.done &&
        !(v.t & 95) &&
        !v.manualTarget &&
        v.w !== s.w &&
        (s.rx
          ? s.rx.order === v.rx?.order &&
            s.rx.plannedKg === v.rx.plannedKg &&
            v.rx.plannedKg === v.w &&
            !v.rx.test
          : !v.rx),
    );
}
function propagate(x) {
  for (const v of remainingTargets(x)) {
    v.w = changedWeight.value.w;
    v.manualTarget = true;
  }
  changedWeight.value = null;
}
function update(s, k, v) {
  if (k === "w") changedWeight.value = s;
  warning.value = null;
  s.t &= ~128;
  s.manualTarget = true;
  if (!Number.isFinite(+v) || +v < 0) {
    s[k] = 0;
    return;
  }
  s[k] = k === "w" ? load(v) : Math.trunc(+v);
}
const canVibrate = !!navigator.vibrate;
const canWake = !!navigator.wakeLock;
let wake,
  requesting = false;
async function syncWake() {
  const wanted = () =>
    !!(d.value.keepAwake && d.value.active && !document.hidden);
  if (!wanted()) {
    await wake?.release().catch(() => {});
    wake = null;
    return;
  }
  if (!navigator.wakeLock || wake || requesting) return;
  requesting = true;
  try {
    const held = await navigator.wakeLock.request("screen");
    if (!wanted()) await held.release();
    else {
      wake = held;
      held.addEventListener("release", () => {
        if (wake === held) wake = null;
      });
    }
  } catch {
    message("Screen wake lock unavailable");
  } finally {
    requesting = false;
  }
}
watch(() => [d.value.keepAwake, d.value.active?.id], syncWake, {
  immediate: true,
});
document.addEventListener("visibilitychange", syncWake);
function rest(seconds, keepTotal = false) {
  const w = d.value.active;
  if (!w) return;
  now.value = Date.now();
  w.restTotal = Math.max(keepTotal ? w.restTotal || 0 : 0, seconds);
  w.until = seconds > 0 ? Date.now() + seconds * 1000 : 0;
  w.pause = 0;
}
function adjustRest(delta) {
  const w = d.value.active;
  const next = Math.min(600, Math.max(0, remaining.value + delta));
  if (w.pause && next) w.pause = next;
  else rest(next, true);
}
function pause() {
  const w = d.value.active;
  if (w.pause) rest(w.pause, true);
  else {
    w.pause = remaining.value;
    w.until = 0;
  }
}
let audio;
function unlockSound() {
  if (!d.value.sound || !window.AudioContext) return;
  try {
    audio ??= new AudioContext();
    audio.resume().catch(() => {});
  } catch {}
}
const samples = new Map();
async function cue(event) {
  if (!d.value.sound) return;
  unlockSound();
  if (!audio) return;
  const variant =
    theme.value === "Cyberpunk"
      ? "cyber"
      : theme.value === "Pastel Pop"
        ? "pastel"
        : "metal";
  const file =
    event === "timer"
      ? "./sound/" + (tones[d.value.tone] || tones.bell).file + ".wav"
      : "./sound/sfx_" + variant + "_" + event + ".wav";
  try {
    if (!samples.has(file))
      samples.set(
        file,
        fetch(file)
          .then((r) => r.arrayBuffer())
          .then((buf) => audio.decodeAudioData(buf)),
      );
    const src = audio.createBufferSource();
    src.buffer = await samples.get(file);
    src.connect(audio.destination);
    src.start();
  } catch {
    samples.delete(file);
  }
}
function tick() {
  now.value = Date.now();
  const w = d.value.active;
  if (w?.until && now.value >= w.until) {
    const late = now.value - w.until;
    rest(0);
    const generation = restGeneration;
    if (late < 15000) {
      message("Rest complete · Next set");
      cue("timer");
      if (d.value.notify && window.Notification?.permission === "granted")
        navigator.serviceWorker?.ready
          .then(
            (reg) =>
              generation === restGeneration &&
              reg.showNotification("RPE 11", {
                body: "Rest complete. Ready for your next set?",
                tag: "rest",
                icon: new URL(logo.value, document.baseURI).href,
              }),
          )
          .catch(() =>
            message("Rest complete · System notifications unavailable"),
          );
    }
  }
}
async function alerts() {
  if (d.value.notify) {
    d.value.notify = false;
    return;
  }
  if (!window.Notification || !navigator.serviceWorker)
    return message("Add to Home Screen and reopen the app to enable alerts.");
  try {
    d.value.notify = (await Notification.requestPermission()) === "granted";
    if (!d.value.notify) message("Allow notifications in device settings.");
  } catch {
    message("System alerts unavailable here.");
  }
}
onMounted(() => {
  setInterval(tick, 500);
  document.addEventListener("visibilitychange", tick);
  tick();
  navigator.serviceWorker?.ready.then(() => (offline.value = true));
  if (d.value.active) tab.value = "Train";
  else if (
    d.value.weeklyDay === ((new Date().getDay() + 6) % 7) + 1 &&
    d.value.lastSummary !== weeklyReport.value.from &&
    d.value.history.length
  ) {
    modal.value = "weekly";
    d.value.lastSummary = weeklyReport.value.from;
  }
});
const removed = ref([]);
function removeSet(x, s) {
  const index = x.sets.indexOf(s);
  if (index < 0) return;
  x.sets.splice(index, 1);
  modal.value = "";
  if (!active.value) return;
  const w = d.value.active;
  removed.value.push({ w, x, s, index });
  if (removed.value.length > 10) removed.value.shift();
  rateActive();
}
const undoable = computed(
  () => removed.value.at(-1)?.w === d.value.active && removed.value.length,
);
watch(
  () => d.value.active?.id,
  () => {
    removed.value = [];
    warning.value = null;
  },
);
function undoSet() {
  const entry = removed.value.pop();
  if (!entry) return;
  const { w, x, s, index } = entry;
  if (w !== d.value.active || !w.ex.includes(x) || x.sets.includes(s)) return;
  x.sets.splice(index, 0, s);
  x.expanded = true;
  rateActive();
}
function duplicateLast(x) {
  const s = x.sets.at(-1);
  if (!s) return;
  x.sets.push({
    ...prescribe(set(s.intent?.load ?? s.w, s.targetReps || s.r, s.t & 95)),
    id: id(),
    manualTarget: true,
    duration: s.duration || 0,
    restOverride: s.restOverride,
  });
  x.expanded = true;
}
function resume(w) {
  if (d.value.active)
    return message("Finish or discard the active session first.");
  if (w.id !== d.value.history[0]?.id)
    return message("Only the latest workout can be resumed.");
  const reopened = copy(w);
  reopened.ex = reopened.resumeRows || reopened.ex;
  delete reopened.resumeRows;
  reopened.excludedMs = (w.excludedMs || 0) + Math.max(0, Date.now() - w.end);
  delete reopened.end;
  d.value.history.shift();
  d.value.active = reopened;
  summary.value = null;
  refreshRecords(d.value);
  go("Train");
}
function pulse(kind) {
  if (!navigator.vibrate || d.value.haptics === "Off") return;
  const tick = d.value.haptics === "Light" ? 10 : 22;
  navigator.vibrate(
    kind === "record"
      ? [tick, 65, tick * 2]
      : kind === "finish"
        ? tick * 2
        : kind === "undo"
          ? tick / 2
          : tick,
  );
}
function complete(x, s, i, keep = false) {
  if (!keep && suspicious(x, s, i)) {
    warning.value = s;
    return;
  }
  warning.value = null;
  dismissRest();
  if (!s.done && x.sets.every((t) => t === s || t.done)) {
    x.manualOpen = !!s.rx?.test;
    x.expanded = true;
    const collapse = () => {
      if (
        !d.value.active?.ex.includes(x) ||
        !finished(x) ||
        !x.expanded ||
        x.manualOpen
      )
        return;
      if (
        modal.value ||
        document.activeElement?.matches("input,textarea,select")
      ) {
        setTimeout(collapse, 350);
        return;
      }
      x.expanded = false;
    };
    setTimeout(collapse, 350);
  } else if (s.done) {
    x.expanded = false;
    x.manualOpen = false;
  }
  if (s.done) {
    pulse("undo");
    s.done = false;
    delete s.completedAt;
    rateActive();
    if (s.timerId === workout.value.timerId) rest(0);
    return;
  }
  if (
    !Number.isInteger(s.r) ||
    s.r < 0 ||
    (!s.r && !s.duration && !(s.t & 32)) ||
    s.w < 0
  )
    return message("Enter the reps you completed.");
  unlockSound();
  s.done = true;
  s.completedAt = Date.now();
  s.pr = [];
  rateActive();
  pulse(s.pr.length ? "record" : "set");
  cue(s.pr.length ? "pr" : x.sets.every((v) => v.done) ? "complete" : "set");

  if (s.pr.length || x.sets.every((v) => v.done))
    effects.value?.trigger(!!s.pr.length);
  if (roundRest(workout.value.ex, x, s)) {
    s.timerId = id();
    workout.value.timerId = s.timerId;
    rest(d.value.rest === 0 ? 0 : B.effectiveRest(d.value, x, s));
  } else rest(0);
}
function finish() {
  const w = d.value.active;
  if (!completed(w).length) return message("Complete a set before finishing.");
  target.value = d.value.plans.find((p) => p.id === w.source);
  modal.value = "finish";
}
function commit(mode) {
  const w = d.value.active;
  if (
    !w ||
    !completed(w).some((x) =>
      x.sets.some((s) => s.r > 0 || s.duration > 0 || s.t & 32),
    )
  )
    return message("Complete a set before finishing.");
  if (target.value && mode !== "keep") {
    const exercises = templateEx(
      mode === "trim"
        ? {
            ...w,
            ex: w.ex
              .filter((x) => x.original || x.sets.some((s) => s.done))
              .map((x) =>
                x.original ? x : { ...x, sets: x.sets.filter((s) => s.done) },
              ),
          }
        : w,
    );
    target.value.ex = exercises;
    target.value.name = w.name;
  }
  refreshRecords(d.value);
  const result = {
    id: w.id,
    name: w.name,
    source: w.source,
    start: w.start,
    excludedMs: w.excludedMs || 0,
    blockId: w.blockId,
    resumeRows: copy(w.ex),
    end: Date.now(),
    ex: completed(w),
    notes: w.notes,
  };
  if (w.source && w.nextNote?.trim())
    d.value.nextNotes = { ...d.value.nextNotes, [w.source]: w.nextNote.trim() };
  if (d.value.history[0]) delete d.value.history[0].resumeRows;
  pulse("finish");
  d.value.history.unshift(result);
  if (block.value && w.id.startsWith("block:")) {
    try {
      result.changes = B.review(d.value, block.value, result, today.value);
    } catch (e) {
      message("Workout saved. Check block changes · " + e.message);
    }
  }
  recovery.value = balance.value.recovery;
  d.value.active = null;
  summary.value = result;
  nextTick(checkpoint);
  fresh.value = unlock(d.value, stats.value);
  modal.value = "";
  page.value = "summary";
  window.scrollTo(0, 0);
}
function summaryOf(w) {
  summary.value = w;
  page.value = "summary";
  window.scrollTo(0, 0);
}
function discard() {
  if (confirm("Discard this workout and all its sets?")) {
    d.value.active = null;
    go("Train");
  }
}
function repeat(w) {
  launch({ name: w.name, ex: w.ex, end: w.end, id: w.source });
}
const previewCard = ref(false);
watch(summary, () => (previewCard.value = false));
function log(l) {
  record.value = l ? { ...l, w: l.w ? weight(l.w) : "" } : { day: today.value };
  modal.value = "body";
}
function deleteLog() {
  if (
    confirm(
      "Delete weight, steps and measurements for " + record.value.day + "?",
    )
  ) {
    d.value.logs = d.value.logs.filter((l) => l.day !== record.value.day);
    modal.value = "";
  }
}
function saveLog() {
  const l = record.value;
  if (
    !l.day ||
    l.day > today.value ||
    (!l.w && !l.steps && !l.waist && !l.height && !l.bf)
  )
    return message("Enter a date and a measurement.");
  const merge = new Map(d.value.logs.map((x) => [x.day, x]));
  const entry = { ...merge.get(l.day), day: l.day };
  for (const k of ["steps", "height", "waist", "neck", "hip", "bf", "w"])
    if (l[k] !== undefined) entry[k] = k === "w" ? load(l[k]) : Number(l[k]);
  merge.set(l.day, entry);
  d.value.logs = [...merge.values()].sort((a, b) => b.day.localeCompare(a.day));
  modal.value = "";
  fresh.value = unlock(d.value, stats.value);
  message("Check-in saved");
}
async function download(type) {
  const json = type === "json";
  const payload = json ? backup(d.value) : csv(d.value.history);
  if (json) {
    try {
      restore(JSON.parse(payload));
    } catch {
      return message(
        "Could not verify this archive. Previous backup retained.",
      );
    }
  }
  const a = document.createElement("a");
  a.href = URL.createObjectURL(
    new Blob([payload], {
      type: json ? "application/json" : "text/csv",
    }),
  );
  a.download = "RPE11-" + today.value + "." + type;
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 60000);
}
function chooseFile(type) {
  fileType.value = type;
  nextTick(() => fileInput.value.click());
}
async function importFile(e) {
  const file = e.target.files[0];
  e.target.value = "";
  if (!file) return;
  reading.value = true;
  try {
    if (fileType.value === "csv") {
      const raw = await file.text();
      const rows = importCsv(raw, d.value.history);
      if (
        !raw.split("\n")[0].includes("session_id") &&
        !confirm(
          "Legacy CSV groups matching names and dates and can skip overlaps. Preview " +
            rows.length +
            " sessions\n" +
            rows
              .slice(0, 5)
              .map((w) => w.name + " · " + new Date(w.start).toLocaleString())
              .join("\n"),
        )
      )
        return;
      if (!rows.length) throw Error("No new completed workouts.");
      if (!confirm("Add " + rows.length + " workouts to your log?")) return;
      d.value.history = [...d.value.history, ...rows].sort(
        (a, b) => b.start - a.start,
      );
      refreshRecords(d.value);
      unlock(d.value, stats.value);
      go("History");
      view.value = "Workout Log";
    } else if (fileType.value === "health") {
      const rows = await new Promise((resolve, reject) => {
        const worker = new Worker(
          new URL("./health.worker.js", import.meta.url),
          { type: "module" },
        );
        worker.onmessage = (e) => {
          worker.terminate();
          resolve(e.data);
        };
        worker.onerror = () => {
          worker.terminate();
          reject(Error("Could not read the file."));
        };
        worker.postMessage(file);
      });
      if (!rows?.length)
        throw Error(
          "No step or weight records found in this Apple Health export.",
        );
      if (
        !confirm(
          "Merge " +
            rows.length +
            " days? Matching daily steps and weight will be replaced.",
        )
      )
        return;
      const logs = new Map(d.value.logs.map((l) => [l.day, l]));
      for (const l of rows) logs.set(l.day, { ...logs.get(l.day), ...l });
      d.value.logs = [...logs.values()].sort((a, b) =>
        b.day.localeCompare(a.day),
      );
      unlock(d.value, stats.value);
      go("Body");
    } else {
      const next = restore(JSON.parse(await file.text()));
      if (
        !confirm(
          "Replace ALL local data, including any active workout, with " +
            next.history.length +
            " workouts and " +
            next.plans.length +
            " routines?",
        )
      )
        return;
      d.value = next;
      folder.value = "All";
      fresh.value = [];
      go("Train");
    }
    message("Import complete");
  } catch (err) {
    alert("Import failed. " + err.message);
  } finally {
    reading.value = false;
  }
}
const goals = computed(() => readGoals(d.value));
const snapshot = computed(() => bioSummary(d.value, stats.value, today.value));
function bestDate(g) {
  const found = d.value.history.find((w) =>
    working(w).some(
      (s) =>
        !(s.t & 24) &&
        s.name === g.best.name &&
        s.w === g.best.w &&
        s.r === g.best.r,
    ),
  );
  return found ? day(found.start) : "";
}
const selectedLift = ref(null);
const short = (n) =>
  ({ "bench press": "Bench Press", squat: "Squat", deadlift: "Deadlift" })[
    key(n)
  ] || n;
const goalRows = computed(() => {
  const pinned = d.value.pinned;
  const active = goals.value.slots.filter((g) => g.target > 0);
  return pinned.slice(0, 3).map((name) => ({
    name,
    best: stats.value.best[key(name)],
    target: active.find((g) => key(g.name) === key(name))?.target,
  }));
});
const editingGoals = ref(null),
  drafts = ref({});
function openGoals(months = goals.value.months) {
  if (modal.value !== "goals") drafts.value = {};
  editingGoals.value = drafts.value[months] ??= readGoals(d.value, months);
  modal.value = "goals";
}
function submitGoals() {
  try {
    saveGoals(d.value, editingGoals.value);
    modal.value = "";
  } catch (e) {
    message(e.message);
  }
}
const modalTitle = computed(
  () =>
    ({
      manageFolder: folder.value,
      routineActions: planView.value?.name,
      backoffs: "Fill backoffs",
      workoutMenu: "Workout options",
      rest: "Exercise rest",
      quick: "Start workout",
      folder: "Create folder",
      move: "Move routine",
      plan: "Routine",
      setup: rebuild.value ? "Build warmup sets" : "Plan sets",
      weekly: "Weekly summary",
      setRest: "Rest after set",
      tags: "Set details",
      body: "Check in",
      finish: "Finish workout?",
      custom: "Custom exercise",
      exercise: "Exercise options",
      schedule: "Training calendar",
      medals: "Choose up to three trophies",
      medal: medal.value?.[0],
      pin: "Featured lifts",
      lift: selectedLift.value?.best?.name || selectedLift.value?.name,
      account: "Profile",
      goals: "Lift goals",
    })[modal.value],
);
import {
  source,
  fill,
  effort,
  replacements,
  replacePending,
} from "./session.js";
const drops = [10, 12, 15, 20, 25],
  drop = ref(15),
  recovery = ref(false);
const balance = computed(() => effort(d.value.history));
const finished = (x) => x.sets.length > 0 && x.sets.every((s) => s.done);
const toggleCard = (x) => {
  x.expanded = !x.expanded;
  x.manualOpen = x.expanded;
};
function recap(x) {
  const best = working({ ex: [x] }).sort((a, b) => b.w - a.w || b.r - a.r)[0];
  return (
    "✓ " +
    x.sets.length +
    "/" +
    x.sets.length +
    " sets · " +
    (best ? "Best " + show(best.w) + " × " + best.r + " · " : "") +
    show(volume({ ex: [x] }))
  );
}
const collapsed = (x) => active.value && finished(x) && !x.expanded;
const {
  drag,
  order,
  pitch,
  begin: beginDrag,
  move: dragMove,
  stop: stopDrag,
  ignoreClick,
} = useExerciseOrder(workout, finished);
watch(
  () => drag.value?.to,
  (to) => {
    if (to != null) pulse("undo");
  },
);
const accentStyle = computed(() =>
  theme.value === "Cyberpunk" ? cyberPalette(d.value.cyberAccent) : {},
);
watch(
  accentStyle,
  (style) => {
    document
      .querySelector("meta[name=theme-color]")
      ?.setAttribute("content", style["--bg"] || "#101113");
    document.body.style.backgroundColor = style["--bg"] || "";
  },
  { immediate: true },
);
function chooseBackoff(x) {
  focus.value = x;
  drop.value = 15;
  modal.value = "backoffs";
}
function generateBackoff() {
  const x = focus.value;
  fill(x, source(x), drop.value, d.value.step);
  x.expanded = false;
  modal.value = "";
}
const loadAfterDrop = computed(
  () => (source(focus.value)?.w * (100 - drop.value)) / 100,
);
function inspect(x) {
  if (ignoreClick() || modal.value) return;
  if (active.value && finished(x)) toggleCard(x);
  else details(x.name);
}
let restGeneration = 0;
function dismissRest() {
  restGeneration++;
  if (toast.value.startsWith("Rest complete")) toast.value = "";
  if (d.value.notify && navigator.serviceWorker?.controller)
    navigator.serviceWorker.ready
      .then((r) => r.getNotifications({ tag: "rest" }))
      .then((items) => items.forEach((n) => n.close()))
      .catch(() => {});
}
const targets = computed(() => {
  void historyVersion.value;
  return recommendations(
    {
      ...d.value,
      history: toRaw(d.value.history).filter(
        (w) => w.start >= Date.now() - 120 * 86400000,
      ),
    },
    lookup.value,
  );
});
const todayDuration = computed(() =>
  duration(todayPlan.value, d.value.history),
);
const upcoming = computed(() => {
  if (!todayEntry.value.rest) return;
  for (let i = 1; i <= 365; i++) {
    const k = B.plus(today.value, i),
      a = B.agenda(d.value, k);
    if (a.pending)
      return "Next: " + a.title + " · " + (i === 1 ? "Tomorrow" : k);
  }
});
const plannedDays = computed(
  () =>
    Array.from({ length: 28 }, (_, i) =>
      B.agenda(d.value, B.plus(today.value, i)),
    ).filter((a) => a.pending).length,
);
const lastDates = computed(
  () =>
    new Map(
      [...d.value.history]
        .reverse()
        .filter((w) => w.source)
        .map((w) => [
          w.source,
          new Date(w.end).toLocaleDateString("en", {
            month: "short",
            day: "numeric",
          }),
        ]),
    ),
);
const repHints = computed(
  () =>
    new Map(
      (active.value ? d.value.active.ex : []).map((x) => [
        x,
        x.hideCoach || !currentTarget(x)
          ? repTarget(d.value, x, lifetime.value)
          : null,
      ]),
    ),
);
function currentTarget(x) {
  if (x.sets.some((s) => s.rx)) return;
  const limit = { LOW: 1, MEDIUM: 3 }[d.value.frequency];
  if (
    limit &&
    !workout.value.ex
      .filter((v) => !v.sets.some((s) => s.rx) && targets.value.has(v.name))
      .slice(0, limit)
      .includes(x)
  )
    return;
  return targetFor(workout.value, x, targets.value.get(x.name));
}
function applyTarget(x) {
  if (applyRecommendation(workout.value, x, targets.value.get(x.name))) {
    x.hideCoach = true;
    message("Target applied. Edit any set to adjust.");
  }
}
function deleteSession() {
  if (confirm("Delete this workout?")) {
    d.value.history = d.value.history.filter((w) => w.id !== summary.value.id);
    refreshRecords(d.value);
    go("History");
    view.value = "Workout Log";
  }
}
function linkNext() {
  const x = focus.value,
    list = workout.value.ex,
    next = list[list.indexOf(x) + 1];
  if (x.link) {
    const group = list.filter((y) => y.link === x.link);
    delete x.link;
    if (group.length === 2) group.forEach((y) => delete y.link);
  } else if (next) x.link = next.link ?? (next.link = id());
  modal.value = "";
}
watch(page, () => window.scrollTo(0, 0));
</script>
<template>
  <div
    class="shell"
    :data-theme="theme"
    :style="accentStyle"
    @click.capture="dismissRest"
    @input.capture="dismissRest"
  >
    <header>
      <button
        class="circle"
        aria-label="Open menu"
        @click="drawer = true"
        v-if="!editing && !adding"
      >
        <Menu /></button
      ><button v-else class="circle" @click="backFromEditor()">
        <ChevronLeft />
      </button>
      <img :src="logo" alt="" /><b>RPE 11</b><span>// {{ title }}</span
      ><button
        v-if="d.active && tab !== 'Train'"
        class="live"
        @click="go('Train')"
      >
        <Activity />{{ elapsed }}
      </button>
    </header>
    <div v-if="drag" class="order-board" :style="{ top: drag.top + 'px' }">
      <div
        v-for="(row, i) in drag.rows"
        :key="i"
        :class="['order-row', { held: i === drag.from }]"
        :style="{
          transform:
            'translateY(' +
            (i === drag.from
              ? Math.max(0, Math.min(drag.height - pitch, drag.y - pitch / 2))
              : drag.offset + order.indexOf(i) * pitch) +
            'px)',
        }"
      >
        <b>{{ order.indexOf(i) + 1 }}</b><span>{{ row.name }}</span
        ><Check v-if="row.done" /><span v-else aria-hidden="true">⠿</span>
      </div>
      <div
        class="order-slot"
        :style="{
          transform: 'translateY(' + (drag.offset + drag.to * pitch) + 'px)',
        }"
      ></div>
    </div>
    <div v-if="drawer" class="shade" @click.self="drawer = false">
      <aside>
        <div class="row">
          <img :src="logo" alt="" />
          <div>
            <b>RPE 11</b
            ><small>{{
              {
                Cyberpunk: "NO LIMITS // CYBER OS",
                "Pastel Pop": "PASTEL POP ✦ TRAINING",
                "Abyssal Metal": "ABYSSAL IRON ⛧ ENTER THE FORGE",
                Forge: "FORGED IN STEEL",
              }[theme]
            }}</small>
          </div>
          <button aria-label="Close menu" @click="drawer = false"><X /></button>
        </div>
        <button
          v-for="[k, icon, label] in nav"
          :aria-label="label"
          :class="{ selected: title === label }"
          @click="navigate(k)"
        >
          <component :is="icon" />{{ label
          }}<small v-if="k === 'Train' && d.active">LIVE</small
          ><small v-if="k === 'Achievements'"
            >{{ earned.length }}/{{ trophies.length }}</small
          >
        </button>
      </aside>
    </div>
    <Effects
      ref="effects"
      :d="d"
      :theme="theme"
      :settings="false"
      @play="cue"
      @samples="sampleWorkouts"
      @weekly="modal = 'weekly'"
    />
    <main>
      <small v-if="saving" role="status" style="position: absolute; top: 0"
        >Saving…</small
      >
      <div v-if="failure" class="warning">
        {{ failure }} <button @click="download('json')">Export</button>
      </div>
      <template v-if="page === 'settings'">
        <button class="sub" @click="page = ''"><ChevronLeft /> Back</button>
        <h1>Settings</h1>
        <section class="box list">
          <label
            >Coach suggestions<input
              type="checkbox"
              :checked="d.suggestions !== false"
              @change="d.suggestions = $event.target.checked"
          /></label>
          <label
            >Suggestion frequency<select
              :value="d.frequency || 'HIGH'"
              @change="d.frequency = $event.target.value"
            >
              <option value="LOW">Once</option>
              <option value="MEDIUM">Up to three</option>
              <option value="HIGH">Every exercise</option>
            </select></label
          >
          <label
            >Strength records window<select
              :value="d.recordsWindow ?? 0"
              @change="range = d.recordsWindow = Number($event.target.value)"
            >
              <option value="365">Last year</option>
              <option value="0">All time</option>
            </select></label
          >
          <label>Athlete<input v-model.trim="d.name" maxlength="40" /></label>
          <h2>Appearance // Theme</h2>
          <button
            class="sample"
            v-for="t in ['Cyberpunk', 'Pastel Pop', 'Abyssal Metal', 'Forge']"
            :data-theme="t"
            :style="t === 'Cyberpunk' ? cyberPalette(d.cyberAccent) : {}"
            @click="d.theme = t"
          >
            <img
              :src="
                './' +
                (t === 'Pastel Pop'
                  ? 'pastel'
                  : t === 'Cyberpunk'
                    ? 'cyberpunk'
                    : 'metal') +
                '.webp'
              "
              alt=""
            />{{ t }}<Check v-if="theme === t" />
          </button>
          <div class="wrap" v-if="theme === 'Cyberpunk'">
            <button
              v-for="(hex, label) in colors"
              :style="{ color: hex, borderColor: hex }"
              class="chip"
              @click="d.cyberAccent = label"
            >
              {{ label }} {{ (d.cyberAccent || "Cyan") === label ? "✓" : "" }}
            </button>
          </div>
          <label
            >Age<input
              v-model.number="d.age"
              type="number"
              min="1"
              max="120" /></label
          ><label
            >Sex<select v-model="d.sex">
              <option>Female</option>
              <option>Male</option>
            </select></label
          >
          <label
            >Weights<select v-model="d.unit">
              <option>kg</option>
              <option>lb</option>
            </select></label
          >
          <label
            >Weekly goal<select v-model="d.goal">
              <option v-for="i in 7" :value="i">{{ i }} sessions</option>
            </select></label
          >
          <label
            >Rest timer<select v-model="d.rest">
              <option
                v-for="s in [0, 30, 45, 60, 90, 120, 150, 180, 240, 300]"
                :value="s"
              >
                {{ s ? fmtTime(s) : "Off" }}
              </option>
            </select></label
          >
          <label
            >Bar + collars ({{ d.unit }})<input
              type="number"
              inputmode="decimal"
              :value="weight(d.bar)"
              @change="
                d.bar = load(Math.min(500, Math.max(0, +$event.target.value)))
              "
          /></label>
          <label
            >Increment ({{ d.unit }})<input
              type="number"
              inputmode="decimal"
              :value="weight(d.step)"
              @change="
                d.step = load(
                  Math.min(100, Math.max(0.1, +$event.target.value)),
                )
              "
          /></label>
          <label
            >1RM formula<select v-model="d.formula">
              <option v-for="f in ['Auto', 'Wathan', 'Epley', 'Brzycki']">
                {{ f }}
              </option>
            </select></label
          >
          <label v-if="canWake"
            >Keep screen awake during workouts<input
              type="checkbox"
              v-model="d.keepAwake"
          /></label>
          <label v-if="canVibrate"
            >Workout haptics<select
              :value="d.haptics || 'Standard'"
              @change="d.haptics = $event.target.value"
            >
              <option>Off</option>
              <option>Light</option>
              <option>Standard</option>
            </select></label
          >
          <label>Sound<input type="checkbox" v-model="d.sound" /></label>
          <label
            >Rest notifications<button class="chip" @click="alerts">
              {{ d.notify ? "On" : "Enable" }}
            </button></label
          >
          <p>
            On iPhone, install to the Home Screen first. Keep the app open
            during rest. Locked or backgrounded apps may miss alerts.
          </p>
        </section>
        <Effects
          :d="d"
          :theme="theme"
          settings
          @play="cue"
          @samples="sampleWorkouts"
          @weekly="modal = 'weekly'"
        />
        <h2>Data & backup</h2>
        <button v-if="verified" class="secondary" @click="exportVerified">
          {{ verified }} · Download
        </button>
        <section class="box stack">
          <p>
            Stored on this device. Export regularly and before clearing website
            data. On iPhone, install first, then import inside the Home Screen
            app.
          </p>
          <button class="secondary" @click="download('json')">
            <Download />Export JSON backup
          </button>
          <button class="secondary" @click="download('csv')">
            <Download />Export limited CSV
          </button>
          <button class="secondary" @click="chooseFile('backup')">
            <Upload />Restore Android or web JSON
          </button>
          <p>
            From Android, choose Settings · Data & Backup · Export JSON.
            Restoring replaces this app’s data. Android database backups include
            sets, routines, schedules and measurements. App preferences and
            achievements may differ.
          </p>
          <button class="secondary" @click="chooseFile('health')">
            <HeartPulse />Import Apple Health
          </button>
          <p>
            In Health, tap your picture, then Export All Health Data. Choose the
            ZIP or export.xml here. Only weight and steps are read locally. For
            overlapping sources we use the largest daily source total, so steps
            may differ from Apple Health.
          </p>
        </section>
        <h2>Home Screen</h2>
        <section class="box">
          <p>
            In Safari tap Share, then Add to Home Screen. Turn on Open as Web
            App if shown, then tap Add.
          </p>
          <b class="good">{{
            offline ? "Ready offline" : "Preparing offline files…"
          }}</b>
        </section>
      </template>
      <template v-else-if="page === 'details'">
        <button class="sub" @click="page = previousPage">
          <ChevronLeft /> Back
        </button>
        <h1>{{ info.name }}</h1>
        <p>{{ info.group }} · {{ info.equipment }}</p>
        <details>
          <summary>Search aliases</summary>
          <input
            maxlength="160"
            placeholder="Search aliases"
            :value="d.aliases?.[info.name] ?? info.aliases"
            @change="
              d.aliases = {
                ...d.aliases,
                [info.name]: $event.target.value.trim(),
              }
            "
          />
        </details>
        <img
          v-if="info.gif"
          class="demo"
          :src="'./forms/' + info.gif"
          :alt="info.name + ' side view'"
        />
        <section v-if="info.primary" class="box">
          <Anatomy :ex="info" /><b class="accent">{{ info.primary }}</b>
          <p v-if="info.secondary">Assists · {{ info.secondary }}</p>
        </section>
        <section
          class="box"
          v-if="info.instructions || Array.isArray(cues[info.name])"
        >
          <h2>Form cues</h2>
          <ol>
            <li
              v-for="cue in info.instructions?.split('\n') || cues[info.name]"
            >
              {{ cue }}
            </li>
          </ol>
        </section>
        <h2>Training history</h2>
        <p v-if="!last.has(info.name)">No completed sets yet.</p>
        <button
          v-for="w in d.history
            .filter((w) => w.ex.some((x) => x.name === info.name))
            .slice(0, 12)"
          class="box spread"
          @click="editing ? message('Save your routine first.') : summaryOf(w)"
        >
          <b>{{ date(w.start) }}</b><span
            >{{
              w.ex
                .find((x) => x.name === info.name)
                .sets.map((s) => weight(s.w) + "×" + s.r)
                .join(" · ")
            }}
            {{ d.unit }}</span
          >
        </button>
        <button v-if="adding || workout" class="primary" @click="setup(info)">
          <Plus />{{ swap ? "Replace exercise" : "Add exercise" }}
        </button>
      </template>
      <template v-else-if="page === 'picker' || (tab === 'Library' && !page)"
        ><div :class="{ shade: swap }" @click.self="swap && backFromEditor()">
          <div :class="{ sheet: swap }" :role="swap ? 'dialog' : undefined">
            <button
              v-if="adding"
              class="sub"
              @click="
                page = '';
                adding = false;
                swap = false;
              "
            >
              <ChevronLeft /> Back
            </button>
            <div class="spread">
              <h1>
                {{
                  swap
                    ? "Replace · " + focus.name
                    : adding
                      ? "Choose exercise"
                      : "Exercises"
                }}
              </h1>
              <button
                v-if="!adding && !swap"
                class="chip"
                :disabled="syncing"
                @click="syncExercises"
              >
                {{ syncing ? "Syncing…" : "Sync exercises" }}
              </button>
              <button
                class="circle"
                aria-label="Custom exercise"
                @click="modal = 'custom'"
              >
                <Plus />
              </button>
            </div>
            <label class="search"
              ><Search /><input
                placeholder="Search exercises or equipment"
                v-model="text"
                type="search"
            /></label>
            <div class="scroll">
              <button
                v-for="g in ['All', ...groups]"
                :class="['chip', { selected: group === g }]"
                @click="group = g"
              >
                {{ g.toLowerCase() }}
              </button>
            </div>
            <p>
              {{ swap && !text && group === "All" ? "Suggestions first · " : ""
              }}{{ searches.length }} exercises
            </p>
            <button
              v-for="x in searches.slice(0, count)"
              :key="x.name"
              class="exercise spread"
              @click="adding ? setup(x) : details(x.name)"
            >
              <div>
                <b>{{ x.name }}</b><small
                  >{{ x.primary || x.group }} · {{ x.equipment
                  }}<template v-if="swap && lastWork(x.name)">
                    · Last: {{ show(lastWork(x.name).w) }} ×
                    {{ lastWork(x.name).r }}</template
                  ></small
                >
              </div>
              <Info v-if="adding" @click.stop="details(x.name)" /><ChevronRight
                v-else
              />
            </button>
            <button
              v-if="count < searches.length"
              class="secondary"
              @click="count += 50"
            >
              Show more
            </button>
          </div>
        </div>
      </template>
      <template v-else-if="page === 'summary'">
        <button
          class="sub"
          @click="
            go('History');
            view = 'Workout Log';
          "
        >
          <ChevronLeft />History
        </button>
        <section class="box recap">
          <img :src="logo" alt="" /><small
            >{{ date(summary.start) }} ·
            {{
              fmtTime(
                Math.max(
                  0,
                  Math.floor(
                    (summary.end - summary.start - (summary.excludedMs || 0)) /
                      1000,
                  ),
                ),
              )
            }}</small
          >
          <h1>{{ summary.name }}</h1>
          <strong v-if="working(summary).some((s) => s.pr?.length)"
            >PR · {{ working(summary).find((s) => s.pr?.length).name }}</strong
          >
          <div class="stats">
            <div>
              <strong>{{ show(volume(summary)) }}</strong><small>Volume</small>
            </div>
            <div>
              <strong>{{
                summary.ex.reduce(
                  (n, x) => n + x.sets.filter((s) => s.done).length,
                  0,
                )
              }}</strong><small>Sets</small>
            </div>
            <div>
              <strong>{{
                working(summary).filter((s) => s.pr?.length).length
              }}</strong><small>PRs</small>
            </div>
          </div>
        </section>
        <section
          class="box"
          v-for="a in summary.changes?.filter((v) => !v.dismissed)"
        >
          <b v-if="a.heavy"
            >Next heavy {{ a.base }} ·
            {{ a.heavy.loads.map(show).join(" / ") }} × {{ a.heavy.reps }}</b
          >
          <b v-else
            >{{ a.base }} · {{ +a.before.toFixed(2) }} →
            {{ +a.after.toFixed(2) }} {{ a.unit }}</b
          >
          <small>{{
            a.applied && !a.heavy ? "Training max updated" : a.reason
          }}</small>
          <details>
            <summary>{{ a.changes.length }} future targets</summary>
            <small v-for="v in a.changes">{{ v }}</small>
          </details>
          <button class="sub" @click="approve(a)">
            {{ a.applied ? "Undo" : "Apply" }}
          </button>
          <button class="sub" @click="dismissChange(a)" v-if="!a.applied">
            Dismiss
          </button>
        </section>
        <details>
          <summary>Exercise breakdown</summary>
          <p>{{ summary.notes }}</p>
          <section class="box" v-for="x of summary.ex">
            <b>{{ x.name }}</b>
            <p v-if="x.notes">{{ x.notes }}</p>

            <div class="spread line" v-for="s of x.sets">
              <span
                >{{
                  s.duration ? fmtTime(s.duration) : show(s.w) + " × " + s.r
                }}
                {{ s.rpe ? "@ " + s.rpe : ""
                }}<small v-if="s.rx"
                  >Planned · {{ show(s.rx.plannedKg) }} ×
                  {{ s.rx.plannedReps }} · {{ s.rx.text }}</small
                ></span
              ><small>{{
                names.filter((_, i) => s.t & (2 ** i)).join(" · ")
              }}</small
              ><em v-if="s.pr?.length">{{ s.pr.join(" + ") }} PR</em>
            </div>
          </section>
        </details>
        <button
          class="secondary"
          v-if="summary.id === d.history[0]?.id"
          @click="resume(summary)"
        >
          Resume workout
        </button>
        <button class="primary" v-if="!d.active" @click="repeat(summary)">
          <Repeat2 />Repeat workout
        </button>
        <button class="secondary" @click="previewCard = !previewCard">
          <Share2 />{{ previewCard ? "Close preview" : "Share summary" }}
        </button>
        <SessionCard
          v-if="previewCard"
          :session="summary"
          :theme="theme"
          :unit="d.unit"
          :logo="logo"
        />
        <button
          class="secondary"
          v-if="!d.active"
          @click="
            edit({
              id: id(),
              name: summary.name,
              ex: templateEx(summary),
              folder: 'My plans',
            })
          "
        >
          Save as routine
        </button>
        <button class="danger" @click="deleteSession">Delete workout</button>
      </template>
      <template v-else-if="tab === 'Train' && workout">
        <button
          class="secondary"
          v-if="active && workout.reminder"
          @click="delete workout.reminder"
        >
          Last session · {{ workout.reminder }} ×
        </button>
        <section v-if="active" class="box panel3 session3">
          <div class="row">
            <b>{{ workout.name }}</b><button
              class="circle"
              aria-label="Workout options"
              @click="modal = 'workoutMenu'"
            >
              <Ellipsis /></button
            ><button class="mini" @click="finish"><Check />Finish</button>
          </div>
          <div class="triplet">
            <span
              ><strong>{{ elapsed }}</strong
              >Elapsed</span
            ><span
              ><strong>{{ logged }}/{{ sessionSets.length }}</strong
              >Sets</span
            ><span
              ><strong>{{ show(volume(workout)) }}</strong
              >Volume</span
            >
          </div>
          <div class="progress3">
            <progress :value="logged" :max="sessionSets.length || 1" />{{
              Math.floor((100 * logged) / (sessionSets.length || 1))
            }}%
          </div>
        </section>
        <template v-else
          ><div class="spread">
            Routine editor<button class="mini" @click="savePlan()">Save</button>
          </div>
          <input
            class="title"
            v-model="workout.name"
            placeholder="Workout title"
            maxlength="80"
        /></template>
        <label v-if="editing" class="spread"
          >Folder<input
            v-model="editing.folder"
            placeholder="My plans"
            maxlength="32"
        /></label>
        <section
          v-for="(x, j) in workout.ex"
          :key="j + x.name"
          :id="'e' + j"
          :class="['box', 'logger', { linked: x.link }]"
        >
          <div class="row">
            <button
              class="ename"
              @pointerdown="beginDrag($event, j)"
              @pointermove="dragMove"
              @pointerup="stopDrag($event, true)"
              @pointercancel="stopDrag"
              @lostpointercapture="stopDrag"
              @contextmenu.prevent
              @click="inspect(x)"
            >
              <span v-if="workout.ex.length > 1" class="grip" aria-hidden="true"
                >⠿</span
              >{{ x.name }}
            </button>
            <button
              v-if="active && finished(x)"
              :aria-label="
                collapsed(x) ? 'Expand exercise' : 'Collapse exercise'
              "
              @click="toggleCard(x)"
            >
              <component :is="collapsed(x) ? ChevronDown : ChevronUp" />
            </button>
            <button
              class="sub timer"
              @click="
                focus = x;
                draft =
                  x.rest ?? d.exerciseRest?.[x.name.toLowerCase()] ?? d.rest;
                modal = 'rest';
              "
            >
              <Timer />Default
              {{
                fmtTime(
                  x.rest ?? d.exerciseRest?.[x.name.toLowerCase()] ?? d.rest,
                )
              }}
            </button>
            <button class="bare" aria-label="Exercise options" @click="menu(x)">
              <Ellipsis />
            </button>
          </div>
          <small
            class="muscle3"
            v-if="!collapsed(x) && lookup.get(x.name)?.group"
            >{{ lookup.get(x.name).group }}</small
          >
          <button v-if="collapsed(x)" class="recap3" @click="toggleCard(x)">
            {{ recap(x) }}
          </button>
          <template v-else>
            <div
              v-if="
                active &&
                d.suggestions !== false &&
                !x.hideCoach &&
                currentTarget(x)
              "
              class="spread"
            >
              <details>
                <summary>{{ currentTarget(x)?.label }}</summary>
                <small>{{ currentTarget(x)?.reason }}</small>
              </details>
              <button
                v-if="currentTarget(x)?.canApply"
                class="sub accent"
                @click="applyTarget(x)"
              >
                Apply</button
              ><button
                aria-label="Hide suggestion"
                class="circle"
                @click="x.hideCoach = true"
              >
                <X />
              </button>
            </div>
            <small class="accent" v-if="active && repHints.get(x)"
              >{{ repHints.get(x) }} reps for a new PR</small
            >
            <small v-if="active && x.link && nextInGroup(workout.ex, x.link)"
              >Next · {{ nextInGroup(workout.ex, x.link).name }} · set
              {{ nextInGroup(workout.ex, x.link).index + 1 }}</small
            >
            <small v-else-if="x.link"
              >Superset ·
              {{
                workout.ex
                  .filter((y) => y !== x && y.link === x.link)
                  .map((y) => y.name)
                  .join(" + ")
              }}</small
            >
            <button
              v-if="active && d.cues?.[x.name]"
              class="permanentCue"
              @click="
                focus = x;
                modal = 'exercise';
              "
            >
              Cue · {{ d.cues[x.name] }}
            </button>
            <p v-if="x.notes">{{ x.notes }}</p>
            <button
              v-if="active && remainingTargets(x).length"
              class="sub"
              @click="propagate(x)"
            >
              Apply {{ show(changedWeight.w) }} to remaining sets
            </button>
            <template v-if="active && x.sets.some((s) => s.rx)">
              <small
                v-for="s in x.sets.filter(
                  (s, i, g) =>
                    s.rx &&
                    !(s.t & 1) &&
                    g.findIndex((v) => v.rx?.order === s.rx.order) === i,
                )"
                >{{ s.rx.text }}
                <details
                  v-if="
                    s.rx.detail ||
                    (s.rx.originalKg != null &&
                      s.rx.originalKg !== s.rx.plannedKg)
                  "
                >
                  <summary>
                    {{ s.rx.suggestion ? "Suggested" : "Adjusted" }} ·
                    {{ show(s.rx.suggestion || s.rx.plannedKg) }}
                  </summary>
                  Original {{ show(s.rx.originalKg ?? s.rx.plannedKg) }} ·
                  {{ s.rx.detail }}
                </details>
                <button
                  v-if="s.rx.suggestion && !s.done && !s.manualTarget"
                  class="sub"
                  @click="setOffer(x, s)"
                >
                  Use
                  {{
                    s.rx.detail
                      ? x.sets
                          .filter(
                            (v) =>
                              !v.done &&
                              !v.manualTarget &&
                              v.rx?.order === s.rx.order &&
                              v.rx.suggestion,
                          )
                          .map((v) => show(v.rx.suggestion))
                          .join(" / ")
                      : show(s.rx.suggestion)
                  }}
                  × {{ s.rx.offerReps }}
                </button>
              </small>
              <template v-for="a in [B.attemptAdvice(d, x)]"
                ><div v-if="a" class="spread">
                  <small>{{ a.message }}</small><button
                    v-if="a.target"
                    class="chip"
                    @click="attempt(x)"
                  >
                    Use {{ show(a.target) }}
                  </button>
                </div></template
              >
            </template>
            <div :class="['setrow', 'labels', { editing }]">
              <span>Set</span><span v-if="active">Rest</span
              ><span v-if="active" aria-label="Previous" class="prevLabel"
                >Prev<span>ious</span></span
              ><span>{{ d.unit }}</span
              ><span>Reps</span><Check v-if="active" />
            </div>
            <template v-for="(s, i) in x.sets" :key="i">
              <div
                :class="[
                  'setrow',
                  {
                    done: s.done,
                    editing,
                    next3:
                      active &&
                      s ===
                        (x.link
                          ? nextInGroup(workout.ex, x.link)?.s
                          : x.sets.find((y) => !y.done)),
                  },
                ]"
                @touchstart.passive="swipe = $event.touches[0]"
                @touchend.passive="swipeEnd($event, s)"
              >
                <button
                  class="num"
                  @click="tag(s)"
                  @contextmenu.prevent="tag(s)"
                  :aria-label="'Set ' + (i + 1) + ' details'"
                >
                  {{
                    s.t & 1
                      ? "W"
                      : s.t & 2
                        ? "T"
                        : s.t & 64
                          ? "D"
                          : s.t & 4
                            ? "B"
                            : i + 1
                  }}
                  <small v-if="s.pr?.length">PR</small
                  ><small v-else-if="s.t & 32">F</small
                  ><small v-else-if="s.rpe">@{{ s.rpe }}</small>
                </button>
                <button
                  v-if="active"
                  class="setTime"
                  :class="{ accent: s.restOverride }"
                  :aria-label="'Rest after set ' + (i + 1)"
                  @click="setRest(x, s)"
                >
                  {{ fmtTime(B.effectiveRest(d, x, s)) }}
                </button>
                <button
                  v-if="active"
                  class="prior3"
                  :disabled="s.done || s.manualTarget !== false || !prior(x, i)"
                  @click="useGhost(s, prior(x, i))"
                >
                  {{
                    prior(x, i)
                      ? weight(prior(x, i).w) + " × " + prior(x, i).r
                      : "—"
                  }}
                </button>
                <input
                  :aria-label="'Weight ' + (i + 1)"
                  type="number"
                  inputmode="decimal"
                  step="any"
                  min="0"
                  :value="weight(s.w)"
                  :disabled="s.done"
                  @focus="$event.target.select()"
                  @blur="active && suspicious(x, s, i) && (warning = s)"
                  @input="update(s, 'w', $event.target.value)"
                />
                <input
                  :aria-label="'Reps ' + (i + 1)"
                  type="number"
                  inputmode="numeric"
                  :min="s.t & 32 ? 0 : 1"
                  :value="s.r"
                  :disabled="s.done"
                  @focus="$event.target.select()"
                  @input="update(s, 'r', $event.target.value)"
                />

                <button
                  v-if="active"
                  :class="['tick', { checked: s.done }]"
                  :aria-label="
                    (s.done ? 'Undo' : 'Complete') + ' set ' + (i + 1)
                  "
                  @click="complete(x, s, i)"
                >
                  <Check />
                </button>
              </div>
              <div class="wrap" v-if="active && warning === s">
                Check {{ show(s.w) }}
                <button
                  class="chip"
                  @click="
                    warning = null;
                    $event.currentTarget.parentElement.previousElementSibling
                      .querySelector('input')
                      .focus();
                  "
                >
                  Edit
                </button>
                <button class="chip" @click="complete(x, s, i, true)">
                  Keep & log
                </button>
              </div>
              <button
                class="sub accent"
                v-if="active && source(x) === s"
                @click="chooseBackoff(x)"
              >
                Backoff
              </button>
            </template>
            <div style="display: flex; gap: 6px; align-items: baseline">
              <button
                class="addset"
                @click="
                  x.sets.push(
                    active
                      ? prescribe(
                          set(x.sets.at(-1)?.w || 0, x.sets.at(-1)?.r || 5),
                        )
                      : set(x.sets.at(-1)?.w || 0, x.sets.at(-1)?.r || 5),
                  )
                "
              >
                <Plus />Add set
              </button>
              <button
                v-if="active"
                class="chip"
                style="flex-shrink: 0"
                @click="duplicateLast(x)"
              >
                Duplicate last
              </button>
            </div></template
          >
        </section>
        <button class="primary" @click="pick()"><Plus />Add exercise</button>
        <template v-if="editing">
          <textarea
            v-model="workout.notes"
            placeholder="Workout notes"
            rows="2"
          ></textarea
          ><button class="danger" @click="go('Train')">
            Cancel edit
          </button></template
        >
      </template>
      <template v-else-if="tab === 'Train'">
        <section class="box panel3 today3">
          <div class="row heading">
            <CalendarDays />{{
              new Date(today + "T12:00:00").toLocaleDateString("en", {
                weekday: "long",
                month: "short",
                day: "numeric",
              })
            }}<button
              style="margin-left: auto"
              aria-label="Schedule options"
              @click="inspectDate(today)"
            >
              <Ellipsis />
            </button>
          </div>
          <small v-if="todayEntry.assigned"
            >Completed · {{ todayEntry.title }}</small
          >
          <template v-if="todayEntry.rest"
            ><h2>REST DAY</h2>
            <small>{{ upcoming }}</small></template
          >
          <template v-if="todayEntry.pending"
            ><button class="bare" @click="inspectDate(today)">
              <h1>{{ todayEntry.title }} ›</h1>
            </button>
            <p>
              {{ todayPlan.ex.map((x) => short(x.name)).join(", ") }}
            </p>
            <small v-if="todayDuration">{{ todayDuration }}</small>
            <button
              class="primary"
              @click="launch(todayPlan, todayEntry.key)"
              :disabled="todayEntry.block && block.status === 'paused'"
            >
              <Play />Start workout
            </button>
          </template>
          <div class="row">
            <button
              :class="todayEntry.pending ? 'secondary' : 'primary'"
              @click="
                draft = '';
                modal = 'quick';
              "
            >
              Empty workout</button
            ><button
              class="secondary"
              @click="
                folder = 'All';
                edit();
              "
            >
              <Plus />Template
            </button>
          </div>
        </section>
        <button
          class="box spread libraryCard"
          aria-label="Workout Calendar"
          @click="calendar = !calendar"
        >
          <CalendarDays /><span
            >Workout Calendar<small
              >{{ plannedDays }} workouts · next 28 days</small
            ></span
          ><ChevronDown />
        </button>
        <section v-if="calendar" class="box training">
          <button
            v-if="block"
            class="secondary blockHead"
            @click="training.open('manage')"
          >
            <b
              >{{ block.source.mode.toUpperCase() }} ·
              {{
                block.status === "paused"
                  ? "Paused"
                  : today < block.plan.slots[0].date
                    ? "Upcoming"
                    : blockCount === blockWork.length
                      ? "Completed"
                      : "Active"
              }}
              ›</b
            >
            <small>{{ B.position(block, currentSlot) }}</small>
            <small
              >{{ blockCount }} / {{ blockWork.length }} workouts
              completed</small
            >
            <progress :max="blockWork.length || 1" :value="blockCount" />
          </button>
          <div class="row">
            <button
              v-if="!block"
              class="secondary"
              @click="training.open('choose')"
            >
              Create Block
            </button>
            <RotationEditor
              v-if="!block || d.rotation?.rules?.length"
              :d="d"
              :today="today"
              @launch="launch"
            />
          </div>
          <div class="spread">
            <button
              class="sub"
              @click="
                month = 0;
                selectedDate = today;
              "
            >
              Today</button
            ><button
              class="sub"
              aria-label="Calendar options"
              @click="calendarTools = !calendarTools"
            >
              <Ellipsis />
            </button>
          </div>
          <div v-if="calendarTools" class="wrap">
            <button class="chip" @click="calendarCopy(false)">
              Copy week to next</button
            ><button class="chip" @click="calendarCopy(true)">
              Copy previous month</button
            ><button
              v-if="!block"
              class="chip"
              @click="training.open('import')"
            >
              Import training block</button
            ><button class="chip" @click="training.download(block, true)">
              {{ block ? "Export training block" : "Blank CSV" }}
            </button>
          </div>
          <template v-if="calendar"
            ><div class="spread">
              <button
                class="circle"
                aria-label="Previous month"
                @click="month--"
              >
                <ChevronLeft /></button
              ><b>{{
                first.toLocaleDateString("en", {
                  month: "long",
                  year: "numeric",
                })
              }}</b
              ><button class="circle" aria-label="Next month" @click="month++">
                <ChevronRight />
              </button>
            </div>
            <div class="days">
              <small v-for="k in 'MTWTFSS'">{{ k }}</small><button
                v-for="k in dates"
                :disabled="!k"
                @click="inspectDate(k)"
                :aria-label="
                  k
                    ? [
                        k,
                        agenda.get(k).title,
                        agenda.get(k).rest ? 'Rest' : '',
                        agenda.get(k).sessions.length ? 'Completed' : '',
                        agenda.get(k).pending
                          ? k < today
                            ? 'Missed'
                            : 'Scheduled'
                          : '',
                      ].join(' ')
                    : ''
                "
                :class="{
                  today: k === today,
                  trained: trained.has(k),
                  chosenDay: k === selectedDate,
                }"
              >
                {{ k ? +k.slice(-2) : ""
                }}<small>{{ marker(agenda.get(k), k) }}</small>
              </button>
            </div></template
          >
        </section>
        <button
          class="box spread libraryCard"
          @click="training.open('library')"
        >
          <BookOpen /><span
            >Workout Library<small
              >Strength · Powerbuilding · Bodybuilding</small
            ></span
          ><ChevronRight />
        </button>
        <div class="spread folderhead">
          <div>
            <b>MY ROUTINES ({{ folders.length }})</b>
          </div>
          <button
            class="sub accent"
            @click="
              draft = '';
              modal = 'folder';
            "
          >
            <FolderPlus />Folder
          </button>
        </div>
        <template v-for="f in folders" :key="f">
          <div class="folder row">
            <button class="fold" @click="toggle(f)">
              <Folder fill="currentColor" /><b>{{ f }}</b
              ><span>{{ routines(f).length }}</span>
            </button>
            <button
              aria-label="Folder options"
              @click="
                folder = f;
                modal = 'manageFolder';
              "
            >
              <Ellipsis /></button
            ><button :aria-label="'Toggle ' + f" @click="toggle(f)">
              <component :is="opened.includes(f) ? ChevronUp : ChevronDown" />
            </button>
          </div>
          <template v-if="opened.includes(f)">
            <section
              class="box plan"
              v-for="p in routines(f)"
              :key="p.id"
              @pointerdown="long(p)"
              @pointermove="cancel"
              @pointerup="cancel"
              @pointercancel="cancel"
              @contextmenu.prevent="
                planView = p;
                modal = 'move';
              "
            >
              <button class="ename" @click="!modal && openPlan(p)">
                {{ p.name
                }}<small
                  >{{ p.ex.length }} exercises{{
                    lastDates.has(p.id) ? " · Last: " + lastDates.get(p.id) : ""
                  }}</small
                >
              </button>
              <button class="sub accent" @click="launch(p)">Start</button>
              <button
                aria-label="Routine options"
                @click="
                  planView = p;
                  modal = 'routineActions';
                "
              >
                <Ellipsis />
              </button>
            </section> </template
        ></template>
      </template>
      <template v-else-if="tab === 'Coach'">
        <section class="box">
          <h2>RPE 11 Coach</h2>
          <p>
            Ask for a session, such as “heavy bench” or “legs”. This offline
            coach uses your routines and comparable sessions. Review targets
            before starting.
          </p>
        </section>
        <article v-for="item in d.chat">
          <b>{{ item.q }}</b>
          <section class="box" v-if="item.p">
            <h2>{{ item.p.name }}</h2>
            <small v-for="line in item.advice">{{ line }}</small>
            <div class="line" v-for="x in item.p.ex">
              {{ x.name
              }}<small>{{
                x.sets.map((s) => show(s.w) + " × " + s.r).join(" · ")
              }}</small>
            </div>
            <div class="row">
              <button class="primary" @click="launch({ ...item.p, id: null })">
                Start</button
              ><button class="secondary" @click="edit({ ...item.p, id: id() })">
                Save
              </button>
            </div>
          </section>
          <p v-else-if="item.advice?.length" v-for="line in item.advice">
            {{ line }}
          </p>
          <p v-else>Create a template or log a workout first.</p>
        </article>
        <div class="scroll">
          <button
            type="button"
            class="chip"
            v-for="suggestion in d.chat?.at(-1)?.quick?.length
              ? d.chat.at(-1).quick
              : prompts"
            @click="
              question = suggestion;
              ask();
            "
          >
            {{ suggestion }}
          </button>
        </div>
        <form class="row" @submit.prevent="ask">
          <input placeholder="Ask Coach..." v-model="question" /><button
            class="mini"
          >
            Send
          </button>
        </form>
        <button v-if="d.chat?.length" class="danger" @click="d.chat = []">
          Clear chat
        </button></template
      >

      <template v-else-if="tab === 'History'">
        <ComparePeriods :d="d" :today="today" :lookup="lookup" :show="show" />
        <button class="sub accent" @click="chooseFile('csv')">
          <Upload />CSV Import
        </button>
        <div class="row">
          <button
            v-for="v in ['Overview', 'Workout Log']"
            :class="v === view ? 'primary' : 'secondary'"
            @click="view = v"
          >
            {{ v }}
          </button>
        </div>
        <template v-if="view === 'Overview'"
          ><section class="box stats">
            <div>
              <strong>{{ d.history.length }}</strong><small>Workouts</small>
            </div>
            <div>
              <strong>{{ streak(d.history, 1) }}</strong><small
                >Weekly streak</small
              >
            </div>
            <div>
              <strong>{{ show(stats.totals.volume) }}</strong><small
                >Total volume</small
              >
            </div>
          </section>
          <h2>Current estimated 1RM</h2>
          <div class="box stats">
            <div v-for="n in big">
              <strong>{{
                stats.current[key(n)] ? show(stats.current[key(n)]) : "—"
              }}</strong><small>{{ n }}</small>
            </div>
          </div>
          <section class="box">
            <b>Weekly volume · {{ d.unit }}</b>
            <div class="chart">
              <div v-for="w in weekly">
                <small>{{ Math.round(weight(w.value)) }}</small><i
                  :style="{ height: (100 * w.value) / chartMax + 'px' }"
                /><small>{{ w.label }}</small>
              </div>
            </div>
          </section>
          <section class="box">
            <h2>Performed lifts ({{ performed.length }})</h2>
            <input
              placeholder="Search performed lifts"
              v-model="liftSearch"
              @input="lift = ''"
            /><select
              style="width: 100%; margin: 10px 0"
              v-if="performed.length"
              :value="lift || performed[0]"
              @change="lift = $event.target.value"
            >
              <option v-for="n in performed">{{ n }}</option>
            </select>
            <div class="wrap">
              <button
                v-for="n in [30, 90, 365, 0]"
                :class="['chip', { selected: range === n }]"
                @click="range = n"
              >
                {{ n ? n + " days" : "All time" }}
              </button>
            </div>
            <template v-if="peak"
              ><h2>Best set // {{ date(peak.date) }}</h2>
              <div class="spread">
                <b>{{ show(peak.w) }} × {{ peak.r }}</b
                ><b>Est. 1RM {{ show(peak.estimate) }}</b>
              </div>
              <div class="chart">
                <div v-for="s in trend.slice(0, 6).reverse()">
                  <small>{{ weight(s.estimate) }}</small><i
                    :style="{
                      height: (s.estimate / (peak.estimate || 1)) * 100 + 'px',
                    }"
                  /><small>{{ date(s.date) }}</small>
                </div>
              </div></template
            >
            <p v-else>No working sets in this period.</p>
          </section> </template
        ><template v-else
          ><label class="search"
            ><Search /><input
              placeholder="Find a workout or lift"
              v-model="filter"
          /></label>
          <p v-if="!recent.length">No workouts to show.</p>
          <button v-for="w in recent" class="routine" @click="summaryOf(w)">
            <span class="icon"><History /></span>
            <div>
              <b>{{ w.name }}</b><small
                >{{ date(w.start) }} · {{ working(w).length }} sets ·
                {{ show(volume(w)) }}</small
              >
            </div>
            <ChevronRight />
          </button>
        </template> </template
      ><template v-else-if="tab === 'Body'">
        <MusclePanel
          :d="d"
          :lookup="lookup"
          :today="today"
          :targets="targets"
          @details="details"
        />
        <section class="box">
          <details>
            <summary>Goal & effort</summary>
            <p>
              {{ balance.productive }} / {{ balance.rated }} rated workouts ·
              RPE 7.5–9
            </p>
            <label
              >Weekly goal<select v-model="d.goal">
                <option v-for="i in 7" :value="i">{{ i }}</option>
              </select></label
            >
          </details>
          <h2>{{ weekCount }} / {{ d.goal }} workouts</h2>
          <progress :value="weekCount" :max="d.goal" /><small
            >Streak · {{ streak(d.history, d.goal) }} weeks · On phase
            {{ phaseWeeks(d) }} weeks</small
          >
        </section>
        <section class="box">
          <b>DAILY CALORIE TARGET</b
          ><template v-if="bio.base"
            ><h2>{{ bio.target }} kcal / day</h2>
            <p>Estimated maintenance · {{ bio.maintenance }} kcal</p>
            <details>
              <summary>Training phase & breakdown</summary>
              <div class="stats">
                <span>Base {{ bio.base }}</span
                ><span>Steps +{{ bio.walk }}</span
                ><span>Workout +{{ bio.training }}</span>
              </div>
              <label
                >Daily adjustment ·
                {{ d.customDelta ?? phases[d.phase] ?? 0 }} kcal<input
                  type="range"
                  min="-800"
                  max="800"
                  step="50"
                  :value="d.customDelta ?? phases[d.phase] ?? 0"
                  @input="d.customDelta = +$event.target.value"
              /></label>
              <button
                v-if="d.customDelta != null"
                class="sub"
                @click="delete d.customDelta"
              >
                Use phase target
              </button>
            </details></template
          >
          <p v-else>
            Log weight and body fat, or enter weight, height, age and sex for an
            estimate.
          </p>
          <label class="spread"
            >Phase<select
              :value="d.phase || 'Maintain'"
              @change="
                d.phase = $event.target.value;
                delete d.customDelta;
              "
            >
              <option v-for="(_, phase) in phases">{{ phase }}</option>
            </select></label
          >
        </section>
        <div class="box stats">
          <div>
            <strong>{{
              d.logs.find((l) => l.w) ? show(d.logs.find((l) => l.w).w) : "—"
            }}</strong><small>Latest weight</small>
          </div>
          <div>
            <strong>{{
              d.logs.find((l) => l.day === today)?.steps ?? "—"
            }}</strong><small>Steps today</small>
          </div>
        </div>
        <button class="primary" @click="log()"><Plus />Check in</button>
        <button class="secondary" @click="chooseFile('health')">
          Import Apple Health ZIP or XML
        </button>
        <p>
          Import weight and steps from Export All Health Data in Health.
          Processing stays on this device. See Settings for details.
        </p>
        <h2>Measurements</h2>
        <button class="routine" v-for="l in d.logs" @click="log(l)">
          <div>
            <b>{{ l.day }}</b><small>{{
              [
                l.w && show(l.w),
                l.steps && l.steps + " steps",
                l.height && l.height + " cm tall",
                l.waist && l.waist + " cm waist",
                l.bf && l.bf + "% fat",
              ]
                .filter(Boolean)
                .join(" · ")
            }}</small>
          </div>
          <SquarePen />
        </button>
      </template>
      <template v-else-if="tab === 'Profile'">
        <button
          class="identity"
          aria-label="Edit athlete"
          @click="modal = 'account'"
        >
          <img
            :src="d.photo || logo"
            alt="Athlete"
            @error="$event.target.src = logo"
          />
          <span
            ><b>{{ d.name || "Athlete" }}</b
            ><strong v-if="equippedTitle(d)">{{ equippedTitle(d) }}</strong>
            <small
              >{{ d.history.length }} workout{{
                d.history.length === 1 ? "" : "s"
              }}
              · {{ earned.length }}/{{ trophies.length }} achievements</small
            ></span
          ><SquarePen />
        </button>
        <section class="box panel3">
          <button
            class="spread heading"
            aria-label="Edit profile"
            @click="modal = 'account'"
          >
            Current bio-stats<SquarePen />
          </button>
          <div class="triplet">
            <button @click="go('Body')">
              <strong>{{
                snapshot.w ? show(snapshot.w) : "—"
              }}</strong>Weight<small v-if="snapshot.delta != null"
                >{{ snapshot.delta > 0 ? "+" : "" }}{{ show(snapshot.delta) }} ·
                30d</small
              >
            </button>
            <button @click="log()">
              <strong>{{ bio.bf ? bio.bf + "%" : "—" }}</strong>Est. fat
            </button>
            <button @click="go('History')">
              <strong>{{ snapshot.dots ?? "—" }}</strong>Est. DOTS
            </button>
          </div>
        </section>
        <section class="box panel3">
          <button
            class="row heading"
            aria-label="Edit lifts"
            @click="modal = 'pin'"
          >
            <Dumbbell />Strength records<SquarePen style="margin-left: auto" />
          </button>
          <div v-if="snapshot.total" class="total3">
            <strong>{{ show(snapshot.total) }}</strong>Combined best lifts<small
              v-if="snapshot.target"
              >of {{ show(snapshot.target) }} ·
              {{ show(Math.max(0, snapshot.target - snapshot.total)) }}
              left</small
            >
          </div>
          <button
            class="record3"
            v-for="g in goalRows"
            :key="g.name"
            @click="
              selectedLift = g;
              modal = 'lift';
            "
          >
            <span class="spread"
              ><b>{{
                d.pinned.filter((n) => short(n) === short(g.name)).length > 1
                  ? g.name
                  : short(g.name)
              }}</b
              ><span v-if="g.target"
                >Goal: <strong>{{ show(g.target) }}</strong></span
              ></span
            >
            <small
              >Best:
              {{ g.best ? show(g.best.w) + " × " + g.best.r : "—" }}</small
            >
            <span class="progress3" v-if="g.target && g.best"
              ><progress :value="g.best.w" :max="g.target" />{{
                g.best.w >= g.target
                  ? "✓ 100"
                  : Math.min(99, Math.round((100 * g.best.w) / g.target))
              }}%</span
            >
          </button>
        </section>
        <section class="box panel3">
          <button
            class="row heading"
            aria-label="Edit trophies"
            @click="
              d.medals = showcase.map((t) => t[0]);
              modal = 'medals';
            "
          >
            <Trophy />Trophy showcase<SquarePen style="margin-left: auto" />
          </button>
          <div class="medals">
            <button
              v-for="(t, i) in showcase"
              @click="
                medal = t;
                modal = 'medal';
              "
            >
              <img :src="artwork(t, i)" :alt="t[2]" />{{
                t[0].replace(/\s*\([^)]*\)$/, "")
              }}
            </button>
          </div>
          <button
            v-if="!showcase.length"
            class="sub"
            @click="go('Achievements')"
          >
            Achievements
          </button>
        </section></template
      ><template v-else
        ><Collection
          :d="d"
          :items="achieved"
          :earned="earned"
          :art="artwork"
          :progress="progress"
          :meta="meta"
          v-model="sort"
          @open="
            (t) => {
              medal = t;
              modal = 'medal';
            }
          "
      /></template>
    </main>
    <TrainingPanel
      ref="training"
      :d="d"
      :today="today"
      :catalog="data"
      :last="last"
      :folders="folders"
      @launch="launch"
      @message="message"
      @history="summaryOf"
      @schedule="schedule"
      @resume="go('Train')"
    />
    <footer>
      <div class="rest" v-if="remaining">
        <progress
          class="liveRest"
          :max="Math.max(remaining, d.active.restTotal || 0)"
          :value="remaining"
        />
        <button @click="adjustRest(-30)">−30s</button
        ><strong>{{ fmtTime(remaining) }}</strong
        ><button
          :aria-label="d.active.pause ? 'Resume timer' : 'Pause timer'"
          @click="pause"
        >
          <component :is="d.active.pause ? Play : Pause" /></button
        ><button @click="adjustRest(30)">+30s</button
        ><button @click="rest(0)">Skip</button>
      </div>
    </footer>
    <div v-if="modal" class="shade" @click.self="modal = ''">
      <section role="dialog" class="sheet">
        <div class="spread">
          <h2>{{ modalTitle }}</h2>
          <button class="circle" aria-label="Close" @click="modal = ''">
            <X />
          </button>
        </div>
        <template v-if="modal === 'weekly'">
          <h2>{{ weeklyReport.workouts }} / {{ d.goal }} workouts</h2>
          <b
            >{{ show(weeklyReport.volume) }} lifted · {{ weeklyReport.prs }} PR
            sets</b
          >
          <p v-if="weeklyReport.training != null">
            Estimated workout calories ·
            {{ weeklyReport.training }} kcal<br />Projected steps ·
            {{ weeklyReport.walk }} kcal
          </p>
        </template>
        <form v-if="modal === 'quick'" @submit.prevent="startNamed">
          <input
            placeholder="Workout Name (e.g. Upper Power)"
            v-model="draft"
            maxlength="80"
          /><button class="primary">Launch</button>
        </form>
        <form v-if="modal === 'folder'" @submit.prevent="createFolder">
          <input
            placeholder="Folder Name (e.g. Powerlifting)"
            v-model="draft"
            maxlength="32"
          /><button class="primary">Create</button>
        </form>
        <template v-if="modal === 'move'"
          ><h2>{{ planView.name }}</h2>
          <div class="row">
            <button
              class="secondary"
              @click="
                reorderPlan(planView, -1);
                modal = '';
              "
            >
              Move up</button
            ><button
              class="secondary"
              @click="
                reorderPlan(planView, 1);
                modal = '';
              "
            >
              Move down
            </button>
          </div>
          <button
            v-for="f in folders"
            class="secondary"
            @click="
              planView.folder = f;
              opened = [f];
              modal = '';
            "
          >
            {{ f }}
          </button></template
        ><template v-if="modal === 'workoutMenu' && active"
          ><label
            >Workout title<input v-model="workout.name" maxlength="80" /></label
          ><label>Workout notes<textarea v-model="workout.notes" /></label>
          <details v-if="workout.source">
            <summary>Note for next workout</summary>
            <textarea v-model="workout.nextNote" />
          </details>
          <button
            class="secondary"
            @click="
              rest(d.rest);
              modal = '';
            "
          >
            Start rest timer</button
          ><button
            class="secondary"
            @click="
              modal = '';
              navigate('Settings');
            "
          >
            Settings</button
          ><button class="danger" @click="discard">
            Discard workout
          </button></template
        >
        <template v-if="modal === 'manageFolder'">
          <button class="secondary" @click="edit()">+ Template</button>
          <button class="secondary" @click="reorderFolder(folder, -1)">
            Move up</button
          ><button class="secondary" @click="reorderFolder(folder, 1)">
            Move down
          </button>
          <button
            class="secondary"
            v-if="folder !== 'Uncategorized'"
            @click="
              renameFolder(folder);
              modal = '';
            "
          >
            Rename
          </button>
          <button
            class="danger"
            v-if="folder !== 'Uncategorized'"
            @click="
              erase(folder);
              modal = '';
            "
          >
            Delete folder
          </button></template
        >
        <template v-if="modal === 'routineActions'"
          ><button class="secondary" @click="edit(planView)">
            Edit template &amp; exercises</button
          ><button class="secondary" @click="modal = 'move'">
            Move to folder</button
          ><button class="danger" @click="removePlan">
            Delete template
          </button></template
        >
        <template v-if="modal === 'plan'">
          <WorkoutPreview :plan="planView" :d="d" />
          <button class="primary" @click="launch(planView)">
            Start routine</button
          ><button class="secondary" @click="edit(planView)">
            Edit routine</button
          ><button class="danger" @click="removePlan">Delete routine</button>
        </template>
        <template v-if="modal === 'schedule'">
          <h2>{{ selection }}</h2>
          <small v-if="at(d.rotation, selection) !== undefined"
            >{{ d.schedule[selection] ? "Manual override · " : "" }}Rotation ·
            {{
              d.plans.find((p) => p.id === at(d.rotation, selection))?.name ||
              (at(d.rotation, selection) === null ? "Rest" : "Removed template")
            }}</small
          >
          <button
            class="secondary"
            v-if="
              d.rotation &&
              (d.rotation.skip.includes(selection) ||
                (d.schedule[selection] &&
                  at(d.rotation, selection) !== undefined))
            "
            @click="
              delete d.schedule[selection];
              d.rotation.skip = d.rotation.skip.filter((k) => k !== selection);
              modal = '';
            "
          >
            Use rotation
          </button>
          <button
            v-for="w in d.history.filter((w) => day(w.start) === selection)"
            class="secondary"
            @click="
              modal = '';
              summaryOf(w);
            "
          >
            Completed · {{ w.name }}
          </button>
          <button
            v-if="d.schedule[selection] && B.slotOn(block, selection)"
            class="secondary"
            @click="
              delete d.schedule[selection];
              modal = '';
            "
          >
            Remove manual override
          </button>
          <p>Schedule a routine</p>
          <button
            v-for="p in d.plans"
            class="exercise spread"
            @click="
              d.schedule[selection] = p.id;
              if (d.rotation)
                d.rotation.skip = d.rotation.skip.filter(
                  (k) => k !== selection,
                );
              modal = '';
            "
          >
            {{ p.name }}<Check v-if="scheduled(selection) === p" />
          </button>
          <button
            class="danger"
            @click="
              delete d.schedule[selection];
              if (selection >= today && at(d.rotation, selection) !== undefined)
                d.rotation.skip.push(selection);
              modal = '';
            "
          >
            Clear schedule
          </button>
        </template>
        <template v-if="modal === 'custom'">
          <input
            v-model="custom"
            placeholder="Exercise name"
            maxlength="80"
          /><input
            v-model="alias"
            placeholder="Search aliases (optional)"
          /><select v-model="newGroup">
            <option v-for="g in groups">{{ g }}</option></select
          ><label class="spread"
            >Compound movement<input
              type="checkbox"
              v-model="compound" /></label
          ><button class="primary" @click="create">Create exercise</button>
        </template>
        <template v-if="modal === 'setup'">
          <h2>{{ chosen.name }}</h2>
          <label class="spread"
            >Top weight ({{ d.unit }})<input
              type="number"
              min="0"
              inputmode="decimal"
              v-model.number="top"
              @focus="$event.target.select()"
          /></label>
          <label class="spread" v-if="chosen.compound && !rebuild"
            >Build warmup sets<input type="checkbox" v-model="warm"
          /></label>
          <label class="spread" v-if="warm"
            >Add two backoffs<input type="checkbox" v-model="back"
          /></label>
          <div class="wrap" v-if="back && warm">
            <button
              class="chip"
              :class="{ selected: drop === n }"
              v-for="n in drops"
              @click="drop = n"
            >
              −{{ n }}%
            </button>
          </div>
          <p>
            {{
              proposed.length
                ? proposed.map((s) => show(s.w) + " × " + s.r).join(" · ")
                : "Check top weight or disable warmups."
            }}
          </p>
          <button class="primary" :disabled="!proposed.length" @click="apply">
            {{
              rebuild
                ? "Replace sets"
                : swap
                  ? "Replace exercise"
                  : "Add to workout"
            }}
          </button>
        </template>
        <form
          v-if="modal === 'rest'"
          @submit.prevent="
            focus.rest = Number(draft);
            if (active)
              d.exerciseRest = {
                ...d.exerciseRest,
                [focus.name.toLowerCase()]: Number(draft),
              };
            modal = '';
          "
        >
          <h2>{{ focus.name }}</h2>
          <PlateTool v-if="barbell(focus, lookup)" :d="d" :x="focus" />
          <label
            >Custom seconds (10–600)<input
              type="number"
              inputmode="numeric"
              min="10"
              max="600"
              required
              v-model="draft" /></label
          ><button class="primary">Save</button
          ><button
            type="button"
            class="secondary"
            @click="
              delete focus.rest;
              if (active && d.exerciseRest)
                delete d.exerciseRest[focus.name.toLowerCase()];
              modal = '';
            "
          >
            Use default
          </button>
        </form>
        <template v-if="modal === 'exercise'">
          <h2>{{ focus.name }}</h2>
          <PlateTool v-if="barbell(focus, lookup)" :d="d" :x="focus" />
          <label class="spread"
            >Rest (seconds)<input
              type="number"
              min="0"
              :value="focus.rest"
              @change="
                focus.rest =
                  $event.target.value === ''
                    ? undefined
                    : Math.min(
                        3600,
                        Math.max(0, Math.floor($event.target.value)),
                      )
              "
              :placeholder="d.rest"
          /></label>
          <details v-if="active">
            <summary>Permanent exercise cue</summary>
            <textarea
              :value="d.cues?.[focus.name] || ''"
              @input="d.cues = { ...d.cues, [focus.name]: $event.target.value }"
              placeholder="Rack height, grip or setup"
            />
          </details>
          <textarea
            placeholder="This workout only"
            v-model="focus.notes"
          ></textarea>
          <button class="secondary" @click="details(focus.name)">
            View form cues
          </button>
          <button
            v-if="
              !active &&
              lookup.get(focus.name)?.compound &&
              !focus.sets.some((s) => s.done || s.t & 5)
            "
            class="secondary"
            @click="setup(lookup.get(focus.name), true)"
          >
            Build warmup sets
          </button>
          <WarmupTool
            v-if="active"
            :x="focus"
            :d="d"
            :lookup="lookup"
            :show="show"
            @close="modal = ''"
          />
          <button
            v-if="focus.sets.some((s) => !s.done)"
            class="secondary"
            @click="pick(true)"
          >
            {{ active ? "Replace exercise (today only)" : "Replace exercise" }}
          </button>
          <button
            class="secondary"
            v-if="focus.link || workout.ex.at(-1) !== focus"
            @click="linkNext"
          >
            {{ focus.link ? "Unlink superset" : "Link superset with next" }}
          </button>
          <div class="row">
            <button
              v-for="n in [-1, 1]"
              class="secondary"
              @click="move(workout.ex, workout.ex.indexOf(focus), n)"
            >
              {{ n === 1 ? "Move down" : "Move up" }}
            </button>
          </div>
          <button
            class="danger"
            v-if="!focus.sets.some((s) => s.done)"
            @click="
              if (focus.link) linkNext();
              workout.ex.splice(workout.ex.indexOf(focus), 1);
              modal = '';
            "
          >
            Remove exercise
          </button>
        </template>
        <template v-if="modal === 'backoffs' && source(focus)"
          ><h2>{{ focus.name }}</h2>
          <p>From {{ show(source(focus).w) }} · Rounded to your increment</p>
          <div class="wrap">
            <button
              v-for="n in drops"
              :class="['chip', { selected: drop === n }]"
              @click="drop = n"
            >
              −{{ n }}%
            </button>
          </div>
          <button class="primary" @click="generateBackoff">
            Fill backoffs ·
            {{ show(Math.round(loadAfterDrop / d.step) * d.step) }}
          </button></template
        >
        <form
          v-if="modal === 'setRest'"
          @submit.prevent="
            currentSet.restOverride = Number(draft);
            modal = '';
          "
        >
          <div class="spread">
            <button
              type="button"
              class="sub"
              @click="draft = Math.max(5, +draft - 15)"
            >
              −15s
            </button>
            <h2>{{ fmtTime(+draft) }}</h2>
            <button
              type="button"
              class="sub"
              @click="draft = Math.min(600, +draft + 15)"
            >
              +15s
            </button>
          </div>
          <label
            >Seconds · 5–600<input
              type="number"
              min="5"
              max="600"
              required
              v-model.number="draft"
          /></label>
          <button class="primary">Save</button
          ><button
            class="secondary"
            type="button"
            @click="
              delete currentSet.restOverride;
              modal = '';
            "
          >
            Use default ·
            {{ fmtTime(B.effectiveRest(d, focus, currentSet, 0)) }}
          </button>
        </form>
        <template v-if="modal === 'tags'">
          <small v-if="currentSet.rx">{{ currentSet.rx.text }}</small><button
            class="secondary"
            v-if="active"
            @click="
              rest(B.effectiveRest(d, focus, currentSet));
              modal = '';
            "
          >
            Start timer · {{ fmtTime(B.effectiveRest(d, focus, currentSet)) }}
          </button>
          <label v-if="active" class="spread"
            >Set rest (s)<input
              type="number"
              inputmode="numeric"
              placeholder="Default"
              min="5"
              max="600"
              v-model.number="currentSet.restOverride"
          /></label>
          <small v-if="currentSet.pr?.length"
            >{{ currentSet.pr.join(" · ") }} PR</small
          >
          <div class="wrap">
            <button
              v-for="(n, i) in names"
              :class="[
                'chip',
                {
                  selected:
                    currentSet.t & (2 ** i) && !(i === 2 && currentSet.t & 64),
                },
              ]"
              @click="toggleTag(2 ** i)"
            >
              {{ n }}
            </button>
          </div>
          <label class="spread"
            >RPE<select
              v-model="currentSet.rpe"
              @change="nextTick(() => refreshRecords(d))"
            >
              <option :value="null">None</option>
              <option v-for="i in 11" :value="4.5 + i / 2">
                {{ 4.5 + i / 2 }} · {{ 10 - (4.5 + i / 2) }} RIR
              </option>
            </select></label
          >
          <button class="primary" @click="modal = ''">Done</button>
          <button
            v-if="focus.sets.length > 1"
            class="danger"
            @click="
              removeSet(focus, currentSet);
              modal = '';
            "
          >
            Remove set
          </button>
        </template>
        <template v-if="modal === 'finish'">
          <p v-if="workout.ex.some((x) => x.sets.some((s) => !s.done))">
            You have unfinished sets. Only completed sets will go into history.
          </p>
          <p v-if="target">
            Save weights, reps and exercise changes to {{ target.name }}?
          </p>
          <button class="primary" @click="commit('keep')">
            {{ target ? "Finish without changing routine" : "Save workout" }}
          </button>
          <template v-if="target"
            ><button class="secondary" @click="commit('update')">
              Finish and update routine</button
            ><button
              class="secondary"
              v-if="workout.ex.some((x) => x.sets.some((s) => !s.done))"
              @click="commit('trim')"
            >
              Update and remove unfinished sets
            </button>
          </template>
        </template>
        <form v-if="modal === 'body'" @submit.prevent="saveLog">
          <input type="date" v-model="record.day" :max="today" required />
          <label
            class="spread"
            v-for="[k, label] in [
              ['w', 'Weight (' + d.unit + ')'],
              ['steps', 'Steps'],
              ['height', 'Height (cm)'],
              ['waist', 'Waist (cm)'],
              ['neck', 'Neck (cm)'],
              ...(d.sex === 'Female' ? [['hip', 'Hip (cm)']] : []),
              ['bf', 'Body fat %'],
            ]"
            >{{ label
            }}<input
              type="number"
              min="0"
              step="any"
              inputmode="decimal"
              v-model.number="record[k]"
          /></label>
          <small v-if="!d.sex"
            >Choose sex in Settings for a body fat estimate.</small
          >
          <template v-if="estimate"
            ><button
              type="button"
              class="secondary"
              @click="record.bf = estimate.bf"
            >
              Use estimated body fat · {{ estimate.bf }}%
            </button>
            <small
              >Army {{ estimate.army }}% · Navy {{ estimate.navy }}% · Lean
              {{ show(estimate.lean) }}</small
            ></template
          >
          <button class="primary">Save check-in</button>
          <button
            v-if="d.logs.some((l) => l.day === record.day)"
            class="danger"
            type="button"
            @click="deleteLog"
          >
            Delete check-in
          </button>
        </form>
        <form v-if="modal === 'goals'" @submit.prevent="submitGoals">
          <div class="row">
            <button
              type="button"
              v-for="m in [1, 12]"
              class="chip"
              :class="{ selected: editingGoals.months === m }"
              @click="openGoals(m)"
            >
              {{ m === 1 ? "1 month" : "1 year" }}
            </button>
          </div>
          <small
            >Highest weight lifted ({{ d.unit }}) · Leave blank to clear</small
          >
          <div class="row" v-for="(slot, i) in editingGoals.slots" :key="i">
            <select
              style="min-width: 0"
              v-model="slot.name"
              @change="
                slot.input = '';
                slot.target = 0;
              "
            >
              <option
                v-for="n in new Set([
                  slot.name,
                  ...d.pinned,
                  ...allSets.map((s) => s.name),
                  ...data.map((x) => x.name),
                ])"
                :disabled="
                  editingGoals.slots.some(
                    (other) => other !== slot && key(other.name) === key(n),
                  )
                "
              >
                {{ n }}
              </option>
            </select>
            <input
              :aria-label="'Goal ' + (i + 1)"
              style="max-width: 30%"
              type="number"
              min="0"
              max="9999"
              step="any"
              inputmode="decimal"
              v-model.number="slot.input"
            />
          </div>
          <button class="primary">Save goals</button>
        </form>
        <template v-if="modal === 'medals'"
          ><label v-for="([n], i) in earned"
            ><img
              :src="artwork(earned[i], i)"
              loading="lazy"
              decoding="async"
              width="38"
              height="38"
              alt=""
            /><input
              type="checkbox"
              v-model="d.medals"
              :value="n"
              :disabled="d.medals.length >= 3 && !d.medals.includes(n)"
            />{{ n }}</label
          ><button class="secondary" @click="go('Achievements')">
            Achievements
          </button></template
        >
        <template v-if="modal === 'medal'"
          ><img
            :src="artwork(medal)"
            :class="{ locked: !d.unlocks[medal[0]] }"
            style="display: block; margin: auto"
            width="152"
            alt=""
          /><b>{{ medal[2] }} · {{ meta[medal[4]].category }}</b>
          <button
            class="secondary"
            v-if="d.unlocks[medal[0]]"
            @click="feature(medal)"
          >
            {{
              showcase.some((t) => t[4] === medal[4])
                ? "Unfeature"
                : "Feature on profile"
            }}
          </button>
          <button
            v-if="d.unlocks[medal[0]]"
            @click="
              d.titleId = d.titleId === medal[4] ? '' : medal[4];
              modal = '';
            "
          >
            {{ d.titleId === medal[4] ? "Remove title" : "Equip title" }}
          </button>
          <p>{{ medal[1] }}</p>
          <small v-if="medal[5]"
            >Progress · {{ progress(medal).current }}
            {{
              d.unlocks[medal[0]]
                ? "· Earned"
                : "· " + progress(medal).left + " left"
            }}</small
          >
          <small>{{
            Number.isFinite(d.unlocks[medal[0]])
              ? new Date(d.unlocks[medal[0]]).toLocaleDateString()
              : ""
          }}</small><button class="secondary" @click="go('Achievements')">
            Achievements
          </button></template
        >
        <template v-if="modal === 'account'"
          ><section class="box">
            <b>PRODUCTIVE EFFORT · RPE 7.5–9</b>
            <h2>
              {{
                balance.rated
                  ? balance.productive +
                    " / " +
                    balance.rated +
                    " rated sessions · " +
                    Math.round((100 * balance.productive) / balance.rated) +
                    "%"
                  : "Rate a working set to start tracking."
              }}
            </h2>
            <progress
              :value="balance.productive"
              :max="balance.rated || 1"
            /><small
              >Goal 80% · {{ balance.high }} consecutive sessions at
              9.5–10</small
            >
          </section>
          <label
            >Display name<input v-model.trim="d.name" maxlength="40"
          /></label>
          <input
            ref="avatar"
            type="file"
            hidden
            accept="image/*"
            @change="chooseAvatar"
          />
          <button class="secondary" @click="avatar.click()">Choose photo</button
          ><button class="sub" v-if="d.photo" @click="delete d.photo">
            Remove photo
          </button>
          <label
            >Athlete title
            <img
              v-if="titleAward"
              :src="artwork(titleAward)"
              width="40"
              height="40"
              alt=""
            />
            <select v-model="d.titleId">
              <option value="">None</option>
              <option v-for="t in earned" :value="t[4]">{{ t[0] }}</option>
            </select></label
          >
          <section class="box stats">
            <div>
              <strong>{{ d.history.length }}</strong><small>Workouts</small>
            </div>
            <div>
              <strong>{{ stats.totals.sets }}</strong><small>Sets</small>
            </div>
            <div>
              <strong>{{ stats.totals.prs }}</strong><small>PR sets</small>
            </div>
          </section>
          <button class="secondary" @click="log()">
            Update measurements
          </button></template
        >
        <template v-if="modal === 'lift'">
          <small v-if="selectedLift.best">{{ bestDate(selectedLift) }}</small>
          <p v-if="selectedLift.best">
            Best: {{ show(selectedLift.best.w) }} × {{ selectedLift.best.r }} ·
            Est. 1RM {{ show(max(selectedLift.best, d.formula)) }}
          </p>
          <p v-if="selectedLift.target">
            Demonstrated weight · {{ show(selectedLift.target) }} ·
            {{
              show(
                Math.max(0, selectedLift.target - (selectedLift.best?.w || 0)),
              )
            }}
            left {{ goals.due ? "· Due " + goals.due : "" }}
          </p>
          <button class="primary" @click="openGoals()">Edit goal</button>
          <button class="secondary" @click="modal = 'pin'">
            Replace featured exercise
          </button>
          <b>Recent history</b
          ><small
            v-for="w in d.history
              .filter((w) =>
                working(w).some((s) => key(s.name) === key(selectedLift.name)),
              )
              .slice(0, 6)"
            >{{ day(w.start) }} ·
            {{
              working(w)
                .filter((s) => key(s.name) === key(selectedLift.name))
                .map((s) => show(s.w) + " × " + s.r)
                .join(", ")
            }}</small
          > </template
        ><template v-if="modal === 'pin'"
          ><button class="primary" @click="openGoals()">Lift goals</button
          ><select
            v-for="(_, i) in d.pinned"
            :aria-label="'Featured lift ' + (i + 1)"
            v-model="d.pinned[i]"
          >
            <option
              v-for="n in new Set([
                ...big,
                ...d.pinned,
                ...d.custom.map((x) => x.name),
                ...allSets.map((s) => s.name),
              ])"
            >
              {{ n }}
            </option>
          </select></template
        >
      </section>
    </div>
    <div class="shade" v-if="recovery && !fresh.length">
      <section class="sheet">
        <h2>Time to recover?</h2>
        <p>
          {{ balance.high }} sessions in a row averaged RPE 9.5–10 without
          progress on repeated lifts. Consider a deload week or an extra rest
          day.
        </p>
        <button class="primary" @click="recovery = false">Got it</button>
      </section>
    </div>
    <div class="shade" v-if="fresh.length">
      <section class="sheet recap">
        <small>Achievement unlocked</small>
        <span :key="fresh[0]" :data-effect="theme" class="medalMotion"
          ><img
            v-if="trophies.some((t) => t[0] === fresh[0])"
            :src="artwork(trophies.find((t) => t[0] === fresh[0]))"
            :key="fresh[0]"
            class="newBadge"
            :data-style="theme"
            width="112"
            alt=""
        /></span>
        <h1>{{ fresh[0] }}</h1>
        <button class="primary" @click="fresh.shift()">Continue</button>
      </section>
    </div>
    <button
      v-if="undoable"
      class="chip"
      style="
        position: fixed;
        bottom: calc(100px + env(safe-area-inset-bottom));
        right: 12px;
        z-index: 15;
        background: var(--bg);
      "
      @click="undoSet"
    >
      Undo deleted set
    </button>
    <div class="toast" role="status" v-if="toast || reading">
      {{ reading ? "Reading local file…" : toast }}
    </div>
    <input
      hidden
      ref="fileInput"
      type="file"
      :accept="
        fileType === 'health'
          ? '.zip,.xml'
          : fileType === 'csv'
            ? '.csv'
            : '.json'
      "
      @change="importFile"
    />
  </div>
</template>
