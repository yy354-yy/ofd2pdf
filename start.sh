#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

JAR_FILE="target/ofd-converter-service.jar"
PID_FILE="runtime/ofd-converter-service.pid"

mkdir -p logs runtime/java-work

if [ ! -f "$JAR_FILE" ]; then
  echo "Jar not found: $JAR_FILE"
  echo "Run ./build.sh first."
  exit 1
fi

if [ -f "$PID_FILE" ] && kill -0 "$(cat "$PID_FILE")" >/dev/null 2>&1; then
  echo "Service is already running, PID $(cat "$PID_FILE")"
  exit 0
fi

setsid nohup java -jar "$JAR_FILE" \
  > logs/java-service.out.log \
  2> logs/java-service.err.log \
  < /dev/null &

echo $! > "$PID_FILE"
echo "Service started, PID $(cat "$PID_FILE")"
echo "URL: http://127.0.0.1:${PORT:-5006}/"
