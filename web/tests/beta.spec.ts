import { test, expect } from "@playwright/test";

const live = Boolean(process.env.LOCKEMON_WEB_TEST_URL);
const download = "Descargar el APK";

test("no JS shows noscript", async ({ browser, baseURL }) => {
  const page = await browser.newPage({ javaScriptEnabled: false });
  try {
    await page.goto(baseURL + "/#beta");
    await expect(page.locator("noscript p")).toBeVisible();
    await expect(page.locator("noscript p")).toHaveText("Para descargar hace falta JavaScript.");
    await expect(page.getByRole("button", { name: download })).toBeDisabled();
  } finally {
    await page.close();
  }
});

test("no subtle shows unsupported", async ({ page }) => {
  await page.addInitScript(() => Object.defineProperty(globalThis.crypto, "subtle", { value: undefined }));
  await page.goto("/#beta");
  await expect(page.getByText("Este navegador no puede hacer la comprobación.", { exact: false })).toBeVisible();
});

test("beta against PocketBase", async ({ browser, baseURL }) => {
  test.skip(!live, "Requiere una instancia desechable con 3 plazas y 8 bits");
  const browserAt = (lastByte: number) => browser.newPage({
    extraHTTPHeaders: { "X-Forwarded-For": `192.0.2.${lastByte}` },
  });

  async function getApk(page: Awaited<ReturnType<typeof browserAt>>) {
    const downloaded = page.waitForEvent("download", { timeout: 8000 });
    await page.getByRole("button", { name: download }).click();
    expect((await downloaded).suggestedFilename()).toBe("lockemon-beta.apk");
  }

  for (const [index, lastByte] of [41, 42, 43].entries()) {
    const page = await browserAt(lastByte);
    await page.goto(baseURL + "/#beta");
    await expect(page.locator("#beta").getByText(`Quedan ${3 - index} de 3`)).toBeVisible();
    await getApk(page);
    if (index === 0) {
      await page.reload();
      await page.getByRole("button", { name: download }).click();
      await expect(page.getByText("Ya descargaste hoy desde esta conexión.")).toBeVisible();
    }
    await page.close();
  }

  const page = await browserAt(44);
  await page.goto(baseURL + "/#beta");
  await expect(page.getByText("Beta cerrada. Las 3 plazas están cogidas.")).toBeVisible();
  await expect(page.getByRole("button", { name: download })).toBeDisabled();
  await page.close();
});
