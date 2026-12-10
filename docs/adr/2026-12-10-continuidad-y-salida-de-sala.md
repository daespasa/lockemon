# Restaurar guardados y gestionar la salida de una sala

El cliente descarga el SAV con `GET /api/lockemon/rooms/{id}/backup` y la autorización de su sesión habitual. El servidor selecciona la membresía de esa cuenta y comprueba los respaldos de más reciente a más antiguo. La respuesta binaria incluye `X-Lockemon-Save-Index` y `X-Lockemon-Save-Created` y prohíbe el almacenamiento en caché HTTP. Un JSON con un token de archivo exigiría otra petición y un token en la URL.

Android valida con `SaveFile.parse` y compara el índice antes de escribir con `AtomicFile`. Al reemplazar un guardado legible lo copia a `.sav.prev`. La restauración y las subidas pendientes del mismo miembro comparten el bloqueo de la cola.

El propietario administra los roles. Al salir, cede la propiedad a otro administrador que ya pertenece a la sala. Si hay miembros y nadie puede suceder al último administrador, la API devuelve HTTP 409. Al salir el último miembro, la sala queda cerrada y el código deja de admitir nuevas entradas.

La expulsión y la salida eliminan la membresía. Las relaciones existentes borran en cascada sus eventos, snapshots y recompensas. Una clasificación ya registrada en `locke_history` se conserva y solo pierde el enlace opcional a la membresía. Android informa de la pérdida de respaldos y eventos antes de confirmar. Los SAV locales se conservan con el identificador de la membresía anterior. Volver a entrar genera una membresía nueva. Una baja lógica requeriría distinguir miembros activos en las reglas de acceso y en cada operación de sala.
