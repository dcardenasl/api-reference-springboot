#!/bin/sh
# Builds the production image from the committed tree and runs it against PostgreSQL 19: health must answer 200 and
# the admin created at start must be able to log in. Needs Docker. Usage: sh scripts/image-smoke.sh
set -eu
cd "$(dirname "$0")/.."

id="apiref-smoke-$$"
net="$id-net"
tag="$id:latest"
port="${SMOKE_PORT:-18080}"
secret="smoke-secret-smoke-secret-smoke-secret"
email="admin@example.com"
password="smoke-Password-1"
src=$(mktemp -d)

cleanup() {
  docker rm -f "$id-app" "$id-db" >/dev/null 2>&1 || true
  docker network rm "$net" >/dev/null 2>&1 || true
  docker rmi "$tag" >/dev/null 2>&1 || true
  rm -rf "$src"
}
trap cleanup EXIT INT TERM

fail() { echo "image-smoke: FAIL: $1" >&2; docker logs "$id-app" 2>&1 | tail -n 30 >&2 || true; exit 1; }

# Clean tree: export only the tracked files of HEAD plus the working changes to tracked/untracked non-ignored files.
git ls-files -z --cached --others --exclude-standard | xargs -0 -I{} sh -c 'test -e "{}" && echo "{}"' \
  | tar -cf - -T - | tar -xf - -C "$src"

docker build -q -t "$tag" "$src" >/dev/null || fail "the image does not build"

user=$(docker run --rm --entrypoint id "$tag" -u)
test "$user" != "0" || fail "the image runs as root"

docker network create "$net" >/dev/null
docker run -d --name "$id-db" --network "$net" \
  -e POSTGRES_DB=apireference -e POSTGRES_USER=apireference -e POSTGRES_PASSWORD=apireference \
  postgres:19 >/dev/null
i=0
until docker exec "$id-db" pg_isready -U apireference -d apireference >/dev/null 2>&1; do
  i=$((i + 1)); test "$i" -le 60 || fail "PostgreSQL did not become ready"; sleep 2
done

docker run -d --name "$id-app" --network "$net" -p "$port:8080" \
  -e "DATABASE_URL=jdbc:postgresql://$id-db:5432/apireference?user=apireference&password=apireference" \
  -e "JWT_SECRET=$secret" -e "ADMIN_EMAIL=$email" -e "ADMIN_PASSWORD=$password" \
  "$tag" >/dev/null

i=0
until [ "$(curl -s -o /dev/null -w '%{http_code}' "http://localhost:$port/api/v1/health" || true)" = "200" ]; do
  i=$((i + 1)); test "$i" -le 60 || fail "health did not answer 200"; sleep 2
done
echo "image-smoke: health 200"

code=$(curl -s -o /dev/null -w '%{http_code}' -H 'Content-Type: application/json' \
  -d "{\"email\":\"$email\",\"password\":\"$password\"}" "http://localhost:$port/api/v1/auth/login" || true)
test "$code" = "200" || fail "admin login answered $code, expected 200"
echo "image-smoke: admin login 200"
echo "image-smoke: OK"
