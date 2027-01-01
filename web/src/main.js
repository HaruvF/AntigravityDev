import { createApp } from "vue";
import App from "./App.vue";
import { read } from "./storage";
import "./style.css";
import "@fontsource/barlow-condensed/latin-700.css";
import "@fontsource/barlow-condensed/latin-800-italic.css";
async function boot() {
  try {
    const saved = await read();
    createApp(App, { saved }).mount("#app");
    if ("serviceWorker" in navigator && import.meta.env.PROD)
      navigator.serviceWorker.register("./sw.js").catch(console.error);
  } catch (e) {
    document.getElementById("app").textContent =
      "Cannot open your log. Allow website storage and reload. " + e.message;
  }
}
boot();
import "./native.css";
import "./phase3.css";
import "./v3.css";
import "./training.css";
