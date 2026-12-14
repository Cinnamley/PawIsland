// Adapted from the supplied Mèo Cáo Mũ Cá Mập canvas rig.
import ASSETS from "./shark.json";
export function mount(canvas, options) {
  let stopped = false,
    frame = 0;
  function schedule() {
    if (!stopped) frame = requestAnimationFrame(loop);
  }
  const W = 1056,
    H = 966;
  const NECK_X = 530,
    NECK_Y = 695;
  const EYE_X = 532,
    EYE_Y = 525;

  const ctx = canvas.getContext("2d");

  // Offscreen canvas for strict iris-inside-sclera clipping
  const eyeBuf = document.createElement("canvas");
  eyeBuf.width = 160;
  eyeBuf.height = 146;
  const eyeCtx = eyeBuf.getContext("2d");

  const imgs = {};
  let loadedCount = 0;
  const keys = Object.keys(ASSETS);

  keys.forEach((k) => {
    const im = new Image();
    im.onload = () => {
      loadedCount++;
      if (loadedCount === keys.length) schedule();
    };
    im.src = ASSETS[k].src;
    imgs[k] = im;
  });

  function makeSpring(k, d) {
    return { x: 0, v: 0, k, d };
  }
  function stepSpring(s, target, dt) {
    const sub = 4,
      h = dt / sub;
    for (let i = 0; i < sub; i++) {
      const a = s.k * (target - s.x) - s.d * s.v;
      s.v += a * h;
      s.x += s.v * h;
    }
    return s.x;
  }
  function clamp(v, a, b) {
    return Math.max(a, Math.min(b, v));
  }
  function smoothstep(e0, e1, x) {
    const t = clamp((x - e0) / (e1 - e0), 0, 1);
    return t * t * (3 - 2 * t);
  }

  const sp = {
    gx: makeSpring(140, 14),
    gy: makeSpring(140, 14),
    hx: makeSpring(90, 11),
    hy: makeSpring(90, 11),
    hrot: makeSpring(85, 10),
    backHair: makeSpring(50, 6.5),
    frontHair: makeSpring(80, 8.5),
    strap: makeSpring(44, 4.8),
    hatLag: makeSpring(115, 10),
    earL: makeSpring(155, 10.5),
    earR: makeSpring(155, 10.5),
    squint: makeSpring(220, 14),
    blink: makeSpring(340, 22),
  };

  const state = {
    auto: true,
    squintToggle: false,
    pointerDown: false,
    mx: 0,
    my: 0,
    hasPointer: false,
    blinkTimer: 2.2,
    blinkPhase: 0,
    twitchL: 0,
    twitchR: 0,
    transparent: false,
  };

  const events = new AbortController();
  const opt = { signal: events.signal };
  window.addEventListener(
    "pointermove",
    (e) => {
      const r = canvas.getBoundingClientRect();
      state.mx = clamp(
        ((e.clientX - r.left - r.width / 2) / r.width) * 1.65,
        -1,
        1,
      );
      state.my = clamp(
        ((e.clientY - r.top - r.height / 2) / r.height) * 1.65,
        -1,
        1,
      );
      state.hasPointer = true;
    },
    opt,
  );
  const reset = () => {
    state.hasPointer = false;
    state.pointerDown = false;
  };
  document.documentElement.addEventListener("pointerleave", reset, opt);
  window.addEventListener("blur", reset, opt);
  window.addEventListener(
    "pointerup",
    () => {
      state.pointerDown = false;
    },
    opt,
  );
  window.addEventListener("pointercancel", reset, opt);
  let delayed = 0;
  function twitch() {
    state.twitchL = 1;
    clearTimeout(delayed);
    delayed = window.setTimeout(() => (state.twitchR = 1), 120);
  }
  canvas.addEventListener(
    "pointerdown",
    () => {
      state.pointerDown = true;
      twitch();
    },
    opt,
  );
  canvas.addEventListener("dblclick", twitch, opt);
  canvas.addEventListener(
    "contextmenu",
    (e) => {
      e.preventDefault();
      state.blinkPhase = 0.001;
      twitch();
    },
    opt,
  );
  let width = 0;
  function resize() {
    const w = options.current.open ? 480 : 160;
    if (width === w) return;
    width = w;
    canvas.width = eyeBuf.width = w;
    canvas.height = eyeBuf.height = Math.round((w * H) / W);
    for (const c of [ctx, eyeCtx]) {
      c.setTransform(w / W, 0, 0, canvas.height / H, 0, 0);
      c.imageSmoothingEnabled = true;
      c.imageSmoothingQuality = "medium";
    }
  }
  function drawPart(
    c,
    name,
    tx = 0,
    ty = 0,
    rotDeg = 0,
    sx = 1,
    sy = 1,
    px = NECK_X,
    py = NECK_Y,
    alpha = 1,
  ) {
    const meta = ASSETS[name];
    const im = imgs[name];
    if (!meta || !im || alpha <= 0.005) return;
    c.save();
    c.globalAlpha *= alpha;
    c.translate(px + tx, py + ty);
    if (rotDeg) c.rotate((rotDeg * Math.PI) / 180);
    if (sx !== 1 || sy !== 1) c.scale(sx, sy);
    c.translate(-px, -py);
    c.drawImage(im, meta.x, meta.y, meta.w, meta.h);
    c.restore();
  }

  // Multi-strip mesh sway for soft hair / hat strap without rigid rotation
  function drawHairStrips(
    c,
    name,
    swayX,
    waveAmp,
    wavePhase,
    strips,
    tx,
    ty,
    rotDeg,
    px,
    py,
  ) {
    const meta = ASSETS[name];
    const im = imgs[name];
    if (!meta || !im) return;
    c.save();
    c.translate(px + tx, py + ty);
    c.rotate((rotDeg * Math.PI) / 180);
    c.translate(-px, -py);

    const sh = im.height / strips;
    const dh = meta.h / strips;
    for (let i = 0; i < strips; i++) {
      const t = i / (strips - 1);
      const dx = swayX * (t * t) + Math.sin(t * 3.8 + wavePhase) * waveAmp * t;
      c.drawImage(
        im,
        0,
        i * sh,
        im.width,
        sh + 1.5,
        meta.x + dx,
        meta.y + i * dh,
        meta.w,
        dh + 1.5,
      );
    }
    c.restore();
  }

  let lastT = performance.now();
  let elapsed = 0;

  function loop(now) {
    if (stopped) return;
    const { speed, happy, open } = options.current;
    if (now - lastT < (open || happy || state.hasPointer ? 15 : 32)) {
      schedule();
      return;
    }
    resize();
    state.squintToggle = happy;
    const dt = Math.min(0.065, ((now - lastT) * speed) / 1000);
    lastT = now;
    elapsed += dt;

    const breath = Math.sin(elapsed * 2.1);

    // Periodic natural blink
    if (state.blinkPhase > 0) {
      state.blinkPhase += dt * 5.2;
      if (state.blinkPhase >= 1) state.blinkPhase = 0;
    } else {
      state.blinkTimer -= dt;
      if (state.blinkTimer <= 0) {
        state.blinkPhase = 0.001;
        state.blinkTimer = 2.6 + Math.random() * 2.4;
      }
    }
    const blinkRaw =
      state.blinkPhase > 0 ? Math.sin(state.blinkPhase * Math.PI) : 0;

    // Auto emote cycle if auto mode is on
    const cycle = elapsed % 6.0;
    const autoSquint = state.auto && cycle > 3.0 && cycle < 4.5 ? 1 : 0;
    const wantSquint =
      state.pointerDown || state.squintToggle || autoSquint ? 1 : 0;

    // Decay manual ear twitches
    state.twitchL = Math.max(0, state.twitchL - dt * 3.5);
    state.twitchR = Math.max(0, state.twitchR - dt * 3.5);

    // Target gaze & head pose
    let tgtGx = 0,
      tgtGy = 0,
      tgtHx = 0,
      tgtHy = 0,
      tgtHrot = 0;
    if (state.hasPointer) {
      tgtGx = state.mx * 15;
      tgtGy = state.my * 9;
      tgtHx = state.mx * 12;
      tgtHy = state.my * 7 - 4.5 * breath;
      tgtHrot = state.mx * 4.5;
    }
    if (state.auto) {
      const u = (elapsed / 6.0) * Math.PI * 2;
      tgtHx += Math.sin(u) * 6.5;
      tgtHy += -4.5 * breath;
      tgtHrot += Math.sin(u) * 2.6 + Math.sin(u * 2) * 1.0;
      if (!state.hasPointer) {
        tgtGx = Math.sin(u) * 12;
        tgtGy = Math.cos(u * 1.5) * 4;
      }
    }
    if (wantSquint) {
      tgtHy += 8 - 5 * Math.abs(Math.sin(elapsed * 6.5));
      tgtHrot += Math.sin(elapsed * 6.5) * 3.6;
    }

    const gx = stepSpring(sp.gx, tgtGx, dt);
    const gy = stepSpring(sp.gy, tgtGy, dt);
    const hx = stepSpring(sp.hx, tgtHx, dt);
    const hy = stepSpring(sp.hy, tgtHy, dt);
    const hrot = stepSpring(sp.hrot, tgtHrot, dt);
    const sq = stepSpring(sp.squint, wantSquint, dt);
    const bl = stepSpring(sp.blink, blinkRaw, dt);

    const bhSway = stepSpring(sp.backHair, -hx * 1.5 - hrot * 2.4, dt);
    const fhSway = stepSpring(sp.frontHair, -hx * 1.0 - hrot * 1.8, dt);
    const strapSway = stepSpring(sp.strap, -hx * 2.0 - hrot * 4.2, dt);
    const hatLagY = stepSpring(sp.hatLag, hy, dt);

    const earLTarget =
      -2 * breath - 14 * wantSquint - 14 * Math.sin(state.twitchL * Math.PI);
    const earRTarget =
      2 * breath + 14 * wantSquint + 14 * Math.sin(state.twitchR * Math.PI);
    const earL = stepSpring(sp.earL, earLTarget, dt);
    const earR = stepSpring(sp.earR, earRTarget, dt);

    ctx.clearRect(0, 0, W, H);

    // 2.5D parallax shifts
    const pxBack = hx * 0.65;
    const pxFace = hx * 1.0;
    const pxFeat = hx * 1.28;
    const pxHair = hx * 1.4;
    const pxHat = hx * 1.48;

    // 1. Back hair (soft multi-strip sway)
    drawHairStrips(
      ctx,
      "back_hair",
      bhSway,
      4.5,
      elapsed * 2.2,
      22,
      pxBack,
      hy * 0.85,
      hrot * 0.85,
      NECK_X,
      NECK_Y,
    );

    // 2. Body
    drawPart(
      ctx,
      "body",
      hx * 0.12,
      -2 * breath,
      hrot * 0.12,
      1 + 0.012 * breath,
      1 + 0.018 * breath,
      530,
      960,
    );

    // 3. Paws
    const pawBounceL =
      -3 * breath - clamp(sq, 0, 1) * 14 * Math.max(0, Math.sin(elapsed * 7.5));
    const pawBounceR =
      -3 * breath -
      clamp(sq, 0, 1) * 14 * Math.max(0, -Math.sin(elapsed * 7.5));
    drawPart(
      ctx,
      "paw_left",
      -2 * breath,
      pawBounceL,
      -1.6 * clamp(sq, 0, 1) * Math.sin(elapsed * 7.5),
      1,
      1,
      370,
      950,
    );
    drawPart(
      ctx,
      "paw_right",
      2 * breath,
      pawBounceR,
      1.6 * clamp(sq, 0, 1) * Math.sin(elapsed * 7.5),
      1,
      1,
      685,
      950,
    );

    // 4. Ears (pivoted deep behind face_base)
    ctx.save();
    ctx.translate(NECK_X + pxFace * 0.88, NECK_Y + hy * 0.95);
    ctx.rotate((hrot * 0.95 * Math.PI) / 180);
    ctx.translate(-NECK_X, -NECK_Y);
    drawPart(ctx, "ear_left", 0, 0, earL, 1, 1, 355, 460);
    drawPart(ctx, "ear_right", 0, 0, earR, 1, 1, 665, 460);
    ctx.restore();

    // 5. Face base (anchored at neck pivot)
    drawPart(ctx, "face_base", pxFace, hy, hrot, 1, 1, NECK_X, NECK_Y);

    // 6. Mouth
    const mSx = 1 + 0.08 * Math.max(0, sq);
    const mSy = 1 + 0.14 * Math.max(0, sq) + 0.03 * breath;
    ctx.save();
    ctx.translate(NECK_X + pxFeat, NECK_Y + hy + 1.5 * sq);
    ctx.rotate((hrot * Math.PI) / 180);
    ctx.translate(-NECK_X, -NECK_Y);
    drawPart(ctx, "mouth", 0, 0, 0, mSx, mSy, 538, 606);
    ctx.restore();

    // 7. Eyes (open with strict sclera clipping vs > < squint)
    const sqClamped = clamp(sq, 0, 1);
    ctx.save();
    ctx.translate(NECK_X + pxFeat, NECK_Y + hy);
    ctx.rotate((hrot * Math.PI) / 180);
    ctx.translate(-NECK_X, -NECK_Y);

    if (sqClamped < 0.52) {
      const eyeOpen = Math.max(
        0.08,
        1 - clamp(bl, 0, 1) * 0.92 - sqClamped * 1.4,
      );
      const irisAlpha = smoothstep(0.14, 0.3, eyeOpen);

      // Clip iris strictly inside sclera on offscreen buffer
      eyeCtx.clearRect(0, 0, W, H);
      eyeCtx.globalCompositeOperation = "source-over";
      drawPart(eyeCtx, "sclera", 0, 0, 0, 1, eyeOpen, EYE_X, EYE_Y + 14);
      if (irisAlpha > 0.01) {
        eyeCtx.globalCompositeOperation = "source-atop";
        drawPart(
          eyeCtx,
          "iris",
          gx,
          gy,
          0,
          1,
          Math.min(1, eyeOpen * 1.15),
          EYE_X,
          EYE_Y + 14,
          irisAlpha,
        );
      }
      eyeCtx.globalCompositeOperation = "source-over";
      ctx.drawImage(eyeBuf, 0, 0, W, H);

      // Eyelashes on top
      drawPart(ctx, "eyelashes", 0, 0, 0, 1, eyeOpen, EYE_X, EYE_Y + 14);
    } else {
      const sqScale = 0.92 + 0.11 * sq;
      drawPart(ctx, "squint_eyes", 0, 2, 0, sqScale, sqScale, EYE_X, EYE_Y);
    }

    // 8. Eyebrows
    drawPart(
      ctx,
      "eyebrows",
      0,
      7 * sqClamped + gy * 0.45,
      0,
      1,
      1,
      EYE_X,
      EYE_Y,
    );
    ctx.restore();

    // 9. Front hair
    drawHairStrips(
      ctx,
      "front_hair",
      fhSway,
      3.0,
      elapsed * 2.2 + 0.6,
      18,
      pxHair,
      hy,
      hrot * 1.03,
      NECK_X,
      NECK_Y,
    );

    // 10. Shark hat with subtle strap sway
    drawHairStrips(
      ctx,
      "hat",
      strapSway * 0.65,
      2.0,
      elapsed * 2.2 + 1.2,
      20,
      pxHat,
      hatLagY,
      hrot * 1.06,
      NECK_X,
      NECK_Y,
    );

    schedule();
  }

  return () => {
    stopped = true;
    cancelAnimationFrame(frame);
    events.abort();
    clearTimeout(delayed);
  };
}
