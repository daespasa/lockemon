import { readFileSync } from "node:fs";
import { expect, test } from "@playwright/test";
import { release, source, version } from "../src/lib/release";

const origin = "https://lockemon.es";
const paths = ["/", "/compatibilidad/", "/randomizador/", "/aviso-legal/", "/privacidad/", "/condiciones/", "/cookies/"];

test("home, app schema and downloads match the Android release", async ({ page }) => {
  const gradle = readFileSync("../app/build.gradle.kts", "utf8");
  expect(gradle.match(/versionName\s*=\s*"([^"]+)"/)?.[1]).toBe(version);
  await page.goto("/");
  const graph = JSON.parse(await page.locator('script[type="application/ld+json"]').innerText())["@graph"];
  expect(graph).toContainEqual(expect.objectContaining({
    "@type": "SoftwareApplication", softwareVersion: version,
    releaseNotes: release, installUrl: origin + "/#beta", operatingSystem: "Android",
  }));
  await expect(page.locator('meta[name="description"]')).toHaveAttribute("content", /profesor Oak/);
  await expect(page.locator(".release-link")).toContainText(version);
  await expect(page.locator("#beta .build")).toContainText(version);
  await expect(page.locator("a.beta-source[download]")).toHaveAttribute("href", source);
  await expect(page.locator("#inicio")).toContainText("Con emulador externo · 3DS y Switch");
  await page.locator(".release-link").click();
  await expect(page.locator("#lo-que-viene-title")).toBeInViewport();
  await page.locator(".start-button").click();
  await expect(page.locator("#beta-download")).toBeInViewport();
});

test("indexable HTML, canonical pages, social previews and internal anchors work without JS", async ({ browser, baseURL }) => {
  const page = await browser.newPage({ javaScriptEnabled: false });
  const titles = new Set<string>();
  const descriptions = new Set<string>();
  const ids = new Map<string, Set<string>>();
  const links: URL[] = [];
  for (const path of paths) {
    const response = await page.goto(new URL(path, baseURL).href);
    expect(response?.status()).toBe(200);
    expect(response?.headers()["x-robots-tag"] ?? "").not.toContain("noindex");
    const title = await page.title();
    const description = await page.locator('meta[name=description]').getAttribute("content");
    expect(title).toContain("Lockemon");
    expect(description?.length).toBeGreaterThan(70);
    titles.add(title);
    descriptions.add(description!);
    await expect(page.locator("h1")).toHaveCount(1);
    await expect(page.locator('meta[name=robots][content*="noindex"]')).toHaveCount(0);
    await expect(page.locator('link[rel=canonical]')).toHaveAttribute("href", origin + path);
    await expect(page.locator('meta[property="og:url"]')).toHaveAttribute("content", origin + path);
    for (const [field, value] of [["title", title], ["description", description!], ["image", origin + "/og.png?v=2"]]) {
      await expect(page.locator(`meta[property="og:${field}"]`)).toHaveAttribute("content", value);
      await expect(page.locator(`meta[name="twitter:${field}"]`)).toHaveAttribute("content", value);
    }
    const graph = JSON.parse(await page.locator('script[type="application/ld+json"]').textContent() ?? "")["@graph"];
    expect(graph).toContainEqual(expect.objectContaining({ "@type": "WebPage", name: title, description, url: origin + path }));
    const allIds = await page.locator("[id]").evaluateAll(nodes => nodes.map(n => n.id));
    expect(new Set(allIds).size).toEqual(allIds.length);
    ids.set(path, new Set(allIds));
    for (const href of await page.locator('a[href]:not([download])').evaluateAll(nodes => nodes.map(n => n.getAttribute("href")!))) {
      const url = new URL(href, origin + path);
      if (url.origin === origin && !url.pathname.startsWith("/licenses/")) links.push(url);
    }
  }
  expect(titles.size).toEqual(paths.length);
  expect(descriptions.size).toEqual(paths.length);
  for (const url of links) {
    expect(ids.has(url.pathname), url.href).toBe(true);
    if (url.hash) expect(ids.get(url.pathname)?.has(url.hash.slice(1)), url.href).toBe(true);
  }
  await page.close();
});

test("console and randomizer guides are reachable from the phone menu", async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 800 });
  await page.goto("/");
  await page.locator(".nav-menu summary").click();
  await page.locator(".nav-menu").getByRole("link", { name: "Juegos" }).click();
  await expect(page.locator("#switch")).toContainText("Emulador externo");
  await expect(page.locator("main")).toContainText("Nueva aventura → Opciones avanzadas → BIOS DS");
  await page.getByRole("link", { name: "encuentros de Escarlata y Púrpura" }).click();
  await expect(page.locator("#paldea")).toBeInViewport();
  await expect(page.locator("#paldea")).toContainText("pokedata_array.bin");
  await expect(page.locator("#local")).toContainText("Nueva aventura, elige Randomlocke");
  await expect(page.locator("#galar")).toContainText("add_poke.bin");
  await expect(page.locator('[id="3ds"]')).toContainText("Falta validar");
});

test("failed quota check leaves a readable download panel with no pending message", async ({ page }) => {
  await page.route("**/api/lockemon/beta", route => route.fulfill({ status: 429 }));
  await page.goto("/#beta");
  await expect(page.locator("#beta-status")).toContainText("No se pudo consultar la beta");
  await expect(page.locator("#beta-download")).toBeDisabled();
  await expect(page.locator("#beta [data-beta-count]")).toHaveText("Plazas limitadas");
  await expect(page.locator(".beta-panel")).not.toHaveCSS("background-color", "rgba(0, 0, 0, 0)");
});
