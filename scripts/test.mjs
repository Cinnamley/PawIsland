// Bundle extensionless TypeScript imports with the same esbuild used by Vite.
import { build } from "esbuild";
import { readdir, mkdtemp, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { spawnSync } from "node:child_process";

const dir = await mkdtemp(join(tmpdir(), "paw-tests-"));
try {
  const entries = (await readdir("src/utils")).filter(f => f.endsWith(".test.ts")).sort();
  if (!entries.length) throw new Error("No tests found");
  await build({
    entryPoints: entries.map(f => "src/utils/" + f),
    bundle: true, platform: "node", format: "esm", target: "node22",
    outdir: dir, outExtension: { ".js": ".mjs" },
  });
  const result = spawnSync(process.execPath, ["--test", ...entries.map(f => join(dir, f.replace(/\.ts$/, ".mjs")))], {stdio: "inherit"});
  process.exitCode = result.status ?? 1;
} finally {
  await rm(dir, {recursive: true, force: true});
}
