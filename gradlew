#!/usr/bin/env sh
set -eu
VER=9.5.0
ROOT="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
DIST="$ROOT/.gradle-bin/gradle-$VER"
ZIP="$ROOT/.gradle-bin/gradle-$VER-bin.zip"
if [ ! -x "$DIST/bin/gradle" ]; then
  mkdir -p "$ROOT/.gradle-bin"
  if [ ! -f "$ZIP" ]; then
    echo "Downloading Gradle $VER..."
    if command -v curl >/dev/null 2>&1; then curl -L "https://services.gradle.org/distributions/gradle-$VER-bin.zip" -o "$ZIP";
    elif command -v wget >/dev/null 2>&1; then wget "https://services.gradle.org/distributions/gradle-$VER-bin.zip" -O "$ZIP";
    else echo "Install Gradle $VER or curl/wget."; exit 1; fi
  fi
  (cd "$ROOT/.gradle-bin" && unzip -q -o "gradle-$VER-bin.zip")
fi
exec "$DIST/bin/gradle" "$@"
