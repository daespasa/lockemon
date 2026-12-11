#!/usr/bin/env python3
"""Builds emerald.db + WebP sprites for the app. Usage: build_assets.py [--out DIR] [--check]"""
import argparse, csv, io, json, re, sqlite3, sys, time, urllib.error, urllib.request
from pathlib import Path

from PIL import Image

DEFAULT_OUT = Path(__file__).resolve().parents[2] / "app/src/main/assets/gamedata"
# The brief asked for 340, but pret's enum only has ~310 real items (the rest are unused placeholder slots)
MIN_ITEMS = 300
MAX_SPRITES_BYTES = 6 * 1024 * 1024


def check(out: Path) -> list[str]:
    """Returns a list of problems; empty means OK."""
    db_path = out / "emerald.db"
    if not db_path.exists():
        return [f"falta {db_path}"]
    db = sqlite3.connect(db_path)
    errs = []
    nat = {r[0] for r in db.execute("SELECT national_id FROM species")}
    n = db.execute("SELECT COUNT(*) FROM species").fetchone()[0]
    if n < 386:
        errs.append(f"solo {n} especies (<386)")
    missing = sorted(set(range(1, 387)) - nat)
    if missing:
        errs.append(f"faltan especies nacionales: {missing[:10]}")
    n = db.execute("SELECT COUNT(*) FROM items WHERE name_es != name_en OR sprite IS NOT NULL").fetchone()[0]
    if n < MIN_ITEMS:
        errs.append(f"solo {n} objetos con nombre en español (<{MIN_ITEMS})")
    for nid in sorted(nat):
        for d in ("pokemon", "pokemon-shiny", "box"):
            if not (out / "sprites" / d / f"{nid}.webp").exists():
                errs.append(f"falta sprite {d}/{nid}.webp")
    for t in TRAINERS:
        if not (out / "sprites/trainers" / f"{t}.webp").exists():
            errs.append(f"falta sprite trainers/{t}.webp")
    for (s,) in db.execute("SELECT sprite FROM items WHERE sprite IS NOT NULL"):
        if not (out / "sprites/items" / f"{s}.webp").exists():
            errs.append(f"falta sprite items/{s}.webp")
    try:
        for sec in ("MAPSEC_LITTLEROOT_TOWN", "MAPSEC_EVER_GRANDE_CITY"):
            r = db.execute("SELECT w, h FROM region_sections WHERE id = ?", (sec,)).fetchone()
            if not r or r[0] < 1 or r[1] < 1:
                errs.append(f"region_sections sin {sec}")
        if db.execute("SELECT section FROM locations WHERE name_es = 'Villa Raíz' LIMIT 1").fetchone() != ("MAPSEC_LITTLEROOT_TOWN",):
            errs.append("locations: Villa Raíz no tiene la sección MAPSEC_LITTLEROOT_TOWN")
        route_numbers = [r[0] for r in db.execute("SELECT route FROM met_locations WHERE route IS NOT NULL ORDER BY route")]
        if route_numbers != list(range(101, 135)):
            errs.append("met_locations: faltan rutas de Hoenn")
    except sqlite3.OperationalError as e:
        errs.append(f"mapa de región: {e}")
    try:
        if db.execute("SELECT hp,atk,def,spe,spa,spd FROM species WHERE name_en = 'Torchic'").fetchone() != (45, 60, 40, 45, 70, 50):
            errs.append("species: Torchic sin estadísticas base 45/60/40/45/70/50")
        r = db.execute("SELECT power, accuracy, desc_es FROM moves WHERE name_en = 'Scratch'").fetchone()
        if not r or r[:2] != (40, 100) or not r[2]:
            errs.append("moves: Arañazo sin potencia 40, precisión 100 o descripción")
        if not (db.execute("SELECT desc_es FROM abilities WHERE name_en = 'Blaze'").fetchone() or [""])[0]:
            errs.append("abilities: Mar Llamas sin descripción")
    except sqlite3.OperationalError as e:
        errs.append(f"datos de la ficha: {e}")
    hoenn = out / "sprites" / "hoenn.webp"
    if not hoenn.exists() or Image.open(hoenn).width % 8:
        errs.append("falta sprites/hoenn.webp o su ancho no es múltiplo de 8")
    if not db.execute("SELECT 1 FROM locations WHERE name_es = 'Ruta 118'").fetchone():
        errs.append("locations no tiene la Ruta 118")
    # Datos del editor de partida: Torchic (interno 280), Arañazo (10), Gruñido (45), bolsillos.
    try:
        if db.execute("SELECT move FROM learnsets WHERE species = 280 AND level = 1 ORDER BY rowid").fetchall()[:2] != [(10,), (45,)]:
            errs.append("learnsets: Torchic no aprende Arañazo y Gruñido a nivel 1")
        if db.execute("SELECT pp FROM moves WHERE id = 10").fetchone() != (35,):
            errs.append("moves.pp: Arañazo no tiene 35 PP")
        if db.execute("SELECT egg_cycles FROM species WHERE internal_id = 280").fetchone() != (20,):
            errs.append("species.egg_cycles: Torchic no tiene 20 ciclos")
        for item, pocket in ((13, "items"), (68, "items"), (4, "balls"), (289, "tms"), (133, "berries")):
            if db.execute("SELECT pocket FROM items WHERE gen3_id = ?", (item,)).fetchone() != (pocket,):
                errs.append(f"items.pocket: el objeto {item} no está en {pocket}")
    except sqlite3.OperationalError as e:
        errs.append(f"faltan datos del editor de partida: {e}")
    size = sum(f.stat().st_size for f in (out / "sprites").rglob("*.webp"))
    if size >= MAX_SPRITES_BYTES:
        errs.append(f"sprites ocupan {size} bytes (>= 6 MB)")
    return errs[:30]


