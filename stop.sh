#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

PID_FILE="runtime/ofd-converter-service.pid"

if [ ! -f "$PID_FILE" ]; then
  echo "PID file not found. Service may not be running."
  exit 0
fi

PID="$(cat "$PID_FILE")"

if kill -0 "$PID" >/dev/null 2>&1; then
  kill "$PID"
  echo "Stopping service, PID $PID"
else
  echo "Process $PID is not running."
fi

rm -f "$PID_FILE"
