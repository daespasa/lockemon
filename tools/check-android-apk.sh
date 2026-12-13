#!/usr/bin/env bash
# Validate the universal Android package before release.
set -euo pipefail

if [[ $# -lt 1 || $# -gt 2 || (${2:-} != "" && ${2:-} != --unsigned) ]]; then
    echo "Usage: $0 APK [--unsigned]" >&2
    exit 2
fi
apk=$1
[[ -f $apk ]] || { echo "APK not found: $apk" >&2; exit 1; }

root=$(cd "$(dirname "$0")/.." && pwd)
preview=${LOCKEMON_PREVIEW:-public}
python3 - "$apk" "$root" "$preview" <<'PY_CHECK'
from collections import Counter
from pathlib import Path
import hashlib
import sys
import zipfile

with zipfile.ZipFile(sys.argv[1]) as apk:
    paths = Counter(apk.namelist())
    resources = Path(sys.argv[2]) / "core-nds/src/main/resources"
    assets = [f"assets/gamedata/{name}" for name in ("emerald.db", "gen4.db", "gen5.db", "gb-retail.txt", "gen3-retail.txt", "nds-retail.txt", "encounters.tsv")]
    data = [str(file.relative_to(resources)) for file in resources.rglob("*") if file.is_file()]
    libraries = [f"lib/{abi}/lib{core}_libretro_android.so"
                 for abi in ("arm64-v8a", "x86_64") for core in ("mgba", "melondsds")]
    citra = "lib/arm64-v8a/libcitra_libretro_android.so"
    preview = sys.argv[3]
    if preview not in ("public", "3ds", "switch"):
        sys.exit("Unknown LOCKEMON_PREVIEW")
    if preview != "public":
        libraries.append(citra)
        if paths[citra] != 1 or hashlib.sha256(apk.read(citra)).hexdigest() != "2ecbe27547014b8372577054adbb888a9aac07c7dbbb5e836678be2d7f55032b":
            sys.exit("Missing or unexpected ARM64 Citra binary")
    if preview == "switch":
        libraries.extend(f"lib/arm64-v8a/liblockemon_{name}.so" for name in ("nro", "graphics"))
    for entry in apk.namelist():
        if entry.endswith(".so") and any(name in entry.lower() for name in ("citra", "unicorn", "lockemon_nro", "lockemon_graphics")) and entry not in libraries:
            sys.exit(f"Unexpected preview library: {entry}")
    zx = [f"com/dabomstew/pkrandom/config/gen{gen}_offsets.ini" for gen in range(1, 6)]
    for path in assets + data + libraries + zx:
        if paths[path] != 1:
            sys.exit(f"Expected exactly one {path}")
    for path in libraries:
        if apk.getinfo(path).compress_type != zipfile.ZIP_STORED:
            sys.exit(f"Compressed native library: {path}")
PY_CHECK

work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
declare -A machines=([arm64-v8a]=AArch64 [x86_64]="X86-64")

for abi in arm64-v8a x86_64; do
    cores=(mgba melondsds)
    if [[ $abi == arm64-v8a && $preview != public ]]; then cores+=(citra); fi
    for core in "${cores[@]}"; do
        entry="lib/$abi/lib${core}_libretro_android.so"
        unzip -p "$apk" "$entry" > "$work/core.so"
        LC_ALL=C readelf -h "$work/core.so" | awk -v machine="${machines[$abi]}" '
            /Class:/ { is64 = ($2 == "ELF64") }
            /Machine:/ { arch = index($0, machine) }
            END { exit !(is64 && arch) }
        ' || { echo "Wrong ELF architecture: $entry" >&2; exit 1; }
        segments=$(LC_ALL=C readelf -lW "$work/core.so" | awk '$1 == "LOAD" { print $NF }')
        [[ -n $segments ]] || { echo "No loadable ELF segments: $entry" >&2; exit 1; }
        while IFS= read -r alignment; do
            if ! [[ $alignment =~ ^0x[[:xdigit:]]+$ ]] ||
                ! (( alignment >= 0x4000 && (alignment & (alignment - 1)) == 0 )); then
                echo "Wrong ELF segment alignment: $entry" >&2
                exit 1
            fi
        done <<< "$segments"
        printf '%s  %s\n' "$(sha256sum "$work/core.so" | cut -d' ' -f1)" "$entry"
    done
done

sdk=${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK}
tools=${ANDROID_BUILD_TOOLS:-$(find "$sdk/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -1)}
"$tools/zipalign" -c -P 16 4 "$apk"
if [[ ${2:-} != --unsigned ]]; then
    signature=$("$tools/apksigner" verify --verbose --print-certs "$apk")
    grep -Eq '^Verified using v[23](\.1)? scheme .*: true$' <<< "$signature" ||
        { echo "Missing APK signature scheme v2 or v3" >&2; exit 1; }
    if [[ -n ${LOCKEMON_EXPECTED_CERT_SHA256:-} ]]; then
        grep -Fiqx "Signer #1 certificate SHA-256 digest: $LOCKEMON_EXPECTED_CERT_SHA256" <<< "$signature" ||
            { echo "Unexpected APK signing certificate" >&2; exit 1; }
    fi
fi
printf 'APK size: %s bytes\n' "$(wc -c < "$apk")"
