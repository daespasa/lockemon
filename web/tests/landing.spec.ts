import { test, expect } from "@playwright/test";

test("seo head", async ({ page }) => {
  await page.goto("/");
  await expect(page.locator("html")).toHaveAttribute("lang", "es");
  await expect(page.locator('link[rel="canonical"]')).toHaveAttribute("href", "https://lockemon.es/");
  await expect(page.locator('meta[property="og:image"]')).toHaveAttribute("content", /\/og\.png$/);
  await expect(page.locator('meta[name="twitter:card"]')).toHaveAttribute("content", "summary_large_image");
  await expect(page.locator("h1")).toHaveCount(1);
  expect((await page.title()).length).toBeLessThan(60);
  const desc = await page.locator('meta[name="description"]').getAttribute("content");
  expect(desc!.length).toBeGreaterThanOrEqual(120);
  expect(desc!.length).toBeLessThanOrEqual(160);
  const ld = JSON.parse(await page.locator('script[type="application/ld+json"]').textContent() ?? "");
  expect(ld["@type"]).toBe("SoftwareApplication");
  expect(ld.offers.price).toBe("0");
});

test("home has no third-party requests", async ({ page, baseURL }) => {
  const origin = new URL(baseURL!).origin;
  const foreign: string[] = [];
  page.on("request", (r) => {
    const u = r.url();
    if (!u.startsWith("data:") && new URL(u).origin !== origin) foreign.push(u);
  });
  await page.goto("/", { waitUntil: "networkidle" });
  expect(foreign).toEqual([]);
});

test("layout fits at 360px", async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 740 });
  await page.goto("/");
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBeLessThanOrEqual(360);
});

test("sections present", async ({ page }) => {
  await page.goto("/");
  for (const id of ["inicio", "como-va", "que-hace", "proyecto", "lo-que-viene", "equipo", "beta", "preguntas"]) {
    await expect(page.locator(`section#${id}`)).toBeVisible();
  }
});

test("roadmap features are not advertised as available", async ({ page }) => {
  await page.goto("/");
  const claims = await page.locator("main > section:not(#lo-que-viene):not(#preguntas)").allTextContents();
  expect(claims.join(" ")).not.toMatch(/\b(?:torneo\w*|combate\w*|randomiz\w*|iOS|Google Play)\b/i);
});

test("reduced motion shows posters", async ({ page }) => {
  await page.emulateMedia({ reducedMotion: "reduce" });
  await page.goto("/");
  await expect(page.locator("#inicio .phone img")).toBeVisible();
  await expect(page.locator("video")).toHaveCount(0);
});

test("copy has no exclamation runs", async ({ page }) => {
  await page.goto("/");
  expect(await page.locator("main").innerText()).not.toMatch(/!!|¡[^!]*!\s*¡/);
});

test("all posters load", async ({ page }) => {
  await page.emulateMedia({ reducedMotion: "reduce" });
  await page.goto("/");
  for (const poster of await page.locator(".phone img").all()) {
    await poster.scrollIntoViewIfNeeded();
    await expect.poll(() => poster.evaluate((image: HTMLImageElement) => image.naturalWidth)).toBeGreaterThan(0);
  }
});
