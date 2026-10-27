import { cn } from "@/lib/utils";
import { MARK_PATH, MARK_VIEW_BOX } from "./logo";

/**
 * The loading screen: the MarketWave mark drawing itself and filling, on a loop, with no
 * visible text (screen readers hear "Loading"). It appears only after a short delay, so fast
 * page changes never flash it. With reduced motion it is the still mark.
 */
export function LogoLoader({ className }: { className?: string }) {
  return (
    <div role="status" className={cn("grid flex-1 place-items-center py-24", className)}>
      <span className="logo-loader">
        <svg viewBox={MARK_VIEW_BOX} className="size-14 overflow-visible text-brand" aria-hidden>
          <path d={MARK_PATH} pathLength={1} />
        </svg>
      </span>
      <span className="sr-only">Loading</span>
    </div>
  );
}
