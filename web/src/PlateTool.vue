<script setup>
import { ref, computed } from "vue";
import { inventory, plates, stock } from "./loading.js";
const p = defineProps(["d", "x"]),
  factor = p.d.unit === "lb" ? 2.2046226218 : 1;
const label = (n) => +(n * factor).toFixed(4),
  join = (a) => a.map(label).join(" → ");
const next = p.x.sets.find((s) => !s.done),
  last = p.x.sets
    .filter((s) => s.done)
    .sort((a, b) => (a.completedAt || 0) - (b.completedAt || 0))
    .at(-1);
const target = ref(label(next?.w || last?.w || 0)),
  current = ref(plates(p.d, last?.w)?.side || []);
const raw = ref(
  stock(p.d)
    .split(",")
    .map((row) => label(+row.split(":")[0]) + ":" + row.split(":")[1])
    .join(", "),
);
const error = ref(false);
const plan = computed(() => plates(p.d, target.value / factor, current.value));
function save() {
  try {
    const data = raw.value
      .split(",")
      .map((r) => {
        const [w, n] = r.split(":");
        return +w / factor + ":" + n;
      })
      .join(",");
    const check = inventory({ plates: data });
    if (check.size !== data.split(",").length || check.size > 30) throw Error();
    p.d.plates = data;
    current.value = [];
    error.value = false;
  } catch {
    error.value = true;
  }
}
</script>
<template>
  <details>
    <summary>Plate calculator · {{ d.unit }} per side</summary>
    <p>
      Bar including collars · {{ label(d.bar) }}<br />Assumed inside → out ·
      {{ join(current) || "empty bar" }}
    </p>
    <div class="choices">
      <button @click="current.pop()">Remove outer</button
      ><button
        v-for="[kg, n] of inventory(d)"
        :disabled="current.filter((x) => x === kg).length >= n"
        @click="current.push(kg)"
      >
        +{{ label(kg) }}
      </button>
    </div>
    <label
      >Next total<input type="number" step="any" v-model.number="target"
    /></label>
    <template v-if="plan"
      ><p v-if="plan.remove.length">Remove {{ join(plan.remove) }}</p>
      <p v-if="plan.add.length">Add {{ join(plan.add) }}</p>
      Final · {{ join(plan.side) || "empty bar" }}</template
    >
    <p v-else>No exact load</p>
    <details>
      <summary>Inventory · weight:count (both sides)</summary>
      <input v-model="raw" /><button class="secondary" @click="save">
        Save inventory
      </button>
      <p v-if="error">Check plate sizes and counts</p>
    </details>
  </details>
</template>
