<script setup>
import { computed, ref, watch, nextTick, onMounted } from "vue";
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
  Flame,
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
  Layers,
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
  records,
  key,
  trophies,
  unlock,
  clearEx,
  templateEx,
} from "./core";
import { save } from "./storage";
import { restore, csv } from "./backup";
import catalog from "./catalog.json";
import presets from "./presets.json";
import cues from "./cues.json";
import Iron from "./Iron.vue";
import Anatomy from "./Anatomy.vue";
const props = defineProps(["saved"]);
const d = ref(props.saved || initial(copy(presets)));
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
const nav = [
  ["Train", Dumbbell],
  ["Library", BookOpen],
  ["History", History],
  ["Body", HeartPulse],
  ["Profile", UserRound],
];
const big = ["Bench press", "Deadlift", "Squat"];
const data = computed(() => [...d.value.custom, ...catalog]),
  lookup = computed(() => new Map(data.value.map((x) => [x.name, x])));
const groups = [...new Set(catalog.map((x) => x.group))].sort();
const tabs = computed(() => [
  "All",
  ...new Set(d.value.plans.map((t) => t.folder || "My plans")),
]);
const visible = computed(() =>
  d.value.plans.filter(
    (t) => folder.value === "All" || (t.folder || "My plans") === folder.value,
  ),
);
const stats = computed(() => profile(d.value.history, d.value.formula));
const allSets = computed(() => d.value.history.flatMap(working));
const last = computed(() => {
  const m = new Map();
  for (const w of d.value.history)
    for (const x of w.ex) if (!m.has(x.name)) m.set(x.name, x);
  return m;
});
const ghost = computed(
  () =>
    new Map(
      d.value.history
        .find((w) => w.source && w.source === d.value.active?.source)
        ?.ex.map((x) => [x.name, x.sets]) || [],
    ),
);
const searches = computed(() => {
  const terms = text.value.toLowerCase().trim().split(/\s+/);
  return data.value.filter(
    (x) =>
      (group.value === "All" || group.value === x.group) &&
      terms.every((t) =>
        (x.name + " " + x.equipment + " " + x.primary)
          .toLowerCase()
          .includes(t),
      ),
  );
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
  Array.from({ length: 8 }, (_, i) => {
    const a = new Date(today.value + "T12:00:00");
    a.setDate(a.getDate() - ((a.getDay() + 6) % 7) - 7 * (7 - i));
    const k = day(a);
    return { label: date(k), value: stats.value.weekly[k] || 0 };
  }),
);
const chartMax = computed(() =>
  Math.max(...weekly.value.map((x) => x.value), 1),
);
const achieved = computed(() =>
  trophies.slice().sort((a, b) => {
    const date = (x) => d.value.unlocks[x[0]] || 0,
      rank = (x) => ["Bronze", "Silver", "Gold", "Platinum"].indexOf(x[2]);
    return sort.value === "Date acquired"
      ? date(b) - date(a)
      : rank(b) - rank(a);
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
      Math.floor((now.value - (d.value.active?.start || now.value)) / 1000),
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
watch(
  d,
  () => {
    const snapshot = copy(d.value);
    saving.value = true;
    queue = queue
      .then(() => save(snapshot))
      .then(() => {
        saving.value = false;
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
function launch(p) {
  if (d.value.active)
    return message("Finish or discard your current workout first.");
  go("Train");
  d.value.active = start(p);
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
function scheduled(k) {
  return d.value.plans.find((p) => p.id === d.value.schedule[k]);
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
    equipment: "Custom",
    compound: compound.value,
  };
  d.value.custom.unshift(entry);
  custom.value = "";
  modal.value = "";
  if (adding.value) setup(entry);
  else details(name);
}
const suggested = computed(
  () =>
    last.value.get(chosen.value?.name)?.sets.filter((s) => !(s.t & 1)) || [],
);
const proposed = computed(() => {
  if (!chosen.value) return [];
  const h = load(top.value);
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
  top.value = weight(
    (existing ? focus.value.sets.find((s) => !(s.t & 1)) : suggested.value[0])
      ?.w || 0,
  );
  modal.value = "setup";
}
function apply() {
  const item = { name: chosen.value.name, sets: copy(proposed.value) };
  if (rebuild.value) focus.value.sets = item.sets;
  else if (swap.value) {
    const i = workout.value.ex.indexOf(focus.value);
    item.link = focus.value.link;
    item.original = copy(focus.value.original || focus.value);
    workout.value.ex.splice(i, 1, item);
  } else workout.value.ex.push(item);
  modal.value = "";
  adding.value = false;
  swap.value = false;
  page.value = "";
  tab.value = "Train";
  nextTick(() =>
    document
      .getElementById(
        "e" +
          (rebuild.value
            ? workout.value.ex.indexOf(focus.value)
            : workout.value.ex.indexOf(workout.value.ex.at(-1))),
      )
      ?.scrollIntoView({ block: "center" }),
  );
}
function menu(x) {
  focus.value = x;
  modal.value = "exercise";
}
function tag(s) {
  focus.value = workout.value.ex.find((x) => x.sets.includes(s));
  currentSet.value = s;
  modal.value = "tags";
}
function toggleTag(bit) {
  const s = currentSet.value;
  if (s.t & bit) s.t ^= bit;
  else s.t = (bit < 8 ? s.t & ~7 : s.t) | bit;
  if (!s.done && bit === 2 && s.t & 2 && !s.r) s.r = 5;
  if (s.done) delete s.pr;
}
function update(s, k, v) {
  if (!Number.isFinite(+v) || +v < 0) {
    s[k] = 0;
    return;
  }
  s[k] = k === "w" ? load(v) : Math.trunc(+v);
}
function rest(seconds) {
  const w = d.value.active;
  if (!w) return;
  now.value = Date.now();
  w.until = seconds > 0 ? Date.now() + seconds * 1000 : 0;
  w.pause = 0;
}
function pause() {
  const w = d.value.active;
  if (w.pause) rest(w.pause);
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
function beep() {
  if (!audio || !d.value.sound) return;
  for (const [i, hz] of [590, 880].entries()) {
    const o = audio.createOscillator(),
      g = audio.createGain(),
      t = audio.currentTime + i * 0.14;
    o.frequency.value = hz;
    o.connect(g);
    g.connect(audio.destination);
    g.gain.setValueAtTime(0.08, t);
    g.gain.exponentialRampToValueAtTime(0.001, t + 0.28);
    o.start(t);
    o.stop(t + 0.3);
  }
}
function tick() {
  now.value = Date.now();
  const w = d.value.active;
  if (w?.until && now.value >= w.until) {
    const late = now.value - w.until;
    rest(0);
    message("Rest complete · Next set");
    if (late < 15000) {
      beep();
      if (d.value.notify && window.Notification?.permission === "granted")
        navigator.serviceWorker?.ready
          .then((reg) =>
            reg.showNotification("RPE 11", {
              body: "Rest complete. Ready for your next set?",
              tag: "rest",
              icon: "./icon.png",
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
});
function complete(x, s, i) {
  if (s.done) {
    s.done = false;
    delete s.pr;
    rest(0);
    return;
  }
  if (!s.r || s.r < 1 || s.w < 0)
    return message("Enter the reps you completed.");
  unlockSound();
  s.pr = records(
    { ...s, name: x.name },
    [...allSets.value, ...working(workout.value)],
    d.value.formula,
  );
  s.done = true;
  if (s.pr.length) {
    beep();
    message("Personal record · " + s.pr.join(" + "));
  }
  if (
    !x.link ||
    workout.value.ex
      .filter((y) => y.link === x.link)
      .every((y) => !y.sets[i] || y.sets[i].done)
  )
    rest(x.rest ?? d.value.rest);
}
function finish() {
  const w = d.value.active;
  if (!completed(w).length) return message("Complete a set before finishing.");
  target.value = d.value.plans.find((p) => p.id === w.source);
  modal.value = "finish";
}
function commit(mode) {
  const w = d.value.active;
  if (target.value && mode !== "keep") {
    const exercises = templateEx(
      mode === "trim" ? { ...w, ex: completed(w) } : w,
    );
    target.value.ex = exercises;
    target.value.name = w.name;
  }
  const result = {
    id: w.id,
    name: w.name,
    source: w.source,
    start: w.start,
    end: Date.now(),
    ex: completed(w),
    notes: w.notes,
  };
  d.value.history.unshift(result);
  d.value.active = null;
  summary.value = result;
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
  launch({ name: w.name, ex: w.ex, id: w.source });
}
async function share(w) {
  const output = [
    w.name + " · " + date(w.start),
    working(w).length + " sets · " + show(volume(w)),
    ...w.ex.map(
      (x) =>
        x.name + " · " + x.sets.map((s) => show(s.w) + " × " + s.r).join(", "),
    ),
    "RPE 11",
  ].join("\n");
  try {
    if (navigator.share) await navigator.share({ text: output });
    else {
      await navigator.clipboard.writeText(output);
      message("Summary copied");
    }
  } catch {}
}
function log(l) {
  record.value = l ? { ...l, w: l.w ? weight(l.w) : "" } : { day: today.value };
  modal.value = "body";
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
  for (const k of ["steps", "height", "waist", "bf", "w"])
    if (l[k] !== undefined) entry[k] = k === "w" ? load(l[k]) : Number(l[k]);
  merge.set(l.day, entry);
  d.value.logs = [...merge.values()].sort((a, b) => b.day.localeCompare(a.day));
  modal.value = "";
  fresh.value = unlock(d.value, stats.value);
  message("Check-in saved");
}
function download(type) {
  const json = type === "json";
  const a = document.createElement("a");
  a.href = URL.createObjectURL(
    new Blob([json ? JSON.stringify(d.value) : csv(d.value.history)], {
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
    if (fileType.value === "health") {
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
const modalTitle = computed(
  () =>
    ({
      plan: "Routine",
      setup: rebuild.value ? "Build warmup sets" : "Plan sets",
      tags: "Set details",
      body: "Check in",
      finish: "Finish workout?",
      custom: "Custom exercise",
      exercise: "Exercise options",
      schedule: "Training calendar",
      pin: "Featured lifts",
    })[modal.value],
);
function ifHome() {
  if (editing.value) page.value = "";
  else go("Train");
}
function deleteSession() {
  if (confirm("Delete this workout?")) {
    d.value.history = d.value.history.filter((w) => w.id !== summary.value.id);
    go("History");
  }
}
function useGhost(s, g) {
  s.w = g.w;
  s.r = g.r;
  s.rpe = g.rpe;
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
  <div class="shell" :data-theme="d.theme">
    <header>
      <button class="brand" @click="ifHome" aria-label="RPE 11 home">
        <img src="/icon.png" alt="" />RPE<span>11</span>
      </button>
      <div class="row">
        <button
          v-if="d.active && tab !== 'Train'"
          class="live"
          @click="go('Train')"
        >
          <Activity />{{ elapsed }}</button
        ><button
          class="circle"
          aria-label="Settings"
          @click="
            adding
              ? message('Return to your workout first.')
              : (page = 'settings')
          "
        >
          <Settings2 />
        </button>
      </div>
    </header>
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
          <label>Athlete<input v-model.trim="d.name" maxlength="40" /></label>
          <label
            >Appearance<select v-model="d.theme">
              <option
                v-for="t in ['Redline', 'Cyberpunk', 'Pastel Pop', 'Hellfire']"
              >
                {{ t }}
              </option>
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
            >Bar ({{ d.unit }})<input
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
        <h2>Data & backup</h2>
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
            <Download />Export workouts CSV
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
          <b>{{ date(w.start) }}</b
          ><span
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
          <Plus />{{ swap ? "Swap exercise" : "Add exercise" }}
        </button>
      </template>
      <template v-else-if="page === 'picker' || (tab === 'Library' && !page)">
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
          <h1>{{ adding ? "Choose exercise" : "Library" }}</h1>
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
        <p>{{ searches.length }} exercises</p>
        <button
          v-for="x in searches.slice(0, count)"
          :key="x.name"
          class="exercise spread"
          @click="adding ? setup(x) : details(x.name)"
        >
          <div>
            <b>{{ x.name }}</b
            ><small>{{ x.primary || x.group }} · {{ x.equipment }}</small>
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
      </template>
      <template v-else-if="page === 'summary'">
        <button class="sub" @click="go('History')">
          <ChevronLeft />History
        </button>
        <section class="box recap">
          <img src="/icon.png" alt="" /><small
            >{{ date(summary.start) }} ·
            {{
              fmtTime(
                Math.max(0, Math.floor((summary.end - summary.start) / 1000)),
              )
            }}</small
          >
          <h1>{{ summary.name }}</h1>
          <div class="stats">
            <div>
              <strong>{{ show(volume(summary)) }}</strong
              ><small>Volume</small>
            </div>
            <div>
              <strong>{{ working(summary).length }}</strong
              ><small>Sets</small>
            </div>
            <div>
              <strong>{{
                working(summary).filter((s) => s.pr?.length).length
              }}</strong
              ><small>PRs</small>
            </div>
          </div>
        </section>
        <p>{{ summary.notes }}</p>
        <section class="box" v-for="x of summary.ex">
          <b>{{ x.name }}</b>
          <p v-if="x.notes">{{ x.notes }}</p>
          <div class="spread line" v-for="s of x.sets">
            <span
              >{{ show(s.w) }} × {{ s.r }} {{ s.rpe ? "@ " + s.rpe : "" }}</span
            ><small>{{
              names.filter((_, i) => s.t & (2 ** i)).join(" · ")
            }}</small
            ><em v-if="s.pr?.length">{{ s.pr.join(" + ") }} PR</em>
          </div>
        </section>
        <button class="primary" v-if="!d.active" @click="repeat(summary)">
          <Repeat2 />Repeat workout
        </button>
        <button class="secondary" @click="share(summary)">
          <Share2 />Share summary
        </button>
        <button
          class="secondary"
          v-if="!d.active"
          @click="
            edit({
              id: id(),
              name: summary.name,
              ex: clearEx(summary.ex),
              folder: 'My plans',
            })
          "
        >
          Save as routine
        </button>
        <button class="danger" @click="deleteSession">Delete workout</button>
      </template>
      <template v-else-if="tab === 'Train' && workout">
        <div class="spread">
          <span class="eyebrow">{{
            active ? "Live workout · " + elapsed : "Routine editor"
          }}</span>
          <button class="mini" @click="active ? finish() : savePlan()">
            {{ active ? "Finish" : "Save" }}
          </button>
        </div>
        <input
          class="title"
          v-model="workout.name"
          placeholder="Workout title"
          maxlength="80"
        />
        <label v-if="editing" class="spread"
          >Folder<input
            v-model="editing.folder"
            placeholder="My plans"
            maxlength="32"
        /></label>
        <div class="stats" v-else>
          <span>{{ working(workout).length }} sets</span
          ><span>{{ show(volume(workout)) }}</span
          ><span>{{ workout.ex.length }} exercises</span>
        </div>
        <section
          v-for="(x, j) in workout.ex"
          :key="j + x.name"
          :id="'e' + j"
          :class="['box', 'logger', { linked: x.link }]"
        >
          <div class="row">
            <button class="ename" @click="details(x.name)">{{ x.name }}</button>
            <button class="sub timer" @click="menu(x)">
              <Timer />{{ fmtTime(x.rest ?? d.rest) }}
            </button>
            <button class="bare" aria-label="Exercise options" @click="menu(x)">
              <Ellipsis />
            </button>
          </div>
          <small v-if="x.link"
            >Superset ·
            {{
              workout.ex
                .filter((y) => y !== x && y.link === x.link)
                .map((y) => y.name)
                .join(" + ")
            }}</small
          >
          <p v-if="x.notes">{{ x.notes }}</p>
          <div :class="['setrow', 'labels', { editing }]">
            <span>Set</span><span>{{ d.unit }}</span
            ><span>Reps</span><span>RPE</span><Check v-if="active" />
          </div>
          <template v-for="(s, i) in x.sets" :key="i">
            <div :class="['setrow', { done: s.done, editing }]">
              <button
                class="num"
                @click="tag(s)"
                @contextmenu.prevent="tag(s)"
                :aria-label="'Set ' + (i + 1) + ' details'"
              >
                {{ s.t & 1 ? "W" : s.t & 2 ? "T" : s.t & 4 ? "B" : i + 1 }}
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
                @input="update(s, 'w', $event.target.value)"
              />
              <input
                :aria-label="'Reps ' + (i + 1)"
                type="number"
                inputmode="numeric"
                min="1"
                :value="s.r"
                :disabled="s.done"
                @focus="$event.target.select()"
                @input="update(s, 'r', $event.target.value)"
              />
              <button class="rate" @click="tag(s)">{{ s.rpe || "–" }}</button>
              <button
                v-if="active"
                :class="['tick', { checked: s.done }]"
                :aria-label="(s.done ? 'Undo' : 'Complete') + ' set ' + (i + 1)"
                @click="complete(x, s, i)"
              >
                <Check />
              </button>
            </div>
            <small v-if="s.t || s.pr?.length" class="tags"
              >{{ names.filter((_, n) => s.t & (2 ** n)).join(" · ") }}
              <em v-if="s.pr?.length">{{ s.pr.join(" + ") }} PR</em></small
            >
            <button
              v-if="
                active &&
                !s.done &&
                ghost.get(x.name)?.[i] &&
                !(s.t & 1) &&
                !(ghost.get(x.name)[i].t & 1)
              "
              class="sub ghost"
              @click="useGhost(s, ghost.get(x.name)[i])"
            >
              Use last · {{ show(ghost.get(x.name)[i].w) }} ×
              {{ ghost.get(x.name)[i].r }}
            </button>
          </template>
          <button
            class="addset"
            @click="
              x.sets.push(set(x.sets.at(-1)?.w || 0, x.sets.at(-1)?.r || 5))
            "
          >
            <Plus />Add set
          </button>
        </section>
        <button class="primary" @click="pick()"><Plus />Add exercise</button>
        <textarea
          v-model="workout.notes"
          placeholder="Workout notes"
          rows="2"
        ></textarea>
        <button v-if="active" class="secondary" @click="finish()">
          Finish workout
        </button>
        <button class="danger" @click="active ? discard() : go('Train')">
          {{ active ? "Discard workout" : "Cancel edit" }}
        </button>
      </template>
      <template v-else-if="tab === 'Train'">
        <div class="spread heading">
          <h1>Training</h1>
          <button
            class="sub"
            @click="
              week = 0;
              schedule(today);
            "
          >
            <CalendarDays />{{ date(today) }}
          </button>
        </div>
        <section class="week">
          <div class="spread">
            <div class="row">
              <button class="tiny" @click="week--" aria-label="Previous week">
                <ChevronLeft /></button
              ><b>{{
                week === 0 ? "This week" : date(days[0]) + " – " + date(days[6])
              }}</b
              ><button class="tiny" @click="week++" aria-label="Next week">
                <ChevronRight />
              </button>
            </div>
            <small
              ><strong>{{ weekCount }} / {{ d.goal }}</strong> workouts</small
            >
          </div>
          <div class="days">
            <button
              v-for="(k, i) in days"
              :key="k"
              @click="schedule(k)"
              :class="{
                today: k === today,
                trained: trained.has(k),
                planned: scheduled(k),
              }"
            >
              <small>{{ "MTWTFSS"[i] }}</small
              ><b>{{ +k.slice(-2) }}</b
              ><i />
            </button>
          </div>
        </section>
        <section class="hero">
          <Iron />
          <div>
            <small>{{
              scheduled(today) ? "On the calendar" : "Free training"
            }}</small>
            <h2>{{ scheduled(today)?.name || "Quick workout" }}</h2>
            <button class="mini" @click="launch(scheduled(today))">
              <Play fill="currentColor" />Start workout
            </button>
          </div>
        </section>
        <div class="spread">
          <h2>My routines</h2>
          <button class="sub accent" @click="edit()">
            <Plus />New routine
          </button>
        </div>
        <div class="scroll">
          <button
            v-for="f in tabs"
            :key="f"
            :class="['chip', { selected: f === folder }]"
            @click="folder = f"
          >
            {{ f }}
          </button>
        </div>
        <button
          class="routine"
          v-for="p in visible"
          :key="p.id"
          @click="openPlan(p)"
        >
          <span class="icon"
            ><component
              :is="
                p.folder === 'Powerlifting'
                  ? Dumbbell
                  : p.folder === 'Hypertrophy'
                    ? Flame
                    : Layers
              "
          /></span>
          <div>
            <b>{{ p.name }}</b
            ><small
              >{{ p.ex.length }} exercises <i>·</i>
              {{ p.ex.reduce((n, x) => n + x.sets.length, 0) }} sets</small
            >
          </div>
          <ChevronRight />
        </button>
        <button class="secondary" @click="launch()">Start empty workout</button>
      </template>

      <template v-else-if="tab === 'History'">
        <h1>History</h1>
        <h2>Current estimated 1RM</h2>
        <div class="box stats">
          <div v-for="n in big">
            <strong>{{
              stats.current[key(n)] ? show(stats.current[key(n)]) : "—"
            }}</strong
            ><small>{{ n }}</small>
          </div>
        </div>
        <section class="box">
          <b>Weekly volume · {{ d.unit }}</b>
          <div class="chart">
            <div v-for="w in weekly">
              <small>{{ Math.round(weight(w.value)) }}</small
              ><i
                :style="{ height: (100 * w.value) / chartMax + 'px' }"
              /><small>{{ w.label }}</small>
            </div>
          </div>
        </section>
        <label class="search"
          ><Search /><input
            placeholder="Find a workout or lift"
            v-model="filter"
        /></label>
        <p v-if="!recent.length">No workouts to show.</p>
        <button v-for="w in recent" class="routine" @click="summaryOf(w)">
          <span class="icon"><History /></span>
          <div>
            <b>{{ w.name }}</b
            ><small
              >{{ date(w.start) }} · {{ working(w).length }} sets ·
              {{ show(volume(w)) }}</small
            >
          </div>
          <ChevronRight />
        </button>
      </template>
      <template v-else-if="tab === 'Body'">
        <h1>Body</h1>
        <div class="box stats">
          <div>
            <strong>{{
              d.logs.find((l) => l.w) ? show(d.logs.find((l) => l.w).w) : "—"
            }}</strong
            ><small>Latest weight</small>
          </div>
          <div>
            <strong>{{
              d.logs.find((l) => l.day === today)?.steps ?? "—"
            }}</strong
            ><small>Steps today</small>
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
            <b>{{ l.day }}</b
            ><small>{{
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
      <template v-else>
        <h1>{{ d.name || "Profile" }}</h1>
        <section class="box stats">
          <div>
            <strong>{{ d.history.length }}</strong
            ><small>Workouts</small>
          </div>
          <div>
            <strong>{{ stats.totals.sets }}</strong
            ><small>Sets</small>
          </div>
          <div>
            <strong>{{ stats.totals.prs }}</strong
            ><small>PR sets</small>
          </div>
        </section>
        <div class="spread">
          <h2>Highest weight</h2>
          <button class="sub" @click="modal = 'pin'">Edit lifts</button>
        </div>
        <div class="box spread" v-for="n in d.pinned">
          <b>{{ n }}</b
          ><strong>{{
            stats.best[key(n)]
              ? show(stats.best[key(n)].w) + " × " + stats.best[key(n)].r
              : "—"
          }}</strong>
        </div>
        <div class="spread">
          <h2>Achievements</h2>
          <select v-model="sort">
            <option>Rarity</option>
            <option>Date acquired</option>
          </select>
        </div>
        <div
          v-for="[title, desc, rank] in achieved"
          class="routine"
          :class="{ locked: !d.unlocks[title] }"
        >
          <span class="icon"><Medal /></span>
          <div>
            <b>{{ title }}</b
            ><small>{{ desc }}</small>
          </div>
          <small
            >{{ rank }}<br />{{
              d.unlocks[title] ? date(d.unlocks[title]) : "Locked"
            }}</small
          >
        </div>
      </template>
    </main>
    <footer>
      <div class="rest" v-if="remaining">
        <Timer /><strong>{{ fmtTime(remaining) }}</strong
        ><button @click="pause">
          <component :is="d.active.pause ? Play : Pause" /></button
        ><button @click="rest(remaining + 30)">+30s</button
        ><button @click="rest(0)">Skip</button>
      </div>
      <nav v-if="!editing && !adding">
        <button
          v-for="[name, icon] in nav"
          :class="{ accent: tab === name && !page }"
          @click="go(name)"
        >
          <component :is="icon" />{{ name }}
        </button>
      </nav>
    </footer>
    <div v-if="modal" class="shade" @click.self="modal = ''">
      <section role="dialog" class="sheet">
        <div class="spread">
          <h2>{{ modalTitle }}</h2>
          <button class="circle" aria-label="Close" @click="modal = ''">
            <X />
          </button>
        </div>
        <template v-if="modal === 'plan'">
          <h1>{{ planView.name }}</h1>
          <p>Preset weights are examples. Adjust them for your workout.</p>
          <div v-for="x in planView.ex" class="line">
            <b>{{ x.name }}</b
            ><small
              >{{ x.sets.map((s) => weight(s.w) + "×" + s.r).join(" · ") }}
              {{ d.unit }}</small
            >
          </div>
          <button class="primary" @click="launch(planView)">
            Start routine</button
          ><button class="secondary" @click="edit(planView)">
            Edit routine</button
          ><button class="danger" @click="removePlan">Delete routine</button>
        </template>
        <template v-if="modal === 'schedule'">
          <h2>{{ selection }}</h2>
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
          <p>Schedule a routine</p>
          <button
            v-for="p in d.plans"
            class="exercise spread"
            @click="
              d.schedule[selection] = p.id;
              modal = '';
            "
          >
            {{ p.name }}<Check v-if="scheduled(selection) === p" />
          </button>
          <button
            class="danger"
            @click="
              delete d.schedule[selection];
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
            >Add backoffs (−15%)<input type="checkbox" v-model="back"
          /></label>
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
                  ? "Swap exercise"
                  : "Add to workout"
            }}
          </button>
        </template>
        <template v-if="modal === 'exercise'">
          <h2>{{ focus.name }}</h2>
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
          <textarea
            placeholder="Exercise notes"
            v-model="focus.notes"
          ></textarea>
          <button class="secondary" @click="details(focus.name)">
            View form cues
          </button>
          <template v-if="!focus.sets.some((s) => s.done)">
            <button
              class="secondary"
              v-if="lookup.get(focus.name)?.compound"
              @click="setup(lookup.get(focus.name), true)"
            >
              Build warmup sets
            </button>
            <button class="secondary" v-if="active" @click="pick(true)">
              Swap for today only
            </button>
          </template>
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
        <template v-if="modal === 'tags'">
          <div class="wrap">
            <button
              v-for="(n, i) in names"
              :class="['chip', { selected: currentSet.t & (2 ** i) }]"
              @click="toggleTag(2 ** i)"
            >
              {{ n }}
            </button>
          </div>
          <label class="spread"
            >RPE<select v-model="currentSet.rpe">
              <option :value="null">None</option>
              <option v-for="i in 11" :value="4.5 + i / 2">
                {{ 4.5 + i / 2 }}
              </option>
            </select></label
          >
          <button class="primary" @click="modal = ''">Done</button>
          <button
            v-if="focus.sets.length > 1 && !currentSet.done"
            class="danger"
            @click="
              focus.sets.splice(focus.sets.indexOf(currentSet), 1);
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
            </button></template
          >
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
          <button class="primary">Save check-in</button>
        </form>
        <template v-if="modal === 'pin'"
          ><select v-for="(_, i) in d.pinned" v-model="d.pinned[i]">
            <option
              v-for="n in new Set([
                ...big,
                ...d.pinned,
                ...allSets.map((s) => s.name),
              ])"
            >
              {{ n }}
            </option>
          </select></template
        >
      </section>
    </div>
    <div class="shade" v-if="fresh.length">
      <section class="sheet recap">
        <Trophy /><small>Achievement unlocked</small>
        <h1>{{ fresh[0] }}</h1>
        <button class="primary" @click="fresh.shift()">Continue</button>
      </section>
    </div>
    <div class="toast" role="status" v-if="toast || reading">
      {{ reading ? "Reading local file…" : toast }}
    </div>
    <input
      hidden
      ref="fileInput"
      type="file"
      :accept="fileType === 'health' ? '.zip,.xml' : '.json'"
      @change="importFile"
    />
  </div>
</template>
