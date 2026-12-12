# Juego local y randomizador clásico

## Alcance

Desde el título se puede iniciar una partida local sin credenciales ni sala. El selector admite las generaciones I a V. Para GB y GBC se admiten ediciones del catálogo con huella No-Intro y soporte de ZX. GBA y DS reutilizan el importador actual. Las partidas de grupo mantienen su flujo. El modo local no genera eventos, economía ni datos para otros miembros.

## Contrato de la entrega

- Elegir ROM propia en Android. Ofrecer Original o un perfil de ZX, con semilla positiva visible y editable. En GB y GBC usar iniciales y encuentros ajustados a la generación. Excluir duplicados de otras regiones y rechazar archivos alterados antes de abrir el motor.
- Mantener la copia de entrada separada. Usar espacio privado y archivos temporales acotados. El nombre del guardado depende de la huella de salida y no de la URI, el nombre original o una sala. Al volver al título se puede reanudar la última variante.
- Usar mGBA y proporción 10:9 para GB y GBC. Mantener la pausa y personalización. Al salir, drenar el guardado y conservar la copia previa antes de sobrescribir la SRAM clásica.
- Verificar catálogo, rechazo de entrada externa, aislamiento de partidas, navegación y controles. Probar arranque y recuperación con volcados propios cuando estén disponibles.

## Revisión

mGBA anuncia gba, gb, gbc y sgb. Los lectores de servidor actuales asumen offsets de GBA o DS. El flujo local debe pasar por fuera de esos lectores. Las reglas de sala, el Diario y Showdown para I y II requerirán una entrega separada con lectores verificados y pruebas del servidor.

## Integridad de los guardados clásicos

Verificar el checksum principal y la estructura del equipo antes de rotar una copia. Admitir una partida anterior al inicial con equipo vacío terminado en FF. Un cambio exclusivo del reloj no debe desplazar la copia ni disparar el aviso. Si la principal está dañada, abrir la copia válida sin destruir la principal. Conservar ambas si ninguna valida y comunicar el fallo.

Los rangos se contrastaron con [SAV1](https://github.com/kwsch/PKHeX/blob/86d58edd5280da16f0bd7d2b9db105b36eadccb4/PKHeX.Core/Saves/SAV1.cs) y [SAV2](https://github.com/kwsch/PKHeX/blob/86d58edd5280da16f0bd7d2b9db105b36eadccb4/PKHeX.Core/Saves/SAV2.cs). Probar por separado las variantes japonesas e internacionales con datos sintéticos.

## Biblioteca y variantes de random

Poder alternar entre los últimos doce juegos locales sin volver al selector de archivos. Conservar código de edición, identificador corto, perfil y semilla cuando se conozcan. Un mismo archivo solo aparece una vez. No borrar partidas al retirar un elemento de la lista de recientes. Recuperar la última partida anterior a esta entrega. Ignorar registros inválidos y archivos ausentes.

Ofrecer Equilibrado, Completo y Caos total para GBA y DS. Para GB y GBC mantener iniciales y encuentros en Equilibrado, sumar entrenadores en Completo y liberar fuerza de encuentros y tipos en Caos total. Cada opción debe producir una configuración ZX diferente. No aplicar opciones exclusivas de generaciones posteriores. Probar selector, persistencia, duplicados y opciones serializadas.

Al retirar una variante de recientes, retirar su etiqueta de preferencias. Las copias por huella se comparten con salas y pueden ser originales de otra receta. El historial no tiene autoridad para borrarlas automáticamente. La gestión del espacio pendiente debe identificar referencias de sala, conservar guardados y ofrecer una selección explícita por tamaño.

## Comprobación opcional con una ROM propia

Usar la misma entrada de importación que la app, fuera de las salas y sin enviar ficheros. Para cada perfil local y una edición del catálogo, comparar dos generaciones con la misma semilla y otra distinta. Verificar de nuevo el original y las salidas por huella con lectura en bloques. Marcar la prueba como omitida si no se proporciona un fichero. No inferir arranque ni jugabilidad del éxito de esta prueba.
