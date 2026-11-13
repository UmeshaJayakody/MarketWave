#!/usr/bin/env node
// Seeds a running local stack with a demo marketplace: dealers with published websites,
// private sellers, buyers, about sixty ads with real photos across all eight categories,
// auctions with bids, pre-orders, chats, wanted requests, garages, saved ads, stations with
// bookings and reviews, vehicles for rent, trip buses with their crews and travellers' trips,
// the Reviews & guides articles, two years of price history and a few written comparisons.
//
//   node deploy/scripts/seed/seed.mjs [--gateway URL] [--identity URL] [--mailpit URL]
//                                     [--only step,step] [--force]
//
// Everything goes through the public APIs, as a person would, except the price history
// (written straight into search_db: it is months of past market data no API can backdate).
// The stack must be empty: run reset-local.sh first. Takes about five minutes.
import { spawnSync } from "node:child_process";
import { existsSync, mkdirSync, readFileSync, readdirSync, writeFileSync } from "node:fs";
import path from "node:path";
import { parseArgs } from "node:util";
import { ApiError, Session, sleep, until, uuid } from "./lib/http.mjs";
import { verificationToken } from "./lib/mailpit.mjs";
import { image, logo, photoSet } from "./lib/photos.mjs";
import { rng } from "./lib/rng.mjs";
import {
  AUCTIONS, BUYERS, CHATS, DEALERS, FREE_ADS, GARAGE, MODELS, PASSWORD, PREORDERS, RENTAL_BOOKINGS, RENTAL_HOSTS,
  RENTAL_VEHICLES, SELLERS, SITE_CUSTOMERS, STATIONS, STATION_BOOKINGS, STATION_OWNERS, STATION_REVIEWS, TRIP_BUSES, TRIP_CREW,
  TRIPS, WANTED,
} from "./data/catalog.mjs";

const STEPS = ["users", "wanted", "stores", "slots", "ads", "auctions", "preorders", "chats", "offers", "garage",
  "likes", "customers", "stations", "rentals", "trips", "guides", "history", "compare"];

const { values: flags } = parseArgs({
  options: {
    gateway: { type: "string", default: "http://localhost:8080" },
    identity: { type: "string", default: "http://localhost:8081" },
    mailpit: { type: "string", default: "http://localhost:8025" },
    only: { type: "string" },
    force: { type: "boolean", default: false },
  },
});
const only = flags.only ? new Set(flags.only.split(",")) : null;
const runs = (step) => !only || only.has(step);

const config = { gateway: flags.gateway.replace(/\/$/, ""), identity: flags.identity.replace(/\/$/, "") };
const STATE_FILE = path.resolve(import.meta.dirname, ".cache/seed-state.json");
const ADMIN = { email: "admin@marketwave.local", password: process.env.BOOTSTRAP_ADMIN_PASSWORD ?? "MarketWave-2026-dev" };
const MARKER = "seed.marker@marketwave.local";
const random = rng(20261020);

const CITY = {
  Nugegoda: [6.8649, 79.8997], Kandy: [7.2906, 80.6337], Matara: [5.9549, 80.555], Kalutara: [6.5854, 79.9607],
  Gampaha: [7.0873, 79.999], Ratnapura: [6.6828, 80.3992], Colombo: [6.9271, 79.8612], Galle: [6.0535, 80.221],
  Kurunegala: [7.4863, 80.3623], Negombo: [7.2083, 79.8358], Jaffna: [9.6615, 80.0255],
};

const state = existsSync(STATE_FILE) ? JSON.parse(readFileSync(STATE_FILE, "utf8")) : {};
state.users ??= {};
state.stores ??= {};
state.ads ??= [];
function save() {
  mkdirSync(path.dirname(STATE_FILE), { recursive: true });
  writeFileSync(STATE_FILE, JSON.stringify(state, null, 2));
}

const log = (...parts) => console.log(new Date().toISOString().slice(11, 19), ...parts);

/** Runs fn over items, `limit` at a time. */
async function pool(items, limit, fn) {
  const queue = [...items.entries()];
  const workers = Array.from({ length: Math.min(limit, queue.length) }, async () => {
    for (let next = queue.shift(); next; next = queue.shift()) await fn(next[1], next[0]);
  });
  await Promise.all(workers);
}

const email = (key) => `seed.${key}@marketwave.local`;
const people = Object.fromEntries([...DEALERS, ...SELLERS, ...BUYERS, ...STATION_OWNERS, ...RENTAL_HOSTS]
  .map((person) => [person.key, person]));
const sessions = {};

// ---------------------------------------------------------------------------------------------
// Preflight
// ---------------------------------------------------------------------------------------------

async function preflight() {
  await until("the API gateway", async () => (await fetch(`${config.gateway}/actuator/health`)).ok, { timeoutMs: 120_000, intervalMs: 2_000 });
  await until("identity-service", async () => (await fetch(`${config.identity}/actuator/health`)).ok, { timeoutMs: 60_000 });
  await until("Mailpit", async () => (await fetch(`${flags.mailpit}/api/v1/info`)).ok, { timeoutMs: 30_000 });
  const docker = spawnSync("docker", ["ps", "--format", "{{.Names}}"], { encoding: "utf8" });
  if (docker.status !== 0 || !docker.stdout.includes("marketwave-postgres")) {
    throw new Error("Docker is not running the marketwave stack (deploy/compose)");
  }
  if (!flags.force && !only) {
    const probe = new Session(config, "marker");
    try {
      await probe.login(MARKER, PASSWORD);
      throw new Error(`This stack is already seeded (${MARKER} exists). Run reset-local.sh, or pass --force.`);
    } catch (error) {
      if (!(error instanceof ApiError)) throw error;
    }
  }
}

async function admin() {
  sessions.admin ??= new Session(config, "admin");
  if (!sessions.admin.token) await sessions.admin.login(ADMIN.email, ADMIN.password);
  return sessions.admin;
}

// ---------------------------------------------------------------------------------------------
// People
// ---------------------------------------------------------------------------------------------

/** Signs a seed person in, registering and verifying them first if they are new. */
async function person(key, { seller = false } = {}) {
  if (sessions[key]?.token) return sessions[key];
  const details = people[key];
  const session = new Session(config, key);
  try {
    await session.login(email(key), PASSWORD);
  } catch (error) {
    if (!(error instanceof ApiError) || error.status !== 401) throw error;
    await session.register({
      email: email(key), password: PASSWORD, firstName: details.first, lastName: details.last,
      country: "LK", city: details.city, seller,
    });
  }
  // Also covers a run that stopped between signing someone up and verifying them.
  if (!session.user?.emailVerified) {
    await session.verifyEmail(await verificationToken(flags.mailpit, email(key)));
    // The access token predates the verification; a refresh carries it.
    await session.refresh();
  }
  state.users[key] = session.user?.id;
  sessions[key] = session;
  return session;
}

