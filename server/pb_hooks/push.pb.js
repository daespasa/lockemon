/// <reference path="../pb_data/types.d.ts" />
onRecordAfterCreateSuccess((e) => {
  e.next();
  require(`${__hooks}/lib/push.js`).enqueue(e.app, e.record, "event");
}, "events");

onRecordAfterCreateSuccess((e) => {
  e.next();
  require(`${__hooks}/lib/push.js`).enqueue(e.app, e.record, "edit");
}, "pending_edits");

// JSVM hace HTTP síncrono. El cron evita sumar dos segundos por evento a una misma subida.
cronAdd("push-outbox", "* * * * *", () => {
  if (!$os.getenv("PUSH_SECRET")) return;
  try {
    require(`${__hooks}/lib/push.js`).drain($app);
  } catch (_) {
    console.warn("Push: cola no disponible");
  }
});
