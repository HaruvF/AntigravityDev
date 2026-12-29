<script setup>
import { LockKeyhole } from "@lucide/vue";
import { ref, computed } from "vue";
const p = defineProps(["d", "items", "art", "progress", "meta", "earned"]);
const filter = ref("All"),
  sort = defineModel();
const tiers = ["Bronze", "Silver", "Gold", "Platinum"];
const visible = computed(() =>
  p.items.filter(
    (t) =>
      filter.value === "All" ||
      filter.value === (p.d.unlocks[t[0]] ? "Unlocked" : "Locked") ||
      filter.value === t[2] ||
      filter.value === p.meta[t[4]].category,
  ),
);
const closest = computed(() =>
  p.items
    .filter((t) => !p.d.unlocks[t[0]])
    .map((t) => ({ t, ...p.progress(t) }))
    .filter((x) => x.ratio > 0 && x.ratio < 1)
    .sort((a, b) => b.ratio - a.ratio)
    .slice(0, 3),
);
</script>
<template>
  <section class="collection">
    <h2>
      {{ earned.length }} / {{ items.length }} ·
      {{ Math.round((1000 * earned.length) / items.length) / 10 }}%
    </h2>
    <progress :value="earned.length" :max="items.length" />
    <div class="wrap">
      <small v-for="k in tiers"
        >{{ k }} {{ earned.filter((t) => t[2] === k).length }}</small
      >
    </div>
    <template v-if="closest.length && filter === 'All'"
      ><h3>Closest to unlock</h3>
      <button class="near" v-for="x in closest" @click="$emit('open', x.t)">
        <img :src="art(x.t)" class="locked" width="52" height="52" alt="" /><span
          >{{ x.t[0] }}<small>{{ x.current }} · {{ x.left }} left</small
          ><progress :value="x.ratio" max="1"
        /></span></button
    ></template>
    <div class="spread">
      <select aria-label="Filter achievements" v-model="filter">
        <option
          v-for="k in [
            'All',
            'Locked',
            'Unlocked',
            ...tiers,
            ...new Set(items.map((t) => meta[t[4]].category)),
          ]"
        >
          {{ k }}
        </option></select
      ><select aria-label="Sort achievements" v-model="sort">
        <option>Rarity</option>
        <option>Date acquired</option>
      </select>
    </div>
    <div class="collectionGrid">
      <button v-for="t in visible" :key="t[4]" @click="$emit('open', t)">
        <span class="emblem">
          <img
            :src="art(t)"
            :data-award="t[4]"
            loading="lazy"
            decoding="async"
            :alt="t[2]"
            :class="{ locked: !d.unlocks[t[0]] }"
          />
          <LockKeyhole v-if="!d.unlocks[t[0]]" aria-label="Locked" />
        </span>
        <span>{{ t[0].split(" (")[0] }}</span>
      </button>
    </div>
  </section>
</template>
<style scoped>
.collectionGrid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(6.4rem, 1fr));
  gap: 14px 6px;
  margin: 16px 0;
}
.collectionGrid button {
  display: block;
  align-self: start;
  overflow-wrap: anywhere;
  font-size: 0.9rem;
}
.emblem {
  position: relative;
  aspect-ratio: 1;
  width: 100%;
  max-width: 128px;
  display: block;
  margin: auto;
}
.emblem img {
  width: 100%;
  display: block;
}
.emblem svg {
  position: absolute;
  bottom: 0;
  right: 0;
  width: 16px;
  height: 16px;
}
.collection progress {
  height: 4px;
  width: 100%;
}
.near {
  display: flex;
  gap: 10px;
  text-align: left;
  width: 100%;
  padding: 6px 0;
}
.near span {
  flex: 1;
}
.collection .spread {
  margin-top: 16px;
}
.collection select {
  min-width: 0;
}
</style>
