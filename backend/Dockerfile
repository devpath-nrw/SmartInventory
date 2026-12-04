# syntax=docker/dockerfile:1
FROM maven:3.9.13-eclipse-temurin-21-noble AS build
WORKDIR /workspace
COPY pom.xml ./
COPY backend/pom.xml backend/
COPY desktop/pom.xml desktop/
COPY backend/src/main/ backend/src/main/
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -ntp -pl backend -am -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre-noble
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=build /workspace/backend/target/backend-*.jar /app/backend.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/backend.jar"]
