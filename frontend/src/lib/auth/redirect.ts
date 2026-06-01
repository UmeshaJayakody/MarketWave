/**
 * Where to go after signing in. Only same-site relative paths are allowed: "/account" yes,
 * "//evil.example" or "https://evil.example" no (open-redirect protection).
 */
export function safeNext(next: string | null | undefined, fallback = "/"): string {
  if (!next || !next.startsWith("/") || next.startsWith("//") || next.startsWith("/\\")) return fallback;
  return next;
}

export function loginUrl(currentPath: string): string {
  return `/login?next=${encodeURIComponent(currentPath)}`;
}
