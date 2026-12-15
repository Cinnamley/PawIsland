import type { SoundscapeLayerId, SoundscapeState } from "./soundscape";

interface ChannelNodes {
  gain: GainNode;
}

function createNoiseBuffer(
  ctx: AudioContext,
  kind: "pink" | "brown" | "crackle",
  durationSec: number,
): AudioBuffer {
  const length = Math.floor(ctx.sampleRate * durationSec);
  const buffer = ctx.createBuffer(2, length, ctx.sampleRate);

  for (let ch = 0; ch < 2; ch++) {
    const out = buffer.getChannelData(ch);
    if (kind === "pink") {
      // Paul Kellet pink noise approximation (warm rainfall / pine wind)
      let b0 = 0;
      let b1 = 0;
      let b2 = 0;
      let b3 = 0;
      let b4 = 0;
      let b5 = 0;
      let b6 = 0;
      for (let i = 0; i < length; i++) {
        const white = Math.random() * 2 - 1;
        b0 = 0.99886 * b0 + white * 0.0555179;
        b1 = 0.99332 * b1 + white * 0.0750759;
        b2 = 0.969 * b2 + white * 0.153852;
        b3 = 0.8665 * b3 + white * 0.3104856;
        b4 = 0.55 * b4 + white * 0.5329522;
        b5 = -0.7616 * b5 - white * 0.016898;
        out[i] = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362) * 0.085;
        b6 = white * 0.115926;
      }
    } else if (kind === "brown") {
      let last = 0;
      for (let i = 0; i < length; i++) {
        const white = Math.random() * 2 - 1;
        last = (last + 0.02 * white) / 1.02;
        out[i] = Math.max(-1, Math.min(1, last * 2.8));
      }
    } else {
      // Sparse organic hearth ember crackles
      let decay = 0;
      for (let i = 0; i < length; i++) {
        if (Math.random() < 0.00055) {
          decay = (0.35 + Math.random() * 0.65) * (Math.random() < 0.5 ? 1 : -1);
        }
        out[i] = decay * (0.5 + Math.random() * 0.5);
        decay *= 0.965;
      }
    }

    // Subtle crossfade at loop seam so looping is completely seamless
    const fadeSamples = Math.min(2048, Math.floor(length / 10));
    for (let i = 0; i < fadeSamples; i++) {
      const t = i / fadeSamples;
      out[i] = out[i] * t + out[length - fadeSamples + i] * (1 - t);
    }
  }

  return buffer;
}

export class AmbientSoundscapeEngine {
  private ctx: AudioContext | null = null;
  private masterGain: GainNode | null = null;
  private channels: Partial<Record<SoundscapeLayerId, ChannelNodes>> = {};
  private sources: AudioScheduledSourceNode[] = [];
  private disposed = false;

