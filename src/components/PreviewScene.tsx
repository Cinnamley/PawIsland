interface PreviewSceneProps {
  stars: boolean;
  calm: boolean;
}

const SKY_STARS = [
  { x: 11, y: 18, r: 1.3, o: 0.72, d: 0 },
  { x: 19, y: 29, r: 0.9, o: 0.5, d: 1.1 },
  { x: 27, y: 12, r: 1.1, o: 0.62, d: 0.4 },
  { x: 35, y: 25, r: 0.8, o: 0.44, d: 2.0 },
  { x: 64, y: 14, r: 1.2, o: 0.66, d: 0.8 },
  { x: 72, y: 26, r: 0.9, o: 0.48, d: 1.7 },
  { x: 83, y: 17, r: 1.4, o: 0.76, d: 0.3 },
  { x: 89, y: 32, r: 1.0, o: 0.52, d: 1.4 },
  { x: 15, y: 41, r: 0.8, o: 0.36, d: 2.3 },
  { x: 92, y: 22, r: 0.85, o: 0.45, d: 0.9 },
];

export function PreviewScene({ stars, calm }: PreviewSceneProps) {
  return (
    <div
      className={"scene" + (calm ? " calm" : "")}
      aria-hidden="true"
    >
      <div className="scene-sky" />

      {stars && (
        <svg
          className="scene-stars"
          viewBox="0 0 100 60"
          preserveAspectRatio="xMidYMid slice"
        >
          {SKY_STARS.map((s, i) => (
            <circle
              key={i}
              cx={s.x}
              cy={s.y}
              r={s.r * 0.17}
              fill="#fffaf2"
              opacity={s.o}
              style={{ animationDelay: `${s.d}s` }}
            />
          ))}
        </svg>
      )}

      <div className="scene-orb" />

      <svg
        className="scene-ridge far"
        viewBox="0 0 1440 360"
        preserveAspectRatio="none"
      >
        <path d="M0,210 C220,145 430,152 670,206 C920,262 1170,136 1440,185 L1440,360 L0,360 Z" />
      </svg>

      <div className="scene-mist" />

      <svg
        className="scene-ridge mid"
        viewBox="0 0 1440 320"
        preserveAspectRatio="none"
      >
        <path d="M0,175 C270,115 510,224 810,182 C1080,144 1270,118 1440,156 L1440,320 L0,320 Z" />
      </svg>

      <svg
        className="scene-ridge near"
        viewBox="0 0 1440 260"
        preserveAspectRatio="none"
      >
        <path d="M0,152 C290,196 570,104 920,148 C1170,180 1320,136 1440,146 L1440,260 L0,260 Z" />
      </svg>
    </div>
  );
}
