function readProgress(bytes, game, profile) {
  if (!profile.readProgress || bytes.length < profile.minSaveSize || bytes.length > profile.maxSaveSize) return null;
  return profile.readProgress(bytes, game);
}

function verifyUploadedProgress(snapshot, summary, game, profile) {
  const files = snapshot.getUnsavedFiles("sav");
  if (files.length !== 1 || files[0].size < profile.minSaveSize || files[0].size > profile.maxSaveSize) {
    throw new BadRequestError("Adjunta el archivo SAV de la sala");
  }
  if (!profile.readProgress) throw new BadRequestError("La verificación de guardados aún no está disponible para este juego");
  const reader = files[0].reader.open();
  let progress;
  try {
    progress = readProgress(toBytes(reader, profile.maxSaveSize + 1), game, profile);
  } finally {
    reader.close();
  }
  if (!progress) throw new BadRequestError("El archivo SAV de la sala no se puede leer");
  for (const [field, value] of Object.entries(progress)) {
    if (summary[field] !== undefined && summary[field] !== value) {
      throw new BadRequestError("El resumen no coincide con el SAV: " + field);
    }
    summary[field] = value;
  }
}

function readStoredSave(app, snapshot, profile) {
  const sav = snapshot.getString("sav");
  if (!sav) return null;
  const filesystem = app.newFilesystem();
  try {
    const reader = filesystem.getReader(snapshot.baseFilesPath() + "/" + sav);
    try {
      return toBytes(reader, profile.maxSaveSize + 1);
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

function readPreviousProgress(app, snapshot, game, profile) {
  const bytes = readStoredSave(app, snapshot, profile);
  return bytes ? readProgress(bytes, game, profile) : null;
}

module.exports = { verifyUploadedProgress, readPreviousProgress, readStoredSave, readProgress };
