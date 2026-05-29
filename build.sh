#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

mkdir -p logs runtime/java-work
mvn clean package -DskipTests

echo "Build finished: target/ofd-converter-service.jar"
