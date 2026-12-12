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
