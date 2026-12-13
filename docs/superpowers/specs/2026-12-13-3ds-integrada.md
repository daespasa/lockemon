# Juego local de 3DS dentro de Lockemon

Desde la ficha de un juego se puede iniciar una actividad privada de la app con Citra y volver a la biblioteca. Sin instalación de terceros, sin entregar el documento a otra app ni modificarlo. Switch conserva el flujo externo.

- Empaquetar el núcleo de libretro ARM64 con hash fijo y segmentos de 16 KiB. Comprobar ABI y GLES 3.2 antes de copiar. Mantener el modo externo en equipos sin soporte.
- Inspeccionar juegos base sin cifrar de CIA, CXI y cartuchos NCSD, validar tamaños, identidad de título y límites. No instalar actualizaciones, descargar claves ni aceptar DLC. Copiar en bloques solo la imagen necesaria, con cancelación y limpieza. Mantener las partidas en almacenamiento privado independiente de la imagen.
- Pantallas apiladas 400 por 480, táctil inferior, cruceta y Circle Pad, botones, pausa y salida. Aislar el proceso del núcleo de la biblioteca.
- Revisar contenedores truncados, entradas reales optativas, controles, compilación y APK. Para anunciar compatibilidad jugable, exigir en ARM64 imagen de juego, entrada efectiva, guardado y reapertura. El AVD x86_64 con GLES 3.0 solo valida la ruta de incompatibilidad y la preparación.
