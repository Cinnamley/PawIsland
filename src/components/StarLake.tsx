import { memo, useMemo, useState } from "react";
import {
  ChevronLeft,
  ChevronRight,
  Pause,
  Play,
  Sparkles,
  X,
} from "lucide-react";
import { randomSky, skySeed, songStars, starIndex } from "../utils/starLake";
import type { LyricLine } from "../utils/lyrics";
import { formatDuration } from "../utils/petMood";
import "./starLake.css";

const Night = memo(function Night({
  seed,
  art,
}: {
  seed: number;
  art?: string;
}) {
  const rand = randomSky(seed);
  const ridge = (base: number, depth: number) => {
    let d = "M0 200";
    for (let i = 0; i <= 64; i++) {
      const x = i * 8;
      const y =
        base -
        depth *
          (0.35 +
            Math.abs(i - 32) / 52 +
            0.17 * Math.sin(i / 3) +
            rand() * 0.17);
      d += "L" + x + " " + y.toFixed(1);
    }
    return d + "V200Z";
  };
  const hue = 212 + (seed % 65);
  return (
    <svg
      viewBox="0 0 518 332"
      className="lake-night"
      aria-hidden="true"
      preserveAspectRatio="none"
    >
      <defs>
        <linearGradient id="lkSky" x2="0" y2="1">
          <stop stopColor="#0b1024" />
          <stop offset=".32" stopColor={`hsl(${hue} 50% 28%)`} />
          <stop offset=".56" stopColor="#c682ad" />
          <stop offset=".62" stopColor="#ffbd98" />
          <stop offset=".63" stopColor="#484572" />
          <stop offset=".86" stopColor="#101a36" />
          <stop offset="1" stopColor="#070c1b" />
        </linearGradient>
        <radialGradient id="lkGlow">
          <stop stopColor="#ffe3b7" stopOpacity=".85" />
          <stop offset="1" stopColor="#fd99bc" stopOpacity="0" />
        </radialGradient>
        <linearGradient id="lkOrb" x1="0" y1="0" x2=".65" y2="1">
          <stop stopColor="#fff4ce" />
          <stop offset=".52" stopColor="#ffbcac" />
          <stop offset="1" stopColor="#9c7dda" />
        </linearGradient>
        <clipPath id="lkDisc">
          <circle cx="100" cy="139" r="34" />
        </clipPath>
        <path
          id="lkPine"
          d="M0 0L-3 8H-1L-5 14H-2L-7 21H-1V25H1V21H7L2 14H5L1 8H3Z"
        />
      </defs>
      <rect width="518" height="332" fill="url(#lkSky)" />
      <path
        fill="var(--sleeve)"
        opacity=".15"
        d="M0 66Q160 92 260 51T518 70V202H0Z"
      />
      {Array.from({ length: 115 }, (_, i) => (
        <circle
          key={i}
          cx={rand() * 518}
          cy={48 + rand() * 132}
          r={rand() * 0.85 + 0.15}
          fill="#fff8eb"
          opacity={0.2 + rand() * 0.6}
        />
      ))}
      <circle cx="100" cy="139" r="90" fill="url(#lkGlow)" />
      <ellipse
        cx="100"
        cy="139"
        rx="58"
        ry="10"
        transform="rotate(-22 100 139)"
        fill="none"
        stroke="#fff3ce"
        opacity=".6"
      />
      <circle cx="100" cy="139" r="34" fill="url(#lkOrb)" />
      {art && (
        <image
          href={art}
          x="66"
          y="105"
          width="68"
          height="68"
          clipPath="url(#lkDisc)"
          preserveAspectRatio="xMidYMid slice"
          opacity=".56"
        />
      )}
      <path
        d="M42 139a58 10 0 0 0 116 0"
        transform="rotate(-22 100 139)"
        stroke="#fff1cb"
        strokeWidth="2"
        fill="none"
      />
      <path d={ridge(202, 44)} fill="#624f82" opacity=".75" />
      <path d={ridge(209, 36)} fill="#35335c" />
      <path d={ridge(215, 29)} fill="#202340" />
      <rect x="0" y="200" width="518" height="12" fill="#514775" />
      {Array.from({ length: 90 }, (_, i) => {
        const t = rand(),
          x = i % 3 === 0 ? rand() * 518 : 100 + (rand() - 0.5) * (40 + t * 85);
        return (
          <rect
            key={i}
            x={x}
            y={200 + t * 58}
            width={rand() * 22 + 2}
            height={0.4 + rand()}
            fill="#ffdbbc"
            opacity={(1 - t) * 0.58}
          />
        );
      })}
      <path
        d="M0 180Q28 193 86 208L0 218ZM518 153Q472 185 377 205L518 211Z"
        fill="#121932"
      />
      {Array.from({ length: 46 }, (_, i) => {
        const x = rand() * 88,
          s = 0.3 + rand() * (1 - x / 100) * 1.6;
        return (
          <use
            key={i}
            href="#lkPine"
            fill="#121932"
            transform={`translate(${i % 2 ? x : 518 - x} ${(i % 2 ? 184 : 165) + x * (i % 2 ? 0.3 : 0.43) - s * 24}) scale(${s})`}
          />
        );
      })}
    </svg>
  );
});

