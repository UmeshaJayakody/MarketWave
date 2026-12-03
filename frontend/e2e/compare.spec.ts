import { expect, test, type APIRequestContext, type Page } from "@playwright/test";
import { API, backendUp } from "./support";

/**
 * Comparing two listed vehicles: Compare on the ad pages fills a tray of two, the tray checks
 * they're the same kind and links to the comparison, and the comparison shows the facts with
 * the better side marked and the AI write-up in whatever state it's in (written, being written,
 * or no model running), so these tests don't depend on a model. Uses the demo seed's ads.
 */

test.describe.configure({ mode: "serial" });

test.beforeAll(async ({ request }) => {
  test.skip(!(await backendUp(request)), "needs the backend (deploy/scripts/run-local.sh)");
});

test.skip(({ isMobile }) => isMobile, "one viewport is enough for the journey");

interface Hit { slug: string; title: string }

async function listed(request: APIRequestContext, category: string, limit: number): Promise<Hit[]> {
  const response = await request.get(`${API}/api/v1/search/ads?category=${category}&limit=${limit}`);
  return response.ok() ? ((await response.json()) as { items: Hit[] }).items : [];
}

async function pressCompare(page: Page, ad: Hit) {
  await page.goto(`/ads/${ad.slug}`);
  await page.getByRole("button", { name: "Compare", exact: true }).click();
  await expect(page.getByRole("button", { name: "In your compare tray" })).toBeVisible();
}

test("two cars from the tray to the comparison", async ({ page, request }) => {
  test.setTimeout(90_000);
  const cars = await listed(request, "cars", 3);
  test.skip(cars.length < 3, "needs three cars listed (the demo seed has them)");
  const [first, second, third] = cars;

  await pressCompare(page, first);
  const tray = page.getByRole("complementary", { name: "Compare tray" });
  await expect(tray).toContainText("1 of 2");
  await expect(tray).toContainText("Press Compare on another vehicle");

  // The tray stays from page to page; a third vehicle doesn't fit.
  await pressCompare(page, second);
  await expect(tray).toContainText("2 of 2");
  await page.goto(`/ads/${third.slug}`);
  await page.getByRole("button", { name: "Compare", exact: true }).click();
  await expect(page.getByText("You're comparing two already")).toBeVisible();

  await tray.getByRole("link", { name: "Compare these two" }).click();
  await expect(page).toHaveURL(new RegExp(`/compare/${first.slug}-vs-${second.slug}$`));
  await expect(page.getByRole("heading", { level: 1 })).toContainText("vs");
  await expect(page.getByRole("heading", { name: "The facts" })).toBeVisible();
  for (const fact of ["Price", "Year", "Mileage", "Features"]) {
    await expect(page.getByRole("rowheader", { name: fact, exact: true })).toBeVisible();
  }
  // The tray isn't in the way on the comparison itself.
  await expect(tray).toBeHidden();

  // The write-up: stored, being written, or not available without a model. Never stuck blank.
  const writeUp = page.getByRole("region", { name: "Which to buy" });
  await expect(writeUp).toContainText(
    /Better buy for most people|It depends on what you need|Writing the comparison|isn't available right now|couldn't write this comparison|a lot of new comparisons/,
    { timeout: 20_000 },
  );
});

test("a car and a bike can't be compared", async ({ page, request }) => {
  test.setTimeout(60_000);
  const [[car], [bike]] = await Promise.all([listed(request, "cars", 1), listed(request, "motorcycles", 1)]);
  test.skip(!car || !bike, "needs a car and a motorcycle listed (the demo seed has them)");

  await pressCompare(page, car);
  await pressCompare(page, bike);
  const tray = page.getByRole("complementary", { name: "Compare tray" });
  await expect(tray.getByRole("alert")).toContainText("different kinds of vehicle");
  await expect(tray.getByRole("link", { name: "Compare these two" })).toHaveCount(0);

  // Typed in by hand, the address says the same.
  await page.goto(`/compare/${car.slug}-vs-${bike.slug}`);
  await expect(page.getByText("Two different kinds of vehicle")).toBeVisible();

  // Taking one out leaves the other in the tray.
  await page.goto(`/ads/${car.slug}`);
  await tray.getByRole("button", { name: `Remove ${bike.title}` }).click();
  await expect(tray).toContainText("1 of 2");
});
