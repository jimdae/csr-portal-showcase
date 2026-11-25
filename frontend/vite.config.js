import { defineConfig } from "vite";
import vue from "@vitejs/plugin-vue";
export default defineConfig({
  plugins: [vue()],
  server: {
    port: 15174,
    strictPort: true,
    proxy: { "/api": "http://127.0.0.1:18081" },
  },
  preview: {
    port: 15174,
    strictPort: true,
    proxy: { "/api": "http://127.0.0.1:18081" },
  },
});
