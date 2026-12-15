import { defineConfig } from "vite";
import { viteSingleFile } from "vite-plugin-singlefile";

const isTauriCli = Boolean(
  process.env.TAURI_ENV_PLATFORM || process.env.TAURI_DEV_HOST,
);

export default defineConfig({
  plugins: [viteSingleFile()],
  server: {
    port: isTauriCli ? 1420 : Number(process.env.PORT) || 3000,
    host: "0.0.0.0",
    strictPort: true,
    allowedHosts: true,
    hmr: process.env.DISABLE_HMR === "true" ? false : undefined,
  },
  clearScreen: false,
});