async function users() {
  log("People: 6 dealers, 6 private sellers, 6 buyers");
  await pool(DEALERS, 3, (dealer) => person(dealer.key, { seller: true }));
  await pool(SELLERS, 3, (seller) => person(seller.key, { seller: true }));
  await pool(BUYERS, 3, (buyer) => person(buyer.key));
  save();
}

// ---------------------------------------------------------------------------------------------
// Wanted requests (before any ads, so new ads are matched to them)
// ---------------------------------------------------------------------------------------------

async function wanted() {
  log("Wanted requests:", WANTED.length);
  state.wanted ??= {};
  for (const request of WANTED) {
    if (state.wanted[request.buyer]) continue;
    const buyer = await person(request.buyer);
    const created = await buyer.post("/api/v1/wanted", {
      title: request.title, description: request.description, filters: request.filters,
    });
    state.wanted[request.buyer] = created.id;
  }
  save();
}

// ---------------------------------------------------------------------------------------------
// Dealer stores and their websites
// ---------------------------------------------------------------------------------------------

const HOURS = [
  ...["MON", "TUE", "WED", "THU", "FRI"].map((day) => ({ day, open: "08:30", close: "18:00" })),
  { day: "SAT", open: "09:00", close: "15:00" },
];

async function storeImage(session, storeId, bytes, contentType) {
  const ticket = await session.post(`/api/v1/stores/${storeId}/media`, { contentType, sizeBytes: bytes.length });
  await Session.upload(ticket, bytes);
  return ticket.publicUrl;
}

async function stores() {
  log("Dealer stores and websites:", DEALERS.length);
  await pool(DEALERS, 2, async (dealer, index) => {
    const owner = await person(dealer.key, { seller: true });
    let store = state.stores[dealer.key];
    if (store?.published) return;
    if (!store) {
      const mine = await owner.get("/api/v1/stores/mine");
      const existing = (Array.isArray(mine) ? mine : mine?.items ?? []).find((s) => s.handle === dealer.handle);
      const created = existing ?? await owner.post("/api/v1/stores", {
        name: dealer.store, handle: dealer.handle, country: "LK", city: dealer.city,
        phone: `+94 70 000 01${String(index + 1).padStart(2, "0")}`, templateId: dealer.template,
      });
      store = { id: created.id ?? created.store?.id, handle: dealer.handle };
      state.stores[dealer.key] = store;
      save();
    }

    const initials = dealer.store.split(/\s+/).filter((word) => /^[A-Z]/.test(word)).slice(0, 2).map((word) => word[0]).join("");
    const logoUrl = await storeImage(owner, store.id, await logo(initials, dealer.colour), "image/png");
    const coverUrl = await storeImage(owner, store.id, image(dealer.cover), "image/jpeg");
    await owner.put(`/api/v1/stores/${store.id}`, {
      name: dealer.store, tagline: dealer.tagline,
      description: `${dealer.store} has served buyers in ${dealer.city} and across the island for over a decade. `
        + "Every vehicle is inspected before it goes on sale, with its papers checked and its history explained, "
        + "and we arrange leasing with the main banks.",
      logoUrl, coverUrl, phone: `+94 70 000 01${String(index + 1).padStart(2, "0")}`,
      whatsapp: `+94 70 000 01${String(index + 1).padStart(2, "0")}`, email: `sales@${dealer.handle}.example`,
      address: dealer.address, city: dealer.city, country: "LK", latitude: dealer.lat, longitude: dealer.lng,
      openingHours: HOURS, social: { facebook: null, instagram: null, youtube: null, tiktok: null },
    });

    if (dealer.template !== "marketwave") {
      // The MarketWave template's hero already shows the store cover; the others take an image.
      const draft = await owner.get(`/api/v1/stores/${store.id}/site`);
      for (const page of draft.document.pages ?? []) {
        for (const block of page.blocks ?? []) {
          if (block.type === "HERO") block.props = { ...block.props, image: coverUrl };
        }
      }
      await owner.put(`/api/v1/stores/${store.id}/site`, draft.document, { headers: { "If-Match": `"${draft.version}"` } });
    }
    await owner.post(`/api/v1/stores/${store.id}/site/publish`, { note: "Opening day" });
    store.published = true;
    save();
    log(`  ${dealer.store}: http://${dealer.handle}.localhost:3000`);
  });
  save();
}

// ---------------------------------------------------------------------------------------------
// Ad slots: free ads per category, then mock-paid packs of ten
// ---------------------------------------------------------------------------------------------

/** How many ads each owner posts per category. */
function plannedCounts() {
  const counts = {};
  for (const owner of [...DEALERS, ...SELLERS]) {
    for (const [model, count] of Object.entries(owner.stock)) {
      const category = MODELS[model].categoryId;
      counts[owner.key] ??= {};
      counts[owner.key][category] = (counts[owner.key][category] ?? 0) + count;
    }
  }
  // Pre-order ads take a slot like any other.
  for (const item of PREORDERS) {
    const category = MODELS[item.model].categoryId;
    counts[item.dealer][category] = (counts[item.dealer][category] ?? 0) + 1;
  }
  return counts;
}

async function slots() {
  state.payments ??= {};
  const counts = plannedCounts();
  const purchases = Object.entries(counts).flatMap(([owner, perCategory]) => Object.entries(perCategory)
    .filter(([category, count]) => count > FREE_ADS[category])
    .map(([category]) => [owner, Number(category)]));
  log("Slot packs (mock payments):", purchases.length);
  for (const [owner, categoryId] of purchases) {
    const key = `${owner}:${categoryId}`;
    if (state.payments[key]) continue;
    const session = await person(owner, { seller: true });
    const checkout = await session.post("/api/v1/payments", { categoryId, pack: "SLOTS_10", country: "LK" },
      { headers: { "Idempotency-Key": `seed-${owner}-${categoryId}` } });
    const paymentId = checkout.paymentId ?? checkout.payment?.id ?? checkout.id;
    await session.post(`/api/v1/payments/${paymentId}/test-result`, { succeed: true });
    state.payments[key] = paymentId;
  }
  save();
}

// ---------------------------------------------------------------------------------------------
// Ads
// ---------------------------------------------------------------------------------------------

const formatKm = (km) => km.toLocaleString("en-GB");
const roundTo = (value, step) => Math.round(value / step) * step;

