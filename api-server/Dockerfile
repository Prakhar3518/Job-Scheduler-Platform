# syntax=docker/dockerfile:1
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Copy the whole reactor's POMs first (better layer caching — dependency
# resolution only re-runs when a POM changes, not on every source edit).
COPY pom.xml .
COPY common/pom.xml common/
COPY api-server/pom.xml api-server/
COPY worker-service/pom.xml worker-service/
RUN mvn -q -pl api-server -am dependency:go-offline

# Now copy sources and build. -am builds "also make" dependencies (common)
# in the same reactor run, since api-server depends on it.
COPY common/src common/src
COPY api-server/src api-server/src
RUN mvn -q -pl api-server -am clean package -DskipTests

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

# Non-root user — running the JVM as root in a container is an
# unnecessary privilege-escalation surface with no corresponding benefit.
RUN groupadd -r appuser && useradd -r -g appuser appuser
COPY --from=build /build/api-server/target/api-server.jar app.jar
RUN chown appuser:appuser app.jar
USER appuser

EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=3 \
    CMD wget -qO- http://localhost:8080/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
