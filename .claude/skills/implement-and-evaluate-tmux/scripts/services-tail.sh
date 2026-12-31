#!/usr/bin/env bash
# services-tail.sh <worktree> — logs do projeto Docker Compose daquela worktree.
set -uo pipefail

worktree="${1:?uso: services-tail.sh <worktree>}"
compose() { docker compose --project-directory "$worktree" "$@"; }

echo "═══ $(basename "$worktree") — docker compose logs ═══"
# why: o avaliador derruba e sobe o ambiente várias vezes; `logs -f` termina junto com os containers.
while true; do
    if [ -n "$(compose ps -q 2>/dev/null)" ]; then
        compose logs -f --tail 50 2>&1
    fi
    sleep 5
done