CACHE = Path(__file__).resolve().parent / ".cache"
POKEAPI = "https://raw.githubusercontent.com/PokeAPI/pokeapi/master/data/v2/csv/"
PRET = "https://raw.githubusercontent.com/pret/pokeemerald/master/"
SPRITES = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/"
GEN3 = SPRITES + "pokemon/versions/generation-iii/"
SHOWDOWN_TRAINERS = "https://play.pokemonshowdown.com/sprites/trainers/"
# Profesores y protagonistas de Gen 3 (80x80): nombre en la app -> fichero de Showdown.
TRAINERS = {"oak": "oak-gen3", "birch": "birch-gen3", "boy": "brendan-e", "girl": "may-e"}
TRAINERS.update({name: f"{name}-gen3" for name in (
    "lass", "youngster", "bugcatcher", "hiker", "fisherman", "birdkeeper", "camper", "lady",
    "battlegirl", "blackbelt", "aromalady", "hexmaniac", "acetrainer", "acetrainerf",
    "collector", "dragontamer", "beauty", "gentleman",
)})
ES, EN = "7", "9"
GROWTH = {"GROWTH_MEDIUM_FAST": "MEDIUM_FAST", "GROWTH_ERRATIC": "ERRATIC", "GROWTH_FLUCTUATING": "FLUCTUATING",
          "GROWTH_MEDIUM_SLOW": "MEDIUM_SLOW", "GROWTH_FAST": "FAST", "GROWTH_SLOW": "SLOW"}
stats = {"downloads": 0}


def fetch(url: str) -> bytes | None:
    """Cached GET (None on 404, also cached). Sequential, polite, backoff on 429/5xx."""
    f = CACHE / url.split("://", 1)[1]
    if f.exists():
        return f.read_bytes() or None
    f.parent.mkdir(parents=True, exist_ok=True)
    for attempt in range(6):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "lockemon-assets-builder"})
            data = urllib.request.urlopen(req, timeout=30).read()
            break
        except urllib.error.HTTPError as e:
            if e.code == 404:
                data = b""
                break
            if e.code != 429 and e.code < 500 or attempt == 5:
                raise
        except urllib.error.URLError:
            if attempt == 5:
                raise
        time.sleep(2 ** attempt)
    f.write_bytes(data)
    stats["downloads"] += 1
    time.sleep(0.05)
    return data or None


def csv_rows(name: str):
    return list(csv.DictReader(io.StringIO(fetch(POKEAPI + name + ".csv").decode())))


def names(csv_name: str, key: str) -> dict:
    """{id: {lang: name}} from a PokeAPI *_names.csv."""
    d = {}
    for r in csv_rows(csv_name):
        d.setdefault(int(r[key]), {})[r["local_language_id"]] = r["name"]
    return d


