# One container for the online demo: the Java app on Tomcat (H2 demo database) and the PHP analytics module.
# Build stage: compile and test with Maven.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY database ./database
COPY java-app ./java-app
RUN cd java-app && mvn -B -q package

# Run stage: Tomcat 10.1 on Java 17, PHP for the analytics pages, and Caddy in front of both.
FROM tomcat:10.1-jdk17-temurin
RUN apt-get update \
 && apt-get install -y --no-install-recommends php-cli php-curl caddy \
 && rm -rf /var/lib/apt/lists/* /usr/local/tomcat/webapps/*
COPY --from=build /src/java-app/target/tooltrack.war /usr/local/tomcat/webapps/tooltrack.war
COPY php-reports /opt/php-reports
COPY scripts/docker-start.sh /docker-start.sh
COPY scripts/Caddyfile /etc/caddy/Caddyfile
RUN chmod +x /docker-start.sh

# Demo mode: an in-memory H2 database loaded with the sample data at start-up.
# When deploying, set API_KEY and SESSION_SECRET (shared by the Java app and the PHP module, and by every copy).
# If DATABASE_URL (postgres://...) is set, as Vercel's Neon integration does, the app uses that shared database
# instead, and DEMO_RESET=daily reloads the sample data once a day.
ENV DB_URL="jdbc:h2:mem:tooltrack;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1" \
    DB_USER=sa \
    DB_PASSWORD="" \
    ANALYTICS_URL=/analytics/ \
    TOOLTRACK_API_URL=http://127.0.0.1:8080/tooltrack/api \
    TOOLTRACK_APP_URL=/tooltrack/ \
    DEMO_RESET=daily \
    TZ=Asia/Kuala_Lumpur
# Caddy listens on $PORT (hosting platforms set it) and sends /analytics to PHP, everything else to Tomcat.
ENV PORT=10000
EXPOSE 10000
CMD ["/docker-start.sh"]
