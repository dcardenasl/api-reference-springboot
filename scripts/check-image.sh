#!/bin/sh
# Static checks of the production image definition (no Docker needed): multi-stage, Java 25 runtime running the
# packaged jar, non-root user, port 8080, the spec variables, and the README section.
set -eu
cd "$(dirname "$0")/.."

fail() { echo "check-image: FAIL: $1" >&2; exit 1; }
has() { grep -Eq -- "$1" "$2" || fail "$3"; }

test -f Dockerfile || fail "Dockerfile is missing"
test -f .dockerignore || fail ".dockerignore is missing"

test "$(grep -c '^FROM ' Dockerfile)" -ge 2 || fail "Dockerfile is not multi-stage"
has '^FROM .*(jdk|maven).* AS build' Dockerfile "no build stage"
last_from=$(grep '^FROM ' Dockerfile | tail -n 1)
case "$last_from" in
  *jre*25*|*25*jre*) ;;
  *) fail "the runtime stage is not a Java 25 JRE: $last_from" ;;
esac
has '^COPY --from=build .*\.jar' Dockerfile "the runtime stage does not copy the packaged jar"
has '^ENTRYPOINT .*java.*-jar' Dockerfile "the entrypoint does not run the jar"
has '^USER [^0 ]' Dockerfile "the image does not drop to a non-root user"
! grep -Eq '^USER (root|0)' Dockerfile || fail "the image runs as root"
has '^EXPOSE 8080$' Dockerfile "port 8080 is not exposed"
for v in DATABASE_URL JWT_SECRET ACCESS_TOKEN_TTL_SECONDS REFRESH_TOKEN_TTL_SECONDS ADMIN_EMAIL ADMIN_PASSWORD; do
  has "$v" Dockerfile "Dockerfile does not mention $v"
  has "$v" README.md "README does not document $v"
done
! grep -Eq '^(ENV|ARG) .*(JWT_SECRET|ADMIN_PASSWORD)' Dockerfile || fail "a secret is baked into the image"

# The image must not carry the build context noise or local secrets.
for p in .git target .env; do has "^$p\$" .dockerignore ".dockerignore does not exclude $p"; done

has 'docker build' README.md "README does not document building the image"
has 'docker run' README.md "README does not document running the image"
echo "check-image: OK"