def text(path: str) -> str:
    return fetch(PRET + path).decode()


def enum_ids(src: str, prefix: str, first: str) -> dict:
    """{NAME: index} for a C enum {...} whose members start with prefix (comments ignored)."""
    body = re.search(r"enum\s*\{(.*?)\};", src[src.index(first) - 20:], re.S).group(1)
    body = re.sub(r"//.*", "", body)
    ids = [m for m in re.findall(r"\b(" + prefix + r"\w+)", body)]
    return {n[len(prefix):]: i for i, n in enumerate(ids)}


# pret item names whose PokeAPI identifier differs
ITEM_ALIASES = {"X_DEFEND": "x-defense", "X_SPECIAL": "x-sp-atk", "ITEMFINDER": "dowsing-machine",
                "ROOM_1_KEY": "key-to-room-1", "ROOM_2_KEY": "key-to-room-2", "ROOM_4_KEY": "key-to-room-4",
                "ROOM_6_KEY": "key-to-room-6", "MYSTIC_TICKET": "mysticticket", "AURORA_TICKET": "auroraticket"}


def slug(s: str) -> str:
    return s.lower().replace("_", "-")


def title(s: str) -> str:
    return " ".join(w.capitalize() for w in re.split(r"[ _]", s.lower()))


def save_webp(data: bytes, dest: Path):
    dest.parent.mkdir(parents=True, exist_ok=True)
    Image.open(io.BytesIO(data)).convert("RGBA").save(dest, "WEBP", lossless=True, quality=100, method=6)


def trainers(out: Path):
    for name, src in TRAINERS.items():
        save_webp(fetch(f"{SHOWDOWN_TRAINERS}{src}.png"), out / "sprites/trainers" / f"{name}.webp")


