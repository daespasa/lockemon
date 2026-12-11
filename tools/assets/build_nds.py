"""Generate Nintendo DS display databases, sprites and push names."""
import csv
import io
import json
import re
import sqlite3
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from build_assets import EN, ES, fetch, save_webp

POKEAPI = "https://raw.githubusercontent.com/PokeAPI/pokeapi/5787c890a4d0650e4c624bf1d17e5e7286b4500c/data/v2/csv/"
SPRITES = "https://raw.githubusercontent.com/PokeAPI/sprites/d7b009d97244ac1454f6ef44ed808ad5b9f8edab/sprites/"
PKHEX = "https://raw.githubusercontent.com/kwsch/PKHeX/a95509648a4e74fc6bb1cc906e7c89f45a491d64/PKHeX.Core/Resources/text/locations/gen4/"
PT = "https://raw.githubusercontent.com/pret/pokeplatinum/518e4067ae03e4ebf92da7682b238d1e5be8cbd5/"
DP = "https://raw.githubusercontent.com/pret/pokediamond/b623abef1b4dfe204ca50aab42447ac00c134290/"
HGSS = "https://raw.githubusercontent.com/pret/pokeheartgold/1bb969ba758933a0bc319bbf4017ea0a2ffda588/"

ROOT = Path(__file__).resolve().parents[2]
NDS = ROOT / "core-nds/src/main/resources/dev/lockemon/nds"
GROWTH = ("MEDIUM_FAST", "ERRATIC", "FLUCTUATING", "MEDIUM_SLOW", "FAST", "SLOW")


def rows(table):
    return list(csv.DictReader(io.StringIO(fetch(POKEAPI + table + ".csv").decode())))


def translations(table, key):
    result = {}
    for entry in rows(table):
        result.setdefault(int(entry[key]), {})[entry["local_language_id"]] = entry["name"]
    return result


def display(names, identifier, fallback):
    en = names.get(identifier, {}).get(EN, fallback)
    return names.get(identifier, {}).get(ES, en), en


def values_by_slot(table, value, slot, generation, species_limit):
    historical = {}
    for row in rows(table + "_past"):
        pokemon = int(row["pokemon_id"])
        past_generation = int(row["generation_id"])
        key = pokemon, int(row[slot])
        if pokemon <= species_limit and past_generation >= generation and (key not in historical or past_generation < historical[key][0]):
            historical[key] = (past_generation, int(row[value]))
    result = {(int(row["pokemon_id"]), int(row[slot])): int(row[value]) for row in rows(table)}
    result.update({key: value for key, (_, value) in historical.items()})
    return result


def add_locations(db):
    labels = {}
    for base in (0, 2000, 3000):
        names = fetch(PKHEX + f"text_hgss_{base:05}_es.txt").decode("utf-8-sig").splitlines()
        for i, label in enumerate(names, base):
            label = label.strip()
            if not label or not any(char.isalpha() for char in label):
                continue
            labels[i] = label
            route = re.fullmatch(r"Ruta (\d+)", label) if i < 253 else None
            db.execute("INSERT INTO met_locations (id,name_es,route) VALUES (?,?,?)",
                       (i, label, int(route[1]) if route else None))

    def defines(src, prefix):
        return {key: int(value) for key, value in re.findall(r"^#define " + prefix + r"(\w+)\s+(\d+)\s", src, re.M)}

    def field_maps(base, header, pattern):
        source = fetch(base + header).decode()
        map_ids = defines(fetch(base + "include/constants/maps.h").decode(), "MAP_")
        sections = defines(fetch(base + "include/constants/map_sections.h").decode(), "MAPSEC_")
        return {map_ids[match["key"]]: sections[match["section"]] for match in re.finditer(pattern, source)
                if match["key"] in map_ids and match["section"] in sections}

    dp_maps = field_maps(DP, "arm9/src/map_header.c", r"MAPSEC_(?P<section>\w+)[^}\n]+},\s*// MAP_(?P<key>\w+)")
    hgss_maps = field_maps(HGSS, "src/data/map_headers.h", r"\[MAP_(?P<key>\w+)\] = \{[^}]+?\.mapsec = MAPSEC_(?P<section>\w+)")
    for family, location_ids in ((0, dp_maps), (2, hgss_maps)):
        db.executemany("INSERT INTO locations (map_group,map_num,name_es) VALUES (?,?,?)",
                       [(family, map_id, labels[section]) for map_id, section in sorted(location_ids.items())
                        if section in labels and section])

    en = fetch(PKHEX + "text_hgss_00000_en.txt").decode("utf-8-sig").splitlines()
    sections = sorted(((re.sub(r"[^A-Z0-9]+", "_", name.upper()).strip("_"), i)
                       for i, name in enumerate(en[:126]) if i and i in labels), key=lambda row: -len(row[0]))
    for i, header in enumerate(fetch(PT + "generated/map_headers.txt").decode().splitlines()):
        location = header.removeprefix("MAP_HEADER_")
        match = next((section for name, section in sections if location == name or location.startswith(name + "_")), None)
        if match is not None:
            db.execute("INSERT INTO locations (map_group,map_num,name_es) VALUES (?,?,?)", (1, i, labels[match]))


