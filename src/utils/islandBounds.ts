export interface Bounds {
  width: number;
  height: number;
  radius: number;
  pillWidth: number;
  docked: boolean;
}

// The WebView paints intermediate frames. Reserve space before growing and
// release it on completion, including when a transition reverses midway.
export function envelope(old: Bounds, next: Bounds): Bounds {
  return {
    width: Math.max(old.width, next.width),
    height: Math.max(old.height, next.height),
    radius: Math.min(old.radius, next.radius),
    pillWidth: Math.max(old.pillWidth, next.pillWidth),
    docked: old.docked || next.docked,
  };
}

export function sameBounds(a: Bounds, b: Bounds) {
  return a.width === b.width && a.height === b.height && a.radius === b.radius &&
    a.pillWidth === b.pillWidth && a.docked === b.docked;
}
