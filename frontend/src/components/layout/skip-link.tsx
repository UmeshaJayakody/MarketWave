/** "Skip to content": the first thing a keyboard reaches, hidden until it is focused. */
export function SkipLink() {
  return (
    <a href="#main"
      className="day fixed top-2 left-2 z-50 -translate-y-20 bg-background px-4 py-2.5 text-sm font-semibold shadow-overlay focus-visible:translate-y-0">
      Skip to content
    </a>
  );
}
