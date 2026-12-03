# Modalidades e identidad de las salas

Una partida tiene un nombre y un emblema. El propietario puede editar ambos desde Admin. La modalidad se elige al crear la partida y queda fija. Las salas anteriores se interpretan como privadas y conservan sus códigos.

**Privada** admite la invitación por código existente. **Pública** aparece mientras está abierta en el mapa de Mundo Locke. El catálogo requiere una cuenta y expone únicamente el identificador, nombre y emblema. El jugador confirma la entrada y el servidor crea su membresía antes de darle acceso al contenido de la sala. **Reto individual** conserva el diario y el guardado asociado a la cuenta, admite un único propietario y carece de código.

Se mantienen las reglas de lectura de PocketBase para las colecciones de salas, miembros, eventos e historial. El catálogo usa un endpoint paginado y la unión pública se comprueba dentro de la misma transacción que crea el miembro. De este modo, el mapa puede mostrar una identidad sin exponer partidas ni datos de los jugadores.

La migración 13 añade modalidad y emblema y permite dejar vacío el código. Los códigos de las salas privadas siguen siendo únicos. Un servidor anterior que reciba una petición de creación puede ignorar modalidades nuevas, por lo que la app usa una ruta nueva al elegir una modalidad o un emblema que necesite el contrato actualizado.

Una reversión vuelve al modelo anterior de salas privadas y asigna códigos nuevos a las partidas que carecían de invitación. El código privado existente se conserva.
