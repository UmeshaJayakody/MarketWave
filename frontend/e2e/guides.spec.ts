import { expect, test } from "@playwright/test";
import { ADMIN, API, adminToken, backendUp, signIn, uniqueWord } from "./support";

/**
 * Reviews & guides: staff write an article in the admin editor, preview and publish it, and
 * readers find it on /guides (site-service -> revalidation -> the cached pages). Also the
 * pages the footer links to, and the old /blog address.
 */
test.beforeAll(async ({ request }) => {
  test.skip(!(await backendUp(request)), "needs the backend (deploy/scripts/run-local.sh)");
});

test("staff write and publish an article, and readers find it", async ({ page, isMobile }) => {
  test.skip(isMobile, "the editor is a desktop tool");
  test.setTimeout(120_000);
  const title = `Checking brake pads ${uniqueWord()}`;

  await signIn(page, ADMIN.email, ADMIN.password);
  await page.goto("/admin/guides/new");
  await page.getByLabel("Title").fill(title);
  await page.getByLabel("Summary").fill("Five minutes with a torch tells you when they need changing.");
  await page.getByLabel("Category").selectOption({ label: "Maintenance" });
  await page.getByLabel("Article text").fill("Pads wear on every stop.\n\n## What to look for\n\n- **Thickness** under 3 mm\n- A squeal when braking");

  // The preview is the article as readers will see it.
  await page.getByRole("radio", { name: "Preview" }).click();
  await expect(page.getByRole("heading", { name: "What to look for" })).toBeVisible();

  await page.getByRole("button", { name: "Save" }).click();
  await expect(page).toHaveURL(/\/admin\/guides\/[0-9a-f-]{36}$/);
  const id = /\/admin\/guides\/([0-9a-f-]{36})/.exec(page.url())![1];
  // The page left behind stays in the DOM, hidden (Next keeps it for going back): look at the visible one.
  await expect(page.getByText("Draft", { exact: true }).filter({ visible: true })).toBeVisible();

  await page.getByRole("button", { name: "Publish" }).click();
  await page.getByRole("dialog").getByRole("button", { name: "Publish" }).click();
  await expect(page.getByText("Published on Reviews & guides")).toBeVisible();

  // Readers: the article page, then the list (refreshed by the publish).
  const { slug } = await (await page.request.get(`${API}/api/v1/blog/admin/guides/${id}`, {
    headers: { Authorization: `Bearer ${await adminToken()}` },
  })).json();
  await page.goto(`/guides/${slug}`);
  await expect(page.getByRole("heading", { level: 1, name: title })).toBeVisible();
  await expect(page.getByRole("heading", { name: "What to look for" })).toBeVisible();
  await expect.poll(async () => {
    await page.goto("/guides?category=maintenance");
    return page.getByRole("link", { name: title }).count();
  }, { timeout: 20_000 }).toBeGreaterThan(0);

  // Leave no test article behind.
  const removed = await page.request.delete(`${API}/api/v1/blog/admin/guides/${id}`, {
    headers: { Authorization: `Bearer ${await adminToken()}` },
  });
  expect(removed.status()).toBe(204);
});

test("the footer's pages are there, each with one heading", async ({ page }) => {
  for (const [path, heading] of [
    ["/about", "Buying a vehicle should feel safe."],
    ["/contact", "How can we help?"],
    ["/pricing", "Free ads every month. Pay only for more."],
    ["/terms", "Terms of service"],
    ["/privacy", "Privacy policy"],
    ["/guides", "Read before you buy"],
  ]) {
    await page.goto(path);
    await expect(page.getByRole("heading", { level: 1 })).toHaveText(heading);
    await expect(page.getByRole("heading", { level: 1 })).toHaveCount(1);
  }
  // Prices come live from commerce-service, one row per vehicle type.
  await page.goto("/pricing");
  await expect(page.getByRole("rowheader", { name: "Cars" })).toBeVisible();
});

test("the old /blog address leads to Reviews & guides", async ({ page }) => {
  await page.goto("/blog");
  await expect(page).toHaveURL(/\/guides$/);
});
