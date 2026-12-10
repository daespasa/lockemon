const endpoint = "/api/lockemon/beta";
const button = document.querySelector("#beta-download");
const status = document.querySelector("#beta-status");
const fallback = document.querySelector("#beta-fallback");
const counts = document.querySelectorAll("[data-beta-count]");
const supported = Boolean(globalThis.crypto?.subtle && globalThis.Worker);
let open = false;
let busy = false;
let downloadUrl;

function say(message) {
  status.textContent = message;
}

async function refresh(announceLoading = false) {
  if (announceLoading) say("Comprobando disponibilidad…");
  const response = await fetch(endpoint, { cache: "no-store" });
  if (!response.ok) throw new Error("No se pudo consultar la beta");
  const beta = await response.json();
  open = beta.open;
  for (const count of counts) {
    const prefix = count.dataset.betaPrefix ? `${count.dataset.betaPrefix} · ` : "";
    const label = `${prefix}Quedan ${beta.remaining} de ${beta.limit}`;
    count.toggleAttribute("data-changed", !count.hidden && count.textContent !== label);
    count.textContent = label;
    count.hidden = false;
  }
  if (!supported) {
    say("Este navegador no puede hacer la comprobación. Prueba con Chrome o Firefox actualizados.");
  } else if (!open) {
    say(beta.remaining === 0
      ? `Beta cerrada. Las ${beta.limit} plazas están cogidas.`
      : "La beta aún no está abierta.");
  } else if (announceLoading) {
    say("");
  }
  button.disabled = busy || !open || !supported;
}

async function post(path, body) {
  const response = await fetch(endpoint + path, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
    signal: AbortSignal.timeout(15000),
  });
  if (!response.ok) throw response.status;
  return response.json();
}

function solve({ nonce, bits, expires }) {
  const worker = new Worker(new URL("./pow-worker.js", import.meta.url), { type: "module" });
  let timer;
  return new Promise((resolve, reject) => {
    timer = setTimeout(() => reject(new Error("Reto caducado")), Math.max(0, expires - Date.now()));
    worker.onmessage = ({ data }) => resolve(data.counter);
    worker.onerror = reject;
    worker.postMessage({ nonce, bits });
  }).finally(() => {
    clearTimeout(timer);
    worker.terminate();
  });
}

button.addEventListener("click", async () => {
  if (busy || !open || !supported) return;
  busy = true;
  button.disabled = true;
  say("Comprobando que no eres un bot…");
  try {
    const challenge = await post("/challenge", {});
    const counter = await solve(challenge);
    const { url } = await post("/ticket", { ...challenge, counter });
    const file = await fetch(url, { signal: AbortSignal.timeout(120000) });
    if (!file.ok) throw file.status;

    const blob = await file.blob();
    if (downloadUrl) URL.revokeObjectURL(downloadUrl);
    downloadUrl = URL.createObjectURL(blob);
    const link = fallback.querySelector("a");
    link.href = downloadUrl;
    fallback.hidden = false;
    say("Descarga iniciada. Si no empieza, usa el enlace inferior.");
    link.click();
    await refresh(false).catch(() => {});
  } catch (error) {
    if (error === 429) say("Ya descargaste hoy desde esta conexión.");
    else if (error === 410 || error === 503) {
      open = false;
      say("La descarga ya no está disponible.");
      await refresh().catch(() => {});
    } else say("No se pudo descargar el APK. Vuelve a intentarlo.");
  } finally {
    busy = false;
    button.disabled = !open || !supported;
  }
});

refresh(true).catch(() => {
  say(supported
    ? "No se pudo consultar la beta. Recarga la página para volver a intentarlo."
    : "Este navegador no puede hacer la comprobación. Prueba con Chrome o Firefox actualizados.");
});
