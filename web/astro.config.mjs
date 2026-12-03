import { defineConfig } from "astro/config";

const proxy = { "/api": "http://127.0.0.1:8090" };

export default defineConfig({
  site: "https://lockemon.es",
  output: "static",
  devToolbar: { enabled: false },
  build: { inlineStylesheets: "always" },
  vite: { server: { proxy }, build: { assetsInlineLimit: 0 } },
});
