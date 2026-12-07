#!/bin/sh
# Starts JPostman with the JDK's AOT cache for faster startup (needs JDK 25+).
# The first start after a build runs a short training run (a window opens and closes by itself)
# that writes target/jpostman.aot; later starts load classes from it.
cd "$(dirname "$0")" || exit 1
JAR=target/jpostman-0.1.0-SNAPSHOT-all.jar
AOT=target/jpostman.aot
if [ ! -f "$JAR" ]; then
  echo "Build first: mvn package" >&2
  exit 1
fi
if [ ! -f "$AOT" ] || [ "$JAR" -nt "$AOT" ]; then
  echo "Creating the startup cache (one time after each build)..."
  java -XX:AOTCacheOutput="$AOT" -Xlog:aot=error -Xlog:cds=error -Djpostman.aotTraining=true -jar "$JAR" || rm -f "$AOT"
fi
exec java -XX:AOTCache="$AOT" -Xlog:aot=error -Xlog:cds=error -jar "$JAR" "$@"
