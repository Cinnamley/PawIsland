import type { AiSourceId } from "../utils/aiActivity";

interface AiSourceIconProps {
  source: AiSourceId;
  className?: string;
}

export function AiSourceIcon({ source, className }: AiSourceIconProps) {
  if (source === "codex") {
    return (
      <svg
        viewBox="0 0 20 20"
        fill="none"
        className={className}
        aria-hidden="true"
      >
        <rect
          x="2.25"
          y="3.25"
          width="15.5"
          height="13.5"
          rx="3.5"
          stroke="currentColor"
          strokeWidth="1.5"
        />
        <path
          d="M6.5 8.25L8.75 10L6.5 11.75"
          stroke="currentColor"
          strokeWidth="1.5"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
        <path
          d="M10.75 12H13.5"
          stroke="currentColor"
          strokeWidth="1.5"
          strokeLinecap="round"
        />
      </svg>
    );
  }

  return (
    <svg
      viewBox="0 0 20 20"
      fill="none"
      className={className}
      aria-hidden="true"
    >
      <path
        d="M5.2 14.8L10 4.4L14.8 14.8"
        stroke="currentColor"
        strokeWidth="1.55"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <path
        d="M4.2 11.5C6.8 9.9 13.2 9.9 15.8 11.5"
        stroke="currentColor"
        strokeWidth="1.45"
        strokeLinecap="round"
      />
      <circle cx="10" cy="4.4" r="1.25" fill="currentColor" />
    </svg>
  );
}
