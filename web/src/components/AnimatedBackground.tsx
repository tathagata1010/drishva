/**
 * Ambient, GPU-friendly animated background used across every page (mounted once in the root
 * layout). Layered drifting aurora blobs + a faint grid + a vignette. Pure CSS transforms/opacity
 * so it stays smooth; respects prefers-reduced-motion via globals.css.
 */
export default function AnimatedBackground() {
  return (
    <div aria-hidden className="pointer-events-none fixed inset-0 -z-10 overflow-hidden">
      {/* faint grid */}
      <div
        className="absolute inset-0 opacity-[0.04]"
        style={{
          backgroundImage:
            "linear-gradient(var(--foreground) 1px, transparent 1px), linear-gradient(90deg, var(--foreground) 1px, transparent 1px)",
          backgroundSize: "48px 48px",
        }}
      />

      {/* drifting aurora blobs */}
      <div
        className="absolute -left-[12%] -top-[18%] h-[60vh] w-[60vh] rounded-full blur-[130px]"
        style={{
          background: "radial-gradient(circle, rgba(109,94,252,0.38), transparent 70%)",
          animation: "aurora-a 20s ease-in-out infinite",
        }}
      />
      <div
        className="absolute -right-[12%] top-[8%] h-[55vh] w-[55vh] rounded-full blur-[130px]"
        style={{
          background: "radial-gradient(circle, rgba(0,211,167,0.30), transparent 70%)",
          animation: "aurora-b 24s ease-in-out infinite",
        }}
      />
      <div
        className="absolute bottom-[-20%] left-[28%] h-[55vh] w-[55vh] rounded-full blur-[140px]"
        style={{
          background: "radial-gradient(circle, rgba(124,108,255,0.24), transparent 70%)",
          animation: "aurora-c 28s ease-in-out infinite",
        }}
      />

      {/* vignette to settle the edges into the background colour */}
      <div
        className="absolute inset-0"
        style={{
          background:
            "radial-gradient(ellipse at 50% -10%, transparent 35%, rgba(10,10,11,0.65) 80%, var(--background) 100%)",
        }}
      />
    </div>
  );
}
