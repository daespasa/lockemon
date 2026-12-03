/// <reference path="../pb_data/types.d.ts" />
// terms_* solo los escriben los hooks y el superusuario; el cliente no puede fijarlos.
onRecordUpdateRequest((e) => {
  if (!e.hasSuperuserAuth()) {
    const original = e.record.original();
    e.record.set("terms_version", original.get("terms_version"));
    e.record.set("terms_accepted", original.get("terms_accepted"));
  }
  e.next();
}, "users");
