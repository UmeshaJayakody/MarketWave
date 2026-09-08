# Demo seed

Fills an empty local stack with a believable marketplace, so every page can be checked against real data:

| What | How many |
|---|---|
| Dealers, each with a published website | 6 (four on the MarketWave template, one Bold, one Minimal) |
| Private sellers / buyers | 6 / 6 |
| Live ads with real photos, across all eight categories | 58 |
| Auctions with bids | 4 |
| Reservations on incoming stock | 2 |
| Chats, wanted requests, garage vehicles, saved ads | 3, 6, 3, about 30 |
| Reviews & guides articles | 8 |
| Price history | 26 months for every seeded make, model and year |

## Run it

```bash
deploy/scripts/seed/reset-local.sh      # wipes local data (keeps the Ollama models), restarts everything with AI search on
node deploy/scripts/seed/seed.mjs       # about five minutes
```

The seed needs Docker running the compose stack, the backend started with `deploy/scripts/run-local.sh` (it signs people up directly on identity-service, at :8081, so the gateway's sign-in rate limit does not slow it down), Node 24, and `npm install` done in `frontend/` (the photo crops use its `sharp`).

Options:

- `--only users,stores,ads`: run some steps only (`users`, `wanted`, `stores`, `slots`, `ads`, `auctions`, `reservations`, `chats`, `offers`, `garage`, `likes`, `guides`, `history`).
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

All emails end in `marketwave.local`. Dealer websites are at `http://<handle>.localhost:3000`, for example `http://colombo-prestige.localhost:3000`.

## How it works

Everything goes through the public APIs, as a person would: sign-up and email verification (read from Mailpit), stores and their websites, mock payments for extra ad slots, ads with photo uploads, moderation approval by the admin, then auctions, chats and the rest. The data lives in `data/catalog.mjs`, and the articles in `data/guides/*.md`.

The ad photos are crops of the site's own photography in `frontend/public/images`: each vehicle gets several views (the whole vehicle, the front, a detail, the scene), cached in `.cache/photos`.

The only data written directly is the price history: two years of past asking prices go into `search_db.price_observations`, because no API can backdate a listing. The seed then clears the cached histories in Redis.
