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
