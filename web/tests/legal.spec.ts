import { test, expect } from "@playwright/test";

const pages = [["Aviso legal", "/aviso-legal/"], ["Privacidad", "/privacidad/"],
  ["Condiciones", "/condiciones/"], ["Cookies", "/cookies/"]] as const;

test("legal pages exist and link from footer", async ({ page }) => {
  for (const [label, path] of pages) {
    await page.goto("/");
    const link = page.locator("footer").getByRole("link", { name: label, exact: true });
    await expect(link).toHaveAttribute("href", path);
    await link.click();
    await expect(page).toHaveURL((url) => url.pathname === path);
    await expect(page.locator('link[rel="canonical"]')).toHaveAttribute("href", "https://lockemon.es" + path);
    await expect(page.locator("h1")).toHaveCount(1);
    const day = path === "/privacidad/" || path === "/condiciones/" ? "13" : "03";
    await expect(page.locator("main time")).toHaveAttribute("datetime", `2026-12-${day}`);
  }
});

test("privacy names controller and contact", async ({ page }) => {
  await page.goto("/privacidad/");
  await expect(page.locator("main")).toContainText("Daniel Espasa");
  await expect(page.locator("main").getByRole("link", { name: "daespasa@gmail.com" }).first()).toBeVisible();
});

test("cookies says no cookies", async ({ page, context }) => {
  await page.goto("/");
  for (const [, path] of pages) await page.goto(path);
  await expect(page.locator("main")).toContainText("no usa cookies");
  expect(await context.cookies()).toEqual([]);
});

test("robots and sitemap", async ({ request }) => {
  const robots = await request.get("/robots.txt");
  expect(await robots.text()).toContain("Sitemap: https://lockemon.es/sitemap.xml");
  const sitemap = await request.get("/sitemap.xml");
  expect(sitemap.ok()).toBeTruthy();
  const xml = await sitemap.text();
  expect([...xml.matchAll(/<loc>(.*?)<\/loc>/g)].map((match) => match[1]))
    .toEqual(["/", "/compatibilidad/", "/randomizador/", ...pages.map(([, path]) => path)].map((path) => "https://lockemon.es" + path));
});

test("og image is 1200x630", async ({ request }) => {
  const response = await request.get("/og.png");
  expect(response.ok()).toBeTruthy();
  const png = await response.body();
  expect(png.toString("ascii", 12, 16)).toBe("IHDR");
  expect([png.readUInt32BE(16), png.readUInt32BE(20)]).toEqual([1200, 630]);
});

test("CSP serves the interactive landing", async ({ page }) => {
  await page.route("/", async (route) => {
    const response = await route.fetch();
    await route.fulfill({ response, headers: {
      ...response.headers(),
      "Content-Security-Policy": "default-src 'self'; img-src 'self' data:; media-src 'self'; style-src 'self' 'unsafe-inline'; script-src 'self'; worker-src 'self'; frame-ancestors 'none'",
    } });
  });
  await page.goto("/");
  await expect(page.locator("#beta-status")).toHaveText(/No se pudo consultar la beta|Beta cerrada|La beta aún no está abierta|^$/);
  await expect(page.locator("#inicio video")).toHaveCount(1);
});
