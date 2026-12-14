import { version, source } from "../src/lib/release";
import { test, expect } from "@playwright/test";

test("seo head", async ({ page }) => {
  await page.goto("/");
  await expect(page.locator("html")).toHaveAttribute("lang", "es");
  await expect(page.locator('link[rel="canonical"]')).toHaveAttribute("href", "https://lockemon.es/");
  await expect(page.locator('meta[property="og:image"]')).toHaveAttribute("content", /\/og\.png\?v=2$/);
  await expect(page.locator('meta[name="twitter:card"]')).toHaveAttribute("content", "summary_large_image");
  await expect(page.locator("h1")).toHaveCount(1);
  await expect(page).toHaveTitle(/^Lockemon · Nuzlocke de Pokémon en grupo para Android$/);
  expect((await page.title()).length).toBeLessThan(60);
  const desc = await page.locator('meta[name="description"]').getAttribute("content");
  expect(desc!.length).toBeGreaterThanOrEqual(120);
  expect(desc!.length).toBeLessThanOrEqual(160);
  const ld = JSON.parse(await page.locator('script[type="application/ld+json"]').textContent() ?? "");
  expect(ld["@graph"]).toEqual(expect.arrayContaining([
    expect.objectContaining({ "@type": "WebSite", name: "Lockemon", url: "https://lockemon.es/" }),
    expect.objectContaining({ "@type": "SoftwareApplication", offers: { "@type": "Offer", price: "0", priceCurrency: "EUR" } }),
  ]));

  const icon = page.locator('link[rel="icon"]');
  await expect(icon).toHaveAttribute("sizes", "96x96");
  const image = await page.request.get(await icon.getAttribute("href") ?? "");
  expect(image.ok()).toBe(true);
  expect(image.headers()["content-type"]).toBe("image/png");
  const dimensions = await page.evaluate(async () => {
    const icon = document.querySelector<HTMLLinkElement>('link[rel="icon"]')!;
    const image = new Image();
    image.src = icon.href;
    await image.decode();
    return [image.naturalWidth, image.naturalHeight];
  });
  expect(dimensions).toEqual([96, 96]);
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
  expect(claims.join(" ")).not.toMatch(/\b(?:iOS|Google Play)\b/i);
  const roadmap = page.locator("#lo-que-viene");
  await expect(roadmap).toContainText(`Novedades de la beta ${version}`);
  for (const feature of ["Nintendo DS en pruebas", "Asistente de combate y rutas", "Cinco ediciones de GBA", "Torneos con Showdown", "Avisos y reacciones", "Restauración en la nube"]) {
    await expect(roadmap.getByRole("heading", { name: feature })).toBeVisible();
  }
  await expect(roadmap.locator(".roadmap")).not.toContainText("Torneos");
  await expect(roadmap.locator(".beta-release")).toContainText("21 pasos sin ROM ni cuenta");
  await expect(roadmap.locator(".beta-release")).toContainText("música y efectos de menú");
  await expect(roadmap.locator(".beta-release")).toContainText("Brisa de abril");
  for (const track of ["Sendero del sur", "Plaza del reloj", "Última ronda"]) {
    await expect(roadmap.locator(".beta-release")).toContainText(track);
  }
  for (const text of ["profesor Oak", "Hablar con Oak", "modo zurdo", "Randomlocke", "Mi entrenador → Tutorial de Oak → Partida demo"]) {
    await expect(roadmap.locator(".roadmap")).not.toContainText(text);
    await expect(roadmap.locator(".beta-highlights")).toContainText(text);
  }
  await expect(roadmap.getByText("Tienda y retos", { exact: true })).toBeVisible();
  await expect(roadmap.getByText("Reglamento avanzado", { exact: true })).toBeVisible();
  const randomizer = roadmap.locator("li").filter({ hasText: "Randomizado de generaciones I a V" });
  await expect(randomizer).toContainText("Esmeralda en español");
  const available = roadmap;
  for (const feature of ["Encuentros de Paldea", "pokedata_array.bin", "empaquetado externo", "Iniciales de Espada y Escudo", "add_poke.bin", "Editor de consola", "Juego local sin cuenta", "ZIP con una sola ROM",
    "código de reto", "clasificación de la sala", "nombres únicos", "mod LayeredFS", "Zafiro Alfa y Ultraluna",
    "favoritas", "generaciones I a V", "Equilibrado, Completo o Caos total", "generaciones I a IX",
    "3DS y Switch", "emulador Android externo", "no emula esos juegos", "Tu próximo duelo aparece primero"]) {
    await expect(available).toContainText(feature);
    await expect(roadmap.locator(".roadmap")).not.toContainText(feature);
  }
  await expect(page.locator("a.beta-source[download]")).toHaveAttribute("href", source);
  await expect(randomizer).toContainText(".rnqs");
  await expect(randomizer).toContainText("semilla por jugador");
});

