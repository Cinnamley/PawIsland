import { useMemo } from "react";

interface AndroidNightSkyProps {
  accent: string;
  ink: string;
  sky: string;
  horizon: string;
  hillFar: string;
  hillMid: string;
  hillNear: string;
  stars: boolean;
  height: number;
  transparency: number;
}

/** Exact port of mobile/app/src/main/java/com/cinnamley/pawisland/NightSky.java */
export function AndroidNightSky({
  ink,
  sky,
  horizon,
  hillFar,
  hillMid,
  hillNear,
  stars,
  height,
  transparency,
}: AndroidNightSkyProps) {
  const starDots = useMemo(() => {
    const list: Array<{ x: number; y: number; r: number }> = [];
    for (let i = 0; i < 58; i++) {
      list.push({
        x: ((i + 3) * 83) % 191,
        y: 6 + (((i * i + 4) * 29) % 142),
        r: 0.34 + (i % 4) * 0.24,
      });
    }
    return list;
  }, []);

  const pinePath = useMemo(() => {
    const parts: string[] = [];
    for (let i = 0; i < 21; i++) {
      const x = i * 10;
      const y = 140 + 39 * Math.sin(i / 6) + ((i * 13) % 19);
      const s = 0.6 + (i % 5) * 0.22;
      for (let k = 0; k < 3; k++) {
        const w = (5 + 3 * k) * s;
        const top = y + 10 * k * s;
        parts.push(
          `M${x.toFixed(1)},${top.toFixed(1)}L${(x + w).toFixed(1)},${(top + 14 * s).toFixed(1)}L${(x - w).toFixed(1)},${(top + 14 * s).toFixed(1)}Z`,
        );
      }
      parts.push(
        `M${(x - s).toFixed(1)},${(y + 31 * s).toFixed(1)}h${(2 * s).toFixed(1)}V266h${(-2 * s).toFixed(1)}Z`,
      );
    }
    parts.push("M0,179Q100,229 202,166L202,266L0,266Z");
    return parts.join("");
  }, []);

  const idSuffix = useMemo(
    () => Math.random().toString(36).slice(2, 8),
    [],
  );
  const duskId = `ns-dusk-${idSuffix}`;
  const glowId = `ns-glow-${idSuffix}`;
  const maskId = `ns-mask-${idSuffix}`;
  const maskGradId = `ns-mg-${idSuffix}`;
  const moonMaskId = `ns-moon-${idSuffix}`;
  const opacity = Math.max(0, Math.min(1, (100 - transparency) / 100));

  return (
    <svg
      className="android-night-sky"
      viewBox="0 0 202 266"
      preserveAspectRatio="none"
      style={{ width: 202, height, opacity }}
      aria-hidden="true"
    >
      <defs>
        <linearGradient id={duskId} x1="0" y1="0" x2="50" y2="266" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor={ink} />
          <stop offset="0.34" stopColor={sky} />
          <stop offset="0.69" stopColor={horizon} />
          <stop offset="1" stopColor={hillMid} />
        </linearGradient>
        <radialGradient id={glowId} cx="39" cy="78" r="64" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor="#fff5de" stopOpacity="0.4" />
          <stop offset="1" stopColor="#fff5de" stopOpacity="0" />
        </radialGradient>
        <linearGradient id={maskGradId} x1="68" y1="0" x2="202" y2="0" gradientUnits="userSpaceOnUse">
          <stop offset="0" stopColor="#fff" stopOpacity="1" />
          <stop offset="1" stopColor="#fff" stopOpacity="0" />
        </linearGradient>
        <mask id={maskId}>
          <rect x="0" y="0" width="202" height="266" fill={`url(#${maskGradId})`} />
        </mask>
        <mask id={moonMaskId}>
          <rect x="0" y="0" width="202" height="266" fill="#fff" />
          <circle cx="50" cy="72" r="15" fill="#000" />
        </mask>
      </defs>

      <g mask={`url(#${maskId})`}>
        <rect x="0" y="0" width="202" height="266" fill={`url(#${duskId})`} />
        <circle cx="39" cy="78" r="64" fill={`url(#${glowId})`} />
        <circle cx="39" cy="78" r="16" fill="#fff2cd" mask={`url(#${moonMaskId})`} />
        {stars &&
          starDots.map((d, i) => (
            <circle key={i} cx={d.x} cy={d.y} r={d.r} fill="#fff2cd" />
          ))}
        <ellipse cx="11" cy="119" rx="44" ry="3" fill="#ffebf1" fillOpacity="0.22" />
        <ellipse cx="152" cy="92" rx="42" ry="3" fill="#ffebf1" fillOpacity="0.22" />
        <polygon
          points="0,137 27,151 55,134 80,142 98,132 133,147 161,125 173,128 202,107 202,266 0,266"
          fill={hillFar}
        />
        <path
          d="M0,155Q14,150 38,165Q62,180 96,165L141,149L153,151L202,129L202,266L0,266Z"
          fill={hillMid}
        />
        <path d={pinePath} fill={hillNear} />
      </g>
    </svg>
  );
}