def add_unova_locations(db):
    base_url = PKHEX.replace("/gen4/", "/gen5/")
    en = fetch(base_url + "text_bw2_00000_en.txt").decode("utf-8-sig").splitlines()
    # Read zone identifiers from the verified B2W2 header table, never from a cart dump.
    zones = fetch("https://raw.githubusercontent.com/fuddlesworth/pokebw2/0d9be105b563c48dbff260a1e8d2e127f91ae35b/generated/zones.txt").decode().splitlines()
    for base in (0, 30000, 40000, 60000):
        raw = fetch(base_url + f"text_bw2_{base:05}_es.txt")
        for identifier, label in enumerate(raw.decode("utf-8-sig").splitlines(), base):
            label = label.strip()
            if not label or not any(char.isalpha() for char in label):
                continue
            route = re.fullmatch(r"Ruta (\d+)", label) if identifier < 253 else None
            db.execute("INSERT INTO met_locations (id,name_es,route) VALUES (?,?,?)",
                       (identifier, label, int(route[1]) if route else None))
        if base == 0:
            tokens = sorted(((re.sub(r"[^A-Z0-9]+", "_", name.upper()).strip("_"), label.strip())
                             for name, label in zip(en[1:], raw.decode("utf-8-sig").splitlines()[1:])
                             if name and label), key=lambda row: -len(row[0]))
            for map_id, header in enumerate(zones):
                zone = header.removeprefix("ZONE_")
                match = next((label for key, label in tokens
                              if key and (zone == key or zone.startswith(key + "_"))), None)
                if match is not None:
                    db.execute("INSERT INTO locations (map_group,map_num,name_es) VALUES (1,?,?)", (map_id, match))


def limits(generation):
    return (493, 467, 123, 536) if generation == 4 else (649, 559, 164, 638)

def check(out, generation=4):
    errors = []
    database = out / f"gen{generation}.db"
    if not database.is_file():
        return [f"falta {database.name}"]
    species_limit, move_limit, ability_limit, _ = limits(generation)
    with sqlite3.connect(database) as db:
        for table, expected in (("species", species_limit), ("moves", move_limit), ("abilities", ability_limit)):
            count, = db.execute(f"SELECT count(*) FROM {table}").fetchone()
            if count != expected:
                errors.append(f"Gen {generation}: {table} tiene {count}/{expected} filas")
    for folder in ("pokemon", "pokemon-shiny"):
        missing = [i for i in range(387 if generation == 4 else 494, species_limit + 1) if not (out / f"sprites/{folder}/{i}.webp").is_file()]
        if missing:
            errors.append(f"Gen {generation}: faltan sprites {folder}: {missing}")
    return errors


def item_labels():
    url = PKHEX.replace("/locations/gen4/", "/items/")
    return tuple(fetch(url + f"text_Items_{lang}.txt").decode("utf-8-sig").splitlines() for lang in ("es", "en"))


