/**
 * A comparison's address: "/compare/{left}-vs-{right}". Ad slugs end in six hex characters
 * ("toyota-aqua-2017-3f9c1a"), so the "-vs-" that splits them is the one after such an ending,
 * even when a slug has "-vs-" in its own words.
 */
export function compareHref(left: string, right: string): string {
  return `/compare/${left}-vs-${right}`;
}

const ID_ENDING = /-[0-9a-f]{6}$/;

/** The two slugs in a comparison's address segment; null when it isn't one. */
export function parsePair(pair: string): { left: string; right: string } | null {
  const parts = decodeURIComponent(pair).toLowerCase();
  let fallback: { left: string; right: string } | null = null;
  for (let at = parts.indexOf("-vs-"); at > 0; at = parts.indexOf("-vs-", at + 1)) {
    const left = parts.slice(0, at);
    const right = parts.slice(at + 4);
    if (!/^[a-z0-9-]{3,160}$/.test(left) || !/^[a-z0-9-]{3,160}$/.test(right)) continue;
    if (ID_ENDING.test(left)) return { left, right };
    fallback ??= { left, right };
  }
  return fallback;
}