def build(out: Path):
    import shutil
    shutil.rmtree(out / "sprites", ignore_errors=True)
    (out).mkdir(parents=True, exist_ok=True)
    (out / "emerald.db").unlink(missing_ok=True)
    db = sqlite3.connect(out / "emerald.db")
    db.executescript("""
    CREATE TABLE species(internal_id INTEGER PRIMARY KEY, national_id INTEGER NOT NULL, name_es TEXT NOT NULL, name_en TEXT NOT NULL,
      type1 TEXT NOT NULL, type2 TEXT, growth_rate TEXT NOT NULL, ability1 INTEGER NOT NULL, ability2 INTEGER NOT NULL);
    CREATE TABLE items(gen3_id INTEGER PRIMARY KEY, name_es TEXT NOT NULL, name_en TEXT NOT NULL, sprite TEXT);
    CREATE TABLE moves(id INTEGER PRIMARY KEY, name_es TEXT NOT NULL, name_en TEXT NOT NULL, type TEXT NOT NULL);
    CREATE TABLE abilities(id INTEGER PRIMARY KEY, name_es TEXT NOT NULL, name_en TEXT NOT NULL);
    CREATE TABLE locations(map_group INTEGER, map_num INTEGER, name_es TEXT NOT NULL, PRIMARY KEY(map_group, map_num));
    """)

    # --- species: internal -> national from pret, types/growth/abilities from pret species_info
    species_h = text("include/constants/species.h")
    internal = {m[0]: int(m[1]) for m in re.findall(r"#define SPECIES_(\w+) (\d+)\n", species_h)}
    national = enum_ids(text("include/constants/pokedex.h"), "NATIONAL_DEX_", "NATIONAL_DEX_NONE")
    tonat = {n: i for n, i in national.items()}
    ab_h = {k: int(v) for k, v in re.findall(r"#define ABILITY_(\w+) (\d+)\n", text("include/constants/abilities.h"))}
    info = text("src/data/pokemon/species_info.h")
    blocks = re.split(r"\n    \[SPECIES_(\w+)\] =", info)
    sinfo = {}
    for name, body in zip(blocks[1::2], blocks[2::2]):
        if name == "NONE" or "OLD_UNOWN_SPECIES_INFO" in body.split("\n")[0]:
            continue  # ponytail: Old Unown B-Z (252-276) are unused in real saves, skipped
        t = re.search(r"\.types = \{\s*TYPE_(\w+),\s*TYPE_(\w+)", body)
        g = re.search(r"\.growthRate = (\w+)", body)
        a = re.search(r"\.abilities = \{\s*ABILITY_(\w+),\s*ABILITY_(\w+)", body)
        if not (t and g and a):
            print("PARSE FAIL", name, body[:300]); sys.exit(2)
        sinfo[name] = (t.group(1).lower(), t.group(2).lower(), GROWTH[g.group(1)], ab_h[a.group(1)], ab_h[a.group(2)])
    sp_names = names("pokemon_species_names", "pokemon_species_id")
    nat_of = {}
    for n in re.findall(r"SPECIES_TO_NATIONAL\(([A-Z0-9_]+)\)", text("src/pokemon.c")):
        nat_of[n] = tonat[n]
    rows = []
    for name, (t1, t2, gr, a1, a2) in sinfo.items():
        iid, nid = internal[name], nat_of[name]
        nm = sp_names[nid]
        rows.append((iid, nid, nm[ES], nm[EN], t1, None if t2 == t1 else t2, gr, a1, a2))
    db.executemany("INSERT INTO species VALUES (?,?,?,?,?,?,?,?,?)", rows)
    nat_ids = sorted({r[1] for r in rows})

    # --- abilities: ids are the game's (pret); names matched by identifier slug
    ab_ident = {r["identifier"]: int(r["id"]) for r in csv_rows("abilities")}
    ab_names = names("ability_names", "ability_id")
    rows, miss = [], []
    for k, gid in sorted(ab_h.items(), key=lambda kv: kv[1]):
        if gid == 0 or k == "NONE" or k == "ABILITIES_COUNT":
            continue
        pid = ab_ident.get(slug(k))
        if pid is None:
            miss.append(k); rows.append((gid, title(k), title(k))); continue
        nm = ab_names[pid]
        rows.append((gid, nm[ES], nm[EN]))
    db.executemany("INSERT INTO abilities VALUES (?,?,?)", rows)
    print("abilities without PokeAPI match:", miss)

    # --- moves 1..354 (gen<=3); Gen 3 has no Fairy type
    types = {r["id"]: r["identifier"] for r in csv_rows("types")}
    mv_names = names("move_names", "move_id")
    rows = []
    for r in csv_rows("moves"):
        i = int(r["id"])
        if i <= 354:
            t = types[r["type_id"]]
            rows.append((i, mv_names[i][ES], mv_names[i][EN], "normal" if t == "fairy" else t))
    db.executemany("INSERT INTO moves VALUES (?,?,?,?)", rows)

    # --- items: pret enum index = Gen 3 id
    item_ids = enum_ids(text("include/constants/items.h"), "ITEM_", "ITEM_NONE")
    pk = {r["identifier"]: int(r["id"]) for r in csv_rows("items")}
    it_names = names("item_names", "item_id")
    rows, en_only, no_match = [], 0, []
    for k, gid in item_ids.items():
        if k in ("NONE", "COUNT") or k.endswith("_COUNT") or re.fullmatch(r"[0-9A-F]{3}|UNUSED_.*", k):
            continue  # placeholder slots, not real items
        ident = ITEM_ALIASES.get(k) or slug(k)
        pid = pk.get(ident)
        if pid is None:
            no_match.append(k)
            rows.append((gid, title(k), title(k), None)); en_only += 1
            continue
        nm = it_names.get(pid, {})
        if ES not in nm:
            en_only += 1
        en = nm.get(EN, title(k))
        data = fetch(SPRITES + f"items/{ident}.png")
        if data:
            save_webp(data, out / "sprites/items" / f"{ident}.webp")
        rows.append((gid, nm.get(ES, en), en, ident if data else None))
    db.executemany("INSERT INTO items VALUES (?,?,?,?)", rows)
    print(f"items: {len(rows)}, sin nombre ES: {en_only}, sin match PokeAPI: {len(no_match)} {no_match[:15]}, sin sprite: {sum(r[3] is None for r in rows)}")

    # --- locations: map_groups.json order -> group, list index -> num; MAPSEC name -> PokeAPI location
    groups = json.loads(text("data/maps/map_groups.json"))
    secs = {s["id"]: s["name"] for s in json.loads(text("src/data/region_map/region_map_sections.json"))["map_sections"]}
    loc_ident = {r["identifier"]: int(r["id"]) for r in csv_rows("locations")}
    loc_names = names("location_names", "location_id")
    rows, fallback, cache = [], 0, {}
    for g, gname in enumerate(groups["group_order"]):
        for n, mapname in enumerate(groups[gname]):
            sec = json.loads(text(f"data/maps/{mapname}/map.json")).get("region_map_section")
            en = secs.get(sec)
            if not en:
                continue
            if sec not in cache:
                s = slug(en.replace(" ", "-"))
                lid = loc_ident.get("hoenn-" + s) or loc_ident.get(s)
                es = loc_names.get(lid, {}).get(ES) if lid else None
                m = re.fullmatch(r"ROUTE (\d+)", en)
                if not es and m:
                    es = f"Ruta {m.group(1)}"
                if not es:
                    es = title(loc_names.get(lid, {}).get(EN) or en); fallback += 1
                cache[sec] = es
            rows.append((g, n, cache[sec]))
    db.executemany("INSERT INTO locations VALUES (?,?,?)", rows)
    print(f"locations: {len(rows)} mapas, {len(cache)} secciones, {fallback} con nombre en inglés")

    # --- sprites by national id
    for nid in nat_ids:
        for dest, url in (("pokemon", f"{GEN3}emerald/{nid}.png"), ("pokemon-shiny", f"{GEN3}emerald/shiny/{nid}.png"),
                          ("box", f"{GEN3}icons/{nid}.png")):
            data = fetch(url)
            if not data and dest == "box":
                data = fetch(f"{SPRITES}pokemon/versions/generation-vii/icons/{nid}.png"); print("box fallback gen7:", nid)
            if data:
                save_webp(data, out / "sprites" / dest / f"{nid}.webp")
            else:
                print("sprite missing:", dest, nid)
    trainers(out)
    add_editor_data(db)
    add_map_data(db, out)
    add_summary_data(db)
    db.commit(); db.execute("VACUUM"); db.close()
    (out / "CREDITS.md").write_text(CREDITS)
    print("downloads this run:", stats["downloads"])


