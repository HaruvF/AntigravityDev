const version="rpe11-a220a3648b10dd84",files=["./assets/barlow-condensed-latin-700-normal-Dmwat-ge.woff","./assets/barlow-condensed-latin-700-normal-v1xN8_Wq.woff2","./assets/barlow-condensed-latin-800-italic-B5BpsPSY.woff","./assets/barlow-condensed-latin-800-italic-Cnej2eWp.woff2","./assets/health.worker-FPebgdcf.js","./assets/index-BKAnG2Fm.js","./assets/index-CaxJuX7r.css","./assets/inter-latin-wght-normal-B-_oQOMI.woff2","./forms/arnold-dumbbell-press.gif","./forms/barbell-bench-press-medium-grip.gif","./forms/barbell-curl.gif","./forms/barbell-deadlift.gif","./forms/barbell-full-squat.gif","./forms/barbell-hip-thrust.gif","./forms/barbell-incline-bench-press-medium-grip.gif","./forms/barbell-shoulder-press.gif","./forms/barbell-squat.gif","./forms/bench-press-powerlifting.gif","./forms/bent-over-barbell-row.gif","./forms/bent-over-two-dumbbell-row-with-palms-in.gif","./forms/bent-over-two-dumbbell-row.gif","./forms/bodyweight-squat.gif","./forms/bulgarian-split-squat.gif","./forms/chin-up.gif","./forms/clean-deadlift.gif","./forms/close-grip-barbell-bench-press.gif","./forms/close-grip-front-lat-pulldown.gif","./forms/close-grip-standing-barbell-curl.gif","./forms/dumbbell-bench-press-with-neutral-grip.gif","./forms/dumbbell-bench-press.gif","./forms/dumbbell-bicep-curl.gif","./forms/dumbbell-shoulder-press.gif","./forms/dumbbell-squat.gif","./forms/front-barbell-squat.gif","./forms/front-squat-clean-grip-.gif","./forms/goblet-squat.gif","./forms/hammer-curls.gif","./forms/incline-dumbbell-press.gif","./forms/leg-extensions.gif","./forms/neutral-grip-lat-pulldown.gif","./forms/olympic-squat.gif","./forms/parallel-bar-dip.gif","./forms/pause-back-squat.gif","./forms/pause-deadlift.gif","./forms/pullups.gif","./forms/pushups.gif","./forms/romanian-deadlift.gif","./forms/seated-cable-rows.gif","./forms/seated-dumbbell-press.gif","./forms/seated-side-lateral-raise.gif","./forms/side-lateral-raise.gif","./forms/split-squat-with-dumbbells.gif","./forms/split-squats.gif","./forms/standing-barbell-calf-raise.gif","./forms/standing-calf-raises.gif","./forms/standing-dumbbell-calf-raise.gif","./forms/standing-dumbbell-press.gif","./forms/standing-military-press.gif","./forms/standing-palms-in-dumbbell-press.gif","./forms/stiff-legged-barbell-deadlift.gif","./forms/stiff-legged-dumbbell-deadlift.gif","./forms/sumo-deadlift.gif","./forms/tempo-back-squat.gif","./forms/triceps-pushdown-rope-attachment.gif","./forms/triceps-pushdown-v-bar-attachment.gif","./forms/triceps-pushdown.gif","./forms/underhand-cable-pulldowns.gif","./forms/v-bar-pulldown.gif","./forms/weighted-chest-dip.gif","./forms/weighted-chin-up.gif","./forms/weighted-pull-up.gif","./forms/weighted-pull-ups.gif","./forms/wide-grip-barbell-bench-press.gif","./forms/wide-grip-lat-pulldown.gif","./forms/wide-grip-standing-barbell-curl.gif","./icon.png","./index.html","./manifest.webmanifest"];
self.addEventListener("install", (event) =>
  event.waitUntil(
    (async () => {
      const cache = await caches.open(version);
      // Limit concurrent requests on cellular connections.
      for (let i = 0; i < files.length; i += 6)
        await cache.addAll(
          files
            .slice(i, i + 6)
            .map((path) => new Request(path, { cache: "reload" })),
        );
    })(),
  ),
);
self.addEventListener("activate", (event) =>
  event.waitUntil(
    (async () => {
      for (const key of await caches.keys())
        if (key.startsWith("rpe11-") && key !== version)
          await caches.delete(key);
      await clients.claim();
    })(),
  ),
);
self.addEventListener("fetch", (event) => {
  if (
    event.request.method !== "GET" ||
    !event.request.url.startsWith(self.registration.scope)
  )
    return;
  event.respondWith(
    caches
      .open(version)
      .then(
        async (cache) =>
          (await cache.match(
            event.request.mode === "navigate" ? "./index.html" : event.request,
            { ignoreVary: true },
          )) || fetch(event.request),
      ),
  );
});
self.addEventListener("notificationclick", (event) => {
  event.notification.close();
  event.waitUntil(
    clients
      .matchAll({ type: "window" })
      .then(
        (list) =>
          list
            .find((w) => w.url.startsWith(self.registration.scope))
            ?.focus() || clients.openWindow("./"),
      ),
  );
});
