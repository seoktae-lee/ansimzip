import { useEffect } from "react";

export function StartupScreenDismiss() {
  useEffect(() => {
    const startup = document.getElementById("startup-screen");
    if (!startup) return;

    let removal: number | undefined;
    let secondFrame: number | undefined;
    const firstFrame = window.requestAnimationFrame(() => {
      secondFrame = window.requestAnimationFrame(() => {
        startup.setAttribute("aria-hidden", "true");
        startup.classList.add("opacity-0", "pointer-events-none");
        removal = window.setTimeout(() => startup.remove(), 220);
      });
    });

    return () => {
      window.cancelAnimationFrame(firstFrame);
      if (secondFrame !== undefined) window.cancelAnimationFrame(secondFrame);
      if (removal !== undefined) window.clearTimeout(removal);
    };
  }, []);

  return null;
}
