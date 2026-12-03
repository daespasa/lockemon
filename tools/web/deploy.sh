#!/usr/bin/env bash
set -euo pipefail

if [[ $# != 2 || ! $2 =~ ^[a-zA-Z0-9._@-]+$ || $2 == -* ]]; then
  echo "Uso: $0 {--dry-run|--apply} usuario@servidor" >&2
  exit 2
fi
case $1 in
  --dry-run) flags=(--dry-run --itemize-changes) ;;
  --apply) flags=(--delay-updates) ;;
  *) echo "Usa --dry-run o --apply." >&2; exit 2 ;;
esac

root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)
web="$root/web/dist"
release="$root/deploy/release"
remote="$2:/opt/apps/lockemon"

test -f "$web/index.html"
test -f "$web/sitemap.xml"
python3 - "$release" <<'PY'
import hashlib
import json
from pathlib import Path
import sys

release = Path(sys.argv[1])
apk = release / "lockemon.apk"
manifest = json.loads((release / "latest.json").read_text())
with apk.open("rb") as stream:
    digest = hashlib.file_digest(stream, "sha256").hexdigest()
if apk.stat().st_size != manifest["size"] or digest.lower() != manifest["sha256"].lower():
    sys.exit("lockemon.apk no coincide con latest.json.")
PY

rsync -a "${flags[@]}" -- "$web/" "$remote/web/"
rsync -a "${flags[@]}" -- "$release/lockemon.apk" "$release/latest.json" "$remote/release/"