def build(out, generation=4):
    species_limit, move_limit, ability_limit, item_limit = limits(generation)
    personal = "pt" if generation == 4 else "b2w2"
    past_version = 11 if generation == 4 else 15
    reference_db = out / "emerald.db"
    if not reference_db.is_file():
        raise FileNotFoundError("Genera primero emerald.db con build_assets.py")
    types = {int(row["id"]): row["identifier"] for row in rows("types")}
    pokemon_types = values_by_slot("pokemon_types", "type_id", "slot", generation, species_limit)
    pokemon_stats = values_by_slot("pokemon_stats", "base_stat", "stat_id", generation, species_limit)
    abilities = translations("ability_names", "ability_id")
    moves = translations("move_names", "move_id")
    species_names = translations("pokemon_species_names", "pokemon_species_id")
    items = translations("item_names", "item_id")
    item_slugs = {int(row["id"]): row["identifier"] for row in rows("items")}
    indices = {int(row["game_index"]): int(row["item_id"]) for row in rows("item_game_indices") if int(row["generation_id"]) == generation}
    item_fallbacks = (NDS / "items.txt").read_text().splitlines()
    gen5_labels = item_labels() if generation == 5 else None
    past_moves = sorted(rows("move_changelog"), key=lambda row: -int(row["changed_in_version_group_id"]))
    move_rows = {int(row["id"]): row for row in rows("moves") if 0 < int(row["id"]) <= move_limit}
    for change in past_moves:
        move = move_rows.get(int(change["move_id"]))
        if move is not None and int(change["changed_in_version_group_id"]) >= past_version:
            for field in ("type_id", "power", "accuracy"):
                if change[field]:
                    move[field] = change[field]

    sprite_jobs = {}
    nds_items = {}
    database = out / f"gen{generation}.db"
    database.unlink(missing_ok=True)
    with sqlite3.connect(reference_db.resolve().as_uri() + "?mode=ro", uri=True) as reference, sqlite3.connect(database) as db:
        for (sql,) in reference.execute("SELECT sql FROM sqlite_master WHERE type = 'table' AND sql IS NOT NULL"):
            db.execute(sql)
        for i, line in enumerate((NDS / f"{personal}.tsv").read_text().splitlines()):
            if i == 0:
                continue
            fields, _, learnset = line.partition("\t")
            _, cycles, _, growth, a1, a2 = map(int, fields.split(","))
            t1 = types[pokemon_types[i, 1]]
            t2 = types.get(pokemon_types.get((i, 2), 0))
            t2 = None if t2 == "fairy" or t2 == t1 else t2
            db.execute("INSERT INTO species VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                       (i, i, *display(species_names, i, ""), t1, t2, GROWTH[growth], a1, a2, cycles,
                        *(pokemon_stats[i, stat] for stat in (1, 2, 3, 6, 4, 5))))
            db.executemany("INSERT INTO learnsets VALUES (?,?,?)",
                           [(i, *map(int, entry.split(":"))) for entry in learnset.split(",") if entry])
            if i >= (387 if generation == 4 else 494):
                version = "generation-iv/platinum" if generation == 4 else "generation-v/black-white"
                for shiny, target in (("", "pokemon"), ("shiny/", "pokemon-shiny")):
                    sprite_jobs[out / f"sprites/{target}/{i}.webp"] = f"pokemon/versions/{version}/{shiny}{i}.png"
        pp = (NDS / ("pp.txt" if generation == 4 else "gen5-pp.txt")).read_text().strip().split(",")
        db.executemany("INSERT INTO moves (id,name_es,name_en,type,pp,power,accuracy) VALUES (?,?,?,?,?,?,?)", (
            (i, *display(moves, i, move["identifier"]), types[int(move["type_id"])], int(pp[i]),
             int(move["power"] or 0), int(move["accuracy"] or 0)) for i, move in sorted(move_rows.items())
        ))
        db.executemany("INSERT INTO abilities (id,name_es,name_en) VALUES (?,?,?)", (
            (i, *display(abilities, i, f"Ability {i}")) for i in range(1, ability_limit + 1)
        ))
        for i in range(1, item_limit + 1):
            mapped = indices.get(i)
            fallback = gen5_labels[1][i] if gen5_labels else item_fallbacks[i]
            if not mapped and (not fallback or re.fullmatch(r"\?+|\(.*\)|None|Unused", fallback, re.I)):
                continue
            if gen5_labels and not mapped:
                es, en = gen5_labels[0][i], fallback
            else:
                es, en = display(items, mapped, fallback)
            slug = item_slugs.get(mapped)
            if slug:
                sprite_jobs[out / f"sprites/items/{slug}.webp"] = f"items/{slug}.png"
            nds_items[i] = es
            db.execute("INSERT INTO items (gen3_id,name_es,name_en,sprite,pocket) VALUES (?,?,?,?,?)",
                       (i, es, en, slug, "items"))
        if generation == 4:
            add_locations(db)
        else:
            add_unova_locations(db)

        def sprite(job):
            path, asset = job
            if path.exists():
                return None
            data = fetch(SPRITES + asset)
            if data:
                save_webp(data, path)
                return None
            return path

        with ThreadPoolExecutor(max_workers=8) as pool:
            missing = {path.stem for path in pool.map(sprite, sprite_jobs.items()) if path is not None}
        db.executemany("UPDATE items SET sprite = NULL WHERE sprite = ?", [(slug,) for slug in sorted(missing)])
    names = {
        "species": {i: display(species_names, i, "")[0] for i in range(1, species_limit + 1)},
        "items": nds_items,
    }
    target = ROOT / f"server/pb_hooks/lib/push_names_gen{generation}.js"
    target.write_text(f"// Generado por tools/assets/build_assets.py --gen{generation}.\nmodule.exports = "
                      + json.dumps(names, ensure_ascii=False, indent=2) + ";\n")
