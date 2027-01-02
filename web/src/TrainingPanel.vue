<script setup>
import { ref, computed, nextTick } from "vue";
import { copy, id, day, units, kg, max } from "./core.js";
import { at, ordinal } from "./rotation.js";
import { replacements, searchCatalog } from "./session.js";
import { readBlock, csvBlock } from "./blockFiles.js";
import * as B from "./blocks.js";
import WorkoutPreview from "./WorkoutPreview.vue";
const p = defineProps(["d", "today", "catalog", "last", "folders"]);
const emit = defineEmits([
  "launch",
  "history",
  "schedule",
  "message",
  "resume",
]);
const page = ref(""),
  sheet = ref(),
  date = ref(""),
  under = ref(false),
  category = ref("powerlifting"),
  source = ref(),
  draft = ref(),
  maxes = ref({}),
  targets = ref({}),
  adaptive = ref("Assisted"),
  start = ref(""),
  quick = ref(false),
  old = ref(),
  selected = ref(""),
  to = ref(""),
  folder = ref(""),
  query = ref(""),
  choice = ref(),
  name = ref(""),
  tokens = ref([]),
  live = ref(false),
  error = ref(""),
  matching = ref(""),
  editing = ref(false);
const block = computed(() => B.running(p.d)),
  entry = computed(() => B.agenda(p.d, date.value, under.value));