/** The ads to post: one entry per vehicle, deterministic for a given seed. */
function plannedAds() {
  const taken = new Set();
  const plan = [];
  for (const owner of [...DEALERS, ...SELLERS]) {
    const dealer = DEALERS.includes(owner);
    for (const [modelKey, count] of Object.entries(owner.stock)) {
      const model = MODELS[modelKey];
      for (let i = 0; i < count; i++) {
        const [oldest, newest] = model.years;
        let year;
        let price;
        for (let attempt = 0; ; attempt++) {
          year = random.int(oldest, newest);
          const share = newest === oldest ? 1 : (year - oldest) / (newest - oldest);
          const base = model.price[0] + share * (model.price[1] - model.price[0]);
          const step = base >= 5_000_000 ? 50_000 : base >= 1_500_000 ? 10_000 : 5_000;
          price = roundTo(base * (0.94 + random.next() * 0.12), step);
          const key = `${owner.key}:${modelKey}:${year}:${price}`;
          if (!taken.has(key) || attempt > 20) {
            taken.add(key);
            break;
          }
        }
        const age = Math.max(0, 2026 - year);
        const mileageKm = roundTo(Math.max(800, age * random.int(7_000, 15_000) + random.int(0, 4_000)), 100);
        const recent = age <= 1;
        const condition = recent && dealer ? "RECONDITIONED" : "USED";
        const trim = random.pick(model.trims);
        const colour = random.pick(model.colours);
        const features = model.features.filter(() => random.chance(0.85));
        if (random.chance(0.5)) features.push("SERVICE_HISTORY");
        if (!dealer && random.chance(0.5)) features.push("ONE_OWNER");
        const [lat, lng] = dealer ? [owner.lat, owner.lng] : CITY[owner.city];
        plan.push({
          owner: owner.key, dealer, model: modelKey, index: plan.length,
          body: {
            title: [year, model.name, trim].filter(Boolean).join(" "),
            description: [
              model.blurb,
              `${colour}, ${formatKm(mileageKm)} km${condition === "RECONDITIONED" ? ", unregistered" : ""}.`,
              dealer ? "Leasing available through our partner banks. Trade-ins welcome." : "Selling because I am upgrading. Genuine buyers only, please.",
            ].join("\n\n"),
            categoryId: model.categoryId, brandId: model.brandId, modelId: model.modelId, bodyTypeId: model.bodyTypeId,
            manufactureYear: year, registrationYear: condition === "RECONDITIONED" ? null : Math.min(year + random.int(0, 1), 2026),
            mileageKm, fuelType: model.fuel, transmission: model.transmission, condition, engineCc: model.engineCc,
            color: colour, features: [...new Set(features)], price, currency: "LKR",
            negotiable: random.chance(0.6), country: "LK", city: owner.city,
            latitude: Number((lat + (random.next() - 0.5) * 0.02).toFixed(5)),
            longitude: Number((lng + (random.next() - 0.5) * 0.02).toFixed(5)),
            contactPhone: null, showPhone: false,
          },
        });
      }
    }
  }
  return plan;
}

async function waitForStatus(session, adId, accept, what) {
  return until(what, async () => {
    const ad = await session.get(`/api/v1/ads/${adId}/manage`);
    return accept(ad) ? ad : null;
  }, { timeoutMs: 120_000, intervalMs: 1_000 });
}

/** Creates, photographs and submits one ad; returns it once it has left SUBMITTED. */
async function postAd(item) {
  const session = await person(item.owner, { seller: true });
  const storeId = item.dealer ? state.stores[item.owner]?.id : undefined;
  // A new store reaches listing-service over Kafka; until then posting for it is refused.
  const ad = await until(`listing to know ${item.owner}'s store`, async () => {
    try {
      return await session.post("/api/v1/ads", { ...item.body, storeId });
    } catch (error) {
      if (error instanceof ApiError && error.code === "STORE_ACCESS_DENIED") return null;
      throw error;
    }
  }, { timeoutMs: 90_000, intervalMs: 2_000 });

  const photos = await photoSet(item.model);
  const shift = item.index % photos.length;
  const ordered = [...photos.slice(shift), ...photos.slice(0, shift)];
  for (const photo of ordered) {
    const bytes = readFileSync(photo.path);
    const ticket = await session.post(`/api/v1/ads/${ad.id}/photos`, { view: photo.view, contentType: "image/jpeg", sizeBytes: bytes.length });
    await Session.upload(ticket, bytes);
    await session.post(`/api/v1/ads/${ad.id}/photos/${ticket.photo.id}/complete`);
  }
  await waitForStatus(session, ad.id, (current) => current.photos.length > 0 && current.photos.every((p) => p.status === "READY"),
    `the photos of ${item.body.title}`);

  await session.post(`/api/v1/ads/${ad.id}/submit`);
  const settled = await waitForStatus(session, ad.id, (current) => current.status !== "SUBMITTED", `the slot for ${item.body.title}`);
  return { ...settled, owner: item.owner, model: item.model, dealer: item.dealer };
}

async function approve(record) {
  if (record.status === "PAYMENT_REQUIRED") throw new Error(`${record.title} is waiting for a payment: buy slots first`);
  if (record.status === "REJECTED") throw new Error(`${record.title} was rejected: ${record.rejectionReason}`);
  if (record.status !== "PENDING_REVIEW") return record;
  const moderator = await admin();
  await moderator.post(`/api/v1/moderation/ads/${record.id}/approve`);
  const session = sessions[record.owner];
  return { ...record, ...(await waitForStatus(session, record.id, (ad) => ad.status === "ACTIVE", `approval of ${record.title}`)) };
}

async function ads() {
  const plan = plannedAds();
  const done = new Set(state.ads.map((ad) => ad.index));
  const byOwner = Object.groupBy(plan.filter((item) => !done.has(item.index)), (item) => item.owner);
  log(`Ads: ${plan.length} (${Object.keys(byOwner).length} owners)`);

  await pool(Object.values(byOwner), 4, async (items) => {
    // A new seller's first ad is reviewed by a person; once approved, the rest publish directly.
    const [first, ...rest] = items;
    const record = (item, ad) => {
      state.ads.push({ index: item.index, id: ad.id, slug: ad.slug, owner: item.owner, model: item.model,
        dealer: item.dealer, title: ad.title, price: ad.price, year: item.body.manufactureYear });
      save();
    };
    record(first, await approve(await postAd(first)));
    for (const item of rest) record(item, await approve(await postAd(item)));
    log(`  ${people[first.owner].store ?? `${people[first.owner].first} ${people[first.owner].last}`}: ${items.length} live`);
  });

  // Counted in the index itself: the public stats are cached for a few minutes.
  await until("search to index every ad", async () => {
    const live = Number(psql("SELECT count(*) FROM ad_documents WHERE live", "search_db").trim());
    return live >= state.ads.length;
  }, { timeoutMs: 120_000, intervalMs: 2_000 });
  log("  search has every ad");
}

const adOf = (owner, model, skip = 0) => state.ads.filter((ad) => ad.owner === owner && ad.model === model)[skip];

// ---------------------------------------------------------------------------------------------
// Auctions, pre-orders, chats, offers, garages, saved ads
// ---------------------------------------------------------------------------------------------

/** commerce-service learns about ads over Kafka; retries while it has not yet. */
async function whenKnown(fn, what) {
  return until(what, async () => {
    try {
      return (await fn()) ?? true;
    } catch (error) {
      if (error instanceof ApiError && error.status === 404) return null;
      throw error;
    }
  }, { timeoutMs: 90_000, intervalMs: 2_000 });
}

