<script setup>
import figures from "./figures.json";
import { computed } from "vue";
const props = defineProps({ ex: Object, heat:Function });
const muscle = computed(() =>
  [props.ex.primary, ...(props.ex.secondary || "").split(", ")].map((n) =>
    n?.toLowerCase().replace("upper back", "middle back"),
  ),
);
function fill(name) {
  if(props.heat)return props.heat(name)
  return name === muscle.value[0]
    ? "var(--a)"
    : muscle.value.includes(name)
      ? "#ffb473"
      : "#575962";
}
</script>
<template>
  <svg
    class="anatomy"
    viewBox="0 0 250 245"
    role="img"
    :aria-label="heat ? 'Muscle volume' : ex.primary + ' and ' + ex.secondary"
  >
    <g
      v-for="(parts, i) in figures"
      :key="i"
      :transform="'translate(' + (i ? 188 : 62) + ' 0)'"
    >
      <g
        v-for="sign in [1, -1]"
        :key="sign"
        :transform="'scale(' + sign + ' 1)'"
      >
        <path
          v-for="([name, d], n) in parts"
          :key="n"
          :d="d"
          :fill="fill(name)" @click="$emit('muscle',name)"
          stroke="var(--panel)"
          stroke-width=".6"
        />
      </g>
    </g>
  </svg>
</template>
