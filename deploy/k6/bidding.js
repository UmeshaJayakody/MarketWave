// Six bidders at once on one live auction, each bidding the minimum as fast as it can, then a
// check that no bid was lost or accepted twice: in the auction's history every bid beats the one
// before by at least the increment, and the last one is the current price. Bids that lose a race
// are refused (that's correct); none may be half-accepted.
//
//   docker run --rm -i -e API=http://host.docker.internal:8080 -e IDENTITY=http://host.docker.internal:8081 \
//     grafana/k6:1.4.2 run - < deploy/k6/bidding.js
//
// Bids are real: run it against a demo, then reseed (deploy/scripts/seed/reset-local.sh).
import http from "k6/http";
import { check } from "k6";
import { Counter } from "k6/metrics";
import { uuidv4 } from "https://jslib.k6.io/k6-utils/1.4.0/index.js";

const API = __ENV.API || "http://host.docker.internal:8080";
// Straight to identity-service: the gateway's sign-in limit is meant for people, not this test.
const IDENTITY = __ENV.IDENTITY || "http://host.docker.internal:8081";
const BIDDERS = ["malsha", "ravindu", "sanduni", "lahiru", "hiruni", "dilan"];
const PASSWORD = __ENV.PASSWORD || "Seed-Drive-2026";

const accepted = new Counter("bids_accepted");
const refused = new Counter("bids_refused");

export const options = {
  scenarios: {
    bidding: { executor: "per-vu-iterations", vus: BIDDERS.length, iterations: 10, maxDuration: "2m" },
  },
  thresholds: {
    // Every check, including the history check at the end, must pass.
    checks: ["rate==1"],
    "http_req_duration{kind:bid}": ["p(95)<800"],
  },
};

export function setup() {
  const tokens = BIDDERS.map((name) => {
    const res = http.post(`${IDENTITY}/api/v1/auth/login`,
      JSON.stringify({ email: `seed.${name}@marketwave.local`, password: PASSWORD }),
      { headers: { "Content-Type": "application/json" } });
    if (res.status !== 200) throw new Error(`Can't sign in seed.${name} (${res.status}): needs the demo seed`);
    return res.json("accessToken");
  });
  const live = (http.get(`${API}/api/v1/auctions?limit=20`).json() || []).filter((a) => a.phase === "LIVE");
  if (live.length === 0) throw new Error("No live auction: the demo seed starts some");
  // The one ending last, so it stays live through the test.
  const auction = live.sort((a, b) => Date.parse(b.endsAt) - Date.parse(a.endsAt))[0];
  return { tokens, auctionId: auction.id, before: auction.bidCount };
}

export default function (data) {
  const token = data.tokens[(__VU - 1) % data.tokens.length];
  const params = (kind) => ({
    headers: {
      Authorization: `Bearer ${token}`, "Content-Type": "application/json",
      "X-Forwarded-For": `198.18.200.${__VU}`,
    },
    tags: { kind },
  });
  const auction = http.get(`${API}/api/v1/auctions/${data.auctionId}`, params("read")).json();
  const res = http.post(`${API}/api/v1/auctions/${data.auctionId}/bids`,
    JSON.stringify({ amount: auction.minimumBid, clientBidId: uuidv4() }), params("bid"));
  if (res.status === 200 || res.status === 201) {
    accepted.add(1);
  } else {
    refused.add(1);
  }
  // Refused means someone else's bid got there first, or this bidder already leads: never a server error.
  check(res, { "a bid is accepted or plainly refused": (r) => r.status < 500 });
}

export function teardown(data) {
  const auction = http.get(`${API}/api/v1/auctions/${data.auctionId}`).json();
  const bids = [...auction.bids].sort((a, b) => Date.parse(a.placedAt) - Date.parse(b.placedAt));
  const increment = Number(auction.minIncrement);
  let steps = true;
  for (let i = 1; i < bids.length; i++) {
    if (Number(bids[i].amount) - Number(bids[i - 1].amount) < increment) steps = false;
  }
  check(auction, {
    "every bid beats the one before by the increment": () => steps,
    "the last bid is the current price": () => Number(bids[bids.length - 1].amount) === Number(auction.currentPrice),
    "bids were placed": () => auction.bidCount > data.before,
  });
}
