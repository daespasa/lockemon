# Aislar el núcleo de 3DS en una actividad privada

Estado experimental del 13 de diciembre de 2026.

## Contexto

[El núcleo de Citra](https://github.com/libretro/citra/blob/a0483e9abe8134ae6b290cdca7d49cb77689f05b/src/citra_libretro/citra_libretro.cpp) solicita OpenGL ES 3.2 y una ruta de archivo. LibretroDroid mantiene un núcleo global por proceso. El inicio de gráficos puede abortar el proceso nativo. En el AVD con GLES 3.0 se reprodujo al enlazar los shaders.

## Decisión

Empaquetar solo la variante ARM64 verificada con segmentos de 16 KiB. Comprobar ABI y GLES antes de abrir el documento. La actividad no exportada usa el [proceso privado](https://developer.android.com/guide/topics/manifest/activity-element#proc) `:citra` del mismo APK. Comparte permisos y almacenamiento con la biblioteca, por lo que este aislamiento solo contiene fallos. La biblioteca entrega el URI de lectura y las preferencias de sonido y vibración. Un mutex protege la sesión desde la preparación hasta la destrucción del núcleo y la limpieza.

Copiar por bloques un único ejecutable CXI sin cifrar a la caché. Para CIA, comparar también su SHA-256 con el primer registro del TMD. Esto detecta errores en la copia y no acredita su procedencia. Citra guarda sus datos en `noBackupFilesDir/3ds`. El proceso principal retira la imagen temporal cuando Android comunica un cierre anómalo. Si mueren ambos procesos, la siguiente preparación limpia el resto.

## Alternativas y consecuencias

Reutilizar la sesión de SRAM de GBA y DS expondría la biblioteca al mismo fallo y aplicaría un modelo de guardado distinto al de Citra. El binario x86_64 disponible usa segmentos de 4 KiB y queda fuera de distribución. Se mantiene la opción externa para equipos incompatibles.

Se necesita espacio adicional por cada arranque. Guardar dentro del juego sigue siendo imprescindible. Antes de promover el APK experimental hay que comprobar en ARM64 la imagen, el sonido, la entrada táctil y de mando, la pausa y una partida guardada que persista tras cerrar y reabrir el juego.
