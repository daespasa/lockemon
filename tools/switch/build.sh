#!/usr/bin/env bash
# Linux x86_64, Android NDK r28c, CMake 3.31.6, Ninja 1.11.1.
set -euo pipefail
cd "$(dirname "$0")/../.."
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
curl -fsSL https://codeload.github.com/unicorn-engine/unicorn/tar.gz/refs/tags/2.1.4 -o "$work/uc.tar.gz"
echo "ea8863f095a0136388694e5a6063afd9bb7650e30243dd6251af59c5ce5601f4  $work/uc.tar.gz" | sha256sum -c -
tar -xzf "$work/uc.tar.gz" -C "$work"
if [[ ${1:-} == --test ]]; then
    cmake -S "$work/unicorn-2.1.4" -B "$work/host" -G Ninja -DUNICORN_ARCH=aarch64 \
        -DUNICORN_BUILD_TESTS=OFF -DBUILD_SHARED_LIBS=OFF -DCMAKE_BUILD_TYPE=Release
    cmake --build "$work/host" -j3
    cc -I"${JAVA_HOME:?Set JAVA_HOME}/include" -I"$JAVA_HOME/include/linux" \
        -I"$work/unicorn-2.1.4/include" tools/switch/test.c "$work/host/libunicorn.a" \
        -lm -pthread -o "$work/test-nro"
    "$work/test-nro"
    exit
fi
ndk=${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME to NDK r28c}
grep -q 'Pkg.Revision = 28.2.13676358' "$ndk/source.properties"
cmake -S "$work/unicorn-2.1.4" -B "$work/build" -G Ninja \
    -DCMAKE_TOOLCHAIN_FILE="$ndk/build/cmake/android.toolchain.cmake" \
    -DCMAKE_C_FLAGS="-ffile-prefix-map=$work=." \
    -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DUNICORN_ARCH=aarch64 \
    -DUNICORN_BUILD_TESTS=OFF -DBUILD_SHARED_LIBS=OFF -DCMAKE_BUILD_TYPE=Release
cmake --build "$work/build" -j3
out=app/build/switchLibs/arm64-v8a
mkdir -p "$out"
"$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android26-clang" \
    -O2 -shared -fPIC -fvisibility=hidden -I"$work/unicorn-2.1.4/include" tools/switch/nro.c \
    "$work/build/libunicorn.a" -lm -Wl,--exclude-libs,ALL,-z,defs,-z,max-page-size=16384 -s -o "$out/liblockemon_nro.so"
"$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android26-clang" \
    -O2 -shared -fPIC -fvisibility=hidden tools/switch/vulkan.c -lvulkan \
    -Wl,-z,defs,-z,max-page-size=16384 -s -o "$out/liblockemon_graphics.so"