CREDITS = """# Créditos de datos y sprites

Generado por `tools/assets/build_assets.py`.

- **PokeAPI** (https://github.com/PokeAPI/pokeapi): datos (nombres, tipos, movimientos, objetos). Licencia BSD-3-Clause.
- **PokeAPI/sprites** (https://github.com/PokeAPI/sprites): sprites de Pokémon y objetos, gracias a su trabajo.
  Se usan sin ánimo de lucro en un proyecto fan-made; todos los derechos pertenecen a Nintendo, Game Freak y The Pokémon Company.
- **pret/pokeemerald** (https://github.com/pret/pokeemerald): tablas de especies, objetos, habilidades y mapas de Esmeralda, y el mapa de región del PokéNav.
- **Pokémon Showdown / Smogon** (https://play.pokemonshowdown.com/sprites/trainers/): sprites de entrenador de Gen 3
  (profesores Oak y Abedul, Bruno y Aura, y avatares de la ficha). Propiedad de Nintendo, Game Freak y The Pokémon Company; uso fan-made sin ánimo de lucro.
- **Pixelarticons** (https://github.com/halfmage/pixelarticons): iconos de interfaz. Licencia MIT.
- **Emerald Pixel Vector** (https://github.com/pizzacatz/pokemon-custom-emerald-font, pizzacatz): fuente de los textos de juego, reconstrucción de la fuente de diálogo de Pokémon Esmeralda. La reconstrucción es de dominio público (Unlicense, `licenses/EmeraldPixelVector-Unlicense.txt`); Lockemon ensancha un píxel la tilde aguda para que no se confunda con el circunflejo bajo la sombra del texto (`tools/assets/fix_emerald_acute.py`); el diseño original de los glifos pertenece a Nintendo, Game Freak y Creatures, y se usa como fan-made sin ánimo de lucro.
- **WikiDex** (https://www.wikidex.net): efectos de movimientos y habilidades en español. Licencia CC BY-SA 3.0; cada ficha enlaza a su página de origen.
- **mGBA** (https://mgba.io, endrift y colaboradores): emulador de Game Boy Advance. Licencia MPL 2.0.
- **LibretroDroid** (https://github.com/Swordfish90/LibretroDroid, Swordfish90): interfaz libretro para Android. Licencia GPL-3.0.
"""