async function auctions() {
  state.auctions ??= {};
  log("Auctions:", AUCTIONS.length);
  const bidders = BUYERS.map((buyer) => buyer.key);
  for (const [index, [dealer, model, hours]] of AUCTIONS.entries()) {
    const ad = adOf(dealer, model);
    if (!ad || state.auctions[ad.id]) continue;
    const seller = await person(dealer, { seller: true });
    const price = Number(ad.price);
    const step = price >= 10_000_000 ? 100_000 : price >= 2_000_000 ? 25_000 : 10_000;
    const start = roundTo(price * 0.82, step);
    const auction = await whenKnown(() => seller.post("/api/v1/auctions", {
      adId: ad.id, startPrice: start, reservePrice: roundTo(price * 0.95, step), minIncrement: step,
      durationMinutes: hours * 60,
    }), `commerce to know ${ad.title}`);
    state.auctions[ad.id] = auction.id;
    let amount = start;
    const bids = 3 + (index % 3);
    for (let bid = 0; bid < bids; bid++) {
      const bidder = await person(bidders[(index + bid) % bidders.length]);
      await bidder.post(`/api/v1/auctions/${auction.id}/bids`, { amount, clientBidId: uuid() });
      amount += step * (1 + (bid % 2));
    }
  }
  save();
}

/** "2027-03": the month a pre-order should arrive, counted from today. */
function monthsFromNow(months) {
  const date = new Date();
  date.setUTCDate(1);
  date.setUTCMonth(date.getUTCMonth() + months);
  return date.toISOString().slice(0, 7);
}

const STAGE_ORDER = ["registered", "ordered", "leaving", "shipping", "port", "customs", "ready", "delivered"];
const STAGE_NOTES = {
  ordered: "Confirmed with the supplier; the vehicle is reserved for you.",
  leaving: "Passed export inspection and booked on the next ship.",
  shipping: "On the ship. We will tell you when it reaches Colombo.",
  port: "Unloading at Colombo port this week.",
  customs: "Documents with customs; clearance takes a few days.",
};

async function preorders() {
  state.preorders ??= {};
  log("Pre-order vehicles:", PREORDERS.length);
  for (const [index, item] of PREORDERS.entries()) {
    const key = `${item.dealer}:${item.model}`;
    const model = MODELS[item.model];
    const dealer = DEALERS.find((owner) => owner.key === item.dealer);
    let record = state.preorders[key];
    if (!record) {
      const posted = await approve(await postAd({
        owner: item.dealer, dealer: true, model: item.model, index: 900 + index,
        body: {
          title: [item.year, model.name, item.trim].join(" "),
          description: [
            model.blurb,
            `On its way from ${item.origin === "JP" ? "Japan" : item.origin === "DE" ? "Germany" : "India"}. ${item.note}`,
            "Register for a place and follow every step of the shipment from your account.",
          ].join("\n\n"),
          categoryId: model.categoryId, brandId: model.brandId, modelId: model.modelId, bodyTypeId: model.bodyTypeId,
          manufactureYear: item.year, registrationYear: null, mileageKm: item.mileageKm, fuelType: model.fuel,
          transmission: model.transmission, condition: item.condition, engineCc: model.engineCc, color: model.colours[0],
          features: model.features, price: item.price, currency: "LKR", negotiable: false, country: "LK", city: dealer.city,
          latitude: dealer.lat, longitude: dealer.lng, contactPhone: null, showPhone: false,
          availability: "PRE_ORDER", expectedArrival: monthsFromNow(item.arrivesIn), originCountry: item.origin,
        },
      }));
      record = { adId: posted.id, title: posted.title, registrations: {} };
      state.preorders[key] = record;
      save();
    }
    const seller = await person(item.dealer, { seller: true });
    await whenKnown(() => seller.put(`/api/v1/preorders/ads/${record.adId}/settings`,
      { places: item.places, open: true, note: item.note }), `commerce to know ${record.title} is a pre-order`);

    for (const [position, registration] of item.registrations.entries()) {
      if (record.registrations[registration.buyer]) continue;
      const buyer = await person(registration.buyer);
      const registered = await buyer.post("/api/v1/preorders", {
        adId: record.adId, phone: `+94 70 000 03${String(index * 10 + position).padStart(2, "0")}`,
        message: position === 0 ? "Please call me in the evenings." : undefined,
      }, { headers: { "Idempotency-Key": `seed-preorder-${record.adId}-${registration.buyer}` } });
      // Through each stage in turn, so the buyer's history reads as it happened.
      for (const stage of STAGE_ORDER.slice(1, STAGE_ORDER.indexOf(registration.stage) + 1)) {
        await seller.post(`/api/v1/preorders/ads/${record.adId}/stage`,
          { preorderIds: [registered.id], stageKey: stage, note: STAGE_NOTES[stage] });
      }
      if (registration.deposit) {
        const paidOn = new Date(Date.now() - (10 + position * 3) * 86_400_000).toISOString().slice(0, 10);
        await seller.post(`/api/v1/preorders/${registered.id}/deposit`,
          { amount: registration.deposit, reference: `TT-${4400 + index * 10 + position}`, paidOn });
      }
      record.registrations[registration.buyer] = registered.id;
      save();
    }
    if (item.broadcast && !record.broadcast) {
      await seller.post(`/api/v1/preorders/ads/${record.adId}/broadcast`, { body: item.broadcast });
      record.broadcast = true;
      save();
    }
    log(`  ${record.title}: ${item.registrations.length} of ${item.places} places`);
  }
}

async function chats() {
  state.chats ??= {};
  log("Conversations:", CHATS.length);
  for (const chat of CHATS) {
    const ad = adOf(chat.seller, chat.model);
    if (!ad || state.chats[ad.id]) continue;
    const buyer = await person(chat.buyer);
    const seller = await person(chat.seller, { seller: true });
    const [opening, ...replies] = chat.messages;
    const started = await buyer.post("/api/v1/chat/conversations", { adId: ad.id, body: opening, clientMessageId: uuid() });
    const conversationId = started.conversation.id;
    for (const [index, body] of replies.entries()) {
      await (index % 2 === 0 ? seller : buyer).post(`/api/v1/chat/conversations/${conversationId}/messages`,
        { body, clientMessageId: uuid() });
      await sleep(400);
    }
    state.chats[ad.id] = conversationId;
  }
  save();
}

