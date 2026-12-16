import { memo, useRef, useEffect, useState } from "react";
import {
  MoonStar,
  X,
  Timer,
  ChevronRight,
  AudioLines,
  FoldVertical,
  BellRing,
  Cpu,
  MemoryStick,
  Check,
} from "lucide-react";
import type { Prefs } from "../utils/prefs";
import { formatFocusCountdown } from "../utils/focusTimer";
import type { SkyAtmosphere } from "../utils/soundscape";

const RAIN_STREAKS = [
  [22, 18, 12],
  [54, 42, 14],
  [86, 22, 11],
  [118, 52, 13],
  [148, 28, 12],
  [176, 48, 14],
  [36, 92, 13],
  [74, 114, 12],
  [108, 96, 14],
  [140, 118, 11],
  [168, 98, 13],
  [24, 146, 12],
  [66, 158, 11],
  [124, 152, 13],
  [162, 148, 12],
] as const;

export const Sky = memo(function Sky({
  stars,
  atmosphere,
}: {
  stars: boolean;
  atmosphere?: SkyAtmosphere;
}) {
  const rain = atmosphere?.rain ?? 0;
  const fire = atmosphere?.fire ?? 0;
  const wind = atmosphere?.wind ?? 0;
  return (
    <svg
      preserveAspectRatio="none"
      className="habitat"
      data-rain={rain > 0.02 ? "true" : "false"}
      data-fire={fire > 0.02 ? "true" : "false"}
      data-wind={wind > 0.12 ? "true" : "false"}
      viewBox="0 0 202 266"
      aria-hidden="true"
    >
      <defs>
        <linearGradient id="dusk" x1="0" y1="0" x2=".25" y2="1">
          <stop stopColor="var(--ink)" />
          <stop offset=".34" stopColor="var(--sky)" />
          <stop offset=".69" stopColor="var(--horizon)" />
          <stop offset="1" stopColor="var(--hill-mid)" />
        </linearGradient>
        <radialGradient id="moonlight">
          <stop stopColor="#fff5de" stopOpacity=".40" />
          <stop offset="1" stopColor="#fff5de" stopOpacity="0" />
        </radialGradient>
        <radialGradient id="hearthglow" cx="50%" cy="100%" r="72%">
          <stop stopColor="#ffae68" stopOpacity=".58" />
          <stop offset=".55" stopColor="#ff8946" stopOpacity=".22" />
          <stop offset="1" stopColor="#ff8946" stopOpacity="0" />
        </radialGradient>
        <path
          id="pine"
          d="M0 0l-5 13 3-1-6 11 4-1-7 12 10-2v6h2v-6l10 2-7-12 4 1-6-11 3 1Z"
        />
        <path id="shine" d="M0-6Q.6-.6 4 0Q.6.5 0 6Q-.6.5-4 0Q-.6-.6 0-6" />
      </defs>
      <path fill="url(#dusk)" d="M0 0h202v266H0z" />
      <circle cx="39" cy="78" r="64" fill="url(#moonlight)" />
      <path fill="#fff2cd" d="M43 62a16 16 0 1 0 11 23A14.5 14.5 0 0 1 43 62" />
      {stars && (
        <g fill="#fff9e7">
          {Array.from({ length: 58 }, (_, i) => (
            <circle
              key={i}
              cx={((i + 3) * 83) % 191}
              cy={6 + (((i * i + 4) * 29) % 142)}
              r={(i % 4) * 0.24 + 0.34}
              style={{ animationDelay: -i * 0.51 + "s" }}
            />
          ))}
          {[
            [16, 104],
            [69, 56],
            [96, 80],
            [151, 59],
            [169, 100],
            [53, 67],
          ].map(([x, y], i) => (
            <use
              key={x}
              href="#shine"
              x={x}
              y={y}
              style={{ animationDelay: -i * 0.77 + "s" }}
            />
          ))}
          <path className="comet" d="M0 0L36 -15L2 1Z" />
        </g>
      )}
      <g className="wisps" fill="#ffebf1" opacity=".27">
        <path d="M-30 123q17-7 25-5q20-15 36-4q15 0 21 5l30 4Z" />
        <path d="M104 94l24-3q12-9 19-6q13-12 30 1l29 8Z" />
      </g>
      <path
        fill="var(--hill-far)"
        d="M0 137l27 14 28-17 25 8 18-10 35 15 28-22 12 3 29-21v160H0Z"
      />
      <path
        fill="var(--hill-mid)"
        d="M0 155q14-5 38 10t58 0l45-16 12 2 49-22v137H0Z"
      />
      <g fill="var(--hill-near)">
        {Array.from({ length: 21 }, (_, i) => (
          <use
            key={i}
            href="#pine"
            transform={`translate(${i * 10} ${140 + Math.sin(i / 6) * 39 + ((i * 13) % 19)}) scale(${0.6 + (i % 5) * 0.22})`}
          />
        ))}
        <path d="M0 179Q100 229 202 166V266H0Z" />
      </g>
      {fire > 0.02 && (
        <ellipse
          className="sky-fire-glow"
          cx="98"
          cy="248"
          rx="108"
          ry="84"
          fill="url(#hearthglow)"
          style={{ opacity: Math.min(0.82, fire * 0.9) }}
        />
      )}
      {rain > 0.02 && (
        <g
          className="sky-rain"
          style={{ opacity: Math.min(0.75, 0.22 + rain * 0.65) }}
        >
          {RAIN_STREAKS.map(([x, y, len], i) => (
            <line
              key={i}
              x1={x}
              y1={y}
              x2={x - len * 0.42}
              y2={y + len}
              style={{ animationDelay: `${-(i * 0.13).toFixed(2)}s` }}
            />
          ))}
        </g>
      )}
    </svg>
  );
});

