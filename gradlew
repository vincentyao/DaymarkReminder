#!/usr/bin/env sh
# Small bootstrap wrapper for environments where the Gradle wrapper JAR is not preinstalled.
set -eu
GRADLE_VERSION="8.13"
GRADLE_USER_HOME="${GRADLE_USER_HOME:-$HOME/.gradle}"
DIST_ROOT="$GRADLE_USER_HOME/daymark-wrapper"
GRADLE_BIN="$DIST_ROOT/gradle-$GRADLE_VERSION/bin/gradle"

if [ ! -x "$GRADLE_BIN" ]; then
  mkdir -p "$DIST_ROOT"
  ZIP="$DIST_ROOT/gradle-$GRADLE_VERSION-bin.zip"
  echo "Gradle $GRADLE_VERSION is not cached. Downloading the official distribution..." >&2
  if command -v curl >/dev/null 2>&1; then
    curl -fL --connect-timeout 8 --max-time 180 "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" -o "$ZIP"
  elif command -v wget >/dev/null 2>&1; then
    wget -O "$ZIP" "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip"
  else
    echo "Please install Gradle $GRADLE_VERSION or make curl/wget available." >&2
    exit 1
  fi
  if command -v unzip >/dev/null 2>&1; then
    unzip -q -o "$ZIP" -d "$DIST_ROOT"
  else
    echo "Please install unzip to unpack Gradle." >&2
    exit 1
  fi
fi
exec "$GRADLE_BIN" "$@"
