# Sourced by gates.sh and down.sh: the gates use the folder's project name plus a suffix.
gates_compose() {
  local project
  project=$(docker compose config | sed -n 's/^name: *//p' | tr -d '"')
  docker compose --project-name "${project}-gates" --file compose.gates.yaml "$@"
}
