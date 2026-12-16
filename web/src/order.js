import { ref, computed, nextTick, onUnmounted } from "vue";

export function useExerciseOrder(workout, finished) {
  const drag = ref(null);
  const pitch = 62;
  let timer,
    frame,
    held,
    ignoreUntil = 0;
  const order = computed(() => {
    if (!drag.value) return [];
    const { from, to, rows } = drag.value;
    const list = rows.map((_, i) => i);
    list.splice(to, 0, list.splice(from, 1)[0]);
    return list;
  });
  function begin(event, index) {
    if (event.button !== 0 || held || workout.value.ex.length < 2) return;
    const node = event.currentTarget;
    const { clientX: x, clientY: y, pointerId } = event;
    held = { pointerId, x, y, node, index, rows: workout.value.ex.slice() };
    node.setPointerCapture(pointerId);
    timer = setTimeout(() => {
      if (!held) return;
      document.activeElement?.blur();
      const top = document
        .querySelector(".shell header")
        .getBoundingClientRect().bottom;
      const height = window.innerHeight - top;
      const rows = held.rows.map((row) => ({
        name: row.name,
        done: finished(row),
      }));
      drag.value = {
        from: index,
        to: index,
        rows,
        top,
        height,
        y: y - top,
        offset: y - top - (index + 0.5) * pitch,
      };
      navigator.vibrate?.(20);
      let last = performance.now();
      function animate(time) {
        const d = drag.value;
        if (!d) return;
        const edge = Math.min(pitch, d.height / 4);
        const delta = Math.min(50, time - last) * pitch * 0.008;
        last = time;
        if (Math.abs(d.y + d.top - held.y) > 5) {
          if (d.y < edge && d.offset < 0)
            d.offset = Math.min(
              0,
              d.offset + delta * Math.min(1, 1 - d.y / edge),
            );
          if (
            d.y > d.height - edge &&
            d.offset + d.rows.length * pitch > d.height
          )
            d.offset = Math.max(
              d.height - d.rows.length * pitch,
              d.offset - delta * Math.min(1, (d.y - d.height + edge) / edge),
            );
          target(d);
        }
        frame = requestAnimationFrame(animate);
      }
      frame = requestAnimationFrame(animate);
    }, 450);
  }
  function target(d) {
    d.to = Math.max(
      0,
      Math.min(d.rows.length - 1, Math.floor((d.y - d.offset) / pitch)),
    );
  }
  function move(event) {
    if (held?.pointerId !== event.pointerId) return;
    if (!drag.value) {
      if (Math.hypot(event.clientX - held.x, event.clientY - held.y) > 10)
        stop();
      return;
    }
    drag.value.y = event.clientY - drag.value.top;
    target(drag.value);
  }
  function stop(event, commit = false) {
    if (
      !held ||
      (event?.pointerId != null && held.pointerId !== event.pointerId)
    )
      return;
    clearTimeout(timer);
    cancelAnimationFrame(frame);
    const d = drag.value,
      original = held;
    if (d && commit && event) move(event);
    held = null;
    drag.value = null;
    if (!d) return;
    ignoreUntil = performance.now() + 400;
    const list = workout.value?.ex;
    if (
      !commit ||
      list?.length !== original.rows.length ||
      !original.rows.every((row, i) => row === list[i])
    )
      return;
    for (const x of list) if (finished(x)) x.expanded = false;
    if (d.from !== d.to) list.splice(d.to, 0, list.splice(d.from, 1)[0]);
    nextTick(() => {
      const item = document.getElementById("e" + d.to);
      if (item)
        window.scrollBy(0, item.getBoundingClientRect().top - d.top - 10);
    });
  }
  function key(e) {
    if (e.key === "Escape") stop();
  }
  window.addEventListener("blur", stop);
  window.addEventListener("resize", stop);
  window.addEventListener("keydown", key);
  onUnmounted(() => {
    stop();
    window.removeEventListener("blur", stop);
    window.removeEventListener("resize", stop);
    window.removeEventListener("keydown", key);
  });
  return {
    drag,
    order,
    pitch,
    begin,
    move,
    stop,
    ignoreClick: () => performance.now() < ignoreUntil,
  };
}
