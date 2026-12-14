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

Conserva las fuentes editables. Antes de integrar una propuesta confirma la licencia de los timbres y actualiza la generación reproducible del tema elegido para que no se pierda al regenerar. Si solo se pide una maqueta, entrega la toma temporal. El sintetizador propio sigue generando los efectos.

## Regenerar el repertorio existente

Edita las partituras en `tools/lockemon-audio/scripts/score.py` y los doce efectos en `scripts/render.py`. Conserva los nombres de los recursos y sus señales visuales.

Desde la raíz, ejecuta `python3 tools/lockemon-audio/scripts/render.py app/src/main/res/raw`. Primero genera y verifica los dieciséis OGG en una carpeta temporal. Con crear-musica instalada, para conservar también las partituras JSON, MIDI y WAV previas a la mezcla, usa `python3 tools/lockemon-audio/scripts/score.py /ruta/nueva/tomas /ruta/pruebas/raw`. La primera carpeta debe ser nueva.

La música utiliza Python 3.10+, FluidSynth 2.2.5 y FFmpeg 4.4.2 con libvorbis. Se usa el banco TimGM6mb.sf2 de Tim Brechbill y David Bolton, GPL-2, paquete Debian timgm6mb-soundfont, instalado en /usr/share/sounds/sf2. No se distribuye el banco. Su SHA-256 es c5378b62028c920cb11e4803327983fee2f2cdff5dc89c708e39da417e51c854.
Si está instalada, se usa crear-musica. En su ausencia se genera la vuelta central de tres pasadas MIDI con portable.py. Para probar esa vía usa `LOCKEMON_PORTABLE=1`. Si el banco está en otro directorio indica el archivo con `LOCKEMON_SF2`. Se verifica su SHA-256 antes de sintetizar.

Ejecuta `python3 tools/lockemon-audio/scripts/check.py app/src/main/res/raw`. Verifica duración, picos, estéreo, fase, silencios y unión del bucle. Prueba dos vueltas y el cambio de pantalla en Android. Comprueba los controles de Mi entrenador, silencio, segundo plano y entrada al emulador.
