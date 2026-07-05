# syntax=docker/dockerfile:1
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

COPY pom.xml .
COPY common/pom.xml common/
COPY api-server/pom.xml api-server/
COPY worker-service/pom.xml worker-service/
RUN mvn -q -pl worker-service -am dependency:go-offline

COPY common/src common/src
COPY worker-service/src worker-service/src
RUN mvn -q -pl worker-service -am clean package -DskipTests

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

RUN groupadd -r appuser && useradd -r -g appuser appuser
COPY --from=build /build/worker-service/target/worker-service.jar app.jar
RUN chown appuser:appuser app.jar
USER appuser

# No HTTP port exposed — see HealthFileWriter's javadoc for why. Liveness is
# a file mtime check: if /tmp/worker-alive hasn't been touched in the last
# minute, the poll loop has stalled or died, which is a real signal Docker
# should act on (restart policy), not a cosmetic check.
HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=3 \
    CMD find /tmp/worker-alive -mmin -1 | grep -q . || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
