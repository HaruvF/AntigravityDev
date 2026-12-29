<script setup>
import { ref, computed, watch, onMounted } from "vue";
import { volume, fmtTime, units } from "./core";
import { colors } from "./palette";
const props = defineProps(["session", "unit", "theme", "logo"]);
const canvas = ref(null),
  page = ref(0),
  url = ref(""),
  full = ref(false);
const themes = {
  Cyberpunk: ["#080d18", "#111c2a", colors.Cyan, "#f0ffff", "#94b4cb"],
  "Pastel Pop": ["#ddc8fa", "#fff7ed", "#be296c", "#36213c", "#795479"],
  Forge: ["#10171b", "#222f37", "#ffb34e", "#fff6eb", "#bdc8cd"],
  "Abyssal Metal": ["#100c10", "#211719", "#ff6037", "#fff1df", "#c8aca3"],
};
const load = (n) => units(n, props.unit) + " " + props.unit;
const rows = computed(() =>
  props.session.ex.flatMap((x) => {
    const work = x.sets.filter((s) => s.done && !(s.t & 1));
    const best = work.filter((s) => s.t & 2);
    if (!best.length && work.length)
      best.push([...work].sort((a, b) => b.w - a.w || b.r - a.r)[0]);
    return work
      .filter((s) => best.includes(s) || s.pr?.length)
      .map((s) => ({
        title: x.name,
        detail: [
          best.includes(s) ? "Top set" : "",
          ...(s.pr || []).map((t) => t + " PR"),
        ]
          .filter(Boolean)
          .join("  ·  "),
        value: s.duration
          ? fmtTime(s.duration)
          : (s.w ? load(s.w) : "BW") + " × " + s.r,
        pr: !!s.pr?.length,
      }));
  }),
);
const pages = computed(() =>
  full.value ? Math.max(1, Math.ceil(rows.value.length / 7)) : 1,
);
let serial = 0;
async function draw() {
  const token = ++serial;
  url.value = "";
  const logo = new Image();
  logo.src = props.logo;
  await Promise.all([document.fonts.ready, logo.decode().catch(() => {})]);
  if (!canvas.value || token !== serial) return;
  const ctx = canvas.value.getContext("2d"),
    w = props.session;
  const [bg, panel, accent, ink, muted] =
    themes[props.theme] || themes.Cyberpunk;
  const pastel = props.theme === "Pastel Pop",
    forge = props.theme === "Forge",
    metal = props.theme === "Abyssal Metal";
  function panelAt(x, y, width, height, color, r = 0) {
    ctx.fillStyle = color;
    ctx.beginPath();
    ctx.roundRect(x, y, width, height, r);
    ctx.fill();
  }
  function text(t, x, y, size, width, color, end = false) {
    ctx.textAlign = end ? "right" : "left";
    ctx.fillStyle = color;
    ctx.font = "700 " + size + 'px "Barlow Condensed",sans-serif';
    let str = String(t);
    if (ctx.measureText(str).width > width) {
      const chars = Array.from(str.slice(0, 150));
      while (
        chars.length &&
        ctx.measureText(chars.join("") + "…").width > width
      )
        chars.pop();
      str = chars.join("") + "…";
    }
    ctx.fillText(str, x, y);
  }
  panelAt(0, 0, 1080, 1350, bg);
  panelAt(38, 38, 1004, 1274, panel, pastel ? 60 : 14);
  if (forge)
    for (let i = 48; i < 1299; i += 4) panelAt(50, i, 980, 1, "#ffffff08");
  if (pastel) panelAt(797, 75, 190, 190, bg, 48);
  if (metal)
    for (let i = 1; i < 140; i++)
      panelAt(
        65 + ((i * 271) % 940),
        60 + ((i * 127) % 1200),
        4,
        4,
        "#ff682449",
      );
  if (!metal && !pastel && !forge)
    for (let i = 0; i < 46; i++)
      panelAt(75 + i * 20, 69, 2, i % 5 === 0 ? 22 : 9, accent);
  if (logo.naturalWidth) ctx.drawImage(logo, 809, 88, 166, 166);
  text("RPE 11   /   SESSION REPORT", 84, 143, 32, 700, accent);
  text(w.name, 84, 214, 64, 690, ink);
  text(
    new Date(w.start).toLocaleDateString("en", {
      month: "short",
      day: "numeric",
      year: "numeric",
    }),
    84,
    264,
    32,
    680,
    muted,
  );
  panelAt(84, 295, 912, 4, accent);
  const sets = w.ex.flatMap((x) => x.sets.filter((s) => s.done && !(s.t & 1))),
    prs = sets.filter((s) => s.pr?.length).length;
  const elapsed = Math.max(
    0,
    Math.floor((w.end - w.start - (w.excludedMs || 0)) / 1000),
  );
  [
    ["VOLUME", load(volume(w))],
    ["ELAPSED", fmtTime(elapsed)],
    ["WORK SETS", sets.length],
  ].forEach(([label, value], i) => {
    const x = 84 + i * 313;
    text(label, x, 352, 28, 275, muted);
    text(value, x, 416, 53, 291, ink);
  });
  panelAt(78, 459, 924, 68, pastel ? "#f3dff9" : bg, pastel ? 30 : 6);
  text(
    prs
      ? prs +
          " PR SET" +
          (prs === 1 ? "" : "S") +
          "   /   " +
          rows.value.find((r) => r.pr)?.title
      : "TOP SETS",
    101,
    506,
    36,
    869,
    accent,
  );
  const list = full.value
    ? rows.value.slice(page.value * 7, page.value * 7 + 7)
    : [...rows.value].sort((a, b) => Number(b.pr) - Number(a.pr)).slice(0, 7);
  list.forEach((r, i) => {
    const y = 585 + i * 96;
    text(r.title, 84, y, 38, 572, ink);
    text(r.value, 996, y, 37, 319, ink, true);
    text(r.detail, 84, y + 35, 27, 904, r.pr ? accent : muted);
    panelAt(84, y + 51, 912, 1, muted);
  });
  text(
    full.value
      ? "SESSION   /   " + (page.value + 1) + " OF " + pages.value
      : "HIGHLIGHTS",
    84,
    1270,
    27,
    900,
    accent,
  );
  url.value = canvas.value.toDataURL("image/png");
}
onMounted(draw);
watch(
  () => [props.session, props.theme, props.unit, full.value, page.value],
  draw,
  { deep: true, flush: "post" },
);
async function share() {
  const file = new File([await (await fetch(url.value)).blob()], "RPE11.png", {
    type: "image/png",
  });
  try {
    if (navigator.canShare?.({ files: [file] })) {
      await navigator.share({ files: [file] });
      return;
    }
  } catch (e) {
    if (e.name === "AbortError") return;
  }
  const a = document.createElement("a");
  a.download = "RPE11.png";
  a.href = url.value;
  a.click();
}
</script>
<template>
  <section class="box stack">
    <canvas
      ref="canvas"
      width="1080"
      height="1350"
      style="width: 100%; max-width: 420px; margin: auto"
      aria-label="Workout image preview"
    />
    <div class="wrap">
      <button
        class="chip"
        @click="
          full = !full;
          page = 0;
        "
      >
        {{ full ? "Highlights" : "All pages" }}
      </button>
      <button class="chip" v-if="page" @click="page--">Previous</button>
      <button class="chip" v-if="page + 1 < pages" @click="page++">Next</button>
      <a
        v-if="url"
        class="chip"
        :href="url"
        :download="'RPE11-' + (page + 1) + '.png'"
        >Download PNG</a
      >
      <button class="chip" :disabled="!url" @click="share">Share PNG</button>
    </div>
  </section>
</template>
