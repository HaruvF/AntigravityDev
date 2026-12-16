import { defineConfig } from "vite";
import vue from "@vitejs/plugin-vue";
export default defineConfig({
  base: "./",
  plugins: [vue()],
  build: { target: "safari16", chunkSizeWarningLimit: 1200 },
});
