#!/usr/bin/env sh
set -eu
ROOT="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
TMP="${TMPDIR:-/tmp}/daymark-domain-tests.jar"
kotlinc \
  "$ROOT/app/src/main/java/com/daymark/reminder/domain/ReminderDomain.kt" \
  "$ROOT/app/src/test/java/com/daymark/reminder/domain/ReminderDomainSelfTest.kt" \
  -include-runtime -d "$TMP"
java -jar "$TMP"
