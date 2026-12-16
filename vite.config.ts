import { readFileSync } from "node:fs";
import { defineConfig } from "vite";
import { viteSingleFile } from "vite-plugin-singlefile";

const isTauriCli = Boolean(
  process.env.TAURI_ENV_PLATFORM || process.env.TAURI_DEV_HOST,
);

export default defineConfig(({ mode }) => ({
  define: {
    __PAW_SIGNED__: JSON.stringify(process.env.PAW_SIGNED === "1"),
    __PAW_DEMO__: JSON.stringify(
      mode === "production"
        ? ""
        : "data:audio/mpeg;base64," +
            readFileSync("demo/PaperMoon.mp3").toString("base64"),
    ),
  },
  // Surface and demo assets are imported explicitly. Skip legacy public audio.
  publicDir: false,
  plugins: [viteSingleFile()],
  server: {
    port: isTauriCli ? 1420 : Number(process.env.PORT) || 3000,
    host: "0.0.0.0",
    strictPort: true,
    allowedHosts: true,
    hmr: process.env.DISABLE_HMR === "true" ? false : undefined,
  },
  clearScreen: false,
}));