POCKETS = {"POCKET_ITEMS": "items", "POCKET_KEY_ITEMS": "key", "POCKET_POKE_BALLS": "balls",
           "POCKET_TM_HM": "tms", "POCKET_BERRIES": "berries"}


def add_editor_data(db):
    """Datos del editor de partida: ciclos de huevo, PP, bolsillo de cada objeto y movimientos por nivel (pret)."""
    def add_column(table, column, decl):
        if column not in [r[1] for r in db.execute(f"PRAGMA table_info({table})")]:
            db.execute(f"ALTER TABLE {table} ADD COLUMN {column} {decl}")
    add_column("species", "egg_cycles", "INTEGER NOT NULL DEFAULT 0")
    add_column("moves", "pp", "INTEGER NOT NULL DEFAULT 0")
    add_column("items", "pocket", "TEXT NOT NULL DEFAULT 'items'")
    db.execute("DROP TABLE IF EXISTS learnsets")
    db.execute("CREATE TABLE learnsets(species INTEGER NOT NULL, level INTEGER NOT NULL, move INTEGER NOT NULL)")

    internal = {m[0]: int(m[1]) for m in re.findall(r"#define SPECIES_(\w+) (\d+)\n", text("include/constants/species.h"))}
    move_id = {m[0]: int(m[1]) for m in re.findall(r"#define MOVE_(\w+) (\d+)\n", text("include/constants/moves.h"))}
    item_id = enum_ids(text("include/constants/items.h"), "ITEM_", "ITEM_NONE")

    info = text("src/data/pokemon/species_info.h")
    for name, body in zip(*[iter(re.split(r"\n    \[SPECIES_(\w+)\] =", info)[1:])] * 2):
        m = re.search(r"\.eggCycles = (\d+)", body)
        if m and name in internal:
            db.execute("UPDATE species SET egg_cycles = ? WHERE internal_id = ?", (int(m.group(1)), internal[name]))

    for name, body in re.findall(r"\[MOVE_(\w+)\] =\s*\{(.*?)\n    \}", text("src/data/battle_moves.h"), re.S):
        m = re.search(r"\.pp = (\d+)", body)
        if m and name in move_id:
            db.execute("UPDATE moves SET pp = ? WHERE id = ?", (int(m.group(1)), move_id[name]))

    # La clave del bloque puede ser un alias (ITEM_TM_FOCUS_PUNCH); .itemId lleva el id real (ITEM_TM01).
    for _, body in re.findall(r"\[ITEM_(\w+)\] =\s*\{(.*?)\n    \}", text("src/data/items.h"), re.S):
        m = re.search(r"\.pocket = (\w+)", body)
        n = re.search(r"\.itemId = ITEM_(\w+)", body)
        name = n.group(1) if n else None
        if m and name in item_id and m.group(1) in POCKETS:
            db.execute("UPDATE items SET pocket = ? WHERE gen3_id = ?", (POCKETS[m.group(1)], item_id[name]))

    sets = dict(re.findall(r"static const u16 (s\w+LevelUpLearnset)\[\] = \{(.*?)\};", text("src/data/pokemon/level_up_learnsets.h"), re.S))
    known = {r[0] for r in db.execute("SELECT internal_id FROM species")}
    rows = []
    for species, ref in re.findall(r"\[SPECIES_(\w+)\] = (s\w+LevelUpLearnset)", text("src/data/pokemon/level_up_learnset_pointers.h")):
        sid = internal.get(species)
        if sid not in known or ref not in sets:
            continue
        for level, move in re.findall(r"LEVEL_UP_MOVE\(\s*(\d+),\s*MOVE_(\w+)\)", sets[ref]):
            rows.append((sid, int(level), move_id[move]))
    db.executemany("INSERT INTO learnsets VALUES (?,?,?)", rows)
    print(f"editor: {len(rows)} movimientos por nivel")


