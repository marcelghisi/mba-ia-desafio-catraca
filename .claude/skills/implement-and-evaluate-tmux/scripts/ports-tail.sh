#!/usr/bin/env bash
# ports-tail.sh <worktree> — serviços e portas do projeto Docker Compose daquela worktree.
set -uo pipefail

worktree="${1:?uso: ports-tail.sh <worktree>}"

while true; do
    clear
    printf '═══ %s ═══  %s\n' "$(basename "$worktree")" "$(date '+%H:%M:%S')"
    printf 'branch: %s\n\n' "$(git -C "$worktree" branch --show-current 2>/dev/null)"
    docker compose --project-directory "$worktree" ps --format 'table {{.Service}}\t{{.State}}\t{{.Ports}}' 2>/dev/null \
        || echo "(sem compose nesta worktree ainda)"
    sleep 5
done
