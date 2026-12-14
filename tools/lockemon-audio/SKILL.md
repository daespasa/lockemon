---
name: lockemon-audio
description: Compón y regenera música de menú y efectos originales de Lockemon con Python y FFmpeg. Úsala al ajustar timbres, melodías, niveles o señales sonoras de la app Android.
---

## Componer una propuesta

Para música nueva usa también `$crear-musica`. Lee su SKILL.md y prepara la partitura JSON original. Cada recurso tiene una duración fija. Estos valores corresponden a los arreglos actuales en 4/4.

| Recurso | BPM | Negras totales | Fotogramas a 32 kHz |
| --- | ---: | ---: | ---: |
| menu_theme | 128 | 128 | 1920000 |
| menu_trail | 112 | 64 | 1097143 |
| menu_plaza | 120 | 64 | 1024000 |
| menu_arena | 144 | 64 | 853333 |

Para ensayar desde la raíz con `menu_plaza`, define `partitura` con la ruta al JSON. Si eliges otro tema cambia el nombre y la longitud según la tabla. Convierte el WAV para evitar dos compresiones Vorbis. El ajuste de fotogramas solo debe compensar redondeos del tempo MIDI. Comprueba primero que la partitura cubre los compases previstos.

```sh
(
  set -eu
  trabajo=$(mktemp -d)
  echo "$trabajo"
  python3 "$HOME/.agents/skills/crear-musica/scripts/render.py" "${partitura:?Falta el JSON}" "$trabajo/toma" --loop
  mkdir "$trabajo/raw"
  cp app/src/main/res/raw/menu_*.ogg "$trabajo/raw/"
  ffmpeg -nostdin -v error -y -i "$trabajo/toma/music.wav" -af 'aresample=32000,apad,atrim=end_sample=1024000' -ac 2 -c:a libvorbis -q:a 6 "$trabajo/raw/menu_plaza.ogg"
  python3 tools/lockemon-audio/scripts/check.py "$trabajo/raw"
)
```

Conserva las fuentes editables. Antes de integrar una propuesta confirma la licencia de los timbres y actualiza la generación reproducible del tema elegido para que no se pierda al regenerar. Si solo se pide una maqueta, entrega la toma temporal. Si falta la skill general, el sintetizador propio permite seguir componiendo.

## Regenerar el repertorio existente

Edita la partitura y las envolventes de tools/lockemon-audio/scripts/render.py en el repositorio. Usa motivos originales. Conserva los nombres de recursos usados por MenuAudio y las señales visuales equivalentes.

Ejecuta `python3 tools/lockemon-audio/scripts/render.py app/src/main/res/raw` desde la raíz con Python 3 y FFmpeg con libvorbis. El destino se crea si falta y se sustituyen los dieciséis OGG. Para experimentar usa un directorio temporal.

Comprueba duración y picos con `ffmpeg -i fichero.ogg -af volumedetect -f null -`. Revisa dos vueltas del bucle, cada efecto aislado y los controles en Mi entrenador. Prueba silencio, segundo plano y entrada al emulador.

Para verificar la mezcla, ejecuta `python3 tools/lockemon-audio/scripts/check.py app/src/main/res/raw`. Comprueba los dieciséis recursos Vorbis estéreo a 32 kHz, su duración, sus picos y la unión de los cuatro temas.