async function offers() {
  log("Offers on wanted requests");
  const pairs = [["kandy", "thar", "malsha"], ["kurunegala", "sprinter", "lahiru"], ["galle", "tourismo", "dilan"]];
  for (const [dealer, model, buyer] of pairs) {
    const ad = adOf(dealer, model);
    const requestId = state.wanted?.[buyer];
    if (!ad || !requestId) continue;
    const seller = await person(dealer, { seller: true });
    try {
      await seller.post(`/api/v1/wanted/${requestId}/offers`, {
        adId: ad.id, message: "This one fits what you are looking for. Come and see it any day this week.",
      });
    } catch (error) {
      // Already matched automatically, or offered on an earlier run.
      if (!(error instanceof ApiError) || error.status !== 409) throw error;
    }
  }
}

async function garage() {
  state.garage ??= {};
  log("Garage vehicles:", GARAGE.length);
  for (const vehicle of GARAGE) {
    if (state.garage[vehicle.buyer]) continue;
    const model = MODELS[vehicle.model];
    const owner = await person(vehicle.buyer);
    const created = await owner.post("/api/v1/garage", {
      brandId: model.brandId, modelId: model.modelId, year: vehicle.year, mileageKm: vehicle.mileageKm,
      fuelType: model.fuel, transmission: model.transmission, condition: "USED", nickname: vehicle.nickname, country: "LK",
    });
    state.garage[vehicle.buyer] = created.id;
  }
  save();
}

/** A dealer site's own customer: signs up and in with the site's header, like the dealer's address does. */
async function siteCustomer(details) {
  const key = `site:${details.key}`;
  if (sessions[key]?.token) return sessions[key];
  const handle = DEALERS.find((dealer) => dealer.key === details.dealer).handle;
  const session = new Session(config, details.key, handle);
  try {
    await session.login(email(details.key), PASSWORD);
  } catch (error) {
    if (!(error instanceof ApiError) || error.status !== 401) throw error;
    await session.register({
      email: email(details.key), password: PASSWORD, firstName: details.first, lastName: details.last,
      country: "LK", city: details.city, phone: details.preorder?.phone,
    });
  }
  if (!session.user?.emailVerified) {
    await session.verifyEmail(await verificationToken(flags.mailpit, email(details.key)));
    await session.refresh();
  }
  sessions[key] = session;
  return session;
}

async function customers() {
  state.customers ??= {};
  log("Customers of dealer websites:", SITE_CUSTOMERS.length);
  for (const details of SITE_CUSTOMERS) {
    if (state.customers[details.key]) continue;
    const customer = await siteCustomer(details);
    const dealer = await person(details.dealer, { seller: true });
    if (details.preorder) {
      const record = state.preorders?.[`${details.dealer}:${details.preorder.model}`];
      const registered = await customer.post("/api/v1/preorders", { adId: record.adId, phone: details.preorder.phone },
        { headers: { "Idempotency-Key": `seed-site-preorder-${record.adId}-${details.key}` } });
      for (const stage of STAGE_ORDER.slice(1, STAGE_ORDER.indexOf(details.preorder.stage) + 1)) {
        await dealer.post(`/api/v1/preorders/ads/${record.adId}/stage`,
          { preorderIds: [registered.id], stageKey: stage, note: STAGE_NOTES[stage] });
      }
    }
    if (details.chat) {
      const ad = adOf(details.dealer, details.chat.model);
      const [opening, ...replies] = details.chat.messages;
      const started = await customer.post("/api/v1/chat/conversations", { adId: ad.id, body: opening, clientMessageId: uuid() });
      for (const [index, body] of replies.entries()) {
        await (index % 2 === 0 ? dealer : customer).post(`/api/v1/chat/conversations/${started.conversation.id}/messages`,
          { body, clientMessageId: uuid() });
        await sleep(400);
      }
    }
    for (const model of details.saves) {
      const ad = model === details.preorder?.model
        ? { id: state.preorders[`${details.dealer}:${model}`].adId } : adOf(details.dealer, model);
      await customer.put(`/api/v1/ads/${ad.id}/like`);
    }
    state.customers[details.key] = customer.user?.id;
    save();
  }
}

// ---------------------------------------------------------------------------------------------
// Stations: service, wash and charging stations, approved by the admin, with bookings and reviews
// ---------------------------------------------------------------------------------------------

/** The date in Sri Lanka some days from now, as "2026-10-28". */
function colomboDate(daysAhead) {
  return new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Colombo", year: "numeric", month: "2-digit", day: "2-digit" })
    .format(new Date(Date.now() + daysAhead * 86_400_000));
}

async function stations() {
  state.stations ??= {};
  log("Stations:", STATIONS.length);
  const staff = await admin();
  for (const item of STATIONS) {
    const owner = await person(item.owner);
    let record = state.stations[item.name];
    if (!record) {
      // A logo of the name's initials (there are no photos of garages or chargers in the demo set).
      const initials = item.name.split(/\s+/).filter((word) => /^[A-Z]/.test(word)).slice(0, 2).map((word) => word[0]).join("");
      const bytes = await logo(initials, item.colour);
      const upload = await owner.post("/api/v1/stations/media", { contentType: "image/png", sizeBytes: bytes.length });
      await Session.upload(upload, bytes);
      const created = await owner.post("/api/v1/stations", {
        name: item.name, description: item.description, types: item.types, phone: item.phone, whatsapp: item.whatsapp,
        address: item.address, city: item.city, latitude: item.lat, longitude: item.lng, logoUrl: upload.publicUrl,
        photos: [], services: item.services, chargers: item.chargers ?? [], hours: item.hours, bays: item.bays,
        bookingsOpen: true, slotMinutes: item.slotMinutes,
      });
      record = { id: created.id, slug: created.slug };
      state.stations[item.name] = record;
      save();
    }
    if (item.status !== "PENDING" && !record.approved) {
      await staff.post(`/api/v1/stations/admin/${record.id}/approve`);
      record.approved = true;
      save();
    }
    if (item.offer && !record.offer) {
      await owner.post(`/api/v1/stations/${record.id}/offers`, {
        title: item.offer.title, description: item.offer.description, priceLabel: item.offer.priceLabel,
        startsOn: colomboDate(0), endsOn: colomboDate(item.offer.days),
      });
      record.offer = true;
      save();
    }
    log(`  ${item.name} (${item.city})${item.status === "PENDING" ? ", waiting for approval" : ""}`);
  }

  for (const review of STATION_REVIEWS) {
    const record = state.stations[review.station];
    const key = `${review.station}:${review.author}`;
    state.stationReviews ??= {};
    if (state.stationReviews[key]) continue;
    const author = await person(review.author);
    const written = await author.put(`/api/v1/stations/${record.id}/reviews/mine`, { rating: review.rating, comment: review.comment });
    if (review.reply) {
      const owner = await person(STATIONS.find((station) => station.name === review.station).owner);
      await owner.put(`/api/v1/stations/${record.id}/reviews/${written.id}/reply`, { text: review.reply });
    }
    state.stationReviews[key] = written.id;
    save();
  }
  log("  Reviews:", STATION_REVIEWS.length);

  for (const booking of STATION_BOOKINGS) {
    const record = state.stations[booking.station];
    const item = STATIONS.find((station) => station.name === booking.station);
    const key = `${booking.station}:${booking.customer}`;
    state.stationBookings ??= {};
    if (state.stationBookings[key]) continue;
    // The first day from `daysAhead` that has times (a workshop is closed on Sundays).
    let slots = [];
    for (let day = booking.daysAhead; slots.length === 0 && day < booking.daysAhead + 7; day++) {
      slots = (await staff.get(`/api/v1/stations/${record.id}/slots?date=${colomboDate(day)}`)).filter((slot) => slot.available);
    }
    if (slots.length === 0) continue;
    const customer = await person(booking.customer);
    const service = item.services.findIndex((entry) => entry.name === booking.service);
    const detail = await customer.get(`/api/v1/stations/${record.slug}`);
    const made = await customer.post(`/api/v1/stations/${record.id}/bookings`, {
      serviceKey: service >= 0 ? detail.services[service].key : undefined, startsAt: slots[Math.min(booking.slot, slots.length - 1)].startsAt,
      phone: `+94 70 000 04${String(STATION_BOOKINGS.indexOf(booking)).padStart(2, "0")}`,
      note: booking.answer === "REQUESTED" ? "Could you call me the day before?" : undefined,
    }, { headers: { "Idempotency-Key": `seed-booking-${record.id}-${booking.customer}` } });
    if (booking.answer !== "REQUESTED") {
      const owner = await person(item.owner);
      await owner.post(`/api/v1/stations/${record.id}/bookings/${made.id}/${booking.answer === "ACCEPTED" ? "accept" : "decline"}`,
        { message: booking.message });
    }
    state.stationBookings[key] = made.id;
    save();
  }
  log("  Bookings:", STATION_BOOKINGS.length);
}

