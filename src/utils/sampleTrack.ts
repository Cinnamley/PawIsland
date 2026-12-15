import type { ParsedAudioMeta } from "./audioMeta";

// The preview build and development server inline the demo. Desktop builds omit the audio.
declare const __PAW_DEMO__: string;
export const WEB_PREVIEW_SAMPLE = {
  url: __PAW_DEMO__,
  title: "Paper Moon",
  artist: "PawIsland",
  duration: 42,
} as const;

export async function loadSampleTrackMeta(): Promise<ParsedAudioMeta> {
  return { title: WEB_PREVIEW_SAMPLE.title, artist: WEB_PREVIEW_SAMPLE.artist };
}
