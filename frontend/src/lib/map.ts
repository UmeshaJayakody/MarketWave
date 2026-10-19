/**
 * OpenStreetMap raster tiles: fine for development and demos. Production should use a tile
 * provider (or self-hosted tiles), per the OSM tile usage policy.
 */
export const OSM_STYLE = {
  version: 8 as const,
  sources: {
    osm: {
      type: "raster" as const,
      tiles: ["https://tile.openstreetmap.org/{z}/{x}/{y}.png"],
      tileSize: 256,
      maxzoom: 19,
      attribution: "© OpenStreetMap contributors",
    },
  },
  layers: [{ id: "osm", type: "raster" as const, source: "osm" }],
};

/** Sri Lanka, for an empty map. */
export const DEFAULT_CENTER: [number, number] = [80.7, 7.8];

/** MapLibre, loaded only when a map is shown. */
export async function loadMapLibre() {
  const maplibre = await import("maplibre-gl");
  // Served by us (scripts/copy-map-worker.mjs): once bundled, the library cannot find its own worker file.
  maplibre.setWorkerUrl(`/vendor/maplibre-gl-worker.mjs?v=${maplibre.getVersion()}`);
  return maplibre;
}