// ---------------------------------------------------------------------------------------------
// Rentals: owners' profiles, their vehicles (approved by the admin), requests and reviews
// ---------------------------------------------------------------------------------------------

async function rentals() {
  state.rentals ??= { hosts: {}, vehicles: {}, bookings: {} };
  log("Rentals:", RENTAL_VEHICLES.length, "vehicles from", RENTAL_HOSTS.length, "owners");
  const staff = await admin();
  for (const host of RENTAL_HOSTS) {
    if (state.rentals.hosts[host.key]) continue;
    const owner = await person(host.key);
    const initials = host.name.split(/\s+/).filter((word) => /^[A-Z]/.test(word)).slice(0, 2).map((word) => word[0]).join("");
    const bytes = await logo(initials, host.colour);
    const upload = await owner.post("/api/v1/rentals/media", { contentType: "image/png", sizeBytes: bytes.length });
    await Session.upload(upload, bytes);
    const saved = await owner.put("/api/v1/rentals/host", {
      name: host.name, kind: host.kind, about: host.about, logoUrl: upload.publicUrl, phone: host.phone, whatsapp: host.whatsapp,
      city: host.city, latitude: host.lat, longitude: host.lng,
    });
    state.rentals.hosts[host.key] = saved.slug;
    save();
  }

  for (const item of RENTAL_VEHICLES) {
    if (state.rentals.vehicles[item.title]) continue;
    const host = RENTAL_HOSTS.find((candidate) => candidate.key === item.host);
    const owner = await person(item.host);
    const photos = [];
    for (const photo of await photoSet(item.photos)) {
      const bytes = readFileSync(photo.path);
      const ticket = await owner.post("/api/v1/rentals/media", { contentType: "image/jpeg", sizeBytes: bytes.length });
      await Session.upload(ticket, bytes);
      photos.push(ticket.publicUrl);
    }
    const { host: _host, photos: _set, ...details } = item;
    const created = await owner.post("/api/v1/rentals/vehicles", {
      ...details, photos, airConditioned: !["MOTORCYCLE", "THREE_WHEELER"].includes(item.category),
      description: `${item.title}, kept and serviced by ${host.name}. Collected in ${host.city}; ask about delivery.`,
      city: host.city, latitude: host.lat, longitude: host.lng,
    });
    await staff.post(`/api/v1/rentals/admin/${created.id}/approve`);
    state.rentals.vehicles[item.title] = { id: created.id, slug: created.slug };
    save();
    log(`  ${item.title} (${host.city})`);
  }

  for (const [index, booking] of RENTAL_BOOKINGS.entries()) {
    const key = `${booking.vehicle}:${booking.renter}`;
    if (state.rentals.bookings[key]) continue;
    const vehicle = state.rentals.vehicles[booking.vehicle];
    const item = RENTAL_VEHICLES.find((candidate) => candidate.title === booking.vehicle);
    const owner = await person(item.host);
    const renter = await person(booking.renter);
    const made = await renter.post(`/api/v1/rentals/vehicles/${vehicle.id}/bookings`, {
      startsOn: colomboDate(booking.inDays), endsOn: colomboDate(booking.inDays + booking.days), pickupMinute: 9 * 60,
      returnMinute: 18 * 60, withDriver: booking.driver, phone: `+94 70 000 05${String(index).padStart(2, "0")}`,
      message: booking.message,
    }, { headers: { "Idempotency-Key": `seed-rental-${vehicle.id}-${booking.renter}` } });
    if (booking.answer === "DECLINED") {
      await owner.post(`/api/v1/rentals/bookings/${made.id}/decline`, { message: booking.reply });
    } else if (booking.answer !== "REQUESTED") {
      await owner.post(`/api/v1/rentals/bookings/${made.id}/accept`, { message: "See you then. Bring your licence." });
      if (booking.deposit) {
        await owner.post(`/api/v1/rentals/bookings/${made.id}/deposit`,
          { amount: item.deposit ?? 10_000, reference: "Cash", paidOn: colomboDate(0) });
      }
      if (booking.answer === "COMPLETED") {
        await owner.post(`/api/v1/rentals/bookings/${made.id}/complete`);
        const review = await renter.put(`/api/v1/rentals/bookings/${made.id}/review`,
          { rating: booking.review.rating, comment: booking.review.comment });
        if (booking.review.reply) await owner.put(`/api/v1/rentals/reviews/${review.id}/reply`, { text: booking.review.reply });
      }
    }
    state.rentals.bookings[key] = made.id;
    save();
  }
  log("  Requests:", RENTAL_BOOKINGS.length);
}

// ---------------------------------------------------------------------------------------------
// Trips: operators' crews and buses (approved by the admin), travellers' trips, prices and reviews
// ---------------------------------------------------------------------------------------------

/** A rental owner who also runs trip buses, with their rental profile made if it isn't yet. */
async function operator(key) {
  const session = await person(key);
  if (!(await session.get("/api/v1/rentals/host"))) {
    const host = RENTAL_HOSTS.find((candidate) => candidate.key === key);
    await session.put("/api/v1/rentals/host", {
      name: host.name, kind: host.kind, about: host.about, phone: host.phone, whatsapp: host.whatsapp, city: host.city,
      latitude: host.lat, longitude: host.lng,
    });
  }
  return session;
}

