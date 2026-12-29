#!/usr/bin/env bash
# next-version.sh v1.2.3 patch|minor|major  ->  1.2.4 | 1.3.0 | 2.0.0      (no previous version -> 1.0.0)
set -euo pipefail
[ -n "$1" ] || { echo 1.0.0; exit; }
[[ "$1" =~ ^v([0-9]+)\.([0-9]+)\.([0-9]+)$ ]] || { echo "not a version: $1" >&2; exit 1; }
major=${BASH_REMATCH[1]} minor=${BASH_REMATCH[2]} patch=${BASH_REMATCH[3]}
case "$2" in
  patch) echo "$major.$minor.$((patch + 1))" ;;
  minor) echo "$major.$((minor + 1)).0" ;;
  major) echo "$((major + 1)).0.0" ;;
  *) echo "unknown kind: $2" >&2; exit 1 ;;
esac
