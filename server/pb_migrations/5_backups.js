/// <reference path="../pb_data/types.d.ts" />
// Copia automática de pb_data cada día a las 04:00, conservando las 7 últimas (en pb_data/backups).
migrate((app) => {
  const settings = app.settings();
  settings.backups.cron = "0 4 * * *";
  settings.backups.cronMaxKeep = 7;
  app.save(settings);
}, (app) => {
  const settings = app.settings();
  settings.backups.cron = "";
  app.save(settings);
});
