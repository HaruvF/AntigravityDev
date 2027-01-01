<script setup>
import { computed, ref } from "vue";
import { running } from "./blocks.js";
import { day, iso } from "./analytics.js";
import { at, empty, rule, change, shift, index, ordinal } from "./rotation.js";
const p = defineProps(["d", "today"]),
  emit = defineEmits(["launch"]);
const rotation = computed(() => p.d.rotation || empty()),
  last = computed(() =>
    rotation.value.rules.at(-1)?.days.length
      ? rotation.value.rules.at(-1)
      : rule(rotation.value, p.today)?.days.length
        ? rule(rotation.value, p.today)
        : null,
  );
const draft = ref(null),
  remember = ref(false),
  pick = ref(false);
function edit() {
  const c = last.value,
    from = c?.from > p.today ? c.from : p.today;
  draft.value = {
    from,
    days: [...(c?.days || [])],
    repeat: c?.repeat ?? true,
    pos: index(c, from) ?? 0,
    holds: [],
    paused: false,
  };
  remember.value = !!rotation.value.preference;
  pick.value = false;
}
const yesterday = computed(() => iso(ordinal(p.today) - 1));
const plan = (id) => p.d.plans.find((t) => t.id === id);
const name = (id) =>
  id === null ? "Rest" : plan(id)?.name || "Removed template";
const missed = computed(() => {
  const y = yesterday.value,
    c = last.value,
    id = at(rotation.value, y);
  if (
    c &&
    rule(rotation.value, y) === c &&
    !c.holds.includes(y) &&
    !p.d.schedule[y] &&
    !p.d.history.some((w) => w.source === id && day(w.start) >= ordinal(y))
  )
    return plan(id);
});
function handle(action) {
  const r = { ...rotation.value, preference: remember.value ? action : "" },
    y = yesterday.value,
    t = missed.value;
  if (action === "Skip") r.skip = [...r.skip, y];
  p.d.rotation = action === "Shift forward" ? shift(r, y) : r;
  draft.value = null;
  if (action === "Train today") emit("launch", t);
}
function save(action) {
  let c = draft.value;
  if (c.from < p.today || !Number.isInteger(ordinal(c.from))) return;
  if (action)
    c = {
      ...c,
      days: action === "stop" ? [] : last.value.days,
      paused: action === "pause",
      pos: ["restart", "stop"].includes(action)
        ? 0
        : (index(last.value, c.from) ?? 0),
      repeat: last.value.repeat,
    };
  const candidate = change(rotation.value, c);
  if (
    running(p.d)?.plan.slots.some(
      (s) => s.date >= c.from && at(candidate, s.date) !== undefined,
    )
  ) {
    alert(
      "This rotation overlaps a training block. Choose a later start date.",
    );
    return;
  }
  p.d.rotation = candidate;
  draft.value = null;
}
function move(i, j) {
  const a = draft.value.days;
  a.splice(j, 0, a.splice(i, 1)[0]);
}
const preview = computed(() => {
  const c = draft.value;
  if (!c?.from || !c.days.length) return [];
  return Array.from(
    { length: Math.min(10, c.days.length + Number(c.repeat)) },
    (_, i) => {
      const k = iso(ordinal(c.from) + i);
      return (
        k +
        " · " +
        (p.d.schedule[k]
          ? name(p.d.schedule[k]) + " · manual"
          : rotation.value.skip.includes(k)
            ? "Skipped"
            : name(c.days[index(c, k)]))
      );
    },
  );
});
</script>
<template>
  <button class="secondary" @click="edit">
    {{ last ? "Manage rotation" : "Create Rotation"
    }}<small v-if="last">{{
      last.paused
        ? "Paused"
        : last.days.length +
          " days · " +
          name(last.days[index(last, today) ?? last.pos])
    }}</small>
  </button>
  <div class="shade" v-if="draft" @click.self="draft = null">
    <section class="sheet rotationForm" role="dialog">
      <div class="spread">
        <h2>Workout rotation</h2>
        <button @click="draft = null">Close</button>
      </div>
      <template v-if="missed"
        ><b>Yesterday · {{ missed.name }} missed</b>
        <label
          >Remember preferred action<input type="checkbox" v-model="remember"
        /></label>
        <div class="choices">
          <button
            v-for="a in [
              'Keep schedule',
              'Skip',
              'Shift forward',
              'Train today',
            ].sort(
              (a, b) =>
                Number(b === rotation.preference) -
                Number(a === rotation.preference),
            )"
            @click="handle(a)"
          >
            {{ a }}
          </button>
        </div></template
      >
      <label>From<input type="date" v-model="draft.from" :min="today" /></label>
      <div class="choices" v-if="last">
        <button @click="save(last.paused ? 'resume' : 'pause')">
          {{ last.paused ? "Resume" : "Pause" }}</button><button
          @click="save('restart')"
        >
          Restart</button
        ><button @click="save('stop')">Stop from date</button>
      </div>
      <small>Select starting day</small>
      <div v-for="(id, i) in draft.days" class="spread dayRow">
        <label
          ><input type="radio" v-model="draft.pos" :value="i" />{{ i + 1 }}.
          {{ name(id) }}</label
        >
        <button aria-label="Move up" :disabled="!i" @click="move(i, i - 1)">
          ↑</button
        ><button
          aria-label="Move down"
          :disabled="i === draft.days.length - 1"
          @click="move(i, i + 1)"
        >
          ↓</button
        ><button
          aria-label="Remove day"
          @click="
            draft.days.splice(i, 1);
            draft.pos = Math.max(0, Math.min(draft.days.length - 1, draft.pos));
          "
        >
          ×
        </button>
      </div>
      <div class="choices">
        <button @click="pick = !pick">+ Template</button
        ><button @click="draft.days.push(null)">+ Rest</button>
      </div>
      <template v-if="pick"
        ><button
          class="exercise"
          v-for="t in d.plans"
          @click="
            draft.days.push(t.id);
            pick = false;
          "
        >
          {{ t.name }}
        </button></template
      >
      <label
        >Repeat continuously<input type="checkbox" v-model="draft.repeat"
      /></label>
      <small>Preview · manual dates take priority</small>
      <div v-for="line in preview">{{ line }}</div>
      <button
        class="primary"
        :disabled="!draft.days.some(plan) || !draft.from || draft.from < today"
        @click="save()"
      >
        Save rotation
      </button>
    </section>
  </div>
</template>
