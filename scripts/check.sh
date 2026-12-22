#!/bin/sh
# Quality gate. `sh scripts/check.sh` runs format check and unit tests offline;
# `sh scripts/check.sh verify` also runs the integration tests (needs Docker).
set -eu
cd "$(dirname "$0")/.."

brew_jdk=/opt/homebrew/opt/openjdk@25/libexec/openjdk.jdk/Contents/Home
if [ -x "$brew_jdk/bin/java" ]; then
  JAVA_HOME=$brew_jdk
  export JAVA_HOME
fi

case "${1:-test}" in
  test) exec ./mvnw -o -q -B spotless:check test ;;
  verify) exec ./mvnw -q -B spotless:check verify ;;
  *) echo "usage: sh scripts/check.sh [test|verify]" >&2; exit 2 ;;
esac