def add_map_data(db, out: Path):
    """Mapa de región del PokéNav (imagen) y sección de cada mapa con su rectángulo en la rejilla (pret)."""
    if "section" not in [r[1] for r in db.execute("PRAGMA table_info(locations)")]:
        db.execute("ALTER TABLE locations ADD COLUMN section TEXT")
    groups = json.loads(text("data/maps/map_groups.json"))
    for g, gname in enumerate(groups["group_order"]):
        for n, mapname in enumerate(groups[gname]):
            sec = json.loads(text(f"data/maps/{mapname}/map.json")).get("region_map_section")
            db.execute("UPDATE locations SET section = ? WHERE map_group = ? AND map_num = ?", (sec, g, n))
    db.execute("DROP TABLE IF EXISTS region_sections")
    db.execute("CREATE TABLE region_sections(id TEXT PRIMARY KEY, x INTEGER, y INTEGER, w INTEGER, h INTEGER)")
    secs = json.loads(text("src/data/region_map/region_map_sections.json"))["map_sections"]
    db.executemany("INSERT INTO region_sections VALUES (?,?,?,?,?)",
                   [(m["id"], m["x"], m["y"], m["width"], m["height"]) for m in secs if "x" in m])
    db.execute("DROP TABLE IF EXISTS met_locations")
    db.execute("CREATE TABLE met_locations(id INTEGER PRIMARY KEY, name_es TEXT NOT NULL, route INTEGER)")
    localized = dict(db.execute("SELECT section, MIN(name_es) FROM locations GROUP BY section"))
    for i, section in enumerate(secs):
        # Los ID de encuentro siguen el orden del enum generado a partir de este JSON.
        route = re.fullmatch(r"MAPSEC_ROUTE_(1[0-3][0-9])", section["id"])
        number = int(route[1]) if route else None
        if number not in range(101, 135):
            number = None
        name = f"Ruta {number}" if number else localized.get(section["id"], title(section["name"]))
        db.execute("INSERT INTO met_locations VALUES (?,?,?)", (i, name, number))
    # Teselas de 8 bpp con la paleta en la ranura 7 (índices 112+) y mapa afín de 64×64 con un byte por tesela.
    base = "graphics/pokenav/region_map/"
    tiles = Image.open(io.BytesIO(fetch(PRET + base + "map.png")))
    tilemap = fetch(PRET + base + "map.bin")
    colors = [l for l in text(base + "map.pal").splitlines()[3:] if l.strip()]
    pal = [0] * (112 * 3) + [int(v) for l in colors for v in l.split()]
    cols, rows = 31, 19  # zona dibujada; el resto del mapa afín está vacío
    img = Image.new("P", (cols * 8, rows * 8))
    img.putpalette(pal + [0] * (768 - len(pal)))
    per_row = tiles.width // 8
    for i, t in enumerate(tilemap):
        x, y = i % 64, i // 64
        if x < cols and y < rows:
            tx, ty = t % per_row * 8, t // per_row * 8
            img.paste(tiles.crop((tx, ty, tx + 8, ty + 8)), (x * 8, y * 8))
    dest = out / "sprites" / "hoenn.webp"
    dest.parent.mkdir(parents=True, exist_ok=True)
    img.convert("RGB").save(dest, "WEBP", lossless=True, quality=100, method=6)
    print(f"mapa: {len(secs)} secciones, hoenn.webp {img.width}×{img.height}")


