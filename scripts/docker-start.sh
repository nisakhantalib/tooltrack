#!/bin/sh
# Container start-up: PHP module on 8091, Tomcat on 8080 (both internal), then Caddy on $PORT in the foreground.
set -e
# The Java app and the PHP module must share these. If the host doesn't set them, make random ones for this
# container. Several copies of the app (as on Vercel) need the same values, so set them on the host there.
if [ -z "${SESSION_SECRET:-}" ] && [ -n "${DATABASE_URL:-}" ]; then
  # Every copy gets the same DATABASE_URL (it holds the database password), so a secret derived from it
  # is the same in every copy without storing another value. Setting SESSION_SECRET explicitly is still better.
  SESSION_SECRET=$(printf 'tooltrack-session:%s' "$DATABASE_URL" | sha256sum | cut -d' ' -f1); export SESSION_SECRET
  echo "SESSION_SECRET not set: derived from DATABASE_URL, so every copy shares it"
elif [ -z "${SESSION_SECRET:-}" ]; then
  SESSION_SECRET=$(head -c 32 /dev/urandom | base64 | tr -d '\n'); export SESSION_SECRET
  echo "SESSION_SECRET not set: generated one for this container only"
fi
if [ -z "${API_KEY:-}" ]; then
  API_KEY=$(head -c 24 /dev/urandom | base64 | tr -d '\n/+='); export API_KEY
  echo "API_KEY not set: generated one, so only the PHP module inside this container can write through the API"
fi
php -S 127.0.0.1:8091 -t /opt/php-reports/public >/tmp/php.log 2>&1 &
/usr/local/tomcat/bin/catalina.sh start
exec caddy run --config /etc/caddy/Caddyfile --adapter caddyfile
