#!/usr/bin/env bash
set -euo pipefail
source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/env.sh"

cd "$REPO_ROOT"
mkdir -p build
echo "Running JVM unit tests..."
"$GRADLE_BIN" --no-daemon testDebugUnitTest | tee build/test.log
