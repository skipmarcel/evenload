#!/bin/bash
# Starts the Java API and the React screen together. Press Ctrl+C to stop both.
cd "$(dirname "$0")" || exit 1
export JAVA_HOME="${JAVA_HOME:-$(/usr/libexec/java_home -v 21)}"
[ -d web/node_modules ] || (cd web && npm install) || exit 1

trap 'kill 0' EXIT
(cd api && ./mvnw -q spring-boot:run) &

echo "Starting the API…"
until curl -s localhost:8080/api/day >/dev/null; do
  kill -0 $! 2>/dev/null || { echo "The API didn't start. Is something else using port 8080?"; exit 1; }
  sleep 1
done
echo "Open http://localhost:5180"
(cd web && npm run dev)