type Props = {
  track: string;
  title: string;
  art?: string;
  lines?: LyricLine[];
  seconds: number;
  duration: number;
  shift: number;
  playing: boolean;
  seekable: boolean;
  quiet: boolean;
  shower: number;
  summon: () => void;
  seek: (seconds: number) => void;
  toggle: () => void;
  close: () => void;
};
export function StarLake(p: Props) {
  const seed = skySeed(p.track);
  const stars = useMemo(
    () => songStars(p.lines ?? [], p.duration, p.shift),
    [p.lines, p.duration, p.shift],
  );
  const active = starIndex(stars, p.seconds);
  const current = Math.floor(Math.max(0, active) / 7);
  const pages = Math.ceil(stars.length / 7);
  const [manual, setPage] = useState<number | null>(null);
  const [hover, setHover] = useState<number | null>(null);
  const page = Math.max(0, Math.min(pages - 1, manual ?? current));
  const rand = randomSky(seed + page);
  const group = stars.slice(page * 7, page * 7 + 7).map((star, i) => ({
    ...star,
    id: page * 7 + i,
    x: 161 + (i + (7 - Math.min(7, stars.length - page * 7)) / 2) * 45,
    y: 56 + rand() * 40 + (i % 2) * 15,
  }));
  const point =
    group.find((s) => s.id === hover) ??
    group.find((s) => s.id === active) ??
    group[0];
  const path = group.map((s) => s.x + "," + s.y).join(" ");
  const step = (n: number) => {
    setHover(null);
    setPage(n === current ? null : n);
  };
  return (
    <div className="lake" data-quiet={p.quiet} data-testid="star-lake">
      <Night seed={seed} art={p.art} />
      {p.shower > 0 && (
        <div key={p.shower} className="lake-rain" aria-hidden="true">
          {Array.from({ length: 9 }, (_, i) => (
            <i
              key={i}
              style={{
                left: 95 + i * 44,
                top: 7 + ((i * 23) % 69),
                animationDelay: i * 0.085 + "s",
              }}
            />
          ))}
        </div>
      )}
      <div className="lake-title">
        <Sparkles /> Hồ Sao <span>{p.title || "Chưa có bài hát"}</span>
        <button onClick={p.close} aria-label="Đóng Hồ Sao">
          <X />
        </button>
      </div>
      <svg className="lake-map" viewBox="0 0 484 286" aria-hidden="true">
        <polyline
          points={path}
          stroke="#f4e4ff88"
          strokeDasharray="3 4"
          fill="none"
        />
        <polyline
          points={group
            .filter((s) => s.id <= active)
            .map((s) => s.x + "," + s.y)
            .join(" ")}
          stroke="#ffefcc"
          fill="none"
        />
      </svg>
      {group.map((s) => (
        <button
          key={s.id}
          className="lake-star"
          style={{ left: s.x, top: s.y }}
          data-testid="lake-star"
          aria-current={s.id === active ? "true" : undefined}
          aria-label={formatDuration(s.time) + " · " + (s.label || "Mốc nhạc")}
          aria-disabled={!p.seekable}
          onMouseEnter={() => setHover(s.id)}
          onMouseLeave={() => setHover(null)}
          onFocus={() => setHover(s.id)}
          onBlur={() => setHover(null)}
          onClick={() => {
            if (p.seekable) {
              p.seek(s.time);
              setPage(null);
              setHover(null);
            }
          }}
        >
          <span>✦</span>
        </button>
      ))}
      <div className="lake-caption">
        <strong title={point?.label}>
          {point?.label ||
            (point
              ? formatDuration(point.time)
              : "Mở một bài nhạc để thắp sao")}
        </strong>
        <small>
          {point
            ? p.seekable
              ? hover != null
                ? formatDuration(point.time) + " · Bấm để tua"
                : "Chọn một ngôi sao để tua"
              : "Trình phát chưa hỗ trợ tua"
            : "Chạm vào pet để gọi mưa sao băng"}
        </small>
      </div>
      <div className="lake-controls">
        <button
          onClick={p.toggle}
          disabled={!p.title}
          aria-label={p.playing ? "Tạm dừng" : "Phát"}
        >
          {p.playing ? <Pause /> : <Play />}
        </button>
        <time>
          {formatDuration(p.seconds)} / {formatDuration(p.duration)}
        </time>
        {pages > 1 && (
          <>
            <button
              disabled={page === 0}
              aria-label="Chòm sao trước"
              onClick={() => step(page - 1)}
            >
              <ChevronLeft />
            </button>
            <button
              className="lake-page"
              title="Theo câu đang phát"
              onClick={() => step(current)}
            >
              {page + 1} / {pages}
            </button>
            <button
              disabled={page >= pages - 1}
              aria-label="Chòm sao sau"
              onClick={() => step(page + 1)}
            >
              <ChevronRight />
            </button>
          </>
        )}
        <button
          className="lake-meteor"
          aria-label="Gọi mưa sao băng"
          title="Mưa sao băng"
          onClick={p.summon}
        >
          <Sparkles />
        </button>
      </div>
    </div>
  );
}
