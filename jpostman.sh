#!/bin/sh
# Starts JPostman with the JDK's AOT cache for faster startup (needs JDK 25+).
# The first start after a build runs a short training run (a window opens and closes by itself)
# that writes target/jpostman.aot; later starts load classes from it.
# -XX:+UseCompactObjectHeaders (JEP 519) shrinks every object header from 12 to 8 bytes; the
# cache must be created with the same flag, so both commands use it.
cd "$(dirname "$0")" || exit 1
JAR=$(ls target/jpostman-*-all.jar 2>/dev/null | head -n 1)
AOT=target/jpostman.aot
if [ -z "$JAR" ] || [ ! -f "$JAR" ]; then
  echo "Build first: mvn package" >&2
  exit 1
fi
if [ ! -f "$AOT" ] || [ "$JAR" -nt "$AOT" ]; then
  echo "Creating the startup cache (one time after each build)..."
  java -XX:AOTCacheOutput="$AOT" -XX:+UseCompactObjectHeaders -Xlog:aot=error -Xlog:cds=error -Djpostman.aotTraining=true -jar "$JAR" || rm -f "$AOT"
fi
exec java -XX:AOTCache="$AOT" -XX:+UseCompactObjectHeaders -Xlog:aot=error -Xlog:cds=error -jar "$JAR" "$@"
