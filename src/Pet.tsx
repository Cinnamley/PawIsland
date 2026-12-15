import { useRef, useEffect } from "react";
import { mount } from "./rig";
import type { PetMood } from "./utils/petMood";
import type { AiActivityStatus } from "./utils/aiActivity";

export interface GlobalGaze {
  x: number;
  y: number;
  active: boolean;
}

export interface PetProps {
  bass: { current: number };
  dance: boolean;
  happy: boolean;
  open: boolean;
  speed: number;
  calm: boolean;
  mood: PetMood;
  gaze: GlobalGaze | null;
  celebrateTick: number;
  accent: string;
  aiStatus?: AiActivityStatus | null;
}

export function Pet(props: PetProps) {
  const ref = useRef<HTMLCanvasElement>(null);
  const options = useRef(props);
  options.current = props;
  useEffect(() => mount(ref.current!, options), []);
  return (
    <canvas
      ref={ref}
      aria-label="Mèo cáo mũ cá mập"
      data-testid="pet-canvas"
      data-mood={props.mood}
      data-calm={props.calm ? "true" : "false"}
      data-ai-status={props.aiStatus ?? "off"}
      width={192}
      height={176}
    />
  );
}