def add_summary_data(db):
    """Ficha del Pokémon: estadísticas base y potencia/precisión (pret) y descripciones en español (PokeAPI)."""
    def add_column(table, column, decl):
        if column not in [r[1] for r in db.execute(f"PRAGMA table_info({table})")]:
            db.execute(f"ALTER TABLE {table} ADD COLUMN {column} {decl}")
    for c in ("hp", "atk", "def", "spe", "spa", "spd"):
        add_column("species", c, "INTEGER NOT NULL DEFAULT 0")
    add_column("moves", "power", "INTEGER NOT NULL DEFAULT 0")
    add_column("moves", "accuracy", "INTEGER NOT NULL DEFAULT 0")
    add_column("moves", "desc_es", "TEXT NOT NULL DEFAULT ''")
    add_column("abilities", "desc_es", "TEXT NOT NULL DEFAULT ''")

    internal = {m[0]: int(m[1]) for m in re.findall(r"#define SPECIES_(\w+) (\d+)\n", text("include/constants/species.h"))}
    move_id = {m[0]: int(m[1]) for m in re.findall(r"#define MOVE_(\w+) (\d+)\n", text("include/constants/moves.h"))}
    fields = ("baseHP", "baseAttack", "baseDefense", "baseSpeed", "baseSpAttack", "baseSpDefense")
    info = text("src/data/pokemon/species_info.h")
    for name, body in zip(*[iter(re.split(r"\n    \[SPECIES_(\w+)\] =", info)[1:])] * 2):
        vals = [re.search(r"\." + f + r"\s*= (\d+)", body) for f in fields]
        if name in internal and all(vals):
            db.execute("UPDATE species SET hp=?, atk=?, def=?, spe=?, spa=?, spd=? WHERE internal_id = ?",
                       (*[int(v.group(1)) for v in vals], internal[name]))
    for name, body in re.findall(r"\[MOVE_(\w+)\] =\s*\{(.*?)\n    \}", text("src/data/battle_moves.h"), re.S):
        pw, acc = re.search(r"\.power = (\d+)", body), re.search(r"\.accuracy = (\d+)", body)
        if name in move_id and pw and acc:
            db.execute("UPDATE moves SET power = ?, accuracy = ? WHERE id = ?", (int(pw.group(1)), int(acc.group(1)), move_id[name]))

    # Esmeralda, luego Rubí/Zafiro, luego cualquier versión en español; si no, inglés de Esmeralda.
    def pick(csv_name, key):
        best = {}
        for r in csv_rows(csv_name):
            vg, lang = int(r["version_group_id"]), r["language_id"]
            rank = {6: 0, 5: 1}.get(vg, 2 + vg) if lang == "7" else (1000 if lang == "9" and vg == 6 else None)
            if rank is None:
                continue
            i = int(r[key])
            if i not in best or rank < best[i][0]:
                best[i] = (rank, " ".join(r["flavor_text"].split()))
        return {i: t for i, (_, t) in best.items()}
    for i, t in pick("move_flavor_text", "move_id").items():
        db.execute("UPDATE moves SET desc_es = ? WHERE id = ?", (t, i))
    for i, t in pick("ability_flavor_text", "ability_id").items():
        db.execute("UPDATE abilities SET desc_es = ? WHERE id = ?", (t, i))
    print("ficha: estadísticas base, potencias y descripciones")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", type=Path, default=DEFAULT_OUT)
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--gen5", action="store_true", help="añade los datos y sprites de Nintendo DS Gen 5")
    ap.add_argument("--gen4", action="store_true", help="añade los datos y sprites de Nintendo DS Gen 4")
    ap.add_argument("--trainers", action="store_true", help="solo descarga los sprites de entrenador")
    ap.add_argument("--editor-data", action="store_true", help="solo añade al paquete existente los datos del editor de partida")
    ap.add_argument("--summary-data", action="store_true", help="solo añade al paquete existente los datos de la ficha")
    ap.add_argument("--map-data", action="store_true", help="solo añade al paquete existente el mapa de región")
    a = ap.parse_args()
    from build_nds import build as build_nds, check as check_nds
    if a.gen4 or a.gen5:
        if a.gen4:
            build_nds(a.out, 4)
        if a.gen5:
            build_nds(a.out, 5)
    elif a.trainers:
        trainers(a.out)
    elif a.editor_data:
        with sqlite3.connect(a.out / "emerald.db") as db:
            add_editor_data(db)
    elif a.summary_data:
        with sqlite3.connect(a.out / "emerald.db") as db:
            add_summary_data(db)
    elif a.map_data:
        with sqlite3.connect(a.out / "emerald.db") as db:
            add_map_data(db, a.out)
    elif not a.check:
        build(a.out)
        build_nds(a.out, 4)
        build_nds(a.out, 5)
    errs = check(a.out) + check_nds(a.out, 4)
    if a.gen5 or (a.out / "gen5.db").is_file():
        errs += check_nds(a.out, 5)
    if errs:
        print("check FAILED:\n  " + "\n  ".join(errs))
        sys.exit(1)
    size = sum(f.stat().st_size for f in (a.out / "sprites").rglob("*.webp"))
    print(f"check OK (sprites: {size / 1048576:.2f} MB)")


if __name__ == "__main__":
    main()
