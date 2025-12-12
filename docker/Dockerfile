FROM eclipse-temurin:21-jdk-alpine AS build

WORKDIR /app

RUN apk add --no-cache bash

COPY gradle ./gradle
COPY gradlew settings.gradle build.gradle ./
COPY chaos-db/build.gradle ./chaos-db/
COPY chaos-api/build.gradle ./chaos-api/

RUN chmod +x ./gradlew
RUN ./gradlew --no-daemon dependencies

COPY . .
RUN ./gradlew :chaos-api:bootJar --no-daemon

FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

RUN addgroup -g 1000 chaos && \
    adduser -D -u 1000 -G chaos chaos

COPY --from=build --chown=chaos:chaos /app/chaos-api/build/libs/chaos-api.jar app.jar

USER chaos:chaos

EXPOSE 8080
ENTRYPOINT [ "java", "-jar", "app.jar" ]
