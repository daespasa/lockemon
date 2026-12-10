#!/usr/bin/env bash
# Downloads the mGBA libretro core into app/src/main/jniLibs/ and verifies it before installing.
#
# Source: https://buildbot.libretro.com/nightly/android/latest/<abi>/mgba_libretro_android.so.zip
# The URL is a rolling "latest" nightly, so integrity is enforced by the pinned SHA-256 of the
# extracted .so (pins taken 2026-12-10). When upstream publishes a new build the check fails
# on purpose. To update the pins: download each zip, unzip the .so, inspect it, run
# `sha256sum` on it, replace the hashes below and the date above, and re-run this script.
set -euo pipefail

declare -A SHA256=(
    [arm64-v8a]=a1ff030b245016dea59a8cb56d56d7810491af07bc11a1b20ac4dce2908194be
    [x86_64]=712643e18990e6e9d8e4d61b2444f89567a4a2aeb1f4faed7cfb6cc77ca8a8b2
)
declare -A MACHINE=([arm64-v8a]=AArch64 [x86_64]="X86-64")

root=$(cd "$(dirname "$0")/.." && pwd)
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
for abi in "${!SHA256[@]}"; do
    so="$tmp/$abi/libmgba_libretro_android.so"
    mkdir -p "$tmp/$abi"
    curl -fsSL --retry 3 "https://buildbot.libretro.com/nightly/android/latest/$abi/mgba_libretro_android.so.zip" -o "$tmp/$abi.zip"
    unzip -p "$tmp/$abi.zip" mgba_libretro_android.so > "$so"
    echo "${SHA256[$abi]}  $so" | sha256sum -c --quiet - \
        || { echo "ERROR: SHA-256 mismatch for $abi (upstream changed? see header to update pins)" >&2; exit 1; }
    LC_ALL=C readelf -h "$so" | grep -E '^ +Machine:' | grep -q "${MACHINE[$abi]}" \
        || { echo "ERROR: $abi core is not ${MACHINE[$abi]}" >&2; exit 1; }
done
for abi in "${!SHA256[@]}"; do
    install -Dm755 "$tmp/$abi/libmgba_libretro_android.so" "$root/app/src/main/jniLibs/$abi/libmgba_libretro_android.so"
done
echo "mGBA core verified and installed"
