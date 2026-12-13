FROM maven:3.9.10-eclipse-temurin-21 AS build

WORKDIR /app

COPY maven-settings.xml /tmp/maven-settings.xml
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -ntp -s /tmp/maven-settings.xml -Dmaven.test.skip=true package

FROM eclipse-temurin:21-jre-alpine

RUN addgroup -S flownex && adduser -S flownex -G flownex

WORKDIR /app
COPY --from=build /app/target/flownex-api-0.1.0-SNAPSHOT.jar app.jar

USER flownex
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
