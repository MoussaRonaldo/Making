#!/usr/bin/env bash
# Drives the real JavaFX UI headlessly (needs Xvfb on Linux) and writes screenshots.
# Usage: scripts/ui-smoke.sh [screenshot-dir]
set -euo pipefail
cd "$(dirname "$0")/.."
OUT="${1:-target/screens}"
mvn -q test-compile dependency:build-classpath -Dmdep.outputFile=target/cp.txt
CP="target/classes:target/test-classes:$(cat target/cp.txt)"
if command -v xvfb-run >/dev/null 2>&1 && [ -z "${DISPLAY:-}" ]; then
  xvfb-run -a -s "-screen 0 1600x1000x24" java -cp "$CP" com.studyhub.ui.UiSmokeLauncher "$OUT"
else
  java -cp "$CP" com.studyhub.ui.UiSmokeLauncher "$OUT"
fi
