#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

APP_NAME="ofd-converter-service"
JAR_FILE="target/ofd-converter-service.jar"
PID_FILE="runtime/ofd-converter-service.pid"
PORT="${PORT:-5006}"
HOST="${HOST:-0.0.0.0}"
WORK_DIR="${WORK_DIR:-runtime/java-work}"
JAVA_OPTS="${JAVA_OPTS:-"-Xms256m -Xmx1024m -Djava.awt.headless=true"}"

mkdir -p logs runtime "$WORK_DIR"

echo "[1/5] Checking Java and Maven"
java -version >/dev/null
mvn -version >/dev/null

echo "[2/5] Building jar"
mvn clean package -DskipTests

echo "[3/5] Stopping old process if needed"
if [ -f "$PID_FILE" ]; then
  OLD_PID="$(cat "$PID_FILE" || true)"
  if [ -n "${OLD_PID:-}" ] && kill -0 "$OLD_PID" >/dev/null 2>&1; then
    kill "$OLD_PID"
    for _ in $(seq 1 20); do
      if ! kill -0 "$OLD_PID" >/dev/null 2>&1; then
        break
      fi
      sleep 0.5
    done
  fi
  rm -f "$PID_FILE"
fi

PORT_PID="$(ss -ltnp 2>/dev/null | awk -v port=":$PORT" '$4 ~ port {print $0}' | sed -n 's/.*pid=\([0-9]\+\).*/\1/p' | head -1 || true)"
if [ -n "${PORT_PID:-}" ]; then
  echo "Port $PORT is occupied by PID $PORT_PID, stopping it"
  kill "$PORT_PID"
  for _ in $(seq 1 20); do
    if ! kill -0 "$PORT_PID" >/dev/null 2>&1; then
      break
    fi
    sleep 0.5
  done
fi

echo "[4/5] Starting service in background"
setsid nohup java $JAVA_OPTS -jar "$JAR_FILE" \
  > logs/java-service.out.log \
  2> logs/java-service.err.log \
  < /dev/null &

echo $! > "$PID_FILE"

echo "[5/5] Waiting for health check"
for _ in $(seq 1 30); do
  if curl --noproxy 127.0.0.1,localhost -fsS "http://127.0.0.1:$PORT/api/v1/health" >/dev/null 2>&1; then
    echo "$APP_NAME started successfully"
    echo "PID: $(cat "$PID_FILE")"
    echo "URL: http://127.0.0.1:$PORT/"
    echo "Logs:"
    echo "  logs/java-service.out.log"
    echo "  logs/java-service.err.log"
    exit 0
  fi
  sleep 1
done

echo "$APP_NAME failed to start. Recent logs:"
tail -80 logs/java-service.out.log || true
tail -80 logs/java-service.err.log || true
exit 1
