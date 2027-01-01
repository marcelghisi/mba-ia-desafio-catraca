#!/usr/bin/env bash
# Removes containers, networks and volumes of the product and of the gates.
set -euo pipefail
cd "$(dirname "$0")/.."
. scripts/gates-project.sh

docker compose down --volumes --remove-orphans
gates_compose down --volumes --remove-orphans