type Stats = { cpu: number; ram: number };
export function Meter({
  name,
  values,
  tint,
}: {
  name: "CPU" | "RAM";
  values: number[];
  tint: string;
}) {
  const points = values
    .map((v, i) =>
      [
        values.length <= 1 ? 106 : 1 + (i * 105) / (values.length - 1),
        23 - v * 0.21,
      ].join(","),
    )
    .join(" ");
  const Icon = name === "CPU" ? Cpu : MemoryStick;
  return (
    <div className="meter" style={{ color: tint }}>
      <div>
        <Icon />
        {name}
        <b>{Math.round(values.at(-1) ?? 0)}%</b>
      </div>
      <svg viewBox="0 0 108 26">
        <polyline
          points={points}
          stroke="currentColor"
          strokeWidth="1.8"
          fill="none"
          strokeLinejoin="round"
        />
        {values.length > 1 && (
          <polygon
            points={"1,26 " + points + " 106,26"}
            fill="currentColor"
            opacity=".12"
          />
        )}
        <circle
          cx="106"
          cy={23 - (values.at(-1) ?? 0) * 0.21}
          r="2"
          fill="currentColor"
        />
      </svg>
    </div>
  );
}
export function useStats(cpu: number, ram: number, native: boolean) {
  const [series, set] = useState<Stats[]>([]);
  const last = useRef({ cpu, ram });
  last.current = { cpu, ram };
  useEffect(() => {
    if (!native) return;
    const id = setInterval(
      () => set((prev) => [...prev.slice(-30), last.current]),
      1000,
    );
    return () => clearInterval(id);
  }, [native]);
  return series;
}

type Props = {
  series: Stats[];
  native: boolean;
  prefs: Prefs;
  save: (prefs: Prefs) => void;
  remaining: number;
  setSleep: (m: number) => void;
  focus: () => void;
  focusText: string;
  status: string;
};
export const Hub = memo(function Hub({
  series,
  native,
  prefs,
  save,
  remaining,
  setSleep,
  focus,
  focusText,
  status,
}: Props) {
  return (
    <div className="hub-view">
      {native ? (
        <div className="meters">
          <Meter
            name="CPU"
            values={series.map((x) => x.cpu)}
            tint="var(--accent)"
          />
          <Meter name="RAM" values={series.map((x) => x.ram)} tint="#87e3c9" />
        </div>
      ) : (
        <button className="focus-link" onClick={focus}>
          <Timer />
          Tập trung <b>{focusText}</b>
          <ChevronRight />
        </button>
      )}
      <div className="sleep-line">
        <MoonStar />
        {remaining > 0 ? "Dừng nhạc sau" : "Hẹn dừng nhạc"}
        <b>{remaining > 0 ? formatFocusCountdown(remaining) : status}</b>
      </div>
      <div className="sleeps">
        {[15, 30, 60].map((m) => (
          <button key={m} onClick={() => setSleep(m)}>
            {m} phút
          </button>
        ))}
        {remaining > 0 && (
          <button title="Hủy hẹn giờ" onClick={() => setSleep(0)}>
            <X />
          </button>
        )}
      </div>
      <div className="shortcuts">
        {(
          [
            ["dance", "Theo nhạc", "Pet gật đầu theo âm trầm", AudioLines],
            ["peek", "Báo bài", "Hiện bài mới và xem tên bài khi rê chuột", BellRing],
            ["fold", "Tự gập", "Thu gọn sau " + prefs.foldSeconds + " giây khi rời đảo", FoldVertical],
          ] as const
        ).map(([key, label, title, Icon]) => (
          <button
            key={key}
            title={title}
            aria-pressed={prefs[key]}
            onClick={() => save({ ...prefs, [key]: !prefs[key] })}
          >
            <Icon />
            {label}
            {prefs[key] && <Check className="check" />}
          </button>
        ))}
      </div>
    </div>
  );
});
