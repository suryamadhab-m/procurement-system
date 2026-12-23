import { useEffect, useState } from "react";
import { formatINR } from "../../lib/format";

// Rolls a number up from 0 when it first appears. <CountUp value={486150} money /> or <CountUp value={29} suffix="%" />
export default function CountUp({ value, money = false, suffix = "", duration = 1000 }) {
  const target = Number(value ?? 0);
  const [shown, setShown] = useState(0);

  useEffect(() => {
    // People who turned off animations in Windows see the final number straight away.
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
      setShown(target);
      return;
    }
    let frame;
    const start = performance.now();
    const tick = (now) => {
      const p = Math.min(1, (now - start) / duration);
      setShown(target * (1 - Math.pow(1 - p, 3))); // fast at first, then slows down
      if (p < 1) frame = requestAnimationFrame(tick);
    };
    frame = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(frame);
  }, [target, duration]);

  return <>{money ? formatINR(shown, 0) : Math.round(shown).toLocaleString("en-IN") + suffix}</>;
}