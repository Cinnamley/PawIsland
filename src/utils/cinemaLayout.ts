export type VerseSlotRole = "past" | "current" | "upcoming" | "far";

export interface VerseSlotLayout {
  y: number;
  opacity: number;
  scale: number;
  fontSize?: number;
}

/**
 * Computes collision-free editorial vertical positioning and optical scale
 * for synchronized lyric verses in Cinematic Mode.
 * Expands vertical spacing cleanly when the active phrase wraps to 2+ lines.
 */
export function computeVerseSlotLayout(
  role: VerseSlotRole,
  currentPhraseLength: number,
  inInterlude: boolean,
): VerseSlotLayout {
  const safeLen = Math.max(0, Math.floor(currentPhraseLength));
  const isLongCurrent = safeLen > 34;
  const isVeryLongCurrent = safeLen > 52;

  // Give wrapped 2-line active phrases extra vertical clearance so neighbors never crowd.
  const neighborOffset = inInterlude
    ? 52
    : isVeryLongCurrent
      ? 72
      : isLongCurrent
        ? 66
        : 58;

  if (role === "current") {
    return {
      y: 0,
      opacity: 1,
      scale: 1,
      fontSize: isVeryLongCurrent ? 19 : isLongCurrent ? 21 : 24,
    };
  }

  if (role === "past") {
    return {
      y: -neighborOffset,
      opacity: 0.34,
      scale: 0.985,
    };
  }

  if (role === "upcoming") {
    return {
      y: neighborOffset,
      opacity: 0.56,
      scale: 0.985,
    };
  }

  return {
    y: neighborOffset * 1.75,
    opacity: 0.2,
    scale: 0.97,
  };
}

/**
 * Clamps and maps active word progress (0..1) to a CSS percentage string
 * for smooth, diacritic-safe horizontal sweep highlighting.
 */
export function computeWordFillPercent(
  wordProgress: number,
  calm: boolean,
): number {
  if (!Number.isFinite(wordProgress)) return 0;
  const clamped = Math.max(0, Math.min(1, wordProgress));
  if (calm) {
    return Math.round(clamped * 100);
  }
  // Subtle optical ease-out so the word highlight leads slightly with natural singing cadence.
  const eased = 1 - Math.pow(1 - clamped, 1.35);
  return Math.round(eased * 1000) / 10;
}

/**
 * Formats unboxed cinematic track metadata with clean typographic separation.
 */
export function formatCinemaSubtitle(title: string, artist: string): {
  primary: string;
  secondary: string;
} {
  const cleanTitle = title.trim();
  const cleanArtist = artist.trim();
  return {
    primary: cleanTitle || "Lời bài hát",
    secondary: cleanArtist,
  };
}
