# Paquete de datos de Esmeralda

Genera `app/src/main/assets/gamedata/` (emerald.db, sprites WebP sin pérdida, CREDITS.md).

    python3 tools/assets/build_assets.py --out app/src/main/assets/gamedata   # genera y comprueba
    python3 tools/assets/build_assets.py --check                               # solo comprueba

Requiere Python 3 y Pillow. Descarga por HTTPS (PokeAPI CSV, pret/pokeemerald, PokeAPI/sprites) a `tools/assets/.cache/`
(ignorado por git); las ejecuciones siguientes usan la caché. La primera tarda unos 15 minutos (peticiones secuenciales).
Los sprites se nombran por id nacional (`pokemon`, `pokemon-shiny`, `box`) o por la columna `sprite` (`items`).
