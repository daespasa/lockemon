#!/usr/bin/env bash
# Downloads the mGBA libretro core into app/src/main/jniLibs/ and verifies it before installing.
#
# Source: https://buildbot.libretro.com/nightly/android/latest/<abi>/mgba_libretro_android.so.zip
# The URL is a rolling "latest" nightly, so integrity is enforced by the pinned SHA-256 of the
# extracted .so (pins taken 2026-12-10). When upstream publishes a new build the check fails
# on purpose. To update the pins: download each zip, unzip the .so, inspect it, run
# `sha256sum` on it, replace the hashes below and the date above, and re-run this script.
set -euo pipefail
case ${LOCKEMON_PREVIEW:-public} in
    public|3ds|switch) ;;
    *) echo "Unknown LOCKEMON_PREVIEW. Use public, 3ds or switch." >&2; exit 2 ;;
esac

declare -A SHA256=(
    [arm64-v8a]=a1ff030b245016dea59a8cb56d56d7810491af07bc11a1b20ac4dce2908194be
    [x86_64]=712643e18990e6e9d8e4d61b2444f89567a4a2aeb1f4faed7cfb6cc77ca8a8b2
)
declare -A MACHINE=([arm64-v8a]=AArch64 [x86_64]="X86-64")

root=$(cd "$(dirname "$0")/.." && pwd)
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
declare -A MELONDS_SHA256=(
    [arm64-v8a]=4e82f995313476360cc5b8c94f53e5f3907e512cf6ac390b3a250db7cdc1efb1
    [x86_64]=80bbc69730b287c09902cd7943f66220579110c0d1e7e50a855c8a3e7c6c2da9
)

verify() {
    local abi=$1 so=$2 hash=$3
    [[ -f $so ]] || return 1
    echo "$hash  $so" | sha256sum -c --quiet - || return 1
    LC_ALL=C readelf -h "$so" | awk -v machine="${MACHINE[$abi]}" '
        /Class:/ { is64 = ($2 == "ELF64") }
        /Machine:/ { arch = index($0, machine) }
        END { exit !(is64 && arch) }
    ' || return 1
    LC_ALL=C readelf -lW "$so" | awk '
        $1 == "LOAD" { count++; if ($NF != "0x4000") bad = 1 }
        END { exit !(count && !bad) }
    '
}

destination="$root/app/src/main/jniLibs"
nds="${MELONDS_CORE_DIR:-$destination}"
for abi in arm64-v8a x86_64; do
    if ! verify "$abi" "$nds/$abi/libmelondsds_libretro_android.so" "${MELONDS_SHA256[$abi]}"; then
        if [[ -n ${MELONDS_CORE_DIR:-} ]]; then
            echo "Invalid melonDS DS binary for $abi" >&2
            exit 1
        fi
        nds="$tmp/melonds"
        bash "$root/tools/build-melonds.sh" "$nds"
        break
    fi
done

for abi in arm64-v8a x86_64; do
    mgba="$destination/$abi/libmgba_libretro_android.so"
    if ! verify "$abi" "$mgba" "${SHA256[$abi]}"; then
        mgba="$tmp/$abi.so"
        curl -fsSL --retry 3 "https://buildbot.libretro.com/nightly/android/latest/$abi/mgba_libretro_android.so.zip" -o "$tmp/$abi.zip"
        unzip -p "$tmp/$abi.zip" mgba_libretro_android.so > "$mgba"
    fi
    verify "$abi" "$mgba" "${SHA256[$abi]}" || { echo "Invalid mGBA binary for $abi" >&2; exit 1; }
    verify "$abi" "$nds/$abi/libmelondsds_libretro_android.so" "${MELONDS_SHA256[$abi]}" ||
        { echo "Invalid melonDS DS binary for $abi" >&2; exit 1; }
    install -Dm755 "$mgba" "$tmp/verified/$abi/libmgba_libretro_android.so"
    install -Dm755 "$nds/$abi/libmelondsds_libretro_android.so" "$tmp/verified/$abi/libmelondsds_libretro_android.so"
done
for abi in arm64-v8a x86_64; do
    for core in mgba melondsds; do
        so="lib${core}_libretro_android.so"
        install -Dm755 "$tmp/verified/$abi/$so" "$destination/$abi/$so"
    done
done
echo "mGBA and melonDS DS cores verified and installed"

[[ ${LOCKEMON_PREVIEW:-public} != public ]] || exit 0

# libretro/citra a0483e9abe8134ae6b290cdca7d49cb77689f05b, GLES 3.2.
# The x86_64 nightly has 4 KiB LOAD alignment. Never ship it.
citra="$destination/arm64-v8a/libcitra_libretro_android.so"
pin=2ecbe27547014b8372577054adbb888a9aac07c7dbbb5e836678be2d7f55032b
if ! verify arm64-v8a "$citra" "$pin"; then
    curl -fsSL --retry 3 https://buildbot.libretro.com/nightly/android/latest/arm64-v8a/citra_libretro_android.so.zip -o "$tmp/citra.zip"
    unzip -p "$tmp/citra.zip" citra_libretro_android.so > "$tmp/citra.so"
    verify arm64-v8a "$tmp/citra.so" "$pin" || { echo "Invalid Citra binary" >&2; exit 1; }
    install -Dm755 "$tmp/citra.so" "$citra"
fi
echo "Citra verified for ARM64"
