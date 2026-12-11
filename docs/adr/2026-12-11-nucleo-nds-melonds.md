# ADR · Núcleo Nintendo DS en Android

11 de diciembre de 2026 · Spike NDS-0 · **Go condicionado (Opción A)**

## Decisión

**Aprobada la Opción A (Go condicionado)** para avanzar a NDS-1 y las entregas siguientes:

- **Por defecto con FreeBIOS (`melonds_sysfile_mode=builtin`, `melonds_boot_mode=direct`):** todos los volcados `.nds` descifrados (*No-Intro Decrypted*, volcados de consola descifrados y ROM hacks como Boundless Black 2) arrancan directamente en Android sin pedir ni distribuir BIOS propietarias de Nintendo.
- **Volcados con área segura cifrada (opcional por el usuario):** cuando `RomImporter` detecte un volcado cifrado, informará con claridad de que puede usar un volcado descifrado **o** cargar sus propios archivos `bios7.bin`, `bios9.bin` y `firmware.bin` desde `OPCIONES → BIOS NDS` (guardados únicamente en el almacenamiento privado de su dispositivo; jamás entran al repositorio, al APK ni al servidor). Si el usuario aporta las tres BIOS locales, el núcleo cambia a `melonds_sysfile_mode=native`.
- **Pendientes que pasan como requisitos de `NDS-3`:** fijar la revisión exacta de fuentes de `melonDS DS` para cumplir GPLv3, validar escritura real de SRAM desde un juego comercial de Nintendo DS, y medir rendimiento con carga 3D, continuidad de audio y rotación de pantalla.

