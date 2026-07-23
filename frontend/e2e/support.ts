import { readFileSync, statSync } from "node:fs";
import path from "node:path";
import { expect, request as playwrightRequest, type APIRequestContext, type Page } from "@playwright/test";

/** Shared steps for tests that run against the real backend (deploy/scripts/run-local.sh). */
export const API = process.env.E2E_API_URL ?? "http://localhost:8080";
export const MAILPIT = process.env.MAILPIT_URL ?? "http://localhost:8025";
export const ADMIN = { email: process.env.ADMIN_EMAIL ?? "admin@marketwave.local", password: process.env.ADMIN_PASSWORD ?? "MarketWave-2026-dev" };
export const PHOTO = path.join(__dirname, "../../deploy/scripts/fixtures/sample-car.jpg");

export async function backendUp(request: APIRequestContext): Promise<boolean> {
  return request.get(`${API}/api/v1/taxonomy`).then((r) => r.ok()).catch(() => false);
}

/** Letters only: a long digit run in a title reads as a phone number to moderation. */
export const uniqueWord = () => (Date.now().toString(36) + Math.random().toString(36)).replace(/[^a-z]/g, "").slice(0, 10);

/**
 * POST to a rate-limited auth endpoint (login, register). A full run makes more of these
 * than the gateway's per-IP burst allows, so on 429 wait for the bucket to refill and retry,
 * as a well-behaved client would.
 */
async function postPolitely(request: APIRequestContext, url: string, data: unknown) {
  for (let attempt = 1; ; attempt++) {
    const response = await request.post(url, { data });
    if (response.status() !== 429 || attempt === 10) return response;
    const headers = response.headers();
    const cost = Number(headers["x-ratelimit-requested-tokens"] ?? 6);
    const rate = Number(headers["x-ratelimit-replenish-rate"] ?? 1);
    await new Promise((resolve) => setTimeout(resolve, (cost / rate) * 1000 + 250));
  }
}

export async function confirmEmail(request: APIRequestContext, email: string) {
  await expect
    .poll(async () => (await (await request.get(`${MAILPIT}/api/v1/search?query=to:${email}`)).json()).messages_count, { timeout: 15_000 })
    .toBeGreaterThan(0);
  const { messages } = await (await request.get(`${MAILPIT}/api/v1/search?query=to:${email}`)).json();
  const message = await (await request.get(`${MAILPIT}/api/v1/message/${messages[0].ID}`)).json();
  const token = /verify-email\?token=([\w-]+)/.exec(message.Text)?.[1];
  expect(token, "verification link in the email").toBeTruthy();
  expect((await request.post(`${API}/api/v1/auth/verify-email`, { data: { token } })).status()).toBe(204);
}

/**
 * A new seller with a confirmed email. Registering through page.request stores the refresh
 * cookie in that browser context, so the app restores the session on load.
 */
export async function verifiedSeller(page: Page, extra: Record<string, string> = {}): Promise<{ email: string }> {
  const email = `seller-${uniqueWord()}@example.com`;
  const registered = await postPolitely(page.request, `${API}/api/v1/auth/register`, {
    email, password: "Kandy-Lake-2026", firstName: "Nimal", country: "LK", city: "Kandy", phone: "077 123 4567", seller: true, ...extra,
  });
  expect(registered.status()).toBe(201);
  await confirmEmail(page.request, email);
  return { email };
}

/** An access token for the browser context's session (after the email is confirmed, so the claim is in it). */
export async function accessToken(request: APIRequestContext): Promise<string> {
  const response = await request.post(`${API}/api/v1/auth/refresh`);
  expect(response.ok()).toBe(true);
  return (await response.json()).accessToken;
}

let admin: { token: string; expiresAt: number } | null = null;

/**
 * The moderator's access token, reused while it is valid (logins are rate limited per IP).
 * Logged in through a context of its own: a page's context would lose its session cookie.
 */
export async function adminToken(): Promise<string> {
  if (admin && admin.expiresAt - Date.now() > 60_000) return admin.token;
  const context = await playwrightRequest.newContext();
  try {
    const response = await postPolitely(context, `${API}/api/v1/auth/login`, ADMIN);
    expect(response.ok()).toBe(true);
    const body = await response.json();
    admin = { token: body.accessToken, expiresAt: Date.parse(body.expiresAt) };
    return admin.token;
  } finally {
    await context.dispose();
  }
}

