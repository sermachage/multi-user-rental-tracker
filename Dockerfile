FROM maven:3.9.9-eclipse-temurin-21 AS build

WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN mvn -B verify org.apache.maven.plugins:maven-dependency-plugin:3.7.1:copy-dependencies \
    -DincludeScope=runtime \
    -DoutputDirectory=target/dependency

FROM eclipse-temurin:21-jre-jammy AS runtime

WORKDIR /app
RUN groupadd --system app \
    && useradd --system --gid app --home-dir /app app \
    && mkdir -p /app/data \
    && chown -R app:app /app

COPY --from=build --chown=app:app /build/target/rental-tracker-1.0.0-SNAPSHOT.jar /app/rental-tracker.jar
COPY --from=build --chown=app:app /build/target/dependency/ /app/lib/
COPY --chown=app:app data/app.db /app/data/app.db

VOLUME ["/app/data"]
USER app

ENTRYPOINT ["java", "-cp", "/app/rental-tracker.jar:/app/lib/*", "com.rental.App"]
