#!/usr/bin/env bash
# Runs the seed again against the running environment. What already exists is left as it is.
set -euo pipefail
cd "$(dirname "$0")/.."

docker compose exec -T web java -Xmx128m -jar catraca.jar --seed-only
