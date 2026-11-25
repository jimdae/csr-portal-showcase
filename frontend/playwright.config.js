import { defineConfig } from "@playwright/test";
export default defineConfig({
  testDir: "./tests",
  workers: 1,
  reporter: "list",
  use: {
    baseURL: "http://127.0.0.1:15174",
    browserName: "chromium",
    headless: true,
    screenshot: "only-on-failure",
  },
  outputDir: "test-results",
});
