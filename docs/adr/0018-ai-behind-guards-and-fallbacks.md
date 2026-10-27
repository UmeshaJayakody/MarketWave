# 0018. AI behind guards and fallbacks, and only where the sentence supports it

- Status: Accepted
- Date: 2026-07-23

## Context

Phase 7 uses language models in four places: reading a typed search ("family SUV under 8 million
near Kandy"), embedding ads and queries for semantic search, drafting ad descriptions, and
reading new ads for scam warning signs. Models are the slowest and least predictable thing a
request can touch. They may be hosted (cost per call, an outage we cannot fix) or local (Ollama
on a laptop CPU takes 5 to 12 seconds to answer). Tried on real sentences, a small local model
(qwen2.5 1.5B) was also confidently wrong: asked about "room for my big family", it returned a
make, a price range, years, a mileage and a condition, none of them in the sentence.

## Decision

- **Models are configuration.** `commons-ai` brings Spring AI's Ollama and OpenAI starters and
  switches each model on with `AI_CHAT_PROVIDER` / `AI_EMBEDDING_PROVIDER` (`ollama`, `openai`
  or any OpenAI-compatible API, or `none`, the default). Services ask for a `ChatModel` or
  `EmbeddingModel` bean and use a null object when there is none.
- **Every feature works without a model.** Sentences are read by a rule-based interpreter
  (Interpreter pattern) that always runs; search ranks by keywords; descriptions come from a
  template; moderation runs its rules. The model only adds to these.
- **Every call goes through `AiGuard`:** a per-operation circuit breaker (resting a failing
  model), a bulkhead (a slow model cannot hold every request thread), and a timeout (4 s by
  default, `AI_TIMEOUT`, kept under the gateway's 15 s). A failure, a timeout, a full bulkhead
  or an open circuit all give an empty result and the fallback, never an error. Calls run on
  virtual threads; metrics count each outcome per operation.
- **Model output is checked before it is used.** A model's reading of a search counts only
  where the sentence supports it (`Grounding`): makes, models and places must be named in it;
  numbers must appear in it, in the unit it uses; a range the rules read stays theirs; a body
  type may be implied only by words that imply it ("family", "seats", "off road"). A drafted
  description must be about this vehicle, contain no contact details or banned words, and no
  number the seller did not give. Anything that fails is dropped, and the fallback answers.
- **Models never decide anything irreversible.** The scam check can only send an ad to a
  person (a moderation flag); it cannot reject one. Its call happens before the submit
  transaction, so the moderation chain itself stays pure.
- **Readings are cached** in Redis, keyed by a version that changes with the reading logic. A
  reading given while the model was failing is not cached, so the next asker gets the model's.

## Consequences

- Turning a model off, or losing it, degrades answers but never breaks a page or a test; CI
  runs without one, with stand-in models where the AI path itself is tested.
- Checking output throws away some correct inferences (a model that rightly guesses a budget
  from "nothing too expensive" is ignored). For filters people can see and remove, precision
  matters more than recall.
- A local CPU model is too slow for interactive use at the default timeout; it is for trying
  the AI path locally, with `AI_TIMEOUT=10s`. Production would use a hosted model.
