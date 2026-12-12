# Separa las partidas locales, los diarios manuales y las salas

Propuesta implementada el 12 de diciembre de 2026. Pendiente de validación con partidas reales.

## Contexto

Las salas dependen de lectores de guardados, reglas y contratos de servidor para GBA y DS. Una ROM que reconoce el emulador puede carecer de lector de equipo, y una edición que admite el motor ZX puede necesitar otra revisión de la ROM. Una partida en consola externa tampoco proporciona una SRAM a la app.

## Decisión

- El título ofrece juego sin cuenta. La biblioteca local identifica cada copia por huella y extensión. El guardado queda en `local-saves`. GB y GBC validan el bloque principal antes de rotar una copia. Dos muestras estables pueden diferir en el pie del reloj.
- Las salas mantienen sus lectores actuales. La receta v3 identifica el original y requiere la capacidad `zxSources` al entrar. La receta personal se combina con la sala y el miembro para derivar una semilla. Antes de reutilizar un resultado se comprueban las huellas de original y salida. Las recetas antiguas de Esmeralda se conservan.
- El diario externo recibe entradas manuales y permite un sorteo reproducible sobre candidatos aportados por el jugador. Guarda el cambio anterior en privado. No produce eventos de sala, recompensas ni una ROM.

## Alternativas

Tratar una partida clásica como GBA enviaría datos incompatibles al lector de Esmeralda. Usar el nombre de archivo para asociar partidas confundiría copias con semillas diferentes. Habilitar salas por la mera presencia de una edición en el catálogo dejaría sin verificar los intercambios con el servidor.

## Consecuencias

Se pueden probar importación y controles sin servidor. Los doce accesos recientes limitan el historial visible. Las ROM y partidas anteriores siguen ocupando espacio en el dispositivo. Para añadir una familia a las salas hay que validar el recorrido descrito en la [especificación](../superpowers/specs/2026-12-12-editor-y-generaciones.md). Véanse el [contrato de juego local](../superpowers/specs/2026-12-12-juego-local.md) y el [diario externo](../superpowers/specs/2026-12-12-diario-externo.md).
