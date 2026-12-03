import { defineConfig } from "@playwright/test";

const baseURL = process.env.LOCKEMON_WEB_TEST_URL;

export default defineConfig({
  testDir: "tests",
  use: { baseURL: baseURL || "http://127.0.0.1:4321" },
  webServer: baseURL ? undefined : {
    command: "npm run preview -- --host 127.0.0.1 --port 4321",
    url: "http://127.0.0.1:4321",
    reuseExistingServer: false,
  },
});
