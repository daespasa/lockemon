# Acceso a partidas y perfiles en el piloto

El Diario necesita el resumen de las partidas del grupo. El guardado original sirve como respaldo personal. La migración 11 limita su descarga al titular, además del acceso administrativo propio de PocketBase. Las versiones instaladas pueden seguir enviando el mismo formato de guardado y los resúmenes permanecen disponibles para la sala.

El titular ve su historial completo. Su ficha y las consultas directas de PocketBase muestran a otros entrenadores el historial y las estadísticas de las salas que comparten. Las invitaciones continúan concediendo acceso a una sala.

El servidor valida la estructura de los resúmenes y lee del SAV las medallas, el Salón de la Fama, los identificadores del entrenador, el tiempo de juego y el índice de guardado. Usa la ranura más reciente con los catorce sectores válidos. Si el resumen contradice el archivo, se rechaza la petición antes de guardar o emitir eventos. La migración 12 marca las fotos comprobadas. Para la primera transición de un registro antiguo se intenta leer su SAV; si faltaba o era ilegible, el siguiente guardado establece la base y no concede premios retroactivos.

Este control verifica la coherencia entre el archivo y el resumen. Un SAV editado de forma coherente puede satisfacerlo. El equipo, las capturas y las bajas todavía se procesan desde el resumen del cliente.

El panel de superusuario y su API de autenticación se administran desde el VPS o por túnel SSH. El acceso de juego y los enlaces de invitación mantienen sus rutas públicas.