test("reduced motion shows posters", async ({ page }) => {
  await page.emulateMedia({ reducedMotion: "reduce" });
  await page.goto("/");
  await expect(page.locator("#inicio .phone img")).toHaveAttribute("src", "/media/diario.webp");
  await expect(page.locator("#inicio .phone img")).toBeVisible();
  await expect(page.locator("video")).toHaveCount(0);
  await expect(page.locator("[data-route-scene][data-running]")).toHaveCount(0);
  await expect(page.getByRole("button", { name: "Pausar animaciones de la escena" })).toBeHidden();
});

test("the hero scenery and video controls pause independently by keyboard", async ({ page }) => {
  await page.setViewportSize({ width: 1440, height: 1050 });
  await page.emulateMedia({ reducedMotion: "no-preference" });
  await page.goto("/");
  const scene = page.locator("#inicio [data-route-scene]");
  const hero = page.locator("#inicio");
  const player = page.locator("#inicio .phone");
  const video = player.locator("video");
  await expect(scene).toHaveAttribute("data-running", "");
  await expect(video).toHaveJSProperty("paused", false);
  const sceneryToggle = hero.getByRole("button", { name: "Pausar animaciones de la escena" });
  await expect(sceneryToggle).toHaveText("Escena");
  await sceneryToggle.focus();
  await sceneryToggle.press("Enter");
  await expect(page.locator("[data-route-scene][data-running]")).toHaveCount(0);
  await expect(video).toHaveJSProperty("paused", false);
  await hero.getByRole("button", { name: "Reanudar animaciones de la escena" }).press("Enter");
  await expect(scene).toHaveAttribute("data-running", "");
  const videoToggle = player.getByRole("button", { name: "Pausar vídeo" });
  await videoToggle.press("Space");
  await expect(video).toHaveJSProperty("paused", true);
  await expect(scene).toHaveAttribute("data-running", "");
  await player.getByRole("button", { name: "Reproducir vídeo" }).press("Space");
  await expect(video).toHaveJSProperty("paused", false);
  const graveyard = page.locator('#capitulo-partida [data-route-scene="graveyard"]');
  await expect(graveyard).not.toHaveAttribute("data-running");
  await page.getByRole("tab", { name: "Partida" }).click();
  await page.locator("#capitulo-partida").scrollIntoViewIfNeeded();
  await expect(graveyard).toHaveAttribute("data-running", "");
});

test("illustrated sections alternate with plain sections and backgrounds are unique", async ({ page }) => {
  await page.goto("/");
  const bands = await page.locator("main > [data-band]").evaluateAll((sections) => sections.map((section) => ({
    style: section.getAttribute("data-band"),
    sprites: section.querySelectorAll('[data-route-scene="visitor"]').length,
    backgrounds: Array.from(section.querySelectorAll<HTMLImageElement>(".terrain-art")).map((art) => art.getAttribute("src")),
  })));
  expect(bands.map((band) => band.style)).toEqual(["landscape", "plain", "landscape", "plain", "landscape", "plain"]);
  expect(bands.filter((band) => band.style === "plain").map((band) => band.sprites)).toEqual([1, 3, 1]);
  for (const band of bands) {
    if (band.style === "plain") {
      expect(band.backgrounds).toEqual([]);
    } else {
      expect(band.backgrounds.length).toBeGreaterThan(0);
    }
  }
  const backgrounds = bands.flatMap((band) => band.backgrounds);
  expect(new Set(backgrounds).size).toBe(backgrounds.length);
});

test("the chapters keep their size while tabs and clips change", async ({ page }) => {
  for (const width of [360, 1440]) {
    await page.setViewportSize({ width, height: 900 });
    await page.goto("/");
    const stage = page.locator(".chapter-stage");
    const tablist = page.getByRole("tablist");
    await tablist.waitFor();
    await stage.scrollIntoViewIfNeeded();
    const height = await stage.evaluate((element) => element.clientHeight);
    for (const tab of await tablist.getByRole("tab").all()) {
      await tab.click();
      await expect(page.getByRole("tabpanel")).toHaveCount(1);
      expect(await stage.evaluate((element) => element.clientHeight)).toBe(height);
    }
  }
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
    for (const poster of await panel.locator(".phone img").all()) {
      await poster.scrollIntoViewIfNeeded();
      await expect.poll(() => poster.evaluate((image: HTMLImageElement) => image.naturalWidth)).toBeGreaterThan(0);
    }
  }
  await page.getByRole("tab", { name: "Diario" }).click();
  await expect(page.getByRole("img", { name: /Mapa de Hoenn desplegado en el Diario/ })).toBeVisible();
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
  await expect(page.getByRole("tabpanel")).toContainText("Reglamento avanzado y vidas");
  await expect(page.getByRole("tabpanel")).toHaveCSS("margin-top", "0px");
  await expect(page.getByRole("tabpanel")).toHaveAttribute("data-entered", "");
  await page.keyboard.press("End");
  await expect(page.getByRole("tab", { name: "Admin" })).toBeFocused();
  await expect(page.getByRole("tabpanel")).toContainText("Recompensas del admin");
  await expect(page.getByRole("tabpanel")).toContainText("Control de la sala");
  await expect(page.getByRole("tabpanel")).not.toContainText("Mundo Locke");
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

test("mobile menu closes on Escape and returns focus to trigger", async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 800 });
  await page.goto("/");
  const trigger = page.locator(".nav-menu summary");
  const menu = page.locator(".nav-menu");
  await trigger.click();
  await expect(menu).toHaveAttribute("open", "");
  await page.keyboard.press("Escape");
  await expect(menu).not.toHaveAttribute("open", "");
  await expect(trigger).toBeFocused();
  await trigger.click();
  await expect(menu).toHaveAttribute("open", "");
  await page.mouse.click(10, 790);
  await expect(menu).not.toHaveAttribute("open", "");
});

