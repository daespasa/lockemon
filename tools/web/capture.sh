#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 2 || ! $2 =~ ^[a-z0-9-]+$ || ! $1 =~ ^(poster|video)$ ]]; then
  echo "Uso: $0 {poster|video} nombre" >&2
  exit 2
fi

adb_bin=${ADB:-adb}
root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)
scratch=$(mktemp -d)
device_file="/data/local/tmp/lockemon-preview-$$.mp4"
cleanup() {
  rm -rf -- "$scratch"
  if [[ $1 == video ]]; then "$adb_bin" shell rm -f "$device_file" >/dev/null 2>&1 || true; fi
}
trap 'cleanup "$1"' EXIT
destination="$root/web/public/media/$2"
top=${LOCKEMON_CAPTURE_TOP:-0}
filter="crop=iw:ih-${top}:0:${top},scale=-2:720"

if [[ $1 == poster ]]; then
  "$adb_bin" exec-out screencap -p > "$scratch/source.png"
  ffmpeg -v error -i "$scratch/source.png" -vf "$filter" -quality 86 "$scratch/poster.webp"
  mv -- "$scratch/poster.webp" "$destination.webp"
else
  "$adb_bin" shell screenrecord --time-limit 10 "$device_file"
  "$adb_bin" pull "$device_file" "$scratch/source.mp4" >/dev/null
  ffmpeg -v error -i "$scratch/source.mp4" -t 10 -vf "$filter" -an -c:v libx264 -pix_fmt yuv420p -crf 21 -movflags +faststart "$scratch/video.mp4"
  ffmpeg -v error -i "$scratch/source.mp4" -t 10 -vf "$filter" -an -c:v libvpx-vp9 -b:v 0 -crf 32 "$scratch/video.webm"
  mv -- "$scratch/video.mp4" "$destination.mp4"
  mv -- "$scratch/video.webm" "$destination.webm"
fi