const modes = {
  Fixed: "Follow the program",
  Assisted: "Review changes first",
  Automatic: "Apply eligible increases",
};
const titles = {
  choose: "Training blocks",
  library: "Workout Library",
  manage: "Manage block",
  setup: "Set up block",
  preview: "Review block",
  day: "Workout preview",
  save: "Save to folder",
  swap: "Replace exercise",
  scope: "Replace in future workouts?",
  move: "Reschedule",
  import: "Import training block",
  edit: "Adjust future loads",
  archive: "Block summary",
};
const label = (m) => m[0].toUpperCase() + m.slice(1);
const display = (w) => units(w, p.d.unit) + " " + p.d.unit;
const show = (key) => {
  page.value = key;
  error.value = "";
  nextTick(() => sheet.value?.scrollTo(0, 0));
};
const close = () => show("");
const act = (fn) => {
  try {
    error.value = "";
    return fn();
  } catch (e) {
    error.value = e.message;
  }
};
function open(key) {
  selected.value = p.today;
  show(key);
}
function inspect(k, original = false) {
  date.value = k;
  under.value = original;
  quick.value = false;
  const a = entry.value;
  if (!a.title && !a.rest && !a.sessions.length && !a.live) return schedule();
  if (
    !a.pending &&
    !a.rest &&
    a.sessions.length === 1 &&
    !a.live &&
    !a.manual
  ) {
    close();
    emit("history", a.sessions[0]);
    return;
  }
  show("day");
}
function schedule() {
  close();
  emit("schedule", date.value);
}
const dayPlan = computed(() => {
  if (quick.value)
    return (
      draft.value && B.resolve(p.d, draft.value, draft.value.plan.slots[0])
    );
  const a = entry.value;
  if (a.block && !a.rest) return B.resolve(p.d, a.b, a.s);
  return a.template;
});
const next = computed(() => {
  for (let i = 1; i <= 365; i++) {
    const k = B.plus(date.value, i),
      a = B.agenda(p.d, k);
    if (a.pending) return a.title + " · " + k;
  }
});
function launch() {
  const plan = dayPlan.value;
  if (!quick.value) {
    const a = entry.value;
    B.check(
      a.pending && !under.value && (!a.block || a.b.status === "active"),
      "Check Calendar before starting.",
    );
    emit("launch", plan, a.key);
  } else emit("launch", plan, null);
  close();
}
function savePlan(k) {
  if (k)
    B.check(
      k >= p.today &&
        !B.slotOn(block.value, k) &&
        !p.d.schedule[k] &&
        at(p.d.rotation, k) === undefined,
      "Choose a free date.",
    );
  const t = copy(dayPlan.value);
  t.id = id();
  delete t.blockId;
  t.folder = folder.value || "My routines";
  p.d.plans.push(t);
  if (k) p.d.schedule[k] = t.id;
  close();
  emit("message", k ? "Scheduled · " + k : "Saved to " + t.folder);
}
const archived = computed(
  () =>
    p.d.blocks?.filter(
      (b) => b.status === "archived" || b.status === "draft",
    ) || [],
);
function begin(src, one = false, prior = null, adjust = false) {
  source.value = copy(src);
  quick.value = one;
  old.value = prior;
  editing.value = adjust;
  matching.value = "";
  start.value = adjust
    ? p.today
    : prior?.status === "draft" && prior.plan.slots[0].date >= p.today
      ? prior.plan.slots[0].date
      : !one && src.mode === "powerlifting"
        ? B.plus(
            p.today,
            7 - ((new Date(p.today + "T12:00:00").getDay() + 6) % 7),
          )
        : p.today;
  maxes.value = {};
  targets.value = {};
  adaptive.value = prior?.adaptive || "Assisted";
  for (const key of B.required(src)) {
    const m = (prior || block.value)?.plan.maxes[key],
      unit = p.d.unit;
    const best = p.d.history
      .flatMap((w) =>
        w.ex
          .filter((x) => x.name === B.lifts[key])
          .flatMap((x) =>
            x.sets.filter((s) => s.done && !(s.t & 89) && s.r === 1),
          ),
      )
      .reduce((n, s) => Math.max(n, s.w), 0);
    const value = m ? m.value / B.factor(m.unit) : src.inputs?.[key] || best;
    maxes.value[key] = {
      value: value ? units(value, unit) : "",
      step: m
        ? units(m.step / B.factor(m.unit), unit)
        : src.step
          ? units(src.step, unit)
          : unit === "kg"
            ? 2.5
            : 5,
      unit,
      source: m ? "prior" : best ? "single" : "manual",
    };
    if (prior?.plan.goals[key])
      targets.value[key] = units(prior.plan.goals[key], unit);
  }
  show(adjust ? "edit" : "setup");
  if (one && !B.required(src).length) build();
}
const missing = computed(() => [
  ...new Set(
    source.value?.rows
      .filter((r) => !r.key && !B.restRow(r))
      .map((r) => r.exercise),
  ),
]);
const matches = computed(() =>
  searchCatalog(p.catalog, query.value, "All").slice(0, 60),
);
function build() {
  B.check(
    start.value >= p.today &&
      Number.isInteger(ordinal(start.value)) &&
      !missing.value.length,
    "Choose a date and match all exercises.",
  );
  for (const m of Object.values(maxes.value))
    B.check(
      m.value > 0 && m.value <= 2000 && m.step >= 0.01 && m.step <= 500,
      "Confirm each training max and increment.",
    );
  const goals = Object.fromEntries(
    Object.entries(targets.value)
      .filter(([, v]) => v)
      .map(([k, v]) => [k, kg(v, p.d.unit)]),
  );
  const b = editing.value
    ? {
        ...old.value,
        plan: B.adjusted(p.d, old.value, maxes.value, start.value, goals),
      }
    : B.createBlock(
        p.d,
        source.value,
        start.value,
        maxes.value,
        adaptive.value,
        goals,
      );
  B.validateBlock(b);
  draft.value = b;
  selected.value = start.value;
  show(quick.value ? "day" : "preview");
}
function activate(asDraft = false) {
  const b = draft.value;
  if (editing.value) {
    const active = block.value;
    B.check(active === old.value);
    const edits = Object.entries(maxes.value).flatMap(([base, m]) => {
      const before =
        (active.plan.maxes[base].value /
          B.factor(active.plan.maxes[base].unit)) *
        B.factor(m.unit);
      return before === m.value
        ? []
        : [
            {
              base,
              before,
              after: m.value,
              date: start.value,
              unit: m.unit,
              reason: "Manual revision",
            },
          ];
    });
    B.revise(p.d, active, b.plan);
    active.adjustments.push(...edits);
  } else {
    if (!asDraft) {
      B.check(!block.value, "Cancel or archive your current block first.");
      const conflict = b.plan.slots.find(
        (s) => p.d.schedule[s.date] || at(p.d.rotation, s.date) !== undefined,
      );
      B.check(
        !conflict,
        "Manual or rotation conflict on " +
          conflict?.date +
          ". Pause the rotation or choose another start date.",
      );
    }
    b.status = asDraft ? "draft" : "active";
    p.d.blocks = [
      ...(p.d.blocks || []).filter(
        (v) => v.id !== old.value?.id || v.status !== "draft",
      ),
      b,
    ];
  }
  close();
  emit("message", asDraft ? "Draft saved" : "Block updated");
}
function change(action) {
  const b = block.value;
  if (action === "cancel") {
    if (
      !confirm(
        "Cancel block and remove all planned block workouts? Completed sessions, active work and manual assignments stay.",
      )
    )
      return;
    b.status = "archived";
    b.paused = null;
    close();
  } else if (action === "reset") {
    if (
      !confirm(
        "Reset future dates, exercises, maxes, locks and adaptive settings to defaults? Clears undo history. Completed, active and manual dates stay.",
      )
    )
      return;
    B.reset(p.d, b, p.today);
  } else if (action === "pause") {
    if (b.status === "paused") {
      const delay = ordinal(p.today) - ordinal(b.paused);
      if (
        delay > 0 &&
        confirm(
          "Shift pending workouts by " +
            delay +
            " days? Cancel keeps the current dates.",
        )
      ) {
        const first = b.plan.slots.find(
          (s) => s.date >= b.paused && !B.protectedDay(p.d, b, s),
        );
        if (first) B.move(p.d, b, first, B.plus(first.date, delay), "shift");
      }
      b.status = "active";
      b.paused = null;
    } else {
      b.status = "paused";
      b.paused = p.today;
    }
  } else if (action === "undo") B.undo(p.d, b, p.today);
  else if (action === "recover") {
    const count = Number(prompt("Recovery days (4–7)", "5"));
    if (!count) return;
    B.check(
      Number.isInteger(count) &&
        count >= 4 &&
        count <= 7 &&
        b.plan.slots.at(-1).day,
      "Choose 4–7 days once.",
    );
    const plan = copy(b.plan);
    for (let n = 0; n < count; n++)
      plan.slots.push({
        date: B.plus(plan.slots.at(-1).date, 1),
        token: id(),
        day: 0,
        weights: {},
      });
    B.revise(p.d, b, plan);
  } else {
    const s = B.slotOn(b, selected.value);
    B.check(s && s.date >= p.today, "Select an upcoming date first.");
    if (action === "lock") {
      B.check(!B.done(p.d, b, s) && !p.d.schedule[s.date]);
      s.locked = !s.locked;
    } else if (confirm("Update the block from " + s.date + "?"))
      B.move(p.d, b, s, B.plus(s.date, 1), action);
  }
}
function reschedule(action) {
  const a = entry.value,
    k = to.value;
  B.check(
    k >= p.today && k !== date.value,
    "Choose a different date today or later.",
  );
  B.check(
    !B.agenda(p.d, k).sessions.length &&
      !p.d.schedule[k] &&
      at(p.d.rotation, k) === undefined,
    "Choose a free date.",
  );
  if (a.block) B.move(p.d, a.b, a.s, k, action);
  else {
    B.check(!B.slotOn(block.value, k), "Block date");
    p.d.schedule[k] = a.template.id;
    delete p.d.schedule[date.value];
    if (at(p.d.rotation, date.value) !== undefined)
      p.d.rotation.skip.push(date.value);
  }
  inspect(k);
}
function skip() {
  const a = entry.value;
  if (!confirm("Skip only this assignment?")) return;
  if (a.block) {
    B.check(!B.protectedDay(p.d, a.b, a.s));
    p.d.schedule[date.value] = "rest";
  } else {
    delete p.d.schedule[date.value];
    if (at(p.d.rotation, date.value) !== undefined)
      p.d.rotation.skip.push(date.value);
  }
  close();
}
const swapDays = computed(() =>
  block.value && entry.value.s
    ? B.eligible(
        p.d,
        block.value,
        entry.value.s,
        name.value,
        live.value,
        p.today,
      )
    : [],
);
const grouped = computed(() =>
  Object.values(
    swapDays.value
      .filter((s) => live.value || s.date !== date.value)
      .reduce((out, s) => {
        (out[(s.day - 1) % block.value.source.rotationDays] ??= []).push(s);
        return out;
      }, {}),
  ),
);
const options = computed(() => {
  if (!name.value) return [];
  const source = p.catalog.find((x) => x.name === name.value) || {
    name: name.value,
  };
  return replacements(
    searchCatalog(p.catalog, query.value, "All"),
    dayPlan.value,
    source,
    new Map(p.catalog.map((x) => [x.name, x])),
    p.last,
    !query.value,
  ).slice(0, 80);
});
function pick(key) {
  name.value = key;
  query.value = "";
  live.value = false;
  B.check(
    swapDays.value.some((s) => s.date === date.value),
    "This set is protected.",
  );
  show("swap");
}
function offer(key, x) {
  const b = block.value,
    s = b?.plan.slots.find((v) => B.link(b, v) === p.d.active?.id);
  if (!s) return;
  quick.value = false;
  under.value = false;
  date.value = s.date;
  name.value = key;
  live.value = true;
  if (swapDays.value.length) scope(x);
}
function scope(x) {
  choice.value = x;
  tokens.value = live.value
    ? swapDays.value.map((v) => v.token)
    : [entry.value.s.token];
  show("scope");
}
function apply() {
  B.replace(
    p.d,
    block.value,
    entry.value.s,
    name.value,
    choice.value,
    tokens.value,
    p.catalog,
    live.value,
  );
  if (live.value) close();
  else show("day");
}
function download(b, original = false) {
  const a = document.createElement("a");
  a.href = URL.createObjectURL(
    new Blob([BOM + csvBlock(b, original)], { type: "text/csv" }),
  );
  a.download = (b?.source.mode || "Blank-Block") + ".csv";
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 30000);
}
const BOM = "\uFEFF";
async function read(e) {
  try {
    begin(
      readBlock(
        new Uint8Array(await e.target.files[0].arrayBuffer()),
        category.value,
        p.catalog,
      ),
    );
  } catch (ex) {
    error.value = ex.message;
  }
  e.target.value = "";
}
const selectedBlock = computed(() =>
  page.value === "preview"
    ? draft.value
    : page.value === "archive"
      ? old.value
      : block.value,
);
const selectedSlot = computed(() =>
  B.slotOn(selectedBlock.value, selected.value),
);
const planned = computed(
  () =>
    selectedBlock.value?.plan.slots.filter(
      (s) => !B.restRow(B.rows(selectedBlock.value, s)[0]),
    ) || [],
);
function results(b, key) {
  const sessions = p.d.history
    .filter((w) => w.id.startsWith("block:" + b.id + ":"))
    .sort((a, b) => a.start - b.start);
  const work = sessions
    .map((w) =>
      w.ex
        .filter((x) => x.name === B.lifts[key])
        .flatMap((x) =>
          x.sets.filter((s) => s.done && s.r > 0 && !(s.t & 89) && s.w > 0),
        ),
    )
    .filter((g) => g.length);
  return work.length
    ? [work[0], work.at(-1)]
        .map(
          (g) =>
            display(Math.max(...g.map((s) => s.w))) +
            " · est. " +
            display(
              Math.max(
                ...g.map((s) => max({ ...s, name: B.lifts[key] }, p.d.formula)),
              ),
            ),
        )
        .join(" → ")
    : "";
}
defineExpose({ open, inspect, offer, download });
</script>
<template>
  <div v-if="page" class="shade" @click.self="close">
    <section
      class="sheet training"
      role="dialog"
      ref="sheet"
      :aria-label="titles[page]"
    >
      <div class="spread">
        <h2>{{ titles[page] }}</h2>
        <button class="sub" @click="close">Close</button>
      </div>
      <p role="alert" v-if="error">{{ error }}</p>
      <template v-if="page === 'choose'">
        <button
          v-for="m in B.modes"
          class="secondary spread"
          @click="begin(B.program(m))"
        >
          <span
            >{{ label(m)
            }}<small
              >{{ B.program(m).days }} days ·
              {{
                m === "bodybuilding"
                  ? "Hypertrophy"
                  : "Strength · taper · 1RM tests"
              }}</small
            ></span
          >›
        </button>
        <button class="sub" @click="open('import')">
          Import training block
        </button>
        <button
          v-for="b in archived"
          class="secondary"
          @click="
            b.status === 'draft'
              ? begin(b.source, false, b)
              : ((old = b), show('archive'))
          "
        >
          {{ b.status }} · {{ label(b.source.mode) }} ·
          {{ b.plan.slots[0].date }}
        </button>
      </template>
      <template v-if="page === 'library' || page === 'import'">
        <div class="wrap">
          <button
            v-for="m in B.modes"
            class="chip"
            :class="{ selected: m === category }"
            @click="category = m"
          >
            {{ label(m) }}
          </button>
        </div>
        <template v-if="page === 'library'">
          <div v-for="p in B.library(category)" class="line spread">
            <button class="bare" @click="begin(p, true)">
              <b>{{ p.rows[0].session }}</b><small
                >{{ new Set(p.rows.map((r) => r.key)).size }} exercises ·
                {{ p.rows.reduce((n, r) => n + r.sets, 0) }} sets</small
              ><small>{{
                [...new Set(p.rows.map((r) => r.key))].slice(0, 3).join(", ")
              }}</small>
            </button>
            <button
              class="sub accent"
              @click="
                act(() => {
                  begin(p, true);
                  if (!B.required(p).length) launch();
                })
              "
            >
              Start
            </button>
          </div>
        </template>
        <template v-else
          ><label
            >Block CSV or workbook<input
              type="file"
              accept=".csv,.xlsx"
              @change="read" /></label
          ><button class="secondary" @click="download()">
            Blank CSV
          </button></template
        >
      </template>
      <template v-if="page === 'setup' || page === 'edit'">
        <h3>{{ quick ? source.rows[0].session : label(source.mode) }}</h3>
        <label v-if="!quick"
          >{{ editing ? "Apply from" : "Start date"
          }}<input type="date" v-model="start" :min="today"
        /></label>
        <label v-if="!quick && !editing"
          >Adaptive progression<select v-model="adaptive">
            <option v-for="(v, k) in modes" :value="k">
              {{ k }} · {{ v }}
            </option>
          </select></label
        >
        <form @submit.prevent="act(build)">
          <section v-for="(m, k) in maxes" class="line">
            <div class="row">
              <label
                >{{ label(k) }} max · {{ m.unit
                }}<input
                  type="number"
                  step="any"
                  min=".01"
                  max="2000"
                  required
                  v-model.number="m.value"
              /></label>
              <label
                >Step · {{ m.unit
                }}<input
                  type="number"
                  step="any"
                  min=".01"
                  max="500"
                  required
                  v-model.number="m.step"
              /></label>
            </div>
            <label
              v-if="!quick && !source.custom && source.mode !== 'bodybuilding'"
              >Test goal · optional<input
                type="number"
                step="any"
                min=".01"
                max="2000"
                v-model.number="targets[k]"
                :placeholder="String(+m.value + units(B.goals[k], d.unit))"
            /></label>
          </section>
          <button
            type="button"
            v-for="n in missing"
            class="secondary"
            @click="
              matching = n;
              query = '';
            "
          >
            Match · {{ n }}
          </button>
          <template v-if="matching"
            ><input placeholder="Search exercises" v-model="query" /><button
              type="button"
              v-for="x in matches"
              class="exercise"
              @click="
                source.rows
                  .filter((r) => r.exercise === matching)
                  .forEach((r) => (r.key = x.name));
                matching = '';
              "
            >
              {{ x.name }}
            </button></template
          >
          <button class="primary">
            {{ quick ? "Preview workout" : "Review block" }}
          </button>
        </form>
      </template>
      <template
        v-if="['preview', 'manage', 'archive'].includes(page) && selectedBlock"
      >
        <h3>
          {{ label(selectedBlock.source.mode) }} · {{ selectedBlock.status }}
        </h3>
        <small
          >{{ selectedBlock.plan.slots[0].date }} →
          {{ selectedBlock.plan.slots.at(-1).date }} ·
          {{
            planned.filter((s) =>
              d.history.some((w) => w.id === B.link(selectedBlock, s)),
            ).length
          }}
          / {{ planned.length }} workouts</small
        >
        <template v-if="page === 'preview'">
          <button class="primary" @click="act(() => activate())">
            {{ editing ? "Apply future loads" : "Schedule entire block" }}
          </button>
          <div class="row">
            <button class="secondary" @click="show(editing ? 'edit' : 'setup')">
              Back</button
            ><button
              v-if="!editing"
              class="secondary"
              @click="act(() => activate(true))"
            >
              Save draft
            </button>
          </div>
        </template>
        <template v-if="page === 'manage'">
          <small
            >{{
              Math.max(
                0,
                ordinal(block.plan.slots.at(-1).date) - ordinal(today) + 1,
              )
            }}
            days remaining · Next deload
            {{
              block.plan.slots.find(
                (s) => s.date >= today && B.phase(block, s) === "Deload",
              )?.date || "—"
            }}</small
          >
          <label
            >Adaptive progression<select v-model="block.adaptive">
              <option v-for="(v, k) in modes" :value="k">
                {{ k }} · {{ v }}
              </option>
            </select></label
          >
        </template>
        <template v-for="(m, k) in selectedBlock.plan.maxes">
          <div class="spread line">
            <b
              >{{ label(k) }} ·
              {{
                display(
                  selectedBlock.initial[k].value /
                    B.factor(selectedBlock.initial[k].unit),
                )
              }}
              → {{ display(m.value / B.factor(m.unit)) }}</b
            >
            <button
              class="sub"
              v-if="page === 'manage'"
              @click="
                block.lockedLifts = block.lockedLifts.includes(k)
                  ? block.lockedLifts.filter((v) => v !== k)
                  : [...block.lockedLifts, k]
              "
            >
              {{ block.lockedLifts.includes(k) ? "Unlock" : "Lock" }}
            </button>
          </div>
          <small v-if="page !== 'preview'">{{
            results(selectedBlock, k)
          }}</small>
        </template>
        <button
          v-if="page === 'archive'"
          class="primary"
          @click="begin(old.source, false, old)"
        >
          Reuse final maxes
        </button>
        <template v-if="page === 'manage'">
          <button
            v-if="B.required(block.source).length"
            class="secondary"
            @click="begin(block.source, false, block, true)"
          >
            Adjust future loads
          </button>
          <details v-if="block.adjustments.length">
            <summary>Adjustment history</summary>
            <div class="line" v-for="a in block.adjustments">
              {{ a.date }} · {{ a.base }} ·
              {{
                a.heavy
                  ? a.changes?.[0]
                  : a.before + " → " + a.after + " " + a.unit
              }}<small>{{ a.reason }}</small>
              <button
                class="sub"
                v-if="
                  block.plan.maxes[a.base]?.value === a.after &&
                  (!a.heavy ||
                    (a.heavy.accepted &&
                      block.adjustments
                        .filter(
                          (x) =>
                            x.heavy?.token === a.heavy.token &&
                            x.heavy.order === a.heavy.order,
                        )
                        .at(-1) === a))
                "
                @click="
                  act(() =>
                    B.adjust(
                      d,
                      block,
                      {
                        ...a,
                        before: a.after,
                        after: a.before,
                        heavy: a.heavy
                          ? { ...a.heavy, accepted: false }
                          : undefined,
                        reason: 'Undo · ' + a.reason,
                        date: today,
                      },
                      today,
                    ),
                  )
                "
              >
                Undo
              </button>
            </div>
          </details>
          <div class="row">
            <button class="secondary" @click="act(() => change('pause'))">
              {{ block.status === "paused" ? "Resume" : "Pause" }}
            </button>
            <button class="secondary" @click="act(() => change('cancel'))">
              Cancel block
            </button>
          </div>
          <details>
            <summary>More block actions</summary>
            <button class="secondary" @click="act(() => change('reset'))">
              Reset block to defaults
            </button>
            <button
              v-if="block.previous.length"
              class="secondary"
              @click="act(() => change('undo'))"
            >
              Undo last revision
            </button>
            <button class="secondary" @click="act(() => change('recover'))">
              Add post-block recovery
            </button>
            <button class="secondary" @click="act(() => download(block))">
              Export current block
            </button>
            <button class="secondary" @click="download(block, true)">
              Export original program
            </button>
          </details>
        </template>
        <label
          >Full block<select v-model="selected">
            <option v-for="s in selectedBlock.plan.slots" :value="s.date">
              {{ s.date }} · {{ B.rows(selectedBlock, s)[0].session }}
            </option>
          </select></label
        >
        <template v-if="selectedSlot">
          <small>{{ B.position(selectedBlock, selectedSlot) }}</small>
          <template v-if="page === 'manage'">
            <button class="secondary" @click="inspect(selected)">
              Open calendar day ›
            </button>
            <div v-if="selected >= today" class="wrap">
              <button class="chip" @click="act(() => change('lock'))">
                {{ selectedSlot.locked ? "Unlock" : "Lock" }} day</button
              ><button class="chip" @click="act(() => change('insert'))">
                Insert rest day</button
              ><button class="chip" @click="act(() => change('repeat'))">
                Repeat cycle</button
              ><button class="chip" @click="act(() => change('deload'))">
                Deload early
              </button>
            </div>
          </template>
          <WorkoutPreview
            v-if="
              !B.restRow(B.rows(selectedBlock, selectedSlot)[0]) &&
              !B.done(d, selectedBlock, selectedSlot)
            "
            :plan="B.resolve(d, selectedBlock, selectedSlot)"
            :d="d"
          />
        </template>
      </template>
      <template v-if="page === 'day'">
        <button v-if="quick" class="sub" @click="open('library')">
          ‹ Workout Library
        </button>
        <template v-else>
          <b
            >{{ date }} {{ entry.pending && date < today ? "· Missed" : "" }}</b
          >
          <small v-if="entry.s"
            >{{ entry.manual ? "Manual override · " : ""
            }}{{ label(entry.b.source.mode) }} ·
            {{ B.position(entry.b, entry.s) }}</small
          >
          <button
            v-if="entry.live"
            class="primary"
            @click="
              close();
              emit('resume');
            "
          >
            Resume workout
          </button>
          <button
            class="secondary"
            v-for="w in entry.sessions"
            @click="
              close();
              emit('history', w);
            "
          >
            Completed · {{ w.name }} ·
            {{ new Date(w.start).toLocaleTimeString() }}
          </button>
          <template v-if="entry.rest"
            ><h2>Rest day</h2>
            <small v-if="next">Next · {{ next }}</small></template
          >
        </template>
        <WorkoutPreview
          v-if="dayPlan && (quick || entry.pending || under)"
          :plan="dayPlan"
          :d="d"
          :replace="!quick && entry.block && !under && entry.pending"
          @replace-exercise="(n) => act(() => pick(n))"
        />
        <button
          class="primary"
          v-if="
            quick ||
            (entry.pending &&
              !under &&
              (!entry.block || entry.b.status === 'active'))
          "
          @click="act(launch)"
        >
          Start workout
        </button>
        <template v-if="quick"
          ><button
            class="secondary"
            @click="
              folder = folders[0] || 'My routines';
              to = today;
              show('save');
            "
          >
            Save to folder / schedule
          </button></template
        >
        <template v-else>
          <div class="row" v-if="!under && !entry.assigned">
            <button
              v-if="entry.pending"
              class="secondary"
              @click="
                to = B.plus(date > today ? date : today, 1);
                show('move');
              "
            >
              Reschedule</button
            ><button class="secondary" @click="schedule">
              {{ entry.pending ? "Replace" : "Schedule workout" }}
            </button>
          </div>
          <button
            v-if="entry.manual"
            class="secondary"
            @click="
              delete d.schedule[date];
              inspect(date);
            "
          >
            Remove override
          </button>
          <button
            v-if="entry.manual && entry.s"
            class="secondary"
            @click="inspect(date, true)"
          >
            View original prescription
          </button>
          <button
            v-if="entry.s"
            class="secondary"
            @click="
              selected = date;
              show('manage');
            "
          >
            Manage block
          </button>
          <button v-if="!under && entry.pending" class="sub" @click="act(skip)">
            Skip workout
          </button>
          <button
            v-if="dayPlan"
            class="sub"
            @click="
              folder = folders[0] || 'My routines';
              show('save');
            "
          >
            Save as personal template
          </button>
        </template>
      </template>
      <template v-if="page === 'save'"
        ><label
          >Folder<select v-model="folder">
            <option v-for="f in [...new Set([...folders, 'My routines'])]">
              {{ f }}
            </option>
          </select></label
        ><button class="secondary" @click="act(() => savePlan())">
          Save to folder
        </button>
        <template v-if="quick"
          ><label
            >Schedule workout<input
              type="date"
              v-model="to"
              :min="today" /></label
          ><button class="primary" @click="act(() => savePlan(to))">
            Save and schedule
          </button></template
        ></template
      >
      <template v-if="page === 'move'"
        ><input type="date" v-model="to" :min="today" /><button
          class="primary"
          @click="act(() => reschedule('move'))"
        >
          Move only this workout</button
        ><button
          v-if="entry.block"
          class="secondary"
          @click="act(() => reschedule('shift'))"
        >
          Shift future workouts
        </button></template
      >
      <template v-if="page === 'swap'"
        ><b>Replace {{ name }}</b
        ><input v-model="query" placeholder="Search all exercises" /><button
          class="exercise spread"
          v-for="x in options"
          @click="scope(x)"
        >
          {{ x.name }}<small>{{ x.group }}</small>
        </button></template
      >
      <template v-if="page === 'scope'"
        ><p>{{ name }} → {{ choice.name }}</p>
        <small>Each day keeps its sets, reps and intensity.</small>
        <label class="spread" v-for="g in grouped"
          >{{ B.rows(block, g[0])[0].session }} · {{ g.length }} more<input
            type="checkbox"
            :checked="g.every((s) => tokens.includes(s.token))"
            @change="
              tokens = $event.target.checked
                ? [...new Set([...tokens, ...g.map((s) => s.token)])]
                : tokens.filter((t) => !g.some((s) => s.token === t))
            "
        /></label>
        <button class="primary" :disabled="!tokens.length" @click="act(apply)">
          Replace · {{ tokens.length }}</button
        ><button class="secondary" @click="live ? close() : show('swap')">
          {{ live ? "This workout only" : "Back" }}
        </button>
      </template>
    </section>
  </div>
</template>