test("header Beta and source download links meet 44px touch target height", async ({ page }) => {
  await page.setViewportSize({ width: 1280, height: 800 });
  await page.goto("/");
  const betaNav = page.locator(".nav-wide").getByRole("link", { name: "Beta" });
  const betaNavBox = await betaNav.boundingBox();
  expect(betaNavBox?.height).toBeGreaterThanOrEqual(44);
  const sourceLink = page.locator("#beta").getByRole("link", { name: `Código fuente de Lockemon ${version}` });
  const sourceBox = await sourceLink.boundingBox();
  expect(sourceBox?.height).toBeGreaterThanOrEqual(44);
});

test("animated scene actors and trail visitors load", async ({ page }) => {
  await page.goto("/");
  const actors = page.locator(".actor img");
  expect(await actors.count()).toBeGreaterThan(0);
  const visitors = page.locator('[data-route-scene="visitor"] img');
  await expect(visitors).toHaveCount(6);
  for (const img of [...(await actors.all()), ...(await visitors.all())]) {
    await img.scrollIntoViewIfNeeded();
    await expect(img).toHaveAttribute("src", /^\/media\/escenas\/[a-z]+\.webp$/);
    await expect.poll(() => img.evaluate((el) => el.complete && el.naturalWidth > 0)).toBe(true);
  }
});

test("footer credits Randomizer ZX and copy clarifies external emulator behavior", async ({ page }) => {
  await page.goto("/");
  await expect(page.locator("footer")).toContainText("Randomizer ZX 4.6.1");
  await page.getByRole("tab", { name: "Partida" }).click();
  const partida = page.getByRole("tabpanel");
  await expect(partida).toContainText("guardados y premios van aparte");
  await expect(partida).not.toContainText("importa tu guardado");
  await expect(page.locator("#preguntas")).toContainText("La sincronización automática funciona en el emulador integrado");
});

test("dark color scheme opts out of auto-dark and maintains readable contrast", async ({ page }) => {
  const errors: string[] = [];
  page.on("pageerror", (err) => errors.push(err.message));
  page.on("response", (res) => {
    if (res.status() >= 400 && !res.url().includes("/api/lockemon/beta")) {
      errors.push(`${res.status()} ${res.url()}`);
    }
  });
  await page.emulateMedia({ colorScheme: "dark" });
  await page.setViewportSize({ width: 1280, height: 900 });
  await page.goto("/");
  await expect(page.locator('meta[name="color-scheme"]')).toHaveAttribute("content", "light dark");
  await expect(page.locator('meta[name="darkreader-lock"]')).toHaveCount(1);
  const darkColors = await page.evaluate(() => ({
    htmlBg: getComputedStyle(document.documentElement).backgroundColor,
    htmlInk: getComputedStyle(document.documentElement).color,
    heroBg: getComputedStyle(document.querySelector(".hero-copy")!).backgroundColor,
    heroInk: getComputedStyle(document.querySelector(".hero-copy")!).color,
    cardBg: getComputedStyle(document.querySelector(".beta-highlights li")!).backgroundColor,
    cardInk: getComputedStyle(document.querySelector(".beta-highlights li p")!).color,
    betaInk: getComputedStyle(document.querySelector(".beta-panel")!).color,
  }));
  expect(darkColors.htmlBg).toBe("rgb(19, 29, 26)");
  expect(darkColors.htmlInk).toBe("rgb(238, 243, 234)");
  expect(darkColors.heroBg).toBe("rgb(22, 46, 40)");
  expect(darkColors.heroInk).toBe("rgb(238, 243, 234)");
  expect(darkColors.cardBg).toBe("rgb(27, 42, 37)");
  expect(darkColors.cardInk).toBe("rgb(210, 221, 213)");
  expect(darkColors.betaInk).toBe("rgb(238, 243, 234)");

  await page.setViewportSize({ width: 360, height: 800 });
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth > window.innerWidth);
  expect(overflow).toBe(false);

  await page.goto("/aviso-legal/");
  const legalBg = await page.evaluate(() => getComputedStyle(document.documentElement).backgroundColor);
  expect(legalBg).toBe("rgb(19, 29, 26)");
  expect(errors).toEqual([]);
});
