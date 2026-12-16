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
    const req = store.get("current");
    req.onsuccess = () => {
      revision = req.result?.revision || 0;
      resolve(req.result?.data);
    };
    req.onerror = () => reject(req.error);
  });
}
export async function save(data) {
  const conn = await db;
  return new Promise((resolve, reject) => {
    const tx = conn.transaction("log", "readwrite"),
      store = tx.objectStore("log");
    const last = store.get("current");
    last.onsuccess = () => {
      if ((last.result?.revision || 0) !== revision) {
        tx.abort();
        return;
      }
      store.put({ revision: revision + 1, data }, "current");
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
