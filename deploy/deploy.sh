#!/usr/bin/env bash
# Starts a release on the VPS and returns to the previous one if the backend does not become healthy.
# Usage: deploy.sh RELEASE_DIR
#   RELEASE_DIR holds docker-compose.yml, Caddyfile, backend.env and release.env.
# Database migrations are not undone by a rollback.
set -euo pipefail

APP_DIR="${APP_DIR:-/opt/misslaura}"
HEALTH_ATTEMPTS="${HEALTH_ATTEMPTS:-60}"
HEALTH_PAUSE="${HEALTH_PAUSE:-5}"
KEEP_RELEASES=5

release="$(readlink -f "${1:?Usage: deploy.sh RELEASE_DIR}")"
current_link="$APP_DIR/current"
previous=""
if [ -e "$current_link" ]; then
  previous="$(readlink -f "$current_link")"
fi

compose() {
  local dir="$1"
  shift
  docker compose --project-directory "$dir" -f "$dir/docker-compose.yml" --env-file "$dir/release.env" "$@"
}

healthy() {
  local dir="$1" attempt
  for ((attempt = 1; attempt <= HEALTH_ATTEMPTS; attempt++)); do
    if compose "$dir" exec -T misslaura-frontend \
      wget -q -T 5 -O /dev/null http://misslaura-backend:8081/actuator/health 2>/dev/null; then
      return 0
    fi
    sleep "$HEALTH_PAUSE"
  done
  return 1
}

start() {
  compose "$1" up -d --remove-orphans && healthy "$1"
}

echo "Downloading images..."
compose "$release" pull --quiet

echo "Starting $(basename "$release")..."
if ! start "$release"; then
  echo "The new release is not healthy. Last backend log lines:" >&2
  compose "$release" logs --no-color --tail 80 misslaura-backend >&2 || true
  if [ -n "$previous" ] && [ "$previous" != "$release" ]; then
    echo "Going back to $(basename "$previous")..." >&2
    if start "$previous"; then
      echo "The previous release is running again." >&2
    else
      echo "The previous release did not become healthy either. Check the server." >&2
    fi
  fi
  exit 1
fi

ln -sfn "$release" "$current_link"
echo "Live: $(basename "$release")"

# Keep the newest releases; unused images older than a week go too.
find "$APP_DIR/releases" -mindepth 1 -maxdepth 1 -type d -printf '%T@ %p\n' |
  sort -rn | tail -n "+$((KEEP_RELEASES + 1))" | cut -d' ' -f2- |
  while IFS= read -r old; do
    if [ "$old" != "$release" ]; then
      rm -rf -- "$old"
    fi
  done
docker image prune -af --filter "until=168h" >/dev/null || true
