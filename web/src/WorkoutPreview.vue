<script setup>
import { computed } from "vue";
import { units, fmtTime } from "./core.js";
import { duration } from "./duration.js";
import { effectiveRest } from "./blocks.js";
const p = defineProps(["plan", "d", "replace"]);
defineEmits(["replaceExercise"]);
const estimate = computed(() => duration(p.plan, p.d.history));
function segments(x) {
  const list = [];
  for (const s of x.sets) {
    const text =
      (s.rx?.text &&
        [
          s.rx.text,
          s.rx.suggestion
            ? "Suggested " + units(s.rx.suggestion, p.d.unit) + " " + p.d.unit
            : "",
          s.rx.detail,
        ]
          .filter(Boolean)
          .join(" · ")) ||
      [
        s.t & 1
          ? "Warmup"
          : s.t & 4
            ? "Backoff"
            : s.t & 2
              ? "Top set"
              : "Working",
        fmtTime(effectiveRest(p.d, x, s)) + " rest",
      ].join(" · ");
    const load =
      (s.w ? units(s.w, p.d.unit) + " " + p.d.unit + " × " : "") + s.r;
    const last = list.at(-1);
    if (last?.text === text && last.load === load) last.n++;
    else list.push({ text, load, n: 1 });
  }
  return list;
}
</script>
<template>
  <h2>{{ plan.name }}</h2>
  <small
    >{{ plan.ex.length }} exercises ·
    {{ plan.ex.flatMap((x) => x.sets).filter((s) => !(s.t & 1)).length }}
    working sets {{ estimate ? " · " + estimate : "" }}</small
  >
  <details v-for="x in plan.ex" class="line prescription">
    <summary>{{ x.name }} · {{ x.sets.length }}</summary>
    <div v-for="v in segments(x)">
      <b>{{ v.n }} × {{ v.load }}</b
      ><small>{{ v.text }}</small>
    </div>
    <small>{{ x.notes }}</small>
    <button
      v-if="replace"
      class="sub accent"
      @click="$emit('replaceExercise', x.name)"
    >
      Replace exercise
    </button>
  </details>
</template>
