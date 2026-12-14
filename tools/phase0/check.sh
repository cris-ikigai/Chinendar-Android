#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/../.."
studio="/Applications/Android Studio.app/Contents"
export JAVA_HOME="${JAVA_HOME:-$studio/jbr/Contents/Home}"
compiler=${KOTLINC:-"$studio/plugins/Kotlin/kotlinc/bin/kotlinc"}
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
"$compiler" core/src/main/kotlin/Ephemeris.kt tools/phase0/Check.kt -include-runtime -d "$tmp/check.jar"
"$JAVA_HOME/bin/java" -jar "$tmp/check.jar" "$@"
