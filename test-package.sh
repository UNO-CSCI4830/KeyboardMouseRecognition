#!/usr/bin/env bash
#   ./test-package.sh              build fat jar and run
#   ./test-package.sh --settings   extra arguments go to the app
#   ./test-package.sh -Tests       run the unit tests
#   ./test-package.sh -NoRun       build only
#   ./test-package.sh --help       show this help

set -euo pipefail

# --- argument parsing ---
TESTS=false
NORUN=false
ARGS=()

while [[ $# -gt 0 ]]; do
    case "$1" in
        -Tests)   TESTS=true;  shift ;;
        -NoRun)   NORUN=true;  shift ;;
        --)       shift; ARGS+=("$@"); break ;;
        *)        ARGS+=("$1"); shift ;;
    esac
done

SCRIPT_ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$SCRIPT_ROOT"

# --- kill existing java processes running automation-assistant.jar ---
pgrep -f 'java.*automation-assistant\.jar' | while IFS= read -r pid; do
    kill -9 "$pid"
done || true

# --- Maven build ---
if [ "$TESTS" = false ]; then
    mvn clean package -DskipTests
else
    mvn clean package
fi

if [ $? -ne 0 ]; then
    echo "Maven build failed"
    exit 1
fi

JAR="target/dist/automation-assistant.jar"
if [ ! -f "$JAR" ]; then
    echo "Build finished but $JAR wasn't created"
    exit 1
fi
echo "Built $JAR"

if [ "$NORUN" = true ]; then
    exit 0
fi

# --- run the app ---
exec java -jar "$JAR" "${ARGS[@]}"
