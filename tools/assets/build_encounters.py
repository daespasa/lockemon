"""Extract the version-specific encounter index for the in-game guide."""
from collections import defaultdict
from concurrent.futures import ThreadPoolExecutor
import json
from pathlib import Path
import re
import unicodedata

from build_nds import PT, fetch, rows

OUT = Path(__file__).resolve().parents[2] / "app/src/main/assets/gamedata/encounters.tsv"
VERSIONS = {
    "ruby", "sapphire", "emerald", "firered", "leafgreen", "diamond", "pearl", "platinum",
    "heartgold", "soulsilver", "black", "white", "black-2", "white-2",
}

def place_key(value):
    ascii_value = unicodedata.normalize("NFKD", value).encode("ascii", "ignore").decode()
    return " ".join(re.sub(r"[^a-z0-9]+", " ", ascii_value.lower()).split())

B2W2 = "https://raw.githubusercontent.com/fuddlesworth/pokebw2/0d9be105b563c48dbff260a1e8d2e127f91ae35b/"

def add(groups, key, species, low, high):
    if not species or not (1 <= low <= high <= 100):
        return
    previous = groups[key].get(species, (low, high))
    groups[key][species] = min(low, previous[0]), max(high, previous[1])

def add_sequel_routes(groups, ids):
    routes = [(number, f"route_{number}") for number in range(1, 24) if number != 10]
    fields = {"grass": "walk", "dark_grass": "dark-grass", "shaking_grass": "shaking-grass", "surf": "surf",
              "rippling_surf": "rippling-surf", "fishing": "good-rod", "rippling_fishing": "rippling-fishing"}
    urls = [B2W2 + f"res/field/encounters/{route}.json" for _, route in routes]
    with ThreadPoolExecutor(max_workers=8) as pool:
        for (number, _), raw in zip(routes, pool.map(fetch, urls)):
            if not raw:
                continue
            for season in json.loads(raw).values():
                if not isinstance(season, dict):
                    continue
                for field, method in fields.items():
                    slots = season.get(field, [])
                    for game, version in (("black2", "black-2"), ("white2", "white-2")):
                        for species, low, high, *_ in slots.get(game, []) if isinstance(slots, dict) else slots:
                            add(groups, (version, f"ruta {number}", method), ids[species], low, high)

def add_platinum_routes(groups, ids):
    routes = [(number, f"route_{number}{suffix}") for number in range(201, 231)
              for suffix in {205: ("_north", "_south"), 210: ("_north", "_south"),
                             211: ("_east", "_west"), 212: ("_north", "_south")}.get(number, ("",))]
    methods = {"land": "walk", "surf": "surf", "old_rod": "old-rod", "good_rod": "good-rod", "super_rod": "super-rod"}
    urls = [PT + f"res/field/maps/{route}/encounters.json" for _, route in routes]
    with ThreadPoolExecutor(max_workers=8) as pool:
        for (number, _), raw in zip(routes, pool.map(fetch, urls)):
            if not raw:
                continue
            data = json.loads(raw)
            for field, method in methods.items():
                if not data[field + "_rate"]:
                    continue
                for slot in data[field + "_encounters"]:
                    add(groups, ("platinum", f"ruta {number}", method), ids[slot["species"]],
                        slot.get("level_min", slot.get("level", 0)), slot.get("level_max", slot.get("level", 0)))


def build():
    versions = {row["id"]: row["identifier"] for row in rows("versions") if row["identifier"] in VERSIONS}
    areas = {row["id"]: row["location_id"] for row in rows("location_areas")}
    names = {row["location_id"]: place_key(row["name"]) for row in rows("location_names") if row["local_language_id"] == "7"}
    methods = {row["id"]: row["identifier"] for row in rows("encounter_methods")}
    slots = {row["id"]: methods[row["encounter_method_id"]] for row in rows("encounter_slots")}
    pokemon_rows = rows("pokemon")
    pokemon = {row["id"]: int(row["species_id"]) for row in pokemon_rows}
    ids = {"SPECIES_" + row["identifier"].upper().replace("-", "_"): int(row["species_id"])
           for row in pokemon_rows}
    ids.update({"SPECIES_" + row["identifier"].upper().replace("-", "_"): int(row["id"])
                for row in rows("pokemon_species")})
    ids.update(SPECIES_NIDORAN_F=29, SPECIES_NIDORAN_M=32, SPECIES_FARFETCHD=83)
    groups = defaultdict(dict)
    for row in rows("encounters"):
        version = versions.get(row["version_id"])
        place = names.get(areas[row["location_area_id"]])
        if not version or not place:
            continue
        method = slots[row["encounter_slot_id"]]
        species = pokemon[row["pokemon_id"]]
        low, high = int(row["min_level"]), int(row["max_level"])
        add(groups, (version, place, method), species, low, high)
    add_platinum_routes(groups, ids)
    add_sequel_routes(groups, ids)
    with OUT.open("w") as file:
        file.write("# PokeAPI encounter data, selected editions. Areas are grouped by their in-game location.\n")
        for (version, place, method), entries in sorted(groups.items()):
            monsters = ",".join(f"{species}:{low}-{high}" for species, (low, high) in sorted(entries.items()))
            file.write(f"{version}\t{place}\t{method}\t{monsters}\n")
    indexed = sorted({version for version, _, _ in groups})
    print(f"{len(groups)} encounter groups for {', '.join(indexed)}")

if __name__ == "__main__":
    build()
