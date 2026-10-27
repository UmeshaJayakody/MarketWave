// A seeded random generator (mulberry32), so every run builds the same marketplace.
export function rng(seed) {
  let state = seed >>> 0;
  const next = () => {
    state = (state + 0x6d2b79f5) >>> 0;
    let t = state;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
  return {
    next,
    /** An integer in [min, max]. */
    int: (min, max) => Math.floor(next() * (max - min + 1)) + min,
    pick: (list) => list[Math.floor(next() * list.length)],
    /** A price rounded to `step`, between min and max. */
    price: (min, max, step = 10_000) => Math.round((min + next() * (max - min)) / step) * step,
    chance: (p) => next() < p,
  };
}