/** Through the sign-in form; like postPolitely, waits out the gateway's per-IP limit on logins. */
export async function signIn(page: Page, email: string, password: string) {
  await page.goto("/login");
  await page.getByLabel("Email").fill(email);
  await page.getByLabel("Password", { exact: true }).fill(password);
  for (let attempt = 1; ; attempt++) {
    await page.getByRole("button", { name: "Sign in" }).click();
    try {
      await expect(page).not.toHaveURL(/\/login/, { timeout: 5_000 });
      return;
    } catch (error) {
      if (attempt === 8) throw error;
      await page.waitForTimeout(6_500);
    }
  }
}

/**
 * An ad with one photo, submitted through the API (draft, presigned upload, thumbnails,
 * submit), once commerce-service has answered: PENDING_REVIEW with a free or paid slot, or
 * PAYMENT_REQUIRED when the seller has none left.
 */
export async function submittedAd(request: APIRequestContext, token: string, title: string, extra: Record<string, unknown> = {}) {
  const auth = { Authorization: `Bearer ${token}` };
  const ad = {
    title, description: "Dealer maintained, full service history.", categoryId: 1, brandId: 1, modelId: 1, bodyTypeId: 2,
    manufactureYear: 2018, mileageKm: 48000, fuelType: "HYBRID", transmission: "AUTOMATIC", condition: "USED", features: [],
    price: 7_250_000, currency: "LKR", negotiable: true, country: "LK", city: "Kandy", showPhone: false, ...extra,
  };
  // A new store reaches listing-service through an event; retry briefly until it has.
  let created;
  await expect.poll(async () => {
    created = await request.post(`${API}/api/v1/ads`, { headers: auth, data: ad });
    return created.status();
  }, { timeout: 15_000 }).toBe(201);
  const { id } = await created!.json();

  const ticket = await (await request.post(`${API}/api/v1/ads/${id}/photos`, {
    headers: auth, data: { view: "FRONT_ANGLE", contentType: "image/jpeg", sizeBytes: statSync(PHOTO).size },
  })).json();
  const upload = await request.put(ticket.uploadUrl, { headers: ticket.headers, data: readFileSync(PHOTO) });
  expect(upload.ok()).toBe(true);
  await request.post(`${API}/api/v1/ads/${id}/photos/${ticket.photo.id}/complete`, { headers: auth });
  await expect.poll(async () => (await (await request.get(`${API}/api/v1/ads/${id}/manage`, { headers: auth })).json()).photos[0].status,
    { timeout: 30_000 }).toBe("READY");
  expect((await request.post(`${API}/api/v1/ads/${id}/submit`, { headers: auth })).ok()).toBe(true);
  // The slot saga: listing -> Kafka -> commerce -> Kafka -> listing.
  let status = "SUBMITTED";
  await expect.poll(async () => {
    status = (await (await request.get(`${API}/api/v1/ads/${id}/manage`, { headers: auth })).json()).status;
    return status;
  }, { timeout: 30_000 }).not.toBe("SUBMITTED");
  return { id: id as string, status };
}

/** An approved, live ad with one photo, created through the API. Returns its id and slug. */
export async function createLiveAd(request: APIRequestContext, token: string, title: string, extra: Record<string, unknown> = {}) {
  const { id, status } = await submittedAd(request, token, title, extra);
  expect(["PENDING_REVIEW", "ACTIVE"], "the seller had a slot for it").toContain(status);
  if (status === "ACTIVE") {
    // Sellers with approved ads behind them and a clean submission go live without review.
    const { slug } = await (await request.get(`${API}/api/v1/ads/${id}/manage`, { headers: { Authorization: `Bearer ${token}` } })).json();
    return { id, slug: slug as string };
  }
  const approved = await request.post(`${API}/api/v1/moderation/ads/${id}/approve`, { headers: { Authorization: `Bearer ${await adminToken()}` } });
  expect(approved.ok()).toBe(true);
  const { slug } = await approved.json();
  return { id, slug: slug as string };
}

/** Waits until search-service has indexed matching ads (event -> outbox -> Kafka -> read model). */
export async function untilSearchable(request: APIRequestContext, query: string, count = 1) {
  await expect.poll(async () => (await (await request.get(`${API}/api/v1/search/ads?${query}`)).json()).items.length, { timeout: 30_000 })
    .toBeGreaterThanOrEqual(count);
}
