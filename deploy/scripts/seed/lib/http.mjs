// A signed-in person talking to the local stack: the refresh cookie (rotated on every
// refresh, so only the latest one is kept), an access token renewed before it expires, and
// polite retries when the gateway rate-limits.
import { randomUUID } from "node:crypto";

export const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

/** Runs fn until it returns a truthy value, or fails after timeoutMs. */
export async function until(what, fn, { timeoutMs = 60_000, intervalMs = 1_000 } = {}) {
  const deadline = Date.now() + timeoutMs;
  let last;
  for (;;) {
    try {
      const result = await fn();
      if (result) return result;
    } catch (error) {
      last = error;
    }
    if (Date.now() > deadline) throw new Error(`Timed out waiting for ${what}${last ? `: ${last.message}` : ""}`);
    await sleep(intervalMs);
  }
}

export class ApiError extends Error {
  constructor(method, url, status, body) {
    super(`${method} ${url} -> ${status} ${typeof body === "string" ? body.slice(0, 300) : JSON.stringify(body).slice(0, 300)}`);
    this.status = status;
    this.body = body;
  }

  get code() {
    return typeof this.body === "object" && this.body ? this.body.code : undefined;
  }
}

async function readBody(response) {
  const text = await response.text();
  if (!text) return null;
  try {
    return JSON.parse(text);
  } catch {
    return text;
  }
}

/**
 * fetch with retries on 429 (waiting as the rate-limit headers say), on connection errors, and on
 * the gateway's 503 for a service it can't reach yet: right after a reset a service may still be
 * registering or warming up, and the gateway's breaker stays open for a while.
 */
export async function call(method, url, { headers = {}, body, raw } = {}) {
  for (let attempt = 1; ; attempt++) {
    let response;
    try {
      response = await fetch(url, {
        method,
        headers: raw ? headers : { ...(body !== undefined ? { "Content-Type": "application/json" } : {}), ...headers },
        body: raw ?? (body !== undefined ? JSON.stringify(body) : undefined),
      });
    } catch (error) {
      if (attempt >= 5) throw error;
      await sleep(1_000 * attempt);
      continue;
    }
    if (response.status === 429 && attempt < 12) {
      const cost = Number(response.headers.get("x-ratelimit-requested-tokens") ?? 6);
      const rate = Number(response.headers.get("x-ratelimit-replenish-rate") ?? 1);
      const retryAfter = Number(response.headers.get("retry-after") ?? 0);
      await sleep(Math.max(retryAfter * 1_000, (cost / Math.max(rate, 1)) * 1_000) + 300);
      continue;
    }
    if (response.status === 503 && attempt < 24 && /\/fallback\//.test(await response.clone().text())) {
      await sleep(5_000);
      continue;
    }
    return response;
  }
}

export class Session {
  /**
   * @param config.gateway   the API gateway, for everything but auth
   * @param config.identity  identity-service itself (run-local), for auth calls: skips the
   *                         gateway's per-IP limit on logins and registrations
   * @param site             a dealer site's handle, for that site's own customer account (what
   *                         the frontend's proxy says on the dealer's address)
   */
  constructor(config, label, site = null) {
    this.config = config;
    this.label = label;
    this.site = site;
    this.cookie = null;
    this.token = null;
    this.expiresAt = 0;
    this.user = null;
    this.refreshing = null;
  }

  async #auth(path, body) {
    const url = `${this.config.identity}/api/v1/auth${path}`;
    const headers = { ...(this.cookie ? { Cookie: this.cookie } : {}), ...(this.site ? { "X-MarketWave-Site": this.site } : {}) };
    const response = await call("POST", url, { body, headers });
    const cookies = response.headers.getSetCookie?.() ?? [];
    const refresh = cookies.find((value) => value.startsWith("mw_refresh="));
    if (refresh) this.cookie = refresh.split(";")[0];
    const payload = await readBody(response);
    if (!response.ok) throw new ApiError("POST", url, response.status, payload);
    if (payload?.accessToken) {
      this.token = payload.accessToken;
      this.expiresAt = Date.parse(payload.expiresAt);
      if (payload.user) this.user = payload.user;
    }
    return payload;
  }

  register(details) {
    return this.#auth("/register", details);
  }

  login(email, password) {
    return this.#auth("/login", { email, password });
  }

  verifyEmail(token) {
    return this.#auth("/verify-email", { token });
  }

  /** One refresh at a time: the cookie rotates, and a reused one ends the whole session. */
  refresh() {
    this.refreshing ??= this.#auth("/refresh").finally(() => {
      this.refreshing = null;
    });
    return this.refreshing;
  }

  async #fresh() {
    if (this.token && Date.now() > this.expiresAt - 120_000) await this.refresh();
  }

  /** A call through the gateway with this person's token. */
  async api(method, path, { body, headers = {}, expect = [200, 201, 202, 204] } = {}) {
    await this.#fresh();
    const url = `${this.config.gateway}${path}`;
    const response = await call(method, url, {
      body,
      headers: { ...(this.token ? { Authorization: `Bearer ${this.token}` } : {}), ...headers },
    });
    const payload = await readBody(response);
    if (!expect.includes(response.status)) throw new ApiError(method, url, response.status, payload);
    return payload;
  }

  get(path, options) {
    return this.api("GET", path, options);
  }

  post(path, body, options = {}) {
    return this.api("POST", path, { ...options, body });
  }

  put(path, body, options = {}) {
    return this.api("PUT", path, { ...options, body });
  }

  /** A presigned upload straight to object storage (no token). */
  static async upload(ticket, bytes) {
    const response = await call("PUT", ticket.uploadUrl, { headers: ticket.headers ?? {}, raw: bytes });
    if (!response.ok) throw new ApiError("PUT", ticket.uploadUrl, response.status, await readBody(response));
  }
}

export const uuid = () => randomUUID();
