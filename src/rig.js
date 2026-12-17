// Upgraded Live2D-grade 2.5D canvas rig for Mèo Cáo Mũ Cá Mập.
import shark from "./shark.json";
import layered from "./layered.json";
import {
  clamp,
  smoothstep,
  createSpring,
  stepSpring,
  createPendulumChain,
  stepPendulumChain,
  sampleStripOffset,
} from "./utils/rigPhysics";
import { computePetEarReaction } from "./utils/aiActivity";

export function mount(canvas, options) {
  const ASSETS = options.current.skin === "layered" ? layered : shark;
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

  // Offscreen canvas for strict iris-inside-sclera clipping + Live2D catchlights
  const eyeBuf = document.createElement("canvas");
  eyeBuf.width = 192;
  eyeBuf.height = 176;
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

  // Primary & secondary springs (eyes lead head; ears have slight natural asymmetry)
  const sp = {
    gx: createSpring(185, 16),
    gy: createSpring(185, 16),
    catchX: createSpring(72, 7.5),
    catchY: createSpring(72, 7.5),
    hx: createSpring(84, 10.5),
    hy: createSpring(88, 10.8),
    hrot: createSpring(80, 9.6),
    hatLag: createSpring(112, 9.4),
    earL: createSpring(162, 10.2),
    earR: createSpring(146, 9.6),
    squint: createSpring(235, 15),
    blink: createSpring(360, 23),
    droop: createSpring(56, 9.5),
    petSquish: createSpring(145, 12),
    petLean: createSpring(95, 10),
    blush: createSpring(42, 8.5),
  };

  // 2-bone damped pendulum chains for organic S-curve hair & shark-strap motion
  const chains = {
    backHair: createPendulumChain(52, 6.6, 32, 4.9),
    frontHair: createPendulumChain(82, 8.2, 48, 6.0),
    strap: createPendulumChain(46, 4.8, 28, 3.8),
  };

  const state = {
    squintToggle: false,
    pointerDown: false,
    mx: 0,
    my: 0,
    lastMx: 0,
    strokeEnergy: 0,
    hasPointer: false,
    lastPointerAt: 0,
    blinkTimer: 2.4,
    blinkPhase: 0,
    saccadeTimer: 2.2,
    saccadeX: 0,
    saccadeY: 0,
    idleEarTimer: 5.5,
    twitchL: 0,
    twitchR: 0,
    lastCelebrate: 0,
    lastHappy: false,
    sleepZTimer: 2.8,
    lastAiStatus: null,
  };

  // Respect OS / browser reduced-motion preference live
  const reducedMotionQuery =
    typeof window !== "undefined" && typeof window.matchMedia === "function"
      ? window.matchMedia("(prefers-reduced-motion: reduce)")
      : null;
  let reducedMotion = reducedMotionQuery ? reducedMotionQuery.matches : false;
  const onReducedMotionChange = (e) => {
    reducedMotion = e.matches;
  };
  reducedMotionQuery?.addEventListener?.("change", onReducedMotionChange);

  // Lightweight canvas particles (soft pastel hearts/sparks on pet/celebrate; quiet z on sleepy)
  const particles = [];

  function spawnMote(kind, accent) {
    if (particles.length >= 10) particles.shift();
    if (kind === "sleep") {
      particles.push({
        kind: "sleep",
        x: 690 + (Math.random() - 0.5) * 45,
        y: 350 + (Math.random() - 0.5) * 24,
        vx: 14 + Math.random() * 14,
        vy: -36 - Math.random() * 16,
        life: 0,
        maxLife: 2.1,
        size: 32 + Math.random() * 14,
        rot: (Math.random() - 0.5) * 0.2,
        color: accent || "#b7c8ff",
      });
      return;
    }
    const isHeart = kind === "heart";
    particles.push({
      kind,
      x: NECK_X + (Math.random() - 0.5) * 290,
      y: 250 + (Math.random() - 0.5) * 90,
      vx: (Math.random() - 0.5) * 44,
      vy: -65 - Math.random() * 48,
      life: 0,
      maxLife: isHeart ? 1.25 : 1.1,
      size: isHeart ? 26 + Math.random() * 10 : 18 + Math.random() * 10,
      rot: (Math.random() - 0.5) * 0.45,
      color: isHeart ? "#ffa5bc" : accent || "#b7c8ff",
    });
  }

  function spawnPetBurst(accent, count = 2) {
    for (let i = 0; i < count; i++) {
      spawnMote(i % 2 === 0 ? "heart" : "star", accent);
    }
  }

  const events = new AbortController();
  const opt = { signal: events.signal };
  window.addEventListener(
    "pointermove",
    (e) => {
      const r = canvas.getBoundingClientRect();
      const nx = clamp(
        ((e.clientX - r.left - r.width / 2) / Math.max(1, r.width)) * 1.65,
        -1,
        1,
      );
      const ny = clamp(
        ((e.clientY - r.top - r.height / 2) / Math.max(1, r.height)) * 1.65,
        -1,
        1,
      );
      if (state.pointerDown) {
        const delta = Math.abs(nx - state.lastMx);
        state.strokeEnergy = clamp(state.strokeEnergy + delta * 1.8, 0, 1.3);
        if (delta > 0.14 && Math.random() < 0.35) {
          spawnMote("heart", options.current.accent);
        }
      }
      state.lastMx = nx;
      state.mx = nx;
      state.my = ny;
      state.hasPointer = true;
      state.lastPointerAt = performance.now();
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
  function twitch(asymmetric = false) {
    if (asymmetric) {
      if (Math.random() < 0.5) state.twitchL = 0.72;
      else state.twitchR = 0.72;
      return;
    }
    state.twitchL = 1;
    clearTimeout(delayed);
    delayed = window.setTimeout(() => (state.twitchR = 1), 115);
  }
  canvas.addEventListener(
    "pointerdown",
    () => {
      state.pointerDown = true;
      state.strokeEnergy = Math.max(state.strokeEnergy, 0.75);
      twitch(false);
      spawnPetBurst(options.current.accent, 2);
    },
    opt,
  );
  canvas.addEventListener(
    "dblclick",
    () => {
      twitch(false);
      spawnPetBurst(options.current.accent, 3);
    },
    opt,
  );
  canvas.addEventListener(
    "contextmenu",
    (e) => {
      e.preventDefault();
      state.blinkPhase = 0.001;
      twitch(false);
    },
    opt,
  );

  let width = 0;
  function resize() {
    const dpr = clamp(window.devicePixelRatio || 1, 1.5, 3);
    // Keep a single bitmap size for compact, lyrics and record views.
    // Only allocate the large buffers when the pet actually fills the panel.
    const target = options.current.renderWidth <= 80
      ? Math.max(160, Math.min(240, Math.round(80 * dpr)))
      : Math.max(280, Math.min(540, Math.round(options.current.renderWidth * dpr)));
    if (width === target) return;
    width = target;
    canvas.width = eyeBuf.width = target;
    canvas.height = eyeBuf.height = Math.round((target * H) / W);
    for (const c of [ctx, eyeCtx]) {
      c.setTransform(target / W, 0, 0, canvas.height / H, 0, 0);
      c.imageSmoothingEnabled = true;
      c.imageSmoothingQuality = "high";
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

  // Multi-strip 2-bone pendulum mesh sway for silky S-curve hair & shark hat strap
  function drawHairStrips(
    c,
    name,
    rootSway,
    tipSway,
    waveAmp,
    wavePhase,
    strips,
    tx,
    ty,
    rotDeg,
    sx,
    sy,
    px,
    py,
  ) {
    const meta = ASSETS[name];
    const im = imgs[name];
    if (!meta || !im) return;
    c.save();
    c.translate(px + tx, py + ty);
    if (rotDeg) c.rotate((rotDeg * Math.PI) / 180);
    if (sx !== 1 || sy !== 1) c.scale(sx, sy);
    c.translate(-px, -py);

    const sh = im.height / strips;
    const dh = meta.h / strips;
    for (let i = 0; i < strips; i++) {
      const t = i / (strips - 1);
      const dx = sampleStripOffset(t, rootSway, tipSway, waveAmp, wavePhase);
      c.drawImage(
        im,
        0,
        i * sh,
        im.width,
        sh + 1.6,
        meta.x + dx,
        meta.y + i * dh,
        meta.w,
        dh + 1.6,
      );
    }
    c.restore();
  }

  function drawSoftHeart(c, size) {
    const s = size * 0.5;
    c.beginPath();
    c.moveTo(0, s * 0.4);
    c.bezierCurveTo(-s, -s * 0.25, -s * 0.95, -s * 1.05, 0, -s * 0.45);
    c.bezierCurveTo(s * 0.95, -s * 1.05, s, -s * 0.25, 0, s * 0.4);
    c.closePath();
    c.fill();
  }

  function drawFourPointStar(c, size) {
    const r = size * 0.55;
    const inner = r * 0.24;
    c.beginPath();
    for (let i = 0; i < 8; i++) {
      const rad = i % 2 === 0 ? r : inner;
      const a = (i * Math.PI) / 4;
      const x = Math.cos(a) * rad;
      const y = Math.sin(a) * rad;
      if (i === 0) c.moveTo(x, y);
      else c.lineTo(x, y);
    }
    c.closePath();
    c.fill();
  }

  function drawParticles(c, dt) {
    for (let i = particles.length - 1; i >= 0; i--) {
      const p = particles[i];
      p.life += dt;
      if (p.life >= p.maxLife) {
        particles.splice(i, 1);
        continue;
      }
      const u = p.life / p.maxLife;
      p.x += p.vx * dt;
      p.y += p.vy * dt;
      p.vx *= 1 - dt * 1.2;
      p.vy *= 1 - dt * 0.6;

      const fadeIn = smoothstep(0, 0.18, u);
      const fadeOut = 1 - smoothstep(0.55, 1, u);
      const alpha = fadeIn * fadeOut * (p.kind === "sleep" ? 0.48 : 0.85);
      const scale = 0.72 + 0.38 * smoothstep(0, 0.35, u);

      c.save();
      c.globalAlpha = alpha;
      c.translate(p.x, p.y);
      c.rotate(p.rot + Math.sin(p.life * 3.2) * 0.08);
      c.scale(scale, scale);
      c.fillStyle = p.color;

      if (p.kind === "heart") {
        drawSoftHeart(c, p.size);
      } else if (p.kind === "star") {
        drawFourPointStar(c, p.size);
      } else {
        c.font = `600 ${Math.round(p.size)}px system-ui, sans-serif`;
        c.textAlign = "center";
        c.textBaseline = "middle";
        c.fillText("z", 0, 0);
      }
      c.restore();
    }
  }

  let lastT = performance.now();
  let elapsed = 0,
    pulse = 0,
    bassFloor = 0;

  function loop(now) {
    if (stopped) return;
    const {
      speed = 1,
      happy = false,
      open = false,
      calm = true,
      mood = "normal",
      gaze = null,
      celebrateTick = 0,
      accent = "#b7c8ff",
      aiStatus = null,
    } = options.current;

    if (aiStatus !== state.lastAiStatus) {
      const hadPrev = state.lastAiStatus !== null;
      state.lastAiStatus = aiStatus;
      if (hadPrev && aiStatus && !reducedMotion) {
        twitch(true);
      }
    }

    if (celebrateTick !== state.lastCelebrate) {
      state.lastCelebrate = celebrateTick;
      if (celebrateTick > 0) {
        twitch(false);
        spawnPetBurst(accent, 4);
      }
    }
    if (happy && !state.lastHappy && !state.pointerDown) {
      spawnPetBurst(accent, 2);
    }
    state.lastHappy = happy;

    const activeGlobalGaze = !state.hasPointer && gaze && gaze.active;
    const pointerMoving =
      state.hasPointer && now - state.lastPointerAt < 450;
    const isInteracting =
      happy || pointerMoving || state.pointerDown || particles.length > 0;
    const frameInterval = document.hidden
      ? 250
      : isInteracting
        ? 16
        : open
          ? calm
            ? 45
            : 28
          : activeGlobalGaze
            ? 32
            : 50;
    if (now - lastT < frameInterval) {
      schedule();
      return;
    }

    resize();
    state.squintToggle = happy;
    const dt = Math.min(0.065, ((now - lastT) * speed) / 1000);
    lastT = now;
    elapsed += dt;

    const isSleepy = mood === "sleepy";
    const isTired = mood === "tired";
    const breathRate = isSleepy ? 1.4 : isTired ? 1.65 : 2.05;
    const breath = Math.sin(elapsed * breathRate);

    // Decay tactile headpat stroke energy
    state.strokeEnergy = Math.max(0, state.strokeEnergy - dt * 1.7);

    // Periodic natural blink (slower when sleepy)
    if (state.blinkPhase > 0) {
      state.blinkPhase += dt * (isSleepy ? 3.0 : 5.2);
      if (state.blinkPhase >= 1) state.blinkPhase = 0;
    } else {
      state.blinkTimer -= dt;
      if (state.blinkTimer <= 0) {
        state.blinkPhase = 0.001;
        state.blinkTimer = isSleepy
          ? 3.8 + Math.random() * 3.0
          : 2.8 + Math.random() * 2.8;
      }
    }
    const blinkRaw =
      state.blinkPhase > 0 ? Math.sin(state.blinkPhase * Math.PI) : 0;

    // Subtle organic idle micro-saccades (looks softly around instead of robotic loops)
    state.saccadeTimer -= dt;
    if (state.saccadeTimer <= 0) {
      const range = calm ? 0.42 : 0.78;
      if (Math.random() < 0.42) {
        state.saccadeX = 0;
        state.saccadeY = 0;
      } else {
        state.saccadeX = (Math.random() - 0.5) * 2 * range;
        state.saccadeY = (Math.random() - 0.5) * 1.1 * range;
      }
      state.saccadeTimer = calm
        ? 3.2 + Math.random() * 3.4
        : 1.9 + Math.random() * 2.6;
    }

    // Occasional independent fox/cat ear flick when alert
    state.idleEarTimer -= dt;
    if (state.idleEarTimer <= 0) {
      if (!isSleepy && !state.pointerDown) twitch(true);
      state.idleEarTimer = calm
        ? 7.5 + Math.random() * 6.0
        : 4.5 + Math.random() * 5.0;
    }

    // Quiet sleepy z mote
    if (isSleepy && open) {
      state.sleepZTimer -= dt;
      if (state.sleepZTimer <= 0) {
        spawnMote("sleep", accent);
        state.sleepZTimer = 3.2 + Math.random() * 2.2;
      }
    }

    // Auto emote cycle only when lively mode (!calm) and alert
    const cycle = elapsed % 6.8;
    const autoSquint =
      !calm && !isSleepy && !isTired && cycle > 3.6 && cycle < 4.9 ? 1 : 0;
    const wantSquint =
      state.pointerDown || state.squintToggle || autoSquint ? 1 : 0;

    // Decay manual ear twitches
    state.twitchL = Math.max(0, state.twitchL - dt * 3.6);
    state.twitchR = Math.max(0, state.twitchR - dt * 3.6);

    // Target gaze & head pose
    const swayScale = calm ? 0.36 : 1.0;
    const moodScale = isSleepy ? 0.45 : isTired ? 0.65 : 1.0;

    let tgtGx = 0,
      tgtGy = 0,
      tgtHx = 0,
      tgtHy = 0,
      tgtHrot = 0;

    if (state.hasPointer) {
      tgtGx = state.mx * 15.5;
      tgtGy = state.my * 9.2;
      tgtHx = state.mx * (calm ? 8.8 : 12.5);
      tgtHy = state.my * (calm ? 5.2 : 7.2) - 3.6 * breath;
      tgtHrot = state.mx * (calm ? 3.4 : 4.8);
    } else if (activeGlobalGaze) {
      const gxIn = clamp(gaze.x, -1, 1);
      const gyIn = clamp(gaze.y, -1, 1);
      tgtGx = gxIn * 13.5;
      tgtGy = gyIn * 8.2;
      tgtHx = gxIn * 7.4;
      tgtHy = gyIn * 4.2 - 3.2 * breath;
      tgtHrot = gxIn * 2.8;
    }

    const u = (elapsed / (calm ? 9.6 : 6.4)) * Math.PI * 2;
    tgtHx += Math.sin(u) * 6.0 * swayScale * moodScale;
    tgtHy += -4.0 * breath * (isSleepy ? 0.72 : 1.0);
    tgtHrot +=
      (Math.sin(u) * 2.2 + Math.sin(u * 2) * 0.75) * swayScale * moodScale;

    if (!state.hasPointer && !activeGlobalGaze) {
      tgtGx = (state.saccadeX * 12 + Math.sin(u) * 4.5 * swayScale) * moodScale;
      tgtGy =
        (state.saccadeY * 6.5 + Math.cos(u * 1.3) * 2.0 * swayScale) *
        moodScale;
      tgtHx += state.saccadeX * 4.5 * moodScale;
      tgtHrot += state.saccadeX * 1.7 * moodScale;
    }

    if (isSleepy) {
      tgtGy += 2.8;
      tgtHy += 5.5;
      tgtHrot += Math.sin(elapsed * 0.7) * 1.4;
    } else if (isTired) {
      tgtGy += 1.6;
      tgtHy += 4.0;
    }

    // Tactile headpat squish & warm lean into cursor
    const petActive = state.pointerDown ? 1 : state.strokeEnergy * 0.55;
    const petSquish = stepSpring(sp.petSquish, petActive, dt);
    const petLean = stepSpring(
      sp.petLean,
      state.pointerDown ? state.mx * 5.2 : 0,
      dt,
    );

    if (wantSquint) {
      const bounce = calm ? 2.4 : 4.6;
      const rotAmp = calm ? 1.6 : 3.2;
      tgtHy += 6.5 - bounce * Math.abs(Math.sin(elapsed * 5.6));
      tgtHrot += Math.sin(elapsed * 5.6) * rotAmp;
    }

    const low = options.current.dance ? options.current.bass.current : 0;
    bassFloor += (low - bassFloor) * (1 - Math.exp(-dt * 3));
    pulse = Math.max(
      pulse * Math.exp(-dt * 9),
      Math.min(1, Math.max(0, low - bassFloor) * 2.8),
    );
    if (!state.pointerDown && !isSleepy && options.current.dance) {
      tgtHy += pulse * (calm ? 9 : 19);
      tgtHrot += Math.sin(elapsed * 3.5) * pulse * (calm ? 2 : 4);
    }
    tgtHy += petSquish * 14;
    tgtHrot += petLean;

    const gx = stepSpring(sp.gx, tgtGx, dt);
    const gy = stepSpring(sp.gy, tgtGy, dt);
    const catchX = stepSpring(
      sp.catchX,
      gx * 0.28 + Math.sin(elapsed * 2.4) * 1.2,
      dt,
    );
    const catchY = stepSpring(
      sp.catchY,
      gy * 0.25 + Math.cos(elapsed * 1.9) * 1.0,
      dt,
    );
    const hx = stepSpring(sp.hx, tgtHx, dt);
    const hy = stepSpring(sp.hy, tgtHy, dt);
    const hrot = stepSpring(sp.hrot, tgtHrot, dt);
    const sq = stepSpring(sp.squint, wantSquint, dt);
    const bl = stepSpring(sp.blink, blinkRaw, dt);
    const droop = stepSpring(sp.droop, isSleepy ? 1 : isTired ? 0.65 : 0, dt);
    const blush = stepSpring(
      sp.blush,
      clamp(sq * 0.85 + petSquish * 0.55, 0, 1),
      dt,
    );

    // 2-bone pendulum sway chains for fluffy kemono hair & shark-hat strap
    const bh = stepPendulumChain(chains.backHair, -hx * 1.45 - hrot * 2.35, dt);
    const fh = stepPendulumChain(
      chains.frontHair,
      -hx * 0.95 - hrot * 1.75,
      dt,
    );
    const st = stepPendulumChain(chains.strap, -hx * 1.95 - hrot * 4.1, dt);
    const hatLagY = stepSpring(sp.hatLag, hy + petSquish * 5, dt);

    const earDroop = isTired ? -9.5 : isSleepy ? -5.5 : 0;
    const earInertia = clamp(-sp.hrot.v * 0.16, -6, 6);
    const aiEar = computePetEarReaction(aiStatus, elapsed, reducedMotion, calm);
    const earLTarget =
      -2 * breath +
      earDroop +
      earInertia +
      aiEar.leftDeg -
      13.5 * wantSquint -
      14.5 * Math.sin(state.twitchL * Math.PI);
    const earRTarget =
      2 * breath -
      earDroop +
      earInertia +
      aiEar.rightDeg +
      13.5 * wantSquint +
      14.5 * Math.sin(state.twitchR * Math.PI);
    const earL = stepSpring(sp.earL, earLTarget, dt);
    const earR = stepSpring(sp.earR, earRTarget, dt);

    ctx.clearRect(0, 0, W, H);

    // Subtle squash-and-stretch on headpat
    const headSx = 1 + 0.032 * petSquish;
    const headSy = 1 - 0.044 * petSquish;

    // 2.5D parallax shifts
    const pxBack = hx * 0.65;
    const pxFace = hx * 1.0;
    const pxFeat = hx * 1.28;
    const pxHair = hx * 1.4;
    const pxHat = hx * 1.48;

    const hairWaveScale = calm ? 0.58 : 1.0;

    // 1. Back hair (2-bone S-curve multi-strip sway)
    drawHairStrips(
      ctx,
      "back_hair",
      bh.root,
      bh.tip,
      4.4 * hairWaveScale,
      elapsed * 1.95,
      14,
      pxBack,
      hy * 0.85,
      hrot * 0.85,
      headSx,
      headSy,
      NECK_X,
      NECK_Y,
    );

    // 2. Body
    drawPart(
      ctx,
      "body",
      hx * 0.12,
      -2 * breath + petSquish * 4,
      hrot * 0.12,
      1 + 0.011 * breath + 0.014 * petSquish,
      1 + 0.016 * breath - 0.018 * petSquish,
      530,
      960,
    );

    // Soft contact AO shadow cast by head onto neck/chest for crisp 2.5D depth
    ctx.save();
    const aoX = NECK_X + pxFace * 0.55;
    const aoY = NECK_Y + 42 + hy * 0.45;
    const aoGrad = ctx.createRadialGradient(aoX, aoY, 16, aoX, aoY, 155);
    aoGrad.addColorStop(0, "rgba(24, 16, 36, 0.24)");
    aoGrad.addColorStop(0.55, "rgba(24, 16, 36, 0.09)");
    aoGrad.addColorStop(1, "rgba(24, 16, 36, 0)");
    ctx.fillStyle = aoGrad;
    ctx.beginPath();
    ctx.ellipse(aoX, aoY, 155, 76, 0, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();

    // 3. Paws
    const pawAmp = calm ? 8 : 14;
    const pawBounceL =
      -2.6 * breath -
      clamp(sq, 0, 1) * pawAmp * Math.max(0, Math.sin(elapsed * 7.0));
    const pawBounceR =
      -2.6 * breath -
      clamp(sq, 0, 1) * pawAmp * Math.max(0, -Math.sin(elapsed * 7.0));
    drawPart(
      ctx,
      "paw_left",
      -1.8 * breath,
      pawBounceL,
      -1.4 * clamp(sq, 0, 1) * Math.sin(elapsed * 7.0),
      1,
      1,
      370,
      950,
    );
    drawPart(
      ctx,
      "paw_right",
      1.8 * breath,
      pawBounceR,
      1.4 * clamp(sq, 0, 1) * Math.sin(elapsed * 7.0),
      1,
      1,
      685,
      950,
    );

    // 4. Ears (pivoted deep behind face_base)
    ctx.save();
    ctx.translate(NECK_X + pxFace * 0.88, NECK_Y + hy * 0.95);
    ctx.rotate((hrot * 0.95 * Math.PI) / 180);
    ctx.scale(headSx, headSy);
    ctx.translate(-NECK_X, -NECK_Y);
    drawPart(ctx, "ear_left", 0, 0, earL, 1, 1, 355, 460);
    drawPart(ctx, "ear_right", 0, 0, earR, 1, 1, 665, 460);
    ctx.restore();

    // 5. Face base (anchored at neck pivot with gentle tactile squish)
    drawPart(
      ctx,
      "face_base",
      pxFace,
      hy,
      hrot,
      headSx,
      headSy,
      NECK_X,
      NECK_Y,
    );

    // Warm kemono cheek blush glow when petted or happy (moves in 2.5D face space)
    if (blush > 0.02) {
      ctx.save();
      ctx.translate(NECK_X + pxFeat, NECK_Y + hy);
      ctx.rotate((hrot * Math.PI) / 180);
      ctx.scale(headSx, headSy);
      ctx.translate(-NECK_X, -NECK_Y);
      const blushAlpha = 0.24 * blush;
      for (const cx of [414, 650]) {
        const cy = 594;
        const g = ctx.createRadialGradient(cx, cy, 4, cx, cy, 56);
        g.addColorStop(0, `rgba(255, 128, 156, ${blushAlpha})`);
        g.addColorStop(0.6, `rgba(255, 140, 168, ${blushAlpha * 0.42})`);
        g.addColorStop(1, "rgba(255, 140, 168, 0)");
        ctx.fillStyle = g;
        ctx.beginPath();
        ctx.ellipse(cx, cy, 58, 34, 0, 0, Math.PI * 2);
        ctx.fill();
      }
      ctx.restore();
    }

    // 6. Mouth
    const mSx = 1 + 0.075 * Math.max(0, sq) - 0.04 * droop;
    const mSy = 1 + 0.125 * Math.max(0, sq) + 0.025 * breath - 0.06 * droop;
    ctx.save();
    ctx.translate(NECK_X + pxFeat, NECK_Y + hy + 1.5 * sq);
    ctx.rotate((hrot * Math.PI) / 180);
    ctx.scale(headSx, headSy);
    ctx.translate(-NECK_X, -NECK_Y);
    drawPart(ctx, "mouth", 0, 0, 0, mSx, mSy, 538, 606);
    ctx.restore();

    // 7. Eyes (open with strict sclera clipping + Live2D iris catchlights vs > < squint)
    const sqClamped = clamp(sq, 0, 1);
    const maxEyeOpen = 1 - droop * 0.36;
    ctx.save();
    ctx.translate(NECK_X + pxFeat, NECK_Y + hy);
    ctx.rotate((hrot * Math.PI) / 180);
    ctx.scale(headSx, headSy);
    ctx.translate(-NECK_X, -NECK_Y);

    if (sqClamped < 0.52) {
      const eyeOpen = Math.max(
        0.08,
        maxEyeOpen - clamp(bl, 0, 1) * (maxEyeOpen - 0.08) - sqClamped * 1.4,
      );
      const irisAlpha = smoothstep(0.14, 0.3, eyeOpen);

      // Clip iris + subtle specular catchlights strictly inside sclera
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

        // Live2D dynamic micro-catchlight shimmer lagging softly behind gaze
        if (open && eyeOpen > 0.36) {
          const shineAlpha = 0.42 * irisAlpha * smoothstep(0.36, 0.72, eyeOpen);
          eyeCtx.fillStyle = `rgba(255, 255, 255, ${shineAlpha})`;
          const leftCx = 442 + gx * 0.85 + catchX;
          const rightCx = 620 + gx * 0.85 + catchX;
          const cy = 508 + gy * 0.75 + catchY;
          for (const ex of [leftCx, rightCx]) {
            eyeCtx.beginPath();
            eyeCtx.ellipse(ex, cy, 8.5, 6.5 * eyeOpen, -0.25, 0, Math.PI * 2);
            eyeCtx.fill();
          }
        }
      }
      eyeCtx.globalCompositeOperation = "source-over";
      ctx.drawImage(eyeBuf, 0, 0, W, H);

      // Eyelashes on top
      drawPart(ctx, "eyelashes", 0, 0, 0, 1, eyeOpen, EYE_X, EYE_Y + 14);
    } else {
      const sqScale = 0.92 + 0.1 * sq;
      drawPart(ctx, "squint_eyes", 0, 2, 0, sqScale, sqScale, EYE_X, EYE_Y);
    }

    // 8. Eyebrows
    drawPart(
      ctx,
      "eyebrows",
      0,
      7 * sqClamped + 3.5 * droop + gy * 0.45,
      0,
      1,
      1,
      EYE_X,
      EYE_Y,
    );
    ctx.restore();

    // 9. Front hair (2-bone S-curve sway)
    drawHairStrips(
      ctx,
      "front_hair",
      fh.root,
      fh.tip,
      2.9 * hairWaveScale,
      elapsed * 1.95 + 0.65,
      12,
      pxHair,
      hy,
      hrot * 1.03,
      headSx,
      headSy,
      NECK_X,
      NECK_Y,
    );

    // 10. Shark hat with 2-bone strap follow-through
    drawHairStrips(
      ctx,
      "hat",
      st.root * 0.65,
      st.tip * 0.72,
      2.0 * hairWaveScale,
      elapsed * 1.95 + 1.25,
      14,
      pxHat,
      hatLagY,
      hrot * 1.06,
      headSx,
      headSy,
      NECK_X,
      NECK_Y,
    );

    // 11. Subtle floating motes (hearts/sparks on pet/celebrate, soft z when sleepy)
    if (open && particles.length > 0) {
      drawParticles(ctx, dt);
    }

    schedule();
  }

  return () => {
    stopped = true;
    cancelAnimationFrame(frame);
    events.abort();
    reducedMotionQuery?.removeEventListener?.("change", onReducedMotionChange);
    clearTimeout(delayed);
  };
}
