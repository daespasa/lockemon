const { readGen3Progress, SRAM_SIZE, MAX_SAVE_SIZE } = require("./gen3_progress.js");

function readProgress(open, game) {
  const reader = open();
  try {
    return readGen3Progress(toBytes(reader, MAX_SAVE_SIZE + 1), game);
  } finally {
    reader.close();
  }
}

function verifyUploadedProgress(snapshot, summary, game) {
  const files = snapshot.getUnsavedFiles("sav");
  if (files.length !== 1 || files[0].size < SRAM_SIZE || files[0].size > MAX_SAVE_SIZE) {
    throw new BadRequestError("Adjunta el archivo SAV de la sala");
  }
  const progress = readProgress(() => files[0].reader.open(), game);
  if (!progress) throw new BadRequestError("El archivo SAV de la sala no se puede leer");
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

function readPreviousProgress(app, snapshot, game) {
  const bytes = readStoredSave(app, snapshot);
  return bytes ? readGen3Progress(bytes, game) : null;
}

module.exports = { verifyUploadedProgress, readPreviousProgress, readStoredSave };
