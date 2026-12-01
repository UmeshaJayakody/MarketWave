// Ad photos from the marketplace's own photography (frontend/public/images, and the seed's own
// photos/ for the vehicle-type photos the site no longer shows): each vehicle gets several crops
// of its photo (the whole vehicle, the front, a detail, the scene), so an ad has a real gallery.
// Crops are cached in .cache/photos and reused across runs.
import { existsSync, mkdirSync, readFileSync } from "node:fs";
import { createRequire } from "node:module";
import path from "node:path";

function sharp() {
  // sharp ships with the frontend (Next.js image optimisation); the seed borrows it.
  const frontend = path.resolve(import.meta.dirname, "../../../../frontend/package.json");
  return createRequire(frontend)("sharp");
}

const IMAGES = path.resolve(import.meta.dirname, "../../../../frontend/public/images");
// The night photos of each vehicle type left the site (its tiles are studio shots now); the seed
// keeps them, since its ads and guides are cut from them.
const SEED_PHOTOS = path.resolve(import.meta.dirname, "../photos");
const source = (file) => path.join(file.startsWith("types/") ? SEED_PHOTOS : IMAGES, file);
const CACHE = path.resolve(import.meta.dirname, "../.cache/photos");

/**
 * A crop: `w` is the width as a fraction of the source, centred on (x, y) (fractions); the
 * height follows from the aspect (4:3 by default). `full` keeps the source as it is.
 */
async function crop(source, out, { x = 0.5, y = 0.5, w = 1, aspect = 4 / 3, full = false, width = 1440 }) {
  const image = sharp()(source);
  const meta = await image.metadata();
  let pipeline = sharp()(source);
  if (!full) {
    const cropWidth = Math.min(meta.width, Math.round(meta.width * w));
    const cropHeight = Math.min(meta.height, Math.round(cropWidth / aspect));
    const left = Math.max(0, Math.min(meta.width - cropWidth, Math.round(meta.width * x - cropWidth / 2)));
    const top = Math.max(0, Math.min(meta.height - cropHeight, Math.round(meta.height * y - cropHeight / 2)));
    pipeline = pipeline.extract({ left, top, width: cropWidth, height: cropHeight });
  }
  await pipeline.resize({ width, withoutEnlargement: true }).jpeg({ quality: 82, mozjpeg: true }).toFile(out);
}

/**
 * Photo sets per vehicle. Points are where the vehicle, its front and a detail sit in each
 * portrait (types/*) or landscape (hero/*) photo.
 */
const portrait = (file, { c, f, d }) => [
  { file, view: "FRONT_ANGLE", crop: { x: 0.5, y: c, w: 1 } },
  { file, view: "FRONT", crop: { x: f[0], y: f[1], w: 0.6 } },
  { file, view: "WHEELS", crop: { x: d[0], y: d[1], w: 0.42 } },
  { file, view: "OTHER", crop: { full: true, width: 1080 } },
];
const landscape = (file, { c, f }) => [
  { file, view: "LEFT", crop: { full: true } },
  { file, view: "FRONT", crop: { x: f[0], y: f[1], w: 0.55, aspect: 16 / 10 } },
  { file, view: "RIGHT", crop: { x: c[0], y: c[1], w: 0.8, aspect: 16 / 10 } },
];

export const PHOTO_SETS = {
  mustang: [
    ...portrait("types/cars.jpg", { c: 0.585, f: [0.76, 0.6], d: [0.46, 0.64] }),
    ...landscape("hero/car.jpg", { c: [0.52, 0.6], f: [0.3, 0.6] }),
  ],
  thar: portrait("types/suvs.jpg", { c: 0.56, f: [0.72, 0.53], d: [0.44, 0.68] }),
  gclass: landscape("hero/suv.jpg", { c: [0.5, 0.55], f: [0.27, 0.55] }),
  sprinter: portrait("types/vans.jpg", { c: 0.56, f: [0.76, 0.57], d: [0.55, 0.67] }),
  xclass: portrait("types/pickups.jpg", { c: 0.585, f: [0.76, 0.57], d: [0.54, 0.69] }),
  xpulse: portrait("types/motorcycles.jpg", { c: 0.58, f: [0.62, 0.5], d: [0.67, 0.66] }),
  pulsar: landscape("hero/motorcycle.jpg", { c: [0.5, 0.55], f: [0.4, 0.45] }),
  bajaj: portrait("types/three-wheelers.jpg", { c: 0.58, f: [0.7, 0.55], d: [0.78, 0.68] }),
  actros: [
    ...portrait("types/lorries.jpg", { c: 0.55, f: [0.77, 0.57], d: [0.56, 0.67] }),
    ...landscape("hero/lorry.jpg", { c: [0.5, 0.5], f: [0.25, 0.5] }),
  ],
  tourismo: portrait("types/buses.jpg", { c: 0.55, f: [0.8, 0.58], d: [0.54, 0.68] }),
  viking: landscape("hero/bus.jpg", { c: [0.53, 0.5], f: [0.28, 0.5] }),
};

/** Builds (once) and returns the photo files of a set: [{ path, view }]. */
export async function photoSet(name) {
  const set = PHOTO_SETS[name];
  if (!set) throw new Error(`No photo set ${name}`);
  mkdirSync(CACHE, { recursive: true });
  const result = [];
  for (const [index, item] of set.entries()) {
    const out = path.join(CACHE, `${name}-${index + 1}.jpg`);
    if (!existsSync(out)) await crop(source(item.file), out, item.crop);
    result.push({ path: out, view: item.view });
  }
  return result;
}

/** A photo as bytes (store covers, guide covers). */
export function image(relative) {
  return readFileSync(source(relative));
}

/** A square logo: the store's initials in white on its brand colour. */
export async function logo(initials, colour) {
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512">
    <rect width="512" height="512" fill="${colour}"/>
    <text x="256" y="300" font-family="Arial, Helvetica, sans-serif" font-size="200" font-weight="700"
      fill="#ffffff" text-anchor="middle" letter-spacing="-8">${initials}</text></svg>`;
  return sharp()(Buffer.from(svg)).png().toBuffer();
}

