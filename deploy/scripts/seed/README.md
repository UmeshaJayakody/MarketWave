# Demo seed

Fills an empty local stack with a believable marketplace, so every page can be checked against real data:

| What | How many |
|---|---|
| Dealers, each with a published website | 6 (four on the MarketWave template, one Bold, one Minimal) |
| Private sellers / buyers | 6 / 6 |
| Live ads with real photos, across all eight categories | 58 |
| Auctions with bids | 4 |
| Pre-order vehicles on their way, with registrations at different stages, deposits and a message to everyone | 3 (8 registrations) |
| Chats, wanted requests, garage vehicles, saved ads | 3, 6, 3, about 30 |
| Customers of Colombo Prestige's own website (accounts there only): one pre-ordered the G-Class, one is chatting about a Mustang | 2 (`seed.nadeesha`, `seed.kasun`) |
| Reviews & guides articles | 8 |
| Price history | 26 months for every seeded make, model and year |
| Comparisons written by the AI model and opened, so /compare lists them as popular (skipped without a model) | 5 |

## Run it

```bash
deploy/scripts/seed/reset-local.sh      # wipes local data (keeps the Ollama models), restarts everything with AI search on
node deploy/scripts/seed/seed.mjs       # about five minutes
```

End-to-end tests (`npm run e2e` in `frontend/`) add their own users, stores, ads and wanted requests to whatever stack they run against. Run the two commands again before showing the site to anyone.

The seed needs Docker running the compose stack, the backend started with `deploy/scripts/run-local.sh` (it signs people up directly on identity-service, at :8081, so the gateway's sign-in rate limit does not slow it down), Node 24, and `npm install` done in `frontend/` (the photo crops use its `sharp`).

Options:

- `--only users,stores,ads`: run some steps only (`users`, `wanted`, `stores`, `slots`, `ads`, `auctions`, `preorders`, `chats`, `offers`, `garage`, `likes`, `customers`, `stations`, `rentals`, `trips`, `guides`, `history`, `compare`).
- `--force`: run on a stack that is already seeded.
- `--gateway`, `--identity`, `--mailpit`: other addresses.

A run that stops halfway can be started again: what it already created is in `.cache/seed-state.json`.

## Accounts

Everyone's password is `Seed-Drive-2026`.

| Who | Email |
|---|---|
| Admin | `admin@marketwave.local` (password `MarketWave-2026-dev`) |
| Dealers | `seed.colombo@`, `seed.kandy@`, `seed.kurunegala@`, `seed.galle@`, `seed.negombo@`, `seed.jaffna@` |
| Private sellers | `seed.nimal@`, `seed.shanika@`, `seed.tharindu@`, `seed.ayesha@`, `seed.pradeep@`, `seed.ishara@` |
| Buyers | `seed.malsha@`, `seed.ravindu@`, `seed.sanduni@`, `seed.lahiru@`, `seed.hiruni@`, `seed.dilan@` |
| Station owners | `seed.asanka@` (Lanka Auto Care), `seed.mahesh@` (Sparkle Car Spa), `seed.priyanka@` (ChargeNet), `seed.rohan@` (Jaffna) |
| Rental owners | `seed.suresh@` (Kandy Tour Wheels), `seed.dilini@` (Colombo Luxe Rentals), `seed.kavinda@` (Southern Coast Rides), `seed.nuwan@` (private owner, Negombo), `seed.ganesh@` (Northern Coach Hire; also runs trip buses, like Kandy Tour Wheels) |

All emails end in `marketwave.local`. Dealer websites are at `http://<handle>.localhost:3000`, for example `http://colombo-prestige.localhost:3000`.

## How it works

Everything goes through the public APIs, as a person would: sign-up and email verification (read from Mailpit), stores and their websites, mock payments for extra ad slots, ads with photo uploads, moderation approval by the admin, then auctions, chats and the rest. The data lives in `data/catalog.mjs`, and the articles in `data/guides/*.md`.

The ad photos are crops of the site's own photography in `frontend/public/images` (and of the vehicle-type night photos in `photos/types`, which the site no longer shows): each vehicle gets several views (the whole vehicle, the front, a detail, the scene), cached in `.cache/photos`.

So the ads cover only the photographed vehicles: Ford Mustang, Mahindra Thar, Mercedes-Benz G-Class, Sprinter, X-Class, Actros and Tourismo, Hero XPulse 200, Bajaj Pulsar NS200 and RE three-wheelers, and Ashok Leyland Viking. Try searches about those ("diesel lorry under 40 million", "G-Class near Colombo", "bike under 1.5 million"); small cars and hybrids such as the Toyota Aqua aren't in the demo, so searches for them find nothing.

The station finder gets 13 stations across the island (service, wash and EV charging), each approved by the admin except one left in the approval queue, with services and prices, chargers, opening hours, offers, reviews with replies, and bookings that are confirmed, declined or still waiting. They have generated logos and no cover photos: the demo photography has no garages or chargers.

Rentals get five owners with nine vehicles (a self-drive Thar, a van and a coach with drivers, a chauffeured G-Class, a Mustang, tuk-tuks, a trail bike and a double cab), using the vehicle photos, with requests that are confirmed, declined or waiting, and reviews of rentals that are done.

The trip planner gets three buses with their crews (two from Northern Coach Hire, one from Kandy Tour Wheels) and four trips: a pilgrimage with two prices to choose from (Malsha), a school trip with its bus booked (Dilan), an office outing waiting for a price (Ravindu), and a wedding party's trip that's done and reviewed (Sanduni).

The only data written directly is the price history: two years of past asking prices go into `search_db.price_observations`, because no API can backdate a listing. The seed then clears the cached histories in Redis.
