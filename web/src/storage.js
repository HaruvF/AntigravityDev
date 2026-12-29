const db = new Promise((resolve, reject) => {
  const req = indexedDB.open("rpe11-training", 1);
  req.onupgradeneeded = () => req.result.createObjectStore("log");
  req.onsuccess = () => resolve(req.result);
  req.onerror = () => reject(req.error);
});
let revision = 0;
export async function read() {
  const store = (await db).transaction("log").objectStore("log");
  return new Promise((resolve, reject) => {
    const hot = store.get("working");
    const req = store.get("current");
    req.onsuccess = () => {
      revision = hot.result?.revision ?? req.result?.revision ?? 0;
      resolve(
        hot.result
          ? { ...hot.result.data, history: req.result?.data.history || [] }
          : req.result?.data,
      );
    };
    req.onerror = () => reject(req.error);
  });
}
export async function save(data) {
  const conn = await db;
  return new Promise((resolve, reject) => {
    const tx = conn.transaction("log", "readwrite"),
      store = tx.objectStore("log");
    const last = store.get("working");
    last.onsuccess = () => {
      if (last.result && last.result.revision !== revision) {
        tx.abort();
        return;
      }
      if (data.history) {
        store.put(
          { revision: revision + 1, data: { history: data.history } },
          "current",
        );
        delete data.history;
      }
      store.put({ revision: revision + 1, data }, "working");
    };
    tx.oncomplete = () => {
      revision++;
      resolve();
    };
    tx.onabort = () =>
      reject(
        tx.error ||
          Error("Another window changed the log. Reload before editing."),
      );
  });
}

export async function localBackup(statusOnly = false) {
  const conn = await db;
  return new Promise((resolve, reject) => {
    const store = conn.transaction("log").objectStore("log");
    const r = statusOnly ? store.getKey("verified") : store.get("verified");
    r.onsuccess = () => resolve(r.result);
    r.onerror = () => reject(r.error);
  });
}
export async function verifyBackup(raw, restore) {
  const data = restore(JSON.parse(raw));
  if (data.photo) {
    const img = new Image();
    img.src = data.photo;
    await img.decode();
  }
  const conn = await db;
  return new Promise((resolve, reject) => {
    const tx = conn.transaction("log", "readwrite"),
      store = tx.objectStore("log");
    store.put(raw, "stage");
    const check = store.get("stage");
    check.onsuccess = () => {
      if (check.result !== raw) {
        tx.abort();
        return;
      }
      store.put(check.result, "verified");
      store.delete("stage");
    };
    tx.oncomplete = () => resolve(new Date().toLocaleString());
    tx.onabort = () => reject(tx.error);
  });
}