const minutesOf = (time) => (time ? Number(time.slice(0, 2)) * 60 + Number(time.slice(3)) : null);

async function trips() {
  state.trips ??= { crew: {}, buses: {}, trips: {} };
  log("Trips:", TRIP_BUSES.length, "buses with", TRIP_CREW.length, "crew;", TRIPS.length, "trips");
  const staff = await admin();

  for (const member of TRIP_CREW) {
    const key = `${member.host}:${member.name}`;
    if (state.trips.crew[key]) continue;
    const { host, ...details } = member;
    const saved = await (await operator(host)).post("/api/v1/rentals/crew", details);
    state.trips.crew[key] = saved.id;
    save();
  }

  for (const item of TRIP_BUSES) {
    if (state.trips.buses[item.name]) continue;
    const host = RENTAL_HOSTS.find((candidate) => candidate.key === item.host);
    const owner = await operator(item.host);
    const photos = [];
    for (const photo of await photoSet(item.photos)) {
      const bytes = readFileSync(photo.path);
      const ticket = await owner.post("/api/v1/rentals/media", { contentType: "image/jpeg", sizeBytes: bytes.length });
      await Session.upload(ticket, bytes);
      photos.push(ticket.publicUrl);
    }
    const { host: _host, photos: _set, driver, conductor, serviced, ...details } = item;
    const created = await owner.post("/api/v1/rentals/trip-buses", {
      ...details, photos, lastServiceOn: colomboDate(-serviced), city: host.city, latitude: host.lat, longitude: host.lng,
      driverId: state.trips.crew[`${item.host}:${driver}`], conductorId: state.trips.crew[`${item.host}:${conductor}`],
    });
    await staff.post(`/api/v1/rentals/admin/trip-buses/${created.id}/approve`);
    state.trips.buses[item.name] = { id: created.id, slug: created.slug, host: item.host };
    save();
    log(`  ${item.name} (${host.city}, ${item.seats} seats)`);
  }

  for (const [index, trip] of TRIPS.entries()) {
    if (state.trips.trips[trip.title]) continue;
    const traveller = await person(trip.traveller);
    const [lat, lng] = CITY[trip.pickup];
    const made = await traveller.post("/api/v1/rentals/trips", {
      title: trip.title, purpose: trip.purpose, groupSize: trip.groupSize, startsOn: colomboDate(trip.inDays),
      endsOn: colomboDate(trip.inDays + trip.days - 1), pickupPlace: trip.pickupPlace, pickupLatitude: lat, pickupLongitude: lng,
      notes: trip.notes,
      stops: trip.stops.map((stop) => ({
        day: colomboDate(trip.inDays + stop.day), minute: minutesOf(stop.time), place: stop.place, latitude: stop.at?.[0] ?? null,
        longitude: stop.at?.[1] ?? null, note: stop.note, overnight: stop.overnight,
      })),
    });
    for (const ask of trip.asks) {
      const bus = state.trips.buses[ask.bus];
      const owner = await operator(bus.host);
      const request = await traveller.post(`/api/v1/rentals/trips/${made.id}/requests?busId=${bus.id}`,
        { phone: `+94 71 000 06${String(index).padStart(2, "0")}`, message: trip.notes },
        { headers: { "Idempotency-Key": `seed-trip-${made.id}-${bus.id}` } });
      if (ask.amount) {
        await owner.post(`/api/v1/rentals/trip-requests/${request.id}/quote`, { amount: ask.amount, note: ask.note, message: ask.reply });
      }
      if (trip.confirm !== ask.bus) continue;
      await traveller.post(`/api/v1/rentals/trip-requests/${request.id}/confirm`);
      if (trip.review) {
        await owner.post(`/api/v1/rentals/trip-requests/${request.id}/complete`);
        const review = await traveller.put(`/api/v1/rentals/trip-requests/${request.id}/review`,
          { rating: trip.review.rating, comment: trip.review.comment });
        if (trip.review.reply) await owner.put(`/api/v1/rentals/trip-reviews/${review.id}/reply`, { text: trip.review.reply });
      }
    }
    state.trips.trips[trip.title] = made.id;
    save();
    log(`  ${trip.title}: ${trip.asks.length} ${trip.asks.length === 1 ? "bus" : "buses"} asked${trip.confirm ? ", one booked" : ""}`);
  }
}

async function likes() {
  log("Saved ads");
  let count = 0;
  for (const [index, buyer] of BUYERS.entries()) {
    const session = await person(buyer.key);
    const picks = state.ads.filter((_, adIndex) => (adIndex + index) % 9 === 0 || (adIndex * 7 + index) % 13 === 0);
    for (const ad of picks.slice(0, 6)) {
      await session.put(`/api/v1/ads/${ad.id}/like`);
      count++;
    }
  }
  log(`  ${count} likes`);
}

// ---------------------------------------------------------------------------------------------
// Reviews & guides
// ---------------------------------------------------------------------------------------------

function readGuide(file) {
  const text = readFileSync(file, "utf8").replace(/\r\n/g, "\n");
  const match = /^---\n([\s\S]*?)\n---\n([\s\S]*)$/.exec(text);
  if (!match) throw new Error(`${file} has no front matter`);
  const meta = Object.fromEntries(match[1].split("\n").map((line) => {
    const at = line.indexOf(":");
    return [line.slice(0, at).trim(), line.slice(at + 1).trim()];
  }));
  return { ...meta, body: match[2].trim(), featured: meta.featured === "true" };
}

async function guides() {
  state.guides ??= {};
  const folder = path.resolve(import.meta.dirname, "data/guides");
  const files = readdirSync(folder).filter((file) => file.endsWith(".md")).sort();
  log("Reviews & guides:", files.length);
  const editor = await admin();
  for (const file of files) {
    if (state.guides[file]) continue;
    const guide = readGuide(path.join(folder, file));
    const bytes = image(guide.cover);
    const ticket = await editor.post("/api/v1/blog/admin/guides/media", { contentType: "image/jpeg", sizeBytes: bytes.length });
    await Session.upload(ticket, bytes);
    const created = await editor.post("/api/v1/blog/admin/guides", {
      title: guide.title, excerpt: guide.excerpt, body: guide.body, coverUrl: ticket.publicUrl, category: guide.category,
      brandSlug: guide.brand ?? null, modelSlug: guide.model ?? null, byline: "MarketWave editors", featured: guide.featured,
    });
    await editor.post(`/api/v1/blog/admin/guides/${created.id}/publish`);
    state.guides[file] = created.slug;
    // Published one after another, so the newest-first order follows the file order reversed.
    await sleep(300);
  }
  save();
}

// ---------------------------------------------------------------------------------------------
// Price history: two years of past asking prices for every seeded spec
// ---------------------------------------------------------------------------------------------

