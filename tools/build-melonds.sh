#!/usr/bin/env bash
# Builds the corresponding source of the Android melonDS DS cores.
set -euo pipefail

output=$(realpath -m "${1:?Usage: build-melonds.sh OUTPUT_DIRECTORY}")
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
source_revision=f394adbacb5722ee97c1b37c8064da9a25818310 # v1.4.0
melonds_revision=16f127dbb587a73371827ce79689c5d237c4b59b

git clone --quiet --depth 1 --branch v1.4.0 https://github.com/JesseTG/melonds-ds "$work/source"
test "$(git -C "$work/source" rev-parse HEAD)" = "$source_revision"

: "${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME to the Android NDK r28c directory}"
ndk=$(realpath "$ANDROID_NDK_HOME")
grep -q '^Pkg.Revision = 28.2.13676358$' "$ndk/source.properties"
if ! cmake --version | head -1 | grep -q '^cmake version 4\.2\.0$'; then
    echo "Use CMake 4.2.0 and Ninja 1.13.0 to reproduce the pinned binaries." >&2
    exit 1
fi
test "$(ninja --version)" = "1.13.0.git.kitware.jobserver-pipe-1"

export LC_ALL=C TZ=UTC SOURCE_DATE_EPOCH
SOURCE_DATE_EPOCH=$(git -C "$work/source" show -s --format=%ct HEAD)
flags="-ffile-prefix-map=$work=/lockemon-core -ffile-prefix-map=$ndk=/android-ndk"
for abi in arm64-v8a x86_64; do
    cmake -S "$work/source" -B "$work/build-$abi" -G Ninja \
        -DCMAKE_BUILD_TYPE=Release -DANDROID_ABI="$abi" -DANDROID_PLATFORM=android-24 \
        -DANDROID_STL=c++_static -DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON -DENABLE_OPENGL=OFF \
        "-DCMAKE_TOOLCHAIN_FILE=$ndk/build/cmake/android.toolchain.cmake" \
        "-DMELONDS_REPOSITORY_TAG=$melonds_revision" "-DCMAKE_C_FLAGS=$flags" "-DCMAKE_CXX_FLAGS=$flags"
    cmake --build "$work/build-$abi" --parallel "${MELONDS_BUILD_JOBS:-4}"
    binary="$work/build-$abi/src/libretro/melondsds_libretro_android.so"
    "$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip" --strip-unneeded --remove-section=.note.gnu.build-id --remove-section=.comment "$binary"
    install -Dm755 "$binary" "$output/$abi/libmelondsds_libretro_android.so"
done
