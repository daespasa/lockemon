# Switch integrada · primera entrega experimental

Objetivo final pendiente: jugar a Espada en Lockemon con gráficos Vulkan, mando y guardado.
Los dos NSZ locales son contenedores comprimidos con contenido protegido. La prueba inicial
usa un NRO propio, sin claves, firmware ni recursos de terceros.

- En ARM64, ofrecer una prueba local y aceptar por el selector NRO de consola pequeños.
- Validar segmentos, tamaño y límites al vincular y ejecutar. Ejecutar fuera del proceso
  principal, sin permisos, con CPU, memoria y salida limitadas.
- Mostrar el resultado que emite el programa, distinguir parada, error y servicio ausente.
  Verificar por separado la cola gráfica de Vulkan con una señal de sincronización.
- Conservar el acceso externo, los randomizadores y la clasificación de juego y actualización.
- Verificar NRO válido, truncamiento, acceso indebido, bucle y SVC desconocido. Probar
  en Android real. Mantener el APK experimental separado del canal público.
