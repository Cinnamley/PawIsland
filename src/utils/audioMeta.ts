export interface ParsedAudioMeta {
  title: string;
  artist: string;
  artwork?: string;
}

export function stripAudioExtension(filename: string): string {
  return filename.replace(/\.[^/.]+$/, "").trim() || "Không rõ tên";
}

function readSynchsafe(bytes: Uint8Array, offset: number): number {
  return (
    ((bytes[offset] & 0x7f) << 21) |
    ((bytes[offset + 1] & 0x7f) << 14) |
    ((bytes[offset + 2] & 0x7f) << 7) |
    (bytes[offset + 3] & 0x7f)
  );
}

function readUint32(bytes: Uint8Array, offset: number): number {
  return (
    ((bytes[offset] << 24) >>> 0) |
    (bytes[offset + 1] << 16) |
    (bytes[offset + 2] << 8) |
    bytes[offset + 3]
  );
}

function decodeId3Text(frame: Uint8Array): string {
  if (frame.length < 2) return "";
  const encoding = frame[0];
  const payload = frame.subarray(1);
  try {
    if (encoding === 0) {
      return new TextDecoder("iso-8859-1")
        .decode(payload)
        .replace(/\0+$/g, "")
        .trim();
    }
    if (encoding === 3) {
      return new TextDecoder("utf-8")
        .decode(payload)
        .replace(/\0+$/g, "")
        .trim();
    }
    if (encoding === 1 || encoding === 2) {
      const hasLeBom =
        payload.length >= 2 && payload[0] === 0xff && payload[1] === 0xfe;
      const hasBeBom =
        payload.length >= 2 && payload[0] === 0xfe && payload[1] === 0xff;
      const start = hasLeBom || hasBeBom ? 2 : 0;
      const decoder = new TextDecoder(
        hasBeBom || encoding === 2 ? "utf-16be" : "utf-16le",
      );
      return decoder
        .decode(payload.subarray(start))
        .replace(/\0+$/g, "")
        .trim();
    }
  } catch {
    return "";
  }
  return "";
}

function bytesToBase64(bytes: Uint8Array): string {
  let binary = "";
  const chunk = 0x8000;
  for (let i = 0; i < bytes.length; i += chunk) {
    binary += String.fromCharCode(...bytes.subarray(i, i + chunk));
  }
  return btoa(binary);
}

function parseApic(frame: Uint8Array): string | undefined {
  if (frame.length < 16) return undefined;
  const encoding = frame[0];
  let cursor = 1;
  let mimeEnd = cursor;
  while (mimeEnd < frame.length && frame[mimeEnd] !== 0) mimeEnd++;
  const rawMime = new TextDecoder("iso-8859-1")
    .decode(frame.subarray(cursor, mimeEnd))
    .trim()
    .toLowerCase();
  cursor = mimeEnd + 2; // skip null terminator + picture type byte
  if (cursor >= frame.length) return undefined;

  if (encoding === 1 || encoding === 2) {
    while (
      cursor + 1 < frame.length &&
      !(frame[cursor] === 0 && frame[cursor + 1] === 0)
    ) {
      cursor += 2;
    }
    cursor += 2;
  } else {
    while (cursor < frame.length && frame[cursor] !== 0) cursor++;
    cursor += 1;
  }
  if (cursor >= frame.length) return undefined;
  const imageBytes = frame.subarray(cursor);
  if (imageBytes.length < 16 || imageBytes.length > 1_500_000) return undefined;

  const isPng =
    imageBytes[0] === 0x89 &&
    imageBytes[1] === 0x50 &&
    imageBytes[2] === 0x4e &&
    imageBytes[3] === 0x47;
  const mime =
    rawMime === "image/png" ||
    rawMime === "image/jpeg" ||
    rawMime === "image/webp"
      ? rawMime
      : isPng
        ? "image/png"
        : "image/jpeg";
  return `data:${mime};base64,${bytesToBase64(imageBytes)}`;
}

export function parseId3v2(
  buffer: ArrayBuffer,
  fallbackName: string,
): ParsedAudioMeta {
  const fallback: ParsedAudioMeta = {
    title: stripAudioExtension(fallbackName),
    artist: "Nhạc trên máy",
  };
  const bytes = new Uint8Array(buffer);
  if (
    bytes.length < 10 ||
    bytes[0] !== 0x49 ||
    bytes[1] !== 0x44 ||
    bytes[2] !== 0x33
  ) {
    return fallback;
  }
  const version = bytes[3];
  if (version !== 3 && version !== 4) {
    return fallback;
  }
  const tagSize = readSynchsafe(bytes, 6);
  const limit = Math.min(bytes.length, 10 + tagSize);
  let pos = 10;

  let title = "";
  let artist = "";
  let artwork: string | undefined;

  while (pos + 10 <= limit) {
    const id = String.fromCharCode(
      bytes[pos],
      bytes[pos + 1],
      bytes[pos + 2],
      bytes[pos + 3],
    );
    if (!/^[A-Z0-9]{4}$/.test(id)) break;
    const size =
      version === 4 ? readSynchsafe(bytes, pos + 4) : readUint32(bytes, pos + 4);
    if (size <= 0 || pos + 10 + size > limit) break;

    const payload = bytes.subarray(pos + 10, pos + 10 + size);
    if (id === "TIT2" && !title) title = decodeId3Text(payload);
    else if (id === "TPE1" && !artist) artist = decodeId3Text(payload);
    else if (id === "APIC" && !artwork) artwork = parseApic(payload);

    pos += 10 + size;
  }

  return {
    title: title || fallback.title,
    artist: artist || fallback.artist,
    artwork,
  };
}

