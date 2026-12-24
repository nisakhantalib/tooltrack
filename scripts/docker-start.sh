#!/bin/sh
# Container start-up: PHP analytics on 8091, Tomcat on 8080 (both internal), then Caddy on $PORT in the foreground.
set -e
php -S 127.0.0.1:8091 -t /opt/php-reports/public >/tmp/php.log 2>&1 &
/usr/local/tomcat/bin/catalina.sh start
exec caddy run --config /etc/caddy/Caddyfile --adapter caddyfile
