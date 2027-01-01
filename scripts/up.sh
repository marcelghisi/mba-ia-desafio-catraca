#!/usr/bin/env bash
# Builds and starts the product, waits until it is healthy and prints its addresses.
set -euo pipefail
cd "$(dirname "$0")/.."

DEFAULT_PORT=4123
PORT_FILE=.web-port

fail() {
  echo "ERRO: $*" >&2
  exit 1
}

is_worktree() {
  local git_dir common_dir
  git_dir=$(git rev-parse --git-dir 2>/dev/null) || return 1
  common_dir=$(git rev-parse --git-common-dir)
  [ "$git_dir" != "$common_dir" ]
}

free_port() {
  node -e 'const s = require("net").createServer().listen(0, () => { console.log(s.address().port); s.close(); })'
}

# Port this same project is already published on, if it is running.
own_port() {
  docker compose port web 8080 2>/dev/null | sed -n '1s/.*://p' || true
}

port_is_taken() {
  [ "$1" = "$(own_port)" ] && return 1
  (exec 3<>"/dev/tcp/127.0.0.1/$1") 2>/dev/null || (exec 3<>"/dev/tcp/::1/$1") 2>/dev/null
}

docker info >/dev/null 2>&1 || fail "o Docker não está respondendo. Inicie o Docker e tente de novo."

can_change_port=false
if [ -n "${WEB_PORT:-}" ]; then
  port=$WEB_PORT
elif is_worktree; then
  can_change_port=true
  port=$(cat "$PORT_FILE" 2>/dev/null || true)
  [ -n "$port" ] || port=$(free_port)
else
  port=$DEFAULT_PORT
fi

log=$(mktemp)
trap 'rm -f "$log"' EXIT

attempt=1
while true; do
  if port_is_taken "$port"; then
    port_conflict=true
  else
    port_conflict=false
    export WEB_PORT=$port
    docker compose up --detach --build --wait --wait-timeout 180 2>&1 | tee "$log" && break
    grep -qiE 'port is already allocated|address already in use|ports are not available' "$log" && port_conflict=true
  fi

  if [ "$port_conflict" = false ]; then
    docker compose logs --tail 40 web db >&2 || true
    fail "o produto não subiu. A causa está na saída acima."
  fi
  if [ "$can_change_port" = false ]; then
    fail "a porta $port já está em uso por outro programa. Libere a porta $port ou escolha outra: WEB_PORT=<porta> ./scripts/up.sh"
  fi
  [ "$attempt" -lt 5 ] || fail "nenhuma porta livre encontrada em $attempt tentativas; a última foi a $port."
  attempt=$((attempt + 1))
  port=$(free_port)
done

if [ "$can_change_port" = true ]; then
  echo "$port" >"$PORT_FILE"
fi

echo
echo "Produto:          http://localhost:$port"
echo "API de parceiros: http://localhost:$port"
