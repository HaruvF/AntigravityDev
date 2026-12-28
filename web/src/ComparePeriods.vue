<script setup>
import { computed, ref } from "vue";
import { compare, preservation } from "./compare.js";
import { day, iso } from "./analytics.js";
const p = defineProps(["d", "today", "lookup", "show"]);
const open = ref(false),
  start = ref(""),
  end = ref("");
function select(n) {
  end.value = p.today;
  start.value = iso(Date.parse(p.today) / 86400000 + 1 - n);
}
const result = computed(() => {
  const i = Date.parse(start.value) / 86400000,
    j = Date.parse(end.value) / 86400000 + 1;
  if (!open.value || !(i < j) || end.value > p.today) return;
  const a = compare(p.d, p.lookup, 2 * i - j, i),
    b = compare(p.d, p.lookup, i, j);
  return {
    a,
    b,
    keys: [...new Set([...b.m.keys(), ...a.m.keys()])],
    stable: preservation(a, b),
  };
});
const fmt = (k, x) =>
  x == null
    ? "—"
    : /RM$| · best$|^Body weight$|^Estimated total/.test(k)
      ? p.show(x)
      : +x.toFixed(2);
</script>
<template>
  <button
    class="secondary"
    @click="
      select(7);
      open = true;
    "
  >
    Compare periods
  </button>
  <div v-if="open" class="shade" @click.self="open = false">
    <section role="dialog" class="sheet comparison">
      <div class="spread">
        <button @click="select(7)">7D</button
        ><button @click="select(28)">28D</button
        ><button @click="open = false">Close</button>
      </div>
      <label>From<input type="date" v-model="start" :max="end" /></label
      ><label>Through<input type="date" v-model="end" :max="today" /></label>
      <template v-if="result">
        <p v-if="result.stable">
          {{ /cut/i.test(d.phase) ? "Cut · " : "" }}{{ result.stable }} held
          steady as median weight fell.
        </p>
        <small>Previous equal period / Current / Change</small
        ><small
          >Relative = best ÷ median body weight. Scores use weigh-ins on or
          before each lift day.</small
        >
        <p v-if="!result.keys.length">No records in either period</p>
        <div class="compareLine" v-for="k in result.keys">
          <b>{{ k }}</b>
          <div class="spread">
            <span>{{ fmt(k, result.a.m.get(k)) }}</span
            ><span>{{ fmt(k, result.b.m.get(k)) }}</span
            ><span>{{
              result.a.m.get(k) && result.b.m.has(k)
                ? (100 * (result.b.m.get(k) / result.a.m.get(k) - 1)).toFixed(
                    1,
                  ) + "%"
                : "—"
            }}</span>
          </div>
          <small v-if="result.b.dates.has(k)"
            >{{ iso(day(result.b.dates.get(k))) }} ·
            {{ day(Date.now()) - day(result.b.dates.get(k)) }}d ago
            <span v-if="result.b.previous.has(k)"
              >· earlier best {{ show(result.b.previous.get(k)) }}</span
            ></small
          >
        </div>
      </template>
    </section>
  </div>
</template>
