import { useRef, useEffect } from "react";
import { mount } from "./rig";
type Props = { happy: boolean; open: boolean; speed: number };
export function Pet(props: Props) {
  const ref = useRef<HTMLCanvasElement>(null);
  const options = useRef(props);
  options.current = props;
  useEffect(() => mount(ref.current!, options), []);
  return (
    <canvas ref={ref} aria-label="Mèo cáo mũ cá mập" width={160} height={146} />
  );
}