/** Runs SQL in a service database of the compose Postgres; returns what psql prints. */
function psql(statement, database) {
  const run = spawnSync("docker", ["exec", "-i", "marketwave-postgres-1", "psql", "-U", "postgres", "-d", database,
    "-v", "ON_ERROR_STOP=1", "-q", "-tA"], { input: statement, encoding: "utf8" });
  if (run.status !== 0) throw new Error(`psql failed: ${run.stderr}`);
  return run.stdout;
}

/** Search keeps results, stats and histories in Redis for minutes; the seed changed them all. */
function clearSearchCache() {
  const redis = spawnSync("docker", ["exec", "marketwave-redis-1", "redis-cli", "-a", process.env.REDIS_PASSWORD ?? "mw_redis_secret",
    "--no-auth-warning", "EVAL", "local n = 0 for _, k in ipairs(redis.call('KEYS', ARGV[1])) do redis.call('DEL', k) n = n + 1 end return n",
    "0", "search:v1:*"], { encoding: "utf8" });
  if (redis.status !== 0) throw new Error(`redis-cli failed: ${redis.stderr}`);
}

function sql(literal) {
  return literal === null || literal === undefined ? "NULL" : `'${String(literal).replace(/'/g, "''")}'`;
}

async function history() {
  const specs = new Map();
  for (const ad of state.ads) {
    const model = MODELS[ad.model];
    const key = `${model.brand}:${model.model}:${ad.year}`;
    const prices = specs.get(key)?.prices ?? [];
    prices.push(Number(ad.price));
    specs.set(key, { model, year: ad.year, prices });
  }
  log("Price history: 26 months for", specs.size, "specs");

  const history = rng(7);
  const now = new Date();
  const rows = [];
  for (const { model, year, prices } of specs.values()) {
    const today = prices.reduce((sum, price) => sum + price, 0) / prices.length;
    for (let monthsAgo = 26; monthsAgo >= 1; monthsAgo--) {
      // Asking prices drift down about half a percent a month as the vehicle ages, with a bump
      // around the 2025 import reopening.
      const trend = 1 + 0.005 * monthsAgo + (monthsAgo >= 14 && monthsAgo <= 18 ? 0.035 : 0);
      const listings = history.int(2, 5);
      for (let i = 0; i < listings; i++) {
        const from = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth() - monthsAgo, history.int(1, 25), history.int(6, 20)));
        const to = new Date(from.getTime() + history.int(12, 45) * 86_400_000);
        const step = today >= 5_000_000 ? 50_000 : today >= 1_500_000 ? 10_000 : 5_000;
        const price = roundTo(today * trend * (0.96 + history.next() * 0.08), step);
        rows.push(`(gen_random_uuid(), 'LK', ${sql(model.brand)}, ${sql(model.model)}, ${year}, ${sql(model.fuel)}, `
          + `${sql(model.transmission)}, ${price}, 'LKR', ${sql(from.toISOString())}, ${sql(to.toISOString())})`);
      }
    }
  }
  const statement = "INSERT INTO price_observations (ad_id, country, brand_slug, model_slug, manufacture_year, fuel_type, "
    + "transmission, price, currency, live_from, live_to) VALUES\n" + rows.join(",\n") + ";\n";
  psql(statement, "search_db");
  log(`  ${rows.length} past listings`);
}

// ---------------------------------------------------------------------------------------------
// Comparisons: a few pairs written up and opened, so /compare has popular comparisons
// ---------------------------------------------------------------------------------------------

/** Pairs people weigh up: two of one model, and rivals of a kind. The same model takes its second ad. */
const COMPARE_PAIRS = [["mustang", "mustang"], ["thar", "gclass"], ["sprinter", "sprinter"], ["xpulse", "pulsar"], ["actros", "actros"]];

async function compare() {
  state.compare ??= {};
  // Anyone may ask for a write-up: no account, as on the comparison page.
  const visitor = new Session(config, "visitor");
  // Found through search, as a visitor would: the step needs no record of the seeded ads.
  const listed = async (key) => (await visitor.get(`/api/v1/search/ads?brand=${MODELS[key].brand}&model=${MODELS[key].model}&limit=2`)).items;
  const pairs = [];
  for (const [a, b] of COMPARE_PAIRS) {
    const [left, second] = await listed(a);
    const right = a === b ? second : (await listed(b))[0];
    if (left && right) pairs.push([left, right]);
  }
  log("Comparisons:", pairs.length, "pairs, written by the AI model one after another");

  for (const [index, [left, right]] of pairs.entries()) {
    const key = `${left.slug}-vs-${right.slug}`;
    if (state.compare[key]) continue;
    const path = `/api/v1/compare/${left.slug}/${right.slug}`;
    const started = await visitor.post(`${path}/write-up`);
    if (started.status === "UNAVAILABLE") {
      log("  no AI model running: each is written when someone first opens it");
      return;
    }
    let status = started.status;
    try {
      await until(`the ${left.title} vs ${right.title} write-up`, async () => {
        status = (await visitor.get(path)).writeUp.status;
        return status !== "GENERATING";
      }, { timeoutMs: 180_000, intervalMs: 3_000 });
    } catch {
      status = "GENERATING";
    }
    if (status !== "READY") {
      log(`  ${left.title} vs ${right.title}: ${status.toLowerCase()}, written when someone opens it`);
      continue;
    }
    // Opened a few times each, fewer down the list, so the popular ones come in this order.
    for (let view = 0; view < pairs.length - index; view++) await visitor.get(path);
    state.compare[key] = true;
    save();
    log(`  ${left.title} vs ${right.title}`);
  }
}

// ---------------------------------------------------------------------------------------------

async function main() {
  const started = Date.now();
  await preflight();
  const steps = { users, wanted, stores, slots, ads, auctions, preorders, chats, offers, garage, likes, customers, stations, rentals,
    trips, guides, history, compare };
  for (const step of STEPS) {
    if (runs(step)) await steps[step]();
  }
  if (!only) {
    const marker = new Session(config, "marker");
    try {
      await marker.register({ email: MARKER, password: PASSWORD, firstName: "Seed", lastName: "Marker", country: "LK", seller: false });
    } catch (error) {
      if (!(error instanceof ApiError) || error.status !== 409) throw error;
    }
  }
  clearSearchCache();
  const minutes = ((Date.now() - started) / 60_000).toFixed(1);
  log(`Done in ${minutes} min. Sign in as any seed.<name>@marketwave.local with ${PASSWORD}`);
  log("Marketplace: http://localhost:3000   Dealer sites: http://<handle>.localhost:3000");
  log(`Dealer-site customers (${SITE_CUSTOMERS.map((customer) => `seed.${customer.key}`).join(", ")}) sign in on the dealer's own `
    + "site, e.g. http://colombo-prestige.localhost:3000/login");
}

main().catch((error) => {
  save();
  console.error(error);
  process.exit(1);
});
