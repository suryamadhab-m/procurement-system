import { useEffect, useRef } from "react";

// Live background: dots drift slowly and link up with thin lines when they come close, like a
// supply network forming and changing. Amber dots are hubs. Dots near the mouse also link to it.
// Drawn on a canvas behind every page (no library). Light on the computer:
// ~30 frames a second, pauses while the tab is hidden, still picture if animations are turned off.
const LINK_DISTANCE = 140;     // px: dots closer than this get a line
const MOUSE_DISTANCE = 170;
const NAVY = "15, 26, 43";
const AMBER = "233, 162, 59";

export default function LiveBackground() {
  const canvasRef = useRef(null);

  useEffect(() => {
    const canvas = canvasRef.current;
    const ctx = canvas?.getContext("2d");
    if (!ctx) return undefined;

    const reduced = window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;
    let width = 0;
    let height = 0;
    let dots = [];
    let frame = 0;
    let last = 0;
    const mouse = { x: -9999, y: -9999 };

    const makeDots = () => {
      // About one dot per 16,000 px² of screen, between 35 and 95
      const count = Math.max(35, Math.min(95, Math.round((width * height) / 16000)));
      dots = Array.from({ length: count }, (_, i) => ({
        x: Math.random() * width,
        y: Math.random() * height,
        vx: (Math.random() - 0.5) * 0.55,
        vy: (Math.random() - 0.5) * 0.55,
        hub: i % 6 === 0,
      }));
    };

    const resize = () => {
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      width = window.innerWidth;
      height = window.innerHeight;
      canvas.width = Math.round(width * dpr);
      canvas.height = Math.round(height * dpr);
      canvas.style.width = `${width}px`;
      canvas.style.height = `${height}px`;
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      makeDots();
    };

    const draw = () => {
      ctx.clearRect(0, 0, width, height);
      ctx.lineWidth = 1;

      for (let i = 0; i < dots.length; i++) {
        const a = dots[i];
        for (let j = i + 1; j < dots.length; j++) {
          const b = dots[j];
          const dx = a.x - b.x;
          const dy = a.y - b.y;
          const distance = Math.sqrt(dx * dx + dy * dy);
          if (distance < LINK_DISTANCE) {
            const strength = 1 - distance / LINK_DISTANCE;
            const amber = a.hub && b.hub;
            ctx.strokeStyle = amber
              ? `rgba(${AMBER}, ${(0.45 * strength).toFixed(3)})`
              : `rgba(${NAVY}, ${(0.16 * strength).toFixed(3)})`;
            ctx.beginPath();
            ctx.moveTo(a.x, a.y);
            ctx.lineTo(b.x, b.y);
            ctx.stroke();
          }
        }
        // Link to the mouse
        const mx = a.x - mouse.x;
        const my = a.y - mouse.y;
        const toMouse = Math.sqrt(mx * mx + my * my);
        if (toMouse < MOUSE_DISTANCE) {
          ctx.strokeStyle = `rgba(${AMBER}, ${(0.4 * (1 - toMouse / MOUSE_DISTANCE)).toFixed(3)})`;
          ctx.beginPath();
          ctx.moveTo(a.x, a.y);
          ctx.lineTo(mouse.x, mouse.y);
          ctx.stroke();
        }
      }

      for (const d of dots) {
        if (d.hub) {
          // soft glow behind the amber hubs
          const glow = ctx.createRadialGradient(d.x, d.y, 0, d.x, d.y, 10);
          glow.addColorStop(0, `rgba(${AMBER}, 0.35)`);
          glow.addColorStop(1, `rgba(${AMBER}, 0)`);
          ctx.fillStyle = glow;
          ctx.beginPath();
          ctx.arc(d.x, d.y, 10, 0, Math.PI * 2);
          ctx.fill();
        }
        ctx.fillStyle = d.hub ? `rgba(${AMBER}, 0.9)` : `rgba(${NAVY}, 0.32)`;
        ctx.beginPath();
        ctx.arc(d.x, d.y, d.hub ? 3.4 : 2, 0, Math.PI * 2);
        ctx.fill();
      }
    };

    const move = () => {
      for (const d of dots) {
        d.x += d.vx;
        d.y += d.vy;
        // bounce softly at the edges
        if (d.x < 0 || d.x > width) d.vx *= -1;
        if (d.y < 0 || d.y > height) d.vy *= -1;
        d.x = Math.max(0, Math.min(width, d.x));
        d.y = Math.max(0, Math.min(height, d.y));
      }
    };

    const tick = (time) => {
      frame = requestAnimationFrame(tick);
      if (document.hidden || time - last < 33) return;
      last = time;
      move();
      draw();
    };

    const onMouse = (event) => {
      mouse.x = event.clientX;
      mouse.y = event.clientY;
    };
    const onLeave = () => {
      mouse.x = -9999;
      mouse.y = -9999;
    };

    resize();
    window.addEventListener("resize", resize);
    if (reduced) {
      draw();
    } else {
      window.addEventListener("mousemove", onMouse);
      document.addEventListener("mouseleave", onLeave);
      frame = requestAnimationFrame(tick);
    }
    return () => {
      cancelAnimationFrame(frame);
      window.removeEventListener("resize", resize);
      window.removeEventListener("mousemove", onMouse);
      document.removeEventListener("mouseleave", onLeave);
    };
  }, []);

  return (
    <canvas
      ref={canvasRef}
      aria-hidden="true"
      style={{ position: "fixed", inset: 0, zIndex: -1, pointerEvents: "none" }}
    />
  );
}
