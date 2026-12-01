#!/usr/bin/env bash
set -euo pipefail

root=$(cd "$(dirname "$0")/.." && pwd)
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
for abi in arm64-v8a x86_64; do
    mkdir -p "$tmp/$abi"
    curl -fsSL --retry 3 "https://buildbot.libretro.com/nightly/android/latest/$abi/mgba_libretro_android.so.zip" -o "$tmp/$abi.zip"
    unzip -p "$tmp/$abi.zip" mgba_libretro_android.so > "$tmp/$abi/libmgba_libretro_android.so"
    test -s "$tmp/$abi/libmgba_libretro_android.so"
done
for abi in arm64-v8a x86_64; do
    install -Dm755 "$tmp/$abi/libmgba_libretro_android.so" "$root/app/src/main/jniLibs/$abi/libmgba_libretro_android.so"
done
