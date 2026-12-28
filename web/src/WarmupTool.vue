<script setup>
import { ref, computed } from "vue";
import { assisted } from "./core.js";
import { classify } from "./taxonomy.js";
import { warmup, presets, generated, applyWarmup, barbell } from "./loading.js";
const p = defineProps(["x", "d", "lookup", "show"]),
  emit = defineEmits(["close"]);
function initial() {
  const name = p.x.name,
    m = classify(p.lookup.get(name) || { name }).movement;
  if (p.d.warm?.[name]) return p.d.warm[name];
  if (
    !p.lookup.get(name)?.compound ||
    (m &&
      p.d.active?.ex.some(
        (x) =>
          x.name !== name &&
          x.sets.some((s) => s.done && s.r > 0) &&
          classify(p.lookup.get(x.name) || x).movement === m,
      ))
  )
    return presets.Minimal;
  const prev = p.d.history
    .find((w) => w.ex.some((x) => x.name === name))
    ?.ex.find((x) => x.name === name);
  const top = prev?.sets.find((s) => s.done && s.r && !(s.t & 1))?.w;
  return (
    prev?.sets
      .filter((s) => s.done && s.r && s.t & 1 && s.w > 0 && s.w < top)
      .slice(0, 8)
      .map(
        (s) =>
          Math.min(99, Math.round((100 * s.w) / top)) + "x" + Math.min(s.r, 10),
      )
      .join(",") || presets.Standard
  );
}
const spec = ref(initial()),
  plan = computed(() => warmup(p.d, p.x, spec.value, barbell(p.x, p.lookup)));
const work = computed(() => p.x.sets.find((s) => !s.done && !(s.t & 1)));
function apply(rows) {
  if (applyWarmup(p.x, rows)) emit("close");
}
</script>
<template>
  <details
    v-if="
      work?.w > 0 &&
      !assisted(x.name) &&
      !x.sets.slice(x.sets.indexOf(work)).some((s) => s.done)
    "
  >
    <summary>Build warmup sets</summary>
    <div class="choices">
      <button v-for="(value, label) in presets" @click="spec = value">
        {{ label }}
      </button>
    </div>
    <label>Custom · % × reps<input v-model="spec" /></label>
    <p>
      {{
        plan.map((s) => show(s.w) + " × " + s.r).join(" · ") ||
        "No suitable insertions"
      }}
    </p>
    <button
      class="secondary"
      :disabled="!plan.length"
      @click="d.warm = { ...d.warm, [x.name]: spec }"
    >
      {{ d.warm?.[x.name] === spec ? "Saved" : "Save for this exercise" }}
    </button>
    <button v-if="x.sets.some(generated)" class="secondary" @click="apply([])">
      Remove generated warmups
    </button>
    <button class="primary" :disabled="!plan.length" @click="apply(plan)">
      Apply
    </button>
  </details>
</template>
