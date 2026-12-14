import { defineConfig } from "vite";
import { viteSingleFile } from "vite-plugin-singlefile";
export default defineConfig({
  plugins: [viteSingleFile()],
  server: { port: 1420, strictPort: true },
  clearScreen: false,
});
