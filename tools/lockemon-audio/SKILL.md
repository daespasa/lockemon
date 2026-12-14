---
name: lockemon-audio
description: Compón y regenera música de menú y efectos originales de Lockemon con Python y FFmpeg. Úsala al ajustar timbres, melodías, niveles o señales sonoras de la app Android.
---

Edita la partitura y las envolventes de scripts/render.py en el repositorio. Usa motivos originales. Conserva los nombres de recursos usados por MenuAudio y las señales visuales equivalentes.

Ejecuta `python3 tools/lockemon-audio/scripts/render.py app/src/main/res/raw` desde la raíz con Python 3 y FFmpeg con libvorbis. El destino se crea si falta y se sustituyen los dieciséis OGG. Para experimentar usa un directorio temporal.

Comprueba duración y picos con `ffmpeg -i fichero.ogg -af volumedetect -f null -`. Revisa dos vueltas del bucle, cada efecto aislado y los controles en Mi entrenador. Prueba silencio, segundo plano y entrada al emulador.

Para verificar la mezcla, ejecuta `python3 tools/lockemon-audio/scripts/check.py app/src/main/res/raw`. Comprueba los dieciséis recursos Vorbis estéreo a 32 kHz, su duración, sus picos y la unión de los cuatro temas.
