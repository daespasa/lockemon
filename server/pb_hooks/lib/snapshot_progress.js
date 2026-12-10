const { readEmeraldProgress, SRAM_SIZE, MAX_SAVE_SIZE } = require("./emerald_progress.js");

function readProgress(open) {
  const reader = open();
  try {
    return readEmeraldProgress(toBytes(reader, MAX_SAVE_SIZE + 1));
  } finally {
    reader.close();
  }
}

function verifyUploadedProgress(snapshot, summary) {
  const files = snapshot.getUnsavedFiles("sav");
  if (files.length !== 1 || files[0].size < SRAM_SIZE || files[0].size > MAX_SAVE_SIZE) {
    throw new BadRequestError("Adjunta el archivo SAV de Esmeralda");
  }
  const progress = readProgress(() => files[0].reader.open());
  if (!progress) throw new BadRequestError("El archivo SAV de Esmeralda no se puede leer");
  for (const [field, value] of Object.entries(progress)) {
    if (summary[field] !== undefined && summary[field] !== value) {
      throw new BadRequestError("El resumen no coincide con el SAV: " + field);
    }
    summary[field] = value;
  }
}

function readStoredSave(app, snapshot) {
  const sav = snapshot.getString("sav");
  if (!sav) return null;
  const filesystem = app.newFilesystem();
  try {
    const reader = filesystem.getReader(snapshot.baseFilesPath() + "/" + sav);
    try {
      return toBytes(reader, MAX_SAVE_SIZE + 1);
    } finally {
      reader.close();
    }
  } catch (error) {
    // Solo se considera no comprobable un archivo antiguo ausente. Un fallo de
    // almacenamiento debe detener el guardado y dejar que el móvil lo reintente.
    if (!/code=NotFound|no such file|file not found/i.test(String(error))) throw error;
    return null;
  } finally {
    filesystem.close();
  }
}

function readPreviousProgress(app, snapshot) {
  const bytes = readStoredSave(app, snapshot);
  return bytes ? readEmeraldProgress(bytes) : null;
}

module.exports = { verifyUploadedProgress, readPreviousProgress, readStoredSave };
