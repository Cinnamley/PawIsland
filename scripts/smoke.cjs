// Exercise the built HTML in Edge. The second page supplies a deterministic
// IPC contract for the desktop UI. It never connects to real media sessions.
const { chromium } = require("playwright-core");
const { mkdirSync } = require("node:fs");
const { resolve } = require("node:path");
const { pathToFileURL } = require("node:url");
const assert = require("node:assert/strict");

let previewLayout;
async function run(browser, desktop, windowed = false, islandMode = false) {
  const page = await browser.newPage({viewport: desktop ? {width:windowed ? 500 : 536,height:414} : {width:920,height:600}});
  const errors = [], requests = [];
  page.setDefaultTimeout(6000);
  page.on("pageerror", err => errors.push(err.message));
  await page.route("https://**/*", route => {
    requests.push(route.request().url());
    if (!route.request().url().startsWith("https://lrclib.net/api/search?")) return route.abort();
    return route.fulfill({ json: ["One","Two"].map((artistName, i) => ({
      trackName:"ALL THE TIME", artistName, duration:162, id:10+i, syncedLyrics:"[00:00.00]Test " + artistName + "\n[00:10.50]Line 2"
    })) });
  });
  if (desktop) await page.addInitScript(mode => {
    if (mode === "overlay") window.__PAW_OVERLAY__ = true;
    if (mode === "island") window.__PAW_ISLAND__ = true;
    window.isTauri = true;
    window.calls = [];
    window.session = 41;
    const start = Date.now;
    window.advance = 0;
    Date.now = () => start() + window.advance;
    let id = 0;
    window.__TAURI_INTERNALS__ = {
      metadata:{currentWindow:{label:"main"},currentWebview:{label:"main",windowLabel:"main"}},
      transformCallback: () => ++id, unregisterCallback: () => {},
      invoke: async (cmd, args) => {
        window.calls.push([cmd,args]);
        if (cmd === "spectrum") return Array(24).fill(0.35);
        if (cmd === "monitors") return [{index:0,name:"Display",primary:true}];
        if (cmd === "snapshot") return {title:"ALL THE TIME", artist:"Release - Topic",
          cpu:20,ram:42, position:3,duration:162,playing:true,seekable:true,
          session:window.session,source:"Player",players:["Player","Video"],cover:0};
        if (cmd === "shelf_list") return {paths:[],revision:0};
        if (cmd === "get_autostart") return false;
        if (cmd === "plugin:event|listen") return ++id;
        return true;
      },
    };
  }, islandMode ? "island" : windowed ? "windowed" : "overlay");
  const pause = (ms=550) => page.waitForTimeout(ms);
  const label = name => page.getByLabel(name,{exact:true});
  const click = async name => { await label(name).click(); await pause(); };
  const tab = async name => { await page.getByRole("tab",{name,exact:true}).click(); await pause(250); };
  const shot = async name => {
    await pause(200);
    const clip = await page.getByTestId("island").boundingBox();
    const clear = await page.locator("header").evaluate(header => {
      const wave = header.querySelector(".wave-canvas").getBoundingClientRect();
      const next = header.querySelector(".toggle").nextElementSibling.getBoundingClientRect();
      return wave.right <= next.left + 0.5;
    });
    assert.ok(clear, "Spectrum overlaps the toolbar in " + name);
    const flared = await page.getByTestId("island").evaluate(el => {
      const expected = !el.closest(".native") || el.dataset.docked === "true";
      const surface = el.querySelector(".island-surface");
      const style = getComputedStyle(surface);
      if ((style.maskImage !== "none") !== expected) throw Error("Incorrect corner mask");
      if (expected && surface.offsetWidth !== el.offsetWidth + 34) throw Error("Missing corner space");
      if (!expected && style.clipPath === "none") throw Error("Missing floating corner clip");
      for (const side of ["::before","::after"]) {
        if (getComputedStyle(el,side).content !== "none") throw Error("Separate corner layer");
      }
      if (getComputedStyle(el.querySelector(".panel")).backgroundColor !== "rgba(0, 0, 0, 0)")
        throw Error("Duplicate panel background");
      return expected;
    });
    if (flared) {
      clip.x -= 17;
      clip.width += 34;
      assert.ok(clip.x >= 0 && clip.x + clip.width <= page.viewportSize().width);
    }
    await page.screenshot({path:"screens/"+name+".png", clip});
  };
  const library = "Bản thu và LRC đã lưu";
  try {
    await page.goto(pathToFileURL(resolve(desktop ? "dist/index.html" : "demo-build/index.html")).href);
    await pause(900);
    if (islandMode) {
      assert.deepEqual(await page.evaluate(() => window.calls), []);
      await page.screenshot({path:"screens/launch-pill.png",clip:{x:91,y:64,width:354,height:46}});
      await click("Kết nối trình phát Windows");
      await shot("island-mini");
      await click("Mở rộng");
      await shot("island-open");
      await click("Mở Hồ Sao");
      assert.equal(await page.getByTestId("lake-star").count(), 7);
      await page.getByTestId("lake-star").nth(2).click();
      await pause(250);
      assert.ok(await page.evaluate(() => window.calls.some(([cmd,a]) =>
        cmd === "seek" && a.id === 41 && Math.abs(a.seconds - 324/7) < .01)));
      await click("Đóng Hồ Sao");
      const panel = page.getByTestId("island");
      assert.equal(await panel.getAttribute("data-view"), "lyrics");
      await page.evaluate(() => { window.calls.length = 0; });
      await click("Gập xuống");
      await click("Mở rộng");
      const layouts = await page.evaluate(() => window.calls.filter(([cmd]) => cmd === "set_layout"));
      assert.ok(layouts.length > 0 && layouts.length <= 4, JSON.stringify(layouts));
      for (let i = 0; i < 6; i++) {
        await page.locator("header .toggle").evaluate(el => el.click());
        await pause(70);
      }
      await pause(650);
      assert.equal(await panel.getAttribute("data-view"), "lyrics");
      assert.equal(await page.locator(".view-shell").count(), 1);
      const box = await panel.boundingBox();
      assert.equal(Math.round(box.height), 332);
      const calls = await page.evaluate(() => window.calls);
      assert.equal(calls.filter(([cmd]) => cmd === "set_layout").at(-1)[1].height, 332);
      assert.ok(!calls.some(([cmd]) => ["spectrum","pin_island","set_hide_fullscreen"].includes(cmd)));
      assert.deepEqual(errors, []);
      console.log("PASS Frameless startup and rapid reversal, layout calls per cycle:", layouts.length);
      return;
    }
    if (windowed) {
      assert.deepEqual(await page.evaluate(() => window.calls), []);
      assert.deepEqual(requests, []);
      await page.screenshot({path:"screens/window-start.png"});
      await page.getByRole("button", {name:"Kết nối trình phát Windows"}).click();
      await pause(1100);
      await shot("window-connected");
      await click("Mở tuỳ chỉnh");
      await tab("Hệ thống");
      assert.equal(await label("Vị trí ngang").count(), 0);
      const cmds = await page.evaluate(() => window.calls.map(([cmd]) => cmd));
      assert.equal(cmds.filter(cmd => cmd === "connect_media").length, 1);
      assert.ok(cmds.includes("snapshot"));
      for (const cmd of ["spectrum","set_layout","set_monitor","monitors","set_hide_fullscreen"]) {
        assert.ok(!cmds.includes(cmd), "Unexpected windowed invocation " + cmd);
      }
      assert.deepEqual(errors, []);
      console.log("PASS Windowed startup and explicit media connection");
      return;
    }
    const island = page.getByTestId("island");
    assert.equal(await island.getAttribute("data-view"), "lyrics");
    const layout = await island.evaluate(el => {
      const panel = el.getBoundingClientRect();
      return [el, ...el.querySelectorAll(".hub-head, header, header button, article")].map(node => {
        const r = node.getBoundingClientRect();
        return [r.x - panel.x, r.y - panel.y, r.width, r.height].map(Math.round);
      });
    });
    if (desktop) assert.deepEqual(layout, previewLayout);
    else previewLayout = layout;
    if (!desktop) {
      await shot("lyrics");
      await click("Mở Hồ Sao");
      await shot("star-lake");
      const stars = page.getByTestId("lake-star");
      assert.equal(await stars.count(), 7);
      await stars.nth(3).hover();
      await pause(100);
      assert.equal(await page.locator(".lake-caption strong").innerText(), "Chạm khẽ vào bàn tay");
      await stars.nth(3).click();
      await pause(350);
      assert.match(await page.locator(".lake time").innerText(), /0:11/);
      await page.locator(".pet").click();
      await pause(430);
      assert.equal(await page.locator(".lake-rain i").count(), 9);
      await shot("meteor");
      await click("Chòm sao sau");
      assert.equal(await stars.count(), 3);
      await click("Đóng Hồ Sao");
      await page.locator('input[accept=".lrc"]').setInputFiles({
        name:"test.lrc",mimeType:"text/plain",buffer:Buffer.from("[00:00.00]Test intro\n[00:05.00]Verse test 2\n[00:22.56]Last test"),
      });
      await page.getByText("Đã lưu lời vào thư viện").first().waitFor();
      await page.reload();
      await click(library);
      await shot("library");
      assert.equal(await page.locator(".lib-file").count(),1);
      await click("Đóng thư viện");
      await click("Tìm trong lời bài hát");
      await shot("verse");
      await click("Căn lời Verse test 2");
      assert.equal(await page.evaluate(() => JSON.parse(localStorage.getItem("paw.timing"))[0][1]),5000);
      await click("Mở tuỳ chỉnh");
      await shot("settings");
      const skins = page.getByRole("group",{name:"Skin nhân vật"});
      const pet = page.getByTestId("pet-canvas");
      for (const [name,id] of [["Bông","layered"],["Cá mập","shark"]]) {
        await skins.getByRole("button",{name,exact:true}).click();
        await pause();
        assert.equal(await pet.getAttribute("data-skin"),id);
        assert.equal(await page.evaluate(() => JSON.parse(localStorage.getItem("pawIsland")).skin),id);
        await shot("skin-"+id);
      }
      await tab("Nhạc");
      await label("Tìm lời trên LRCLIB").uncheck();
      await page.locator('input[accept="audio/*"]').setInputFiles(resolve("demo/PaperMoon.mp3"));
      await pause(800);
      await page.locator("footer").getByText("Bài mẫu").click();
      await pause();
      await click("Mở lời bài hát");
      await click(library);
      await page.locator('[aria-label^="Gỡ lời"]').click();
      assert.equal(await page.locator(".lib-file").count(),1);
      await page.locator(".lib-delete").click();
      await page.locator(".lib-file").waitFor({ state:"detached" });
      await click("Đóng thư viện");
      assert.deepEqual(requests,[]);
      assert.deepEqual(await page.evaluate(() => JSON.parse(localStorage.getItem("paw.timing"))),[]);
      await click("Mở tuỳ chỉnh");
      await label("Trong suốt").press("End");
      await shot("clear");
      assert.equal(await label("Trong suốt").inputValue(),"100");
      await page.getByRole("button",{name:"Mặc định",exact:true}).click();
      await click("Đóng tuỳ chỉnh");
      await shot("player");
    } else {
      await shot("desktop-lyrics");
      await click("Gập xuống");
      await shot("mini");
      await click("Mở rộng");
      await click("Mở tuỳ chỉnh");
      await tab("Nhạc");
      await shot("music");
      await label("Trình phát ưu tiên").selectOption("Video");
      await tab("Hệ thống");
      await label("Vị trí ngang").press("Home");
      await label("Cách đỉnh").press("End");
      await shot("desktop");
      await click("Đóng tuỳ chỉnh");
      await click("Bài tiếp");
      await page.getByTitle("Mở Hub",{exact:true}).click();
      await pause();
      await shot("hub");
      await page.getByText("15 phút",{exact:true}).click();
      await pause();
      await page.evaluate(() => { window.session = 42; });
      await pause(850);
      await page.evaluate(() => { window.advance = 910000; });
      await page.waitForFunction(() => window.calls.some(([cmd,arg]) => cmd === "control_player" && arg.action === "pause"));
      const calls = await page.evaluate(() => window.calls);
      assert.ok(calls.some(([cmd,arg]) => cmd === "prefer_player" && arg.source === "Video"));
      assert.ok(calls.some(([cmd,arg]) => cmd === "set_monitor" && arg.horizontal === 0 && arg.gap === 160));
      assert.deepEqual(calls.filter(([cmd]) => cmd === "control_player").map(([,arg]) => arg),[{id:41,action:"next"},{id:41,action:"pause"}]);
      await click("Mở lời bài hát");
      await click(library);
      await shot("choices");
      assert.equal(await page.locator(".lib-song").count(),2);
      await page.locator(".lib-song").last().click();
      await pause();
      await click(library);
      assert.equal(await page.locator('.lib-song[aria-pressed=true]').count(),1);
      await label("Dùng tên gốc").waitFor();
      await click("Đóng thư viện");
      await click("Mở Hoạt động AI");
      await shot("activity");
      assert.doesNotMatch(await page.locator("body").innerText(),/Mô phỏng/);
      assert.equal(await page.getByTestId("ai-status-codex").innerText(),"Chưa kết nối");
      await page.evaluate(() => window.dispatchEvent(new CustomEvent("paw:ai-activity",{
        detail:{sourceId:"codex",status:"coding",projectName:"Local test project"}
      })));
      await pause(250);
      assert.notEqual(await page.getByTestId("ai-status-codex").innerText(),"Chưa kết nối");
      assert.equal(await page.getByTestId("ai-project-codex").count(),0);
    }
    assert.deepEqual(errors,[]);
    console.log("PASS",desktop ? "Windows interface with fixture IPC" : "Preview, local files and offline mode");
  } catch (err) {
    await page.screenshot({path:"screens/failure-"+(desktop?"desktop":"preview")+".png"});
    console.error((await page.locator("body").innerText()).slice(0,360),errors);
    throw err;
  } finally { await page.close(); }
}

(async () => {
  mkdirSync("screens",{recursive:true});
  const browser = await chromium.launch({channel:"msedge"});
  try {
    for (const mode of ["preview", "island", "windowed", "overlay"]) {
      try { await run(browser,mode !== "preview",mode === "windowed",mode === "island"); }
      catch (e) { console.error(e); process.exitCode = 1; }
    }
  } finally { await browser.close(); }
})();
