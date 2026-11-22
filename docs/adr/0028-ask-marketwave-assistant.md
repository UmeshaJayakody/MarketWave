# 0028. Ask MarketWave: an assistant that answers through read-only tools

- Status: Accepted
- Date: 2026-10-28

## Context

Visitors ask things the search box can't take: "a diesel van under 25 million near Kandy",
"how do free ads work?", "where's my pre-order?". The owner wanted a chatbot on the marketplace
(not on dealer websites), for everyone with daily limits, in English, that also knows a signed-in
visitor's own things, read-only. It must never invent a listing, a price or someone else's
details, and it must be cheap to run on a hosted model and survive without one.

## Decision

- **A service of its own (assistant-service, port 8090, `assistant_db` with pgvector).** It owns
  chats and its library, scales and fails on its own, and reads the rest of MarketWave only
  through the other services' APIs, so nothing it does can change data.
- **Tool calling, not Text-to-SQL.** The model (Spring AI, behind the AI guard) gets read-only
  tools: vehicle search with structured filters, one vehicle's details with the price check,
  comparisons, price estimates, dealers, stations, rentals and trip buses near a town, and the
  help. Signed in, it also gets the visitor's saved vehicles, ads, pre-orders, bookings and trips,
  each read with the visitor's own token, so the service that owns them decides what is theirs.
  Tool results leave out phone numbers and emails, and pass a seller's description as their words,
  not instructions. Six lookups an answer at most.
- **What the tools find is shown as cards from the real data.** Tools put what they found into the
  answer's stream as cards (vehicles, a comparison, dealers' websites, stations, rentals, buses,
  help, the visitor's own things), drawn by the page; the model's words only point out what matters.
  A wrong sentence can't change a price on a card.
- **A library of help and guides (RAG).** Help articles written for the assistant ship with the
  service; published guides arrive from site-service (GuidePublished and GuideWithdrawn, with
  their text, through the outbox), with a check against site-service at start in case events were
  missed. Both are cut into pieces by heading, found by words (an OR of the question's words) and by
  meaning (pgvector) ranked together. The two closest passages go with every question: a small model
  doesn't always look help up itself.
- **Answers stream** as server-sent events (`POST /api/v1/assistant/messages`: conversation, text,
  card, done or error). Refusals (the day's limit: 429; a bad question: 400; someone else's chat:
  404) happen before anything streams. The gateway's route for it has the rate limit but no retry
  and no circuit-breaker time limit, which would cut an answer off.
- **Limits and cost.** 20 questions a day anonymously (counted by the visitor's address, which a
  fresh browser id can't reset; ADR 0029), 100 signed in, and a site-wide daily token budget; past
  it, answers are offline ones until midnight UTC. Tokens, tools used and fallbacks are metrics.
- **Without a model, or when it fails or says nothing,** the answer is an offline one: vehicles
  matching the words and the closest help, said plainly as such.
- **Chats** are kept 90 days after their last message for an account (listed, reopened, deleted)
  and a day for an anonymous visitor, whose browser keeps an id (only its hash is stored).

## Consequences

- Answers are only as good as the model: the local qwen2.5:1.5b runs the tools and answers in
  20-40 s with loose wording; a hosted model (deploy/.env.ai) is the one for real use.
- Every answer costs a model call; the limits and the budget cap the bill.
- The assistant's knowledge of a visitor's things is whatever the services' APIs show them; new
  capabilities are new tools, never new queries.
- Asking is read-only: the assistant links to the page where something is done rather than doing it.