function findMp4Atom(
  bytes: Uint8Array,
  target: string,
  start: number,
  end: number,
): [number, number] | null {
  let pos = start;
  while (pos + 8 <= end) {
    let size = readUint32(bytes, pos);
    const type = String.fromCharCode(
      bytes[pos + 4],
      bytes[pos + 5],
      bytes[pos + 6],
      bytes[pos + 7],
    );
    if (size === 0) size = end - pos;
    if (size < 8 || pos + size > end) break;
    if (type === target) return [pos, pos + size];
    pos += size;
  }
  return null;
}

/**
 * Parse MP4 / M4A `moov -> udta -> meta -> ilst` metadata (`©nam`, `©ART`, `covr`).
 */
export function parseMp4Meta(
  buffer: ArrayBuffer,
  fallbackName: string,
): ParsedAudioMeta {
  const fallback: ParsedAudioMeta = {
    title: stripAudioExtension(fallbackName),
    artist: "Nhạc trên máy",
  };
  const bytes = new Uint8Array(buffer);
  if (bytes.length < 16) return fallback;

  const moov = findMp4Atom(bytes, "moov", 0, bytes.length);
  if (!moov) return fallback;
  const udta = findMp4Atom(bytes, "udta", moov[0] + 8, moov[1]);
  if (!udta) return fallback;
  const meta = findMp4Atom(bytes, "meta", udta[0] + 8, udta[1]);
  if (!meta || meta[0] + 12 >= meta[1]) return fallback;
  const ilst = findMp4Atom(bytes, "ilst", meta[0] + 12, meta[1]);
  if (!ilst) return fallback;

  let title = "";
  let artist = "";
  let artwork: string | undefined;

  let pos = ilst[0] + 8;
  while (pos + 8 <= ilst[1]) {
    const size = readUint32(bytes, pos);
    if (size < 8 || pos + size > ilst[1]) break;
    const tag = String.fromCharCode(
      bytes[pos + 4],
      bytes[pos + 5],
      bytes[pos + 6],
      bytes[pos + 7],
    );
    const data = findMp4Atom(bytes, "data", pos + 8, pos + size);
    if (data && data[0] + 16 < data[1]) {
      const dtype = readUint32(bytes, data[0] + 8);
      const payload = bytes.subarray(data[0] + 16, data[1]);
      if (tag === "\xa9nam" && dtype === 1 && !title) {
        title = new TextDecoder("utf-8").decode(payload).trim();
      } else if ((tag === "\xa9ART" || tag === "aART") && dtype === 1 && !artist) {
        artist = new TextDecoder("utf-8").decode(payload).trim();
      } else if (tag === "covr" && !artwork && payload.length >= 16 && payload.length <= 1_500_000) {
        const mime =
          dtype === 14 ||
          (payload[0] === 0x89 && payload[1] === 0x50)
            ? "image/png"
            : "image/jpeg";
        artwork = `data:${mime};base64,${bytesToBase64(payload)}`;
      }
    }
    pos += size;
  }

  return {
    title: title || fallback.title,
    artist: artist || fallback.artist,
    artwork,
  };
}

export function parseAudioMeta(
  buffer: ArrayBuffer,
  fallbackName: string,
): ParsedAudioMeta {
  const bytes = new Uint8Array(buffer);
  if (bytes.length >= 3 && bytes[0] === 0x49 && bytes[1] === 0x44 && bytes[2] === 0x33) {
    return parseId3v2(buffer, fallbackName);
  }
  if (
    bytes.length >= 12 &&
    bytes[4] === 0x66 &&
    bytes[5] === 0x74 &&
    bytes[6] === 0x79 &&
    bytes[7] === 0x70
  ) {
    return parseMp4Meta(buffer, fallbackName);
  }
  return {
    title: stripAudioExtension(fallbackName),
    artist: "Nhạc trên máy",
  };
}

export async function readAudioFileMeta(file: File): Promise<ParsedAudioMeta> {
  try {
    const slice = file.slice(0, 1_572_864);
    const buffer = await slice.arrayBuffer();
    return parseAudioMeta(buffer, file.name);
  } catch {
    return {
      title: stripAudioExtension(file.name),
      artist: "Nhạc trên máy",
    };
  }
}

export function isAudioFile(file: File): boolean {
  if (file.type.startsWith("audio/")) return true;
  return /\.(mp3|wav|ogg|flac|m4a|aac|opus|webm)$/i.test(file.name);
}
