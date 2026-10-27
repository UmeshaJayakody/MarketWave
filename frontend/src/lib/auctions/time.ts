/** "2d 4h", "3h 12m", "4m 10s", "0s": how long until an auction ends, at the precision that matters. */
export function timeLeft(endsAt: string, now: number): string {
  const seconds = Math.max(0, Math.floor((Date.parse(endsAt) - now) / 1000));
  const days = Math.floor(seconds / 86_400);
  const hours = Math.floor((seconds % 86_400) / 3_600);
  const minutes = Math.floor((seconds % 3_600) / 60);
  if (days > 0) return `${days}d ${hours}h`;
  if (hours > 0) return `${hours}h ${minutes}m`;
  return minutes > 0 ? `${minutes}m ${seconds % 60}s` : `${seconds}s`;
}

/** Under this, the countdown turns urgent (and a bid would extend the auction). */
export const FINAL_MINUTES_MS = 2 * 60_000;
