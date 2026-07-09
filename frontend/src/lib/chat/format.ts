const time = new Intl.DateTimeFormat(undefined, { hour: "numeric", minute: "2-digit" });
const weekday = new Intl.DateTimeFormat(undefined, { weekday: "long" });
const date = new Intl.DateTimeFormat(undefined, { day: "numeric", month: "short", year: "numeric" });
const shortDate = new Intl.DateTimeFormat(undefined, { day: "numeric", month: "short" });

const startOfDay = (value: Date) => new Date(value.getFullYear(), value.getMonth(), value.getDate()).getTime();
const DAY = 86_400_000;

/** "14:05" */
export function messageTime(iso: string): string {
  return time.format(new Date(iso));
}

/** Day separators in a conversation: "Today", "Yesterday", "Monday", "3 Jun 2026". */
export function dayLabel(iso: string, now = new Date()): string {
  const days = Math.round((startOfDay(now) - startOfDay(new Date(iso))) / DAY);
  if (days <= 0) return "Today";
  if (days === 1) return "Yesterday";
  if (days < 7) return weekday.format(new Date(iso));
  return date.format(new Date(iso));
}

/** Inbox timestamps: the time today, the weekday this week, else the date. */
export function inboxTime(iso: string, now = new Date()): string {
  const days = Math.round((startOfDay(now) - startOfDay(new Date(iso))) / DAY);
  if (days <= 0) return time.format(new Date(iso));
  if (days < 7) return weekday.format(new Date(iso)).slice(0, 3);
  return shortDate.format(new Date(iso));
}

export function sameDay(a: string, b: string): boolean {
  return startOfDay(new Date(a)) === startOfDay(new Date(b));
}
