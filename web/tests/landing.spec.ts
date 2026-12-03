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
  const claims = await page.locator("main section:not(#lo-que-viene):not(#preguntas)").allTextContents();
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
  const hero = page.locator("#inicio .phone img");
  await expect.poll(() => hero.evaluate((image: HTMLImageElement) => image.naturalWidth)).toBeGreaterThan(0);

  const tabs = page.getByRole("tab");
  for (const tab of await tabs.all()) {
    await tab.click();
    const panel = page.getByRole("tabpanel");
    for (const poster of await panel.locator("img").all()) {
      await poster.scrollIntoViewIfNeeded();
      await expect.poll(() => poster.evaluate((image: HTMLImageElement) => image.naturalWidth)).toBeGreaterThan(0);
    }
  }
});

test("chapters support keyboard navigation", async ({ page }) => {
  await page.goto("/#que-hace");
  const journal = page.getByRole("tab", { name: "Diario" });
  await expect(journal).toHaveAttribute("aria-selected", "true");
  await journal.focus();
  await page.keyboard.press("ArrowRight");
  const game = page.getByRole("tab", { name: "Partida" });
  await expect(game).toBeFocused();
  await expect(game).toHaveAttribute("aria-selected", "true");
  await expect(page.getByRole("tabpanel")).toContainText("Reglamento y vidas");
  await expect(page.getByRole("tabpanel")).toHaveCSS("margin-top", "0px");
  await expect(page.getByRole("tabpanel")).toHaveAttribute("data-entered", "");
  await page.keyboard.press("End");
  await expect(page.getByRole("tab", { name: "Admin" })).toBeFocused();
  await expect(page.getByRole("tabpanel")).toContainText("Recompensas del admin");
});

test("chapters remain readable without JavaScript", async ({ browser, baseURL }) => {
  const page = await browser.newPage({ javaScriptEnabled: false });
  try {
    await page.goto(baseURL + "/#que-hace");
    await expect(page.getByRole("heading", { name: "Cada guardado cuenta." })).toBeVisible();
    await expect(page.getByRole("heading", { name: "Organiza tu sala." })).toBeVisible();
  } finally {
    await page.close();
  }
});
