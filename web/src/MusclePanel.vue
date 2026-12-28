<script setup>
import { ref, computed, watch } from "vue";
import { closed } from "./rotation.js";
import Anatomy from "./Anatomy.vue";
import { period, totals, day, iso } from "./analytics.js";
import { muscles } from "./muscles.js";
const p = defineProps(["d", "lookup", "today", "targets"]);
const names = {
  CHEST: "Chest",
  ABS: "Core",
  BICEPS: "Biceps",
  TRICEPS: "Triceps",
  QUADS: "Quads",
  GLUTES_HAMS: "Glutes & hams",
  SHOULDERS: "Shoulders",
  CALVES: "Calves",
  UPPER_BACK: "Traps",
  LATS: "Lats",
};
const region = (n) =>
  ({
    "middle back": "LATS",
    "lower back": "LATS",
    neck: "UPPER_BACK",
    traps: "UPPER_BACK",
    abdominals: "ABS",
    quadriceps: "QUADS",
    glutes: "GLUTES_HAMS",
    hamstrings: "GLUTES_HAMS",
  })[n] || n.toUpperCase();
const editing = ref(false),
  goal = ref("");
function saveGoal() {
  p.d.muscleTargets ??= {};
  if (goal.value > 0) p.d.muscleTargets[selected.value] = goal.value;
  else delete p.d.muscleTargets[selected.value];
  editing.value = false;
}
const selected = ref(""),
  offset = ref(0),
  key = computed(() => p.d.period || "7D"),
  mode = computed(() => p.d.metric || "total");
watch(selected, () => (editing.value = false));
const range = computed(() =>
  period(
    key.value,
    Date.parse(p.today) / 86400000 -
      (key.value === "WEEK" ? offset.value * 7 : 0),
    closed(p.d.rotation, p.today),
  ),
);
const data = computed(() => totals(p.d.history, p.lookup, range.value));
const prev = computed(() => {
  const r = range.value;
  if (r && key.value !== "ROTATION")
    return totals(p.d.history, p.lookup, {
      ...r,
      start: r.start * 2 - r.end,
      end: r.start,
    })[selected.value]?.total;
});
const value = (k) => data.value[k]?.[mode.value] || 0;
const peak = computed(() => Math.max(0.01, ...Object.keys(names).map(value)));
const heat = (n) =>
  value(region(n))
    ? `color-mix(in srgb,var(--a) ${25 + (70 * value(region(n))) / peak.value}%,var(--panel))`
    : "#626573";
