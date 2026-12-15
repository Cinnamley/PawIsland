import { memo, useEffect, useId, useState } from "react";
import { motion } from "motion/react";

// A small, self-contained sleeve illustration for tracks without artwork.
export const Tide = memo(function Tide({ stars = true }: { stars?: boolean }) {
  const id = useId().replaceAll(":", "");
  return (
    <svg
      className="tide"
      aria-hidden="true"
      viewBox="0 0 240 240"
      preserveAspectRatio="xMidYMid slice"
    >
      <defs>
        <linearGradient id={id + "sky"} x2="0" y2="1">
          <stop stopColor="#101735" />
          <stop offset=".54" stopColor="#5363a2" />
          <stop offset=".83" stopColor="#e0909e" />
          <stop offset="1" stopColor="#ffcd91" />
        </linearGradient>
        <linearGradient id={id + "sea"} x2=".2" y2="1">
          <stop stopColor="#706498" />
          <stop offset=".42" stopColor="#354374" />
          <stop offset="1" stopColor="#0a132c" />
        </linearGradient>
        <radialGradient id={id + "glow"}>
          <stop stopColor="#fff1ab" stopOpacity=".68" />
          <stop offset="1" stopColor="#ffcb91" stopOpacity="0" />
        </radialGradient>
      </defs>
      <path fill={"url(#" + id + "sky)"} d="M0 0H240V156H0Z" />
      <circle cx="149" cy="97" r="91" fill={"url(#" + id + "glow)"} />
      {stars &&
        Array.from({ length: 65 }, (_, i) => (
          <circle
            key={i}
            cx={(i * 79 + 19) % 240}
            cy={(i * i * 37 + 11 * i + 8) % 109}
            r={i % 9 === 0 ? 1 : 0.55}
            opacity={0.35 + (i % 5) * 0.14}
            fill="#fff5d2"
          />
        ))}
      <circle cx="149" cy="97" r="34" fill="#fff1c3" />
      <path
        d="M66 40l2 8 7 2-7 1-2 9-1-9-8-1 8-2zM203 22l1 5 5 1-5 1-1 5-1-5-4-1 4-1z"
        fill="#fff4d9"
      />
      <path
        d="M7 106l74-4 23 1 40 3zM116 119l77-6 46 3zM29 87l18-1 67 2z"
        fill="#ffe1cb"
        opacity=".55"
      />
      <path
        d="M0 119l20 8 15-4 7 4 14-2 38 16 11-1 17 9 28-9 11 2 35-20 7 2 24-15 13-3v55H0Z"
        fill="#735877"
      />
      <path
        d="M0 109l16 9 5-2 20 18 16 2 25 12 28 7 64-6 23-9 6-7 12 2 25-10v40H0Z"
        fill="#343459"
      />
      <path fill={"url(#" + id + "sea)"} d="M0 153H240V240H0Z" />
      {Array.from({ length: 55 }, (_, i) => (
        <path
          key={i}
          d={`M${(i * 83) % 235} ${154 + ((i * 17) % 83)}h${3 + (i % 20)}`}
          stroke="#bbb7e9"
          opacity=".35"
          strokeWidth=".8"
        />
      ))}
      {Array.from({ length: 29 }, (_, i) => (
        <path
          key={i}
          d={`M${140 + Math.sin(i * 27) * 13 - i * 0.48} ${155 + i * 2.5}h${8 + ((i * 13) % 26)}`}
          stroke="#ffda99"
          opacity={0.94 - i * 0.026}
          strokeWidth="1.6"
        />
      ))}
      <g className="skiff">
        <path
          fill="#fff3d8"
          d="M112 126l-2 51H86Q103 161 112 126M115 139l15 35h-15Z"
        />
        <path fill="#171e37" d="M83 179h50l-8 6H92ZM113 123h1v59h-1z" />
        <path fill="#ff8059" d="M114 123l11 3-11 3z" />
      </g>
      <path
        fill="#121c38"
        d="M0 148l29 12 14 19 20 3 17 11-34 4 47 26-93 7zM240 169l-22 12-8 14-28 7 38 4-23 12 43 5z"
      />
      <path
        fill="#090f23"
        d="M0 193l61 32 49 7 23 8H0ZM240 196l-22 8-16 14-46 9-20 13h104Z"
      />
    </svg>
  );
});

export function Record({
  art,
  playing,
  name,
  open,
}: {
  art?: string;
  playing: boolean;
  name: string;
  open: () => void;
}) {
  const [failed, setFailed] = useState(false);
  useEffect(() => setFailed(false), [art]);
  return (
    <motion.button
      type="button"
      className="record"
      aria-label="Mở lời bài hát từ bìa đĩa"
      title="Xem lời bài hát"
      initial={{ opacity: 0, x: -12 }}
      animate={{ opacity: 1, x: 0 }}
      exit={{ opacity: 0, x: -20 }}
      transition={{ duration: 0.26 }}
      onClick={open}
    >
      <span className={"disc" + (playing ? " turning" : "")}>
        <i />
      </span>
      <motion.span
        key={name}
        className="jacket"
        initial={{ opacity: 0, rotate: -5, y: 9 }}
        animate={{ opacity: 1, rotate: 0, y: 0 }}
      >
        {art && !failed ? (
          <img
            src={art}
            alt=""
            onError={() => setFailed(true)}
            referrerPolicy="no-referrer"
          />
        ) : (
          <Tide />
        )}
      </motion.span>
    </motion.button>
  );
}

// Sample a tiny image once per cover. Only local, readable art can influence the UI.
export function useSleeveColor(src?: string) {
  const [color, setColor] = useState<string>();
  useEffect(() => {
    setColor(undefined);
    if (!src || !/^(data:image|blob:)/.test(src)) return;
    const img = new Image();
    img.onload = () => {
      const ctx = document.createElement("canvas").getContext("2d");
      if (!ctx) return;
      try {
        ctx.drawImage(img, 0, 0, 16, 16);
        const data = ctx.getImageData(0, 0, 16, 16).data;
        const bins = Array.from({ length: 12 }, () => [0, 0, 0, 0]);
        for (let i = 0; i < data.length; i += 4) {
          const r = data[i],
            g = data[i + 1],
            b = data[i + 2];
          const hi = Math.max(r, g, b),
            s = hi - Math.min(r, g, b);
          if (data[i + 3] < 128 || s < 24 || hi < 50) continue;
          const h =
            hi === r
              ? (g - b) / s
              : hi === g
                ? 2 + (b - r) / s
                : 4 + (r - g) / s;
          const bin = bins[(Math.round(h * 2) + 12) % 12];
          bin[0] += s;
          bin[1] += s * r;
          bin[2] += s * g;
          bin[3] += s * b;
        }
        const [weight, ...rgb] = bins.sort((a, b) => b[0] - a[0])[0];
        if (weight)
          setColor(
            "rgb(" + rgb.map((x) => Math.round(x / weight)).join(" ") + ")",
          );
      } catch {
        setColor(undefined);
      }
    };
    img.src = src;
    return () => {
      img.onload = null;
    };
  }, [src]);
  return color;
}