  private ensureGraph(): boolean {
    if (this.disposed) return false;
    if (this.ctx) return true;
    const AudioCtx =
      typeof window !== "undefined"
        ? window.AudioContext ||
          (window as unknown as { webkitAudioContext?: typeof AudioContext })
            .webkitAudioContext
        : undefined;
    if (!AudioCtx) return false;

    try {
      const ctx = new AudioCtx();
      const master = ctx.createGain();
      master.gain.value = 0;
      master.connect(ctx.destination);

      const pinkBuf = createNoiseBuffer(ctx, "pink", 6);
      const brownBuf = createNoiseBuffer(ctx, "brown", 6);
      const crackleBuf = createNoiseBuffer(ctx, "crackle", 5);

      const startLoop = (buffer: AudioBuffer, playbackRate = 1) => {
        const src = ctx.createBufferSource();
        src.buffer = buffer;
        src.loop = true;
        src.playbackRate.value = playbackRate;
        src.start();
        this.sources.push(src);
        return src;
      };

      // 1. Night Rain: filtered pink canopy + gentle droplet shimmer
      const rainGain = ctx.createGain();
      rainGain.gain.value = 0;
      const rainHp = ctx.createBiquadFilter();
      rainHp.type = "highpass";
      rainHp.frequency.value = 320;
      const rainLp = ctx.createBiquadFilter();
      rainLp.type = "lowpass";
      rainLp.frequency.value = 2350;
      const rainSrc = startLoop(pinkBuf, 1);
      rainSrc.connect(rainHp).connect(rainLp).connect(rainGain).connect(master);

      // 2. Campfire: warm hearth rumble + gentle ember crackles
      const fireGain = ctx.createGain();
      fireGain.gain.value = 0;
      const hearthLp = ctx.createBiquadFilter();
      hearthLp.type = "lowpass";
      hearthLp.frequency.value = 240;
      const hearthGain = ctx.createGain();
      hearthGain.gain.value = 0.72;
      startLoop(brownBuf, 0.92)
        .connect(hearthLp)
        .connect(hearthGain)
        .connect(fireGain);

      const crackleBp = ctx.createBiquadFilter();
      crackleBp.type = "bandpass";
      crackleBp.frequency.value = 1950;
      crackleBp.Q.value = 1.4;
      const crackleGain = ctx.createGain();
      crackleGain.gain.value = 0.55;
      startLoop(crackleBuf, 1)
        .connect(crackleBp)
        .connect(crackleGain)
        .connect(fireGain);
      fireGain.connect(master);

      // 3. Pine Wind: slow LFO-swept bandpass pink noise
      const windGain = ctx.createGain();
      windGain.gain.value = 0;
      const windBp = ctx.createBiquadFilter();
      windBp.type = "bandpass";
      windBp.frequency.value = 440;
      windBp.Q.value = 1.8;
      const windLfo = ctx.createOscillator();
      windLfo.type = "sine";
      windLfo.frequency.value = 0.12;
      const windLfoDepth = ctx.createGain();
      windLfoDepth.gain.value = 170;
      windLfo.connect(windLfoDepth).connect(windBp.frequency);
      windLfo.start();
      this.sources.push(windLfo);
      startLoop(pinkBuf, 0.85).connect(windBp).connect(windGain).connect(master);

      // 4. Deep Focus Brown Noise: velvety warm low-pass bed
      const brownGain = ctx.createGain();
      brownGain.gain.value = 0;
      const brownLp = ctx.createBiquadFilter();
      brownLp.type = "lowpass";
      brownLp.frequency.value = 410;
      startLoop(brownBuf, 1).connect(brownLp).connect(brownGain).connect(master);

      this.ctx = ctx;
      this.masterGain = master;
      this.channels = {
        rain: { gain: rainGain },
        fire: { gain: fireGain },
        wind: { gain: windGain },
        brown: { gain: brownGain },
      };
      return true;
    } catch {
      return false;
    }
  }

  sync(state: SoundscapeState): void {
    if (this.disposed) return;
    const shouldPlay = state.playing && state.master > 0;
    if (!shouldPlay && !this.ctx) return;
    if (shouldPlay && !this.ensureGraph()) return;
    if (!this.ctx || !this.masterGain) return;

    const now = this.ctx.currentTime;
    const masterTarget = shouldPlay ? (state.master / 100) * 0.42 : 0;
    this.masterGain.gain.setTargetAtTime(masterTarget, now, 0.08);

    const channelScales: Record<SoundscapeLayerId, number> = {
      rain: 0.72,
      fire: 0.95,
      wind: 0.85,
      brown: 0.55,
    };

    for (const id of ["rain", "fire", "wind", "brown"] as const) {
      const node = this.channels[id];
      if (!node) continue;
      const target = (state.layers[id] / 100) * channelScales[id];
      node.gain.gain.setTargetAtTime(target, now, 0.06);
    }

    if (shouldPlay && this.ctx.state === "suspended") {
      void this.ctx.resume().catch(() => {});
    }
  }

  dispose(): void {
    this.disposed = true;
    for (const src of this.sources) {
      try {
        src.stop();
        src.disconnect();
      } catch {
        // Ignore already-stopped nodes
      }
    }
    this.sources = [];
    this.channels = {};
    if (this.ctx) {
      void this.ctx.close().catch(() => {});
      this.ctx = null;
      this.masterGain = null;
    }
  }
}