const m = computed(() => data.value[selected.value]);
const fmt = (x) => +x.toFixed(2);
const dates = computed(() =>
  [...m.value.sessions].map((w) => w.start).sort((a, b) => a - b),
);
const groups = computed(() =>
  m.value.work.reduce((a, x) => {
    (a[x.name] ??= []).push(x);
    return a;
  }, Object.create(null)),
);
const sum = (rows) => fmt(rows.reduce((a, x) => a + x.weight, 0));
const explore = computed(() =>
  [...p.lookup.values()]
    .filter(
      (x) =>
        muscles(x.name, x.primary, x.group)[selected.value] >= 0.85 &&
        !m.value?.work.some((r) => r.name === x.name),
    )
    .slice(0, 6),
);
const partial = computed(
  () =>
    key.value === "28D AVG" &&
    !p.d.history.some((w) => day(w.start) <= range.value.start),
);
const insight = computed(() => {
  if (!prev.value || !m.value) return "";
  const diff = m.value.total / prev.value;
  for (const [label, list] of [
    ["declining", ["DECLINING", "FATIGUE"]],
    ["improving", ["IMPROVING"]],
    ["steady", ["MAINTAINING"]],
  ]) {
    const n = Object.keys(groups.value).filter((name) => {
      const t = p.targets.get(name);
      return (
        t &&
        day(t.time) >= range.value.start &&
        day(t.time) < range.value.end &&
        list.includes(t.status)
      );
    }).length;
    if (n >= 2)
      return (
        "Volume " +
        (diff > 1.05 ? "up" : diff < 0.95 ? "down" : "stable") +
        " · " +
        n +
        " lifts " +
        label
      );
  }
});
</script>
<template>
  <section class="box musclePanel">
    <h3>Muscle heatmap</h3>
    <div class="choices">
      <button
        v-for="k in ['7D', '28D AVG', 'WEEK', 'ROTATION']"
        :aria-pressed="key === k"
        @click="d.period = k"
      >
        {{ k }}
      </button>
    </div>
    <div class="choices">
      <button
        v-for="k in ['total', 'Direct', 'Frequency']"
        :aria-pressed="mode === k"
        @click="d.metric = k"
      >
        {{ k === "total" ? "Total" : k }}
      </button>
    </div>
    <template v-if="range">
      <small
        ><button v-if="key === 'WEEK'" @click="offset++">‹</button
        >{{ iso(range.start) }} – {{ iso(range.end - 1) }}
        {{ key === "28D AVG" || key === "ROTATION" ? " / week" : "" }}
        {{ partial ? "· partial history" : ""
        }}<button v-if="key === 'WEEK' && offset" @click="offset--">
          ›
        </button></small
      >
      <Anatomy :heat="heat" @muscle="(n) => (selected = region(n))" />
      <small
        >Muted · none / Bright · most
        {{ mode === "Frequency" ? "sessions" : "sets" }}</small
      >
      <div class="choices">
        <button v-for="(name, k) in names" @click="selected = k">
          {{ name }} {{ fmt(value(k)) }}
        </button>
      </div>
    </template>
    <p v-else>No completed rotation</p>
  </section>
  <div class="shade" v-if="names[selected]" @click.self="selected = ''">
    <section class="sheet muscleInfo" role="dialog">
      <button @click="selected = ''">Close</button>
      <h2>{{ names[selected] }}</h2>
      <template v-if="m"
        ><small v-if="key === 'ROTATION'"
          >{{ range.end - range.start }} elapsed days</small
        ><strong
          >{{ fmt(m.total) }} equivalent sets
          {{ range.factor !== 1 ? " / week" : "" }}</strong
        >
        <p>
          Recorded · {{ m.work.length }} working · {{ m.direct }} direct ·
          {{ m.work.length - m.direct }} indirect ({{ fmt(m.indirect) }} eq)
        </p>
        <p>
          {{ m.sessions.size }} session{{ m.sessions.size === 1 ? "" : "s" }} ·
          {{ m.days.size }} day{{ m.days.size === 1 ? "" : "s" }} ·
          {{ m.failures }} failure · {{ m.warm }} warmups · {{ m.miss }} missed
        </p>
        <p v-if="dates.length">
          Last trained
          {{
            Math.floor(
              (Date.now() -
                Math.max(...[...m.sessions].map((w) => w.end || w.start))) /
                3600000,
            )
          }}h ago
          <span v-if="dates.length > 1"
            >·
            {{
              fmt((dates.at(-1) - dates[0]) / 86400000 / (dates.length - 1))
            }}
            days apart</span
          >
        </p>
        <p v-if="m.rpe.length">
          Mean RPE {{ fmt(m.rpe.reduce((a, b) => a + b) / m.rpe.length) }}
        </p>
        <p v-if="prev">
          Previous {{ fmt(prev) }} eq ·
          {{ fmt(100 * (m.total / prev - 1)) }}%<br />{{ insight }}
        </p>
        <details v-for="(rows, name) in groups">
          <summary>
            {{ name }} ·
            {{ fmt(rows.reduce((a, x) => a + x.weight, 0) * range.factor) }} eq
          </summary>
          <p v-for="w in new Set(rows.map((r) => r.w))">
            {{ iso(day(w.start)) }} · {{ w.name }} ·
            {{ sum(rows.filter((r) => r.w === w)) }}
          </p>
        </details></template
      >
      <label v-if="editing"
        >Weekly equivalent sets<input
          v-model.number="goal"
          type="number"
          step="0.5"
          min="0"
        /><button class="secondary" @click="saveGoal">
          {{ goal > 0 ? "Save target" : "Clear target" }}
        </button></label
      >
      <button
        v-else
        class="secondary"
        @click="
          goal = d.muscleTargets?.[selected] || '';
          editing = true;
        "
      >
        {{
          d.muscleTargets?.[selected]
            ? "Weekly target · " + d.muscleTargets[selected] + " eq"
            : "Set weekly target"
        }}
      </button>
      <details>
        <summary>How sets count</summary>
        Direct counts primary movers (credit ≥ 0.85). Equivalents use the
        exercise weights for all trained muscles, including core bracing.
        Frequency counts distinct sessions.
      </details>
      <h3>Explore exercises</h3>
      <button
        class="exercise"
        v-for="x in explore"
        @click="
          selected = '';
          $emit('details', x.name);
        "
      >
        {{ x.name }}
      </button>
    </section>
  </div>
</template>
