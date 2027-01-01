#!/usr/bin/env bash
# Runs every gate in its own disposable environment. Runs them all even if one fails; exits 1 if any did.
set -euo pipefail
cd "$(dirname "$0")/.."
. scripts/gates-project.sh

cleanup() {
  gates_compose down --volumes --remove-orphans >/dev/null 2>&1 || true
}
trap cleanup EXIT
trap 'exit 130' INT TERM
cleanup

results=""
failed=0

gate() {
  local name=$1
  shift
  echo
  echo "==> $name"
  if "$@"; then
    results="$results\n  ok     $name"
  else
    results="$results\n  FALHOU $name"
    failed=1
  fi
}

in_frontend() {
  gates_compose run --rm -T frontend "$@"
}

gates_compose build

gate "Tipos da API atualizados" in_frontend npm run check --prefix ../tools/api-types
gate "Frontend: lint" in_frontend npm run lint
gate "Frontend: testes" in_frontend npm test
gate "Frontend: compilação" in_frontend npm run build
gate "Backend: testes, arquitetura e contrato da API" gates_compose run --rm -T backend

printf "\nGates:$results\n"
exit "$failed"
