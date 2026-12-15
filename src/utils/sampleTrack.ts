import { parseMp4Meta, type ParsedAudioMeta } from "./audioMeta";

/**
 * Web-preview only sample track (NEVER bundled into or referenced by Rust / src-tauri).
 */
export const WEB_PREVIEW_SAMPLE = {
  url: "/assets/aistudio/Camellia_-__________-Looking_for_Edge_of_Ground-_dca339a5.m4a",
  title: "大地の閾を探して -Looking for Edge of Ground-",
  artist: "Camellia",
  duration: 502.36,
} as const;

let cachedSampleArtwork: string | undefined;

export async function loadSampleTrackMeta(): Promise<ParsedAudioMeta> {
  if (cachedSampleArtwork) {
    return {
      title: WEB_PREVIEW_SAMPLE.title,
      artist: WEB_PREVIEW_SAMPLE.artist,
      artwork: cachedSampleArtwork,
    };
  }

  try {
    // moov atom sits in the first ~330 KB of this faststart M4A
    const res = await fetch(WEB_PREVIEW_SAMPLE.url, {
      headers: { Range: "bytes=0-360000" },
    });
    if (res.ok || res.status === 206) {
      const buf = await res.arrayBuffer();
      const parsed = parseMp4Meta(buf, WEB_PREVIEW_SAMPLE.title);
      if (parsed.artwork) cachedSampleArtwork = parsed.artwork;
      return {
        title: parsed.title || WEB_PREVIEW_SAMPLE.title,
        artist: parsed.artist || WEB_PREVIEW_SAMPLE.artist,
        artwork: parsed.artwork,
      };
    }
  } catch {
    // Graceful fallback if Range fetch fails
  }

  return {
    title: WEB_PREVIEW_SAMPLE.title,
    artist: WEB_PREVIEW_SAMPLE.artist,
  };
}
