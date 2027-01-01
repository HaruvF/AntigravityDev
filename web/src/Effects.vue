<script setup>
import { ref } from "vue";
import { options, packs, tones } from "./effects.json";
import { copy, id } from "./core.js";
const p = defineProps(["d", "theme", "settings"]);
const emit = defineEmits(["play", "samples", "weekly"]);
const pack = ref("HYPERTROPHY"),
  flash = ref(),
  timer = ref();
const defaults = {
  "Pastel Pop": "pink-supernova",
  Cyberpunk: "gamified",
  Forge: "iron-crush",
  "Abyssal Metal": "hellfire-skull",
};
function trigger(pr = false, preview = false) {
  if (!preview && p.d.animations === false) return;
  const pool =
    p.d.animationMode === "RANDOM"
      ? Object.keys(options)
      : p.d.animationMode === "CUSTOM_POOL"
        ? p.d.styles?.filter((v) => options[v])
        : [];
  const key = pool?.length
    ? pool[Math.floor(Math.random() * pool.length)]
    : defaults[p.theme];
  flash.value = { key, pr, id: id() };
  clearTimeout(timer.value);
  timer.value = setTimeout(() => (flash.value = null), pr ? 1400 : 850);
}
function seed() {
  if (
    !confirm(
      "Add sample workouts to your real history? These count toward records and achievements.",
    )
  )
    return;
  const samples = copy(packs[pack.value]).map(({ days, name, minutes, ex }) => {
    const t = new Date();
    t.setDate(t.getDate() - days);
    const start = t.getTime() - 3600000,
      end = start + minutes * 60000;
    for (const x of ex) for (const s of x.sets) s.completedAt = end;
    return { id: id(), start, end, ex, name };
  });
  emit("samples", samples);
}
defineExpose({ trigger });
</script>
<template>
  <div
    v-if="flash"
    :key="flash.id"
    class="blast"
    :class="[flash.key, { record: flash.pr }]"
    aria-hidden="true"
  >
    <img
      v-if="flash.key === 'anime-cheer' || flash.key === 'hellfire-skull'"
      :src="
        flash.key === 'anime-cheer'
          ? './anime_cheer.webp'
          : './skull_hellfire_cutout.webp'
      "
      alt=""
    />
    <strong>{{
      flash.pr ? "PERSONAL RECORD" : options[flash.key]?.stamp
    }}</strong>
  </div>
  <template v-if="settings">
    <details class="box list training">
      <summary>Sounds & set animations</summary>
      <label
        >Rest timer sound<select
          :value="d.tone || 'bell'"
          @change="d.tone = $event.target.value"
        >
          <option v-for="(tone, k) in tones" :value="k">
            {{ tone.label }}
          </option>
        </select></label
      >
      <div class="wrap">
        <button
          v-for="k in ['timer', 'set', 'complete', 'pr']"
          class="chip"
          @click="emit('play', k)"
        >
          ▶ {{ k }}
        </button>
      </div>
      <label class="spread"
        >Completion animations<input
          type="checkbox"
          :checked="d.animations !== false"
          @change="d.animations = $event.target.checked"
      /></label>
      <select
        aria-label="Animation mode"
        :value="d.animationMode || 'THEME_DEFAULT'"
        @change="d.animationMode = $event.target.value"
      >
        <option value="THEME_DEFAULT">Theme default</option>
        <option value="RANDOM">Random all</option>
        <option value="CUSTOM_POOL">Selected</option>
      </select>
      <div v-if="d.animationMode === 'CUSTOM_POOL'" class="wrap">
        <button
          v-for="(v, k) in options"
          class="chip"
          :class="{ selected: d.styles?.includes(k) }"
          @click="
            d.styles = d.styles?.includes(k)
              ? d.styles.filter((v) => v !== k)
              : [...(d.styles || []), k]
          "
        >
          {{ v.label }}
        </button>
      </div>
      <button class="secondary" @click="trigger(false, true)">
        Preview completion
      </button>
      <button class="secondary" @click="trigger(true, true)">
        Test PR blast
      </button>
    </details>
    <details class="box training">
      <summary>Weekly summary</summary>
      <label
        >Show on<select v-model="d.weeklyDay">
          <option
            v-for="(v, i) in [
              'Off',
              'Monday',
              'Tuesday',
              'Wednesday',
              'Thursday',
              'Friday',
              'Saturday',
              'Sunday',
            ]"
            :value="i"
          >
            {{ v }}
          </option>
        </select></label
      >
      <button class="secondary" @click="emit('weekly')">
        View this week's summary
      </button>
    </details>
    <details class="box training">
      <summary>Sample workouts</summary>
      <select v-model="pack" aria-label="Sample pack">
        <option v-for="(_, k) in packs" :value="k">
          {{ k.replaceAll("_", " ") }}
        </option>
      </select>
      <button class="secondary" @click="seed">Load sample workouts</button>
    </details>
  </template>
</template>
<style scoped>
.blast {
  position: fixed;
  inset: auto 0 18%;
  z-index: 18;
  pointer-events: none;
  display: grid;
  place-items: center;
  animation: stamp 0.85s both;
  color: var(--a);
  font: 800 28px var(--display);
}
.blast strong {
  background: var(--panel);
  padding: 10px 20px;
  border: 2px solid currentColor;
}
.blast img {
  width: min(55vw, 250px);
}
.record {
  inset: 0;
  background: #0008;
  align-content: center;
  animation-duration: 1.4s !important;
}
.iron-crush,
.blast-door {
  animation-name: crush;
}
.pink-supernova,
.anime-cheer {
  animation-name: bounce;
}
.screen-ignition,
.sonic-detonation {
  animation-name: ring;
}
.x-out strong {
  transform: rotate(-9deg);
}
.cyberpunk-meltdown strong {
  box-shadow: 5px 4px var(--a);
}
@keyframes stamp {
  0% {
    opacity: 0;
    transform: scale(0.6);
  }
  20%,
  68% {
    opacity: 1;
  }
  100% {
    opacity: 0;
    transform: translateY(-28px);
  }
}
@keyframes crush {
  0% {
    transform: scaleY(2);
    opacity: 0;
  }
  20% {
    transform: scaleY(0.9);
  }
  65% {
    opacity: 1;
  }
  100% {
    opacity: 0;
  }
}
@keyframes bounce {
  0% {
    transform: translateY(50px) scale(0.5);
  }
  35% {
    transform: scale(1.13);
  }
  75% {
    opacity: 1;
  }
  100% {
    opacity: 0;
  }
}
@keyframes ring {
  0% {
    transform: scale(0.5);
  }
  40% {
    opacity: 1;
  }
  100% {
    transform: scale(1.3);
    opacity: 0;
  }
}
@media (prefers-reduced-motion: reduce) {
  .blast {
    animation: none;
  }
}
</style>