Durante el spike previo, la variante sintética preparada con marcadores de área segura descifrada arrancó con FreeBIOS, mientras la segunda variante sin esos marcadores reprodujo el rechazo esperado del núcleo con `The loaded ROM is encrypted and needs native NDS BIOS files, but they're not loaded.` ([comprobación de arranque en el código de referencia](https://github.com/JesseTG/melonds-ds/blob/f394adbacb5722ee97c1b37c8064da9a25818310/src/libretro/config/console.cpp#L405-L425)). La compatibilidad con cartuchos comerciales reales se validará en `NDS-3`/`NDS-4`.

## Binarios inspeccionados

Las dos ABI están disponibles en el Buildbot oficial de Libretro. Los ZIP probados indicaban `Last-Modified` del 10 de diciembre de 2026 y provienen de rutas `latest` mutables. Las huellas identifican los archivos descargados. Queda por identificar la revisión de compilación correspondiente para poder fijar un artefacto reproducible. Libretro documenta GPLv3 y el proyecto incluye el texto de la licencia. Cualquier distribución debe resolver primero la entrega del código fuente correspondiente. [Documentación del núcleo](https://docs.libretro.com/library/melonds_ds/), [licencia del proyecto](https://github.com/JesseTG/melonds-ds/blob/main/LICENSE).

| ABI | Origen | ELF | Tamaño del SO | SHA-256 del SO | SHA-256 del ZIP |
|---|---|---|---:|---|---|
| arm64-v8a | [Libretro Buildbot](https://buildbot.libretro.com/nightly/android/latest/arm64-v8a/melondsds_libretro_android.so.zip) | ELF64 AArch64 | 6 098 584 B | `9915df9386e7dec21ef1a9584e56d1fb1386ff60e5cc3b5ea411b5926a02d8a0` | `7c6d1450dec2f1f0eb71362d1f94968969d8418c9e7c6653b39b7ca11a714662` |
| x86_64 | [Libretro Buildbot](https://buildbot.libretro.com/nightly/android/latest/x86_64/melondsds_libretro_android.so.zip) | ELF64 x86-64 | 6 324 592 B | `bcac4ee630ff57a271987c4f20ee6d2b565813e58a69d140c28dd7487e6cf97a` | `0b9846b04c5850a7eabb1d2f642f036f76b162a12e9cf42176accd69f47c0268` |

`readelf -h -l -d -n` mostró segmentos LOAD alineados a `0x4000` y dependencias en `libc.so`, `libm.so` y `libdl.so` para ambas ABI. Build IDs `509efe113955dd6eaf96cd6f83f51c833840fd6a` (ARM) y `db1bed5d117bb633e87856b83d96fdad21585425` (x86). La ejecución se comprobó en ARM64 con páginas de 4 KiB.

## Configuración probada

```text
LibretroDroid 0.13.2
apk path: lib/<ABI>/libmelondsds_libretro_android.so
GLRetroViewData.coreFilePath=libmelondsds_libretro_android.so
GLRetroViewData.preferLowLatencyAudio=false
GLRetroViewData.enableMicrophone=false
melonds_console_mode=ds
melonds_sysfile_mode=builtin
melonds_boot_mode=direct
melonds_render_mode=software
melonds_screen_layout1=top-bottom
melonds_screen_gap=0
melonds_touch_mode=touch
melonds_mic_input=silence
melonds_network_mode=disabled
```

La actividad registró `GLRetroView` como observador del ciclo de vida y proporcionó directorios privados de sistema y guardados. Inyectó los bytes de guardado mediante `GLRetroViewData.saveRAMState` al abrir y obtuvo el volcado con `GLRetroView.serializeSRAM()`.

Para ese layout, calcular el rectángulo visible con proporción 256:384 y normalizar respecto a la textura completa en `[0, 1]` en ambos ejes. Pasar `sendMotionEvent(MOTION_SOURCE_POINTER, x, y)` solo en la mitad inferior (`y >= 0.5`) y usar `(-1, -1)` al soltar o salir del área. LibretroDroid convierte internamente al rango con signo de libretro. [Implementación de LibretroDroid 0.13.2](https://github.com/Swordfish90/LibretroDroid/blob/0.13.2/libretrodroid/src/main/cpp/input.cpp#L105-L124).

## Verificación

Móvil físico CPH2797, Android 17, ABI ARM64. Variante debug temporal `dev.lockemon.ndsspike`. Se usó un programa ARM7/ARM9 escrito para la prueba y un patrón de guardado generado localmente.

| Prueba | Resultado |
|---|---|
| FreeBIOS y doble pantalla | Arranque directo con el directorio de sistema vacío en la primera apertura del programa sintético. Se vieron ambas pantallas y la superior cambió de color en cada VBlank. |
| Toque | El toque superior quedó fuera del área activa. Con el toque inferior, el programa cambió el fondo de rojo a verde. Comprobado con capturas ADB. |
| SRAM | `serializeSRAM()` devolvió 524 288 bytes. Tras cerrar el proceso y volver a abrirlo con un patrón sintético no uniforme, `cmp` comprobó igualdad byte a byte del nuevo volcado. SHA-256 `33bc8aab40703678c3ebe94d2dd8f2afff285dd901f9234e841e4679f8204fd5`. El intento de escritura desde el programa invitado no modificó los bytes y queda sin validar. |
| Rendimiento | 299 callbacks `FrameRendered` en 5 014 ms y 600 en 10 033 ms en ventanas de prueba, aproximadamente 59,6–59,8 fotogramas por segundo con el programa sintético. Android abrió salida estéreo a 48 kHz. Quedan por medir cargas 3D, continuidad de audio y giro. |
| APK universal debug | Dos compilaciones `:app:assembleDebug` con JDK 17 y empaquetado limpio. Base 24 583 279 B, con ambos SO 37 035 300 B. Incremento **12 452 021 B (11,88 MiB)**. Las entradas compartidas del ZIP conservaron su tamaño y contenido. |
| x86_64 | ELF y empaquetado comprobados. Ejecución pendiente en dispositivo o emulador x86_64. |

La decisión queda reabierta con la **Opción A** (FreeBIOS por defecto para volcados descifrados + carga opcional privada en el móvil de `bios7.bin`/`bios9.bin`/`firmware.bin` para volcados cifrados). La escritura real de SRAM desde cartucho comercial, carga 3D, audio continuo, giro y fijación de fuentes GPLv3 quedan incorporadas en el alcance de `NDS-3`.
