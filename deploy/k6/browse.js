// What most visitors do, under load: search with filters and words, read an ad and its price
// check, compare two, look up dealers and stations, and read a typed sentence (rules only).
//
//   docker run --rm -i -e API=http://host.docker.internal:8080 grafana/k6:1.4.2 run - < deploy/k6/browse.js
//
// Each virtual user presents its own address (198.18.0.0/15 is set aside for benchmarks): the
// gateway believes X-Forwarded-For from inside MarketWave's network, so the test measures the
// services, not the per-address rate limit. From outside, every request would share one bucket.
import http from "k6/http";
import { check, group, sleep } from "k6";

const API = __ENV.API || "http://host.docker.internal:8080";

export const options = {
  scenarios: {
    browse: {
      executor: "ramping-vus",
      stages: [
        { duration: "30s", target: 30 },
        { duration: "1m", target: 30 },
        { duration: "15s", target: 0 },
      ],
    },
  },
  thresholds: {
    http_req_failed: ["rate<0.01"],
    "http_req_duration{kind:search}": ["p(95)<500"],
    "http_req_duration{kind:page}": ["p(95)<500"],
    checks: ["rate>0.99"],
  },
};

const SEARCHES = [
  "limit=12",
  "category=cars&sort=price_low&limit=12",
  "category=suvs&priceMax=50000000&limit=12",
  "q=mustang&limit=12",
  "brand=mercedes-benz&limit=12",
  "near=kandy&radiusKm=25&limit=12",
  "fuel=diesel&body=van&limit=12",
];
const SENTENCES = ["diesel van under 25 million near Kandy", "family suv under 15 million", "cheap motorbike in Galle"];

export function setup() {
  const ads = http.get(`${API}/api/v1/search/ads?category=cars&limit=10`).json("items") || [];
  if (ads.length < 2) throw new Error("Needs the demo seed (deploy/scripts/seed): fewer than two cars listed");
  return { slugs: ads.map((ad) => ad.slug), ids: ads.map((ad) => ad.id) };
}

const pick = (list) => list[Math.floor(Math.random() * list.length)];

export default function (data) {
  const params = (kind) => ({ headers: { "X-Forwarded-For": `198.18.${__VU % 250}.${(__ITER % 250) + 1}` }, tags: { kind } });

  group("search", () => {
    const res = http.get(`${API}/api/v1/search/ads?${pick(SEARCHES)}`, params("search"));
    check(res, { "search answers": (r) => r.status === 200 });
    const read = http.get(`${API}/api/v1/search/understand?rules=true&q=${encodeURIComponent(pick(SENTENCES))}`, params("search"));
    check(read, { "sentence read": (r) => r.status === 200 });
  });

  group("an ad", () => {
    const index = Math.floor(Math.random() * data.slugs.length);
    const ad = http.get(`${API}/api/v1/ads/${data.slugs[index]}`, params("page"));
    check(ad, { "ad answers": (r) => r.status === 200 });
    const price = http.get(`${API}/api/v1/insights/ads/${data.ids[index]}`, params("page"));
    check(price, { "price check answers": (r) => r.status === 200 || r.status === 204 });
  });

  group("compare", () => {
    const [a, b] = [pick(data.slugs), pick(data.slugs)];
    if (a !== b) {
      const res = http.get(`${API}/api/v1/compare/${a}/${b}`, params("page"));
      check(res, { "comparison answers": (r) => r.status === 200 });
    }
  });

  group("dealers and stations", () => {
    check(http.get(`${API}/api/v1/stores?limit=12`, params("page")), { "dealers answer": (r) => r.status === 200 });
    check(http.get(`${API}/api/v1/stations?lat=6.9271&lng=79.8612&radiusKm=40&size=12`, params("page")),
      { "stations answer": (r) => r.status === 200 });
  });

  sleep(1 + Math.random() * 2);
}
