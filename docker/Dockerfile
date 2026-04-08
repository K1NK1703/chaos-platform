FROM eclipse-temurin:21-jdk-alpine AS build

WORKDIR /app

RUN apk add --no-cache bash dos2unix

COPY gradle ./gradle
COPY gradlew settings.gradle build.gradle ./
COPY chaos-api-spec/build.gradle ./chaos-api-spec/
COPY chaos-api-spec/src/main/resources/openapi ./chaos-api-spec/src/main/resources/openapi
COPY chaos-api/build.gradle ./chaos-api/
COPY chaos-core/build.gradle ./chaos-core/
COPY chaos-db/build.gradle ./chaos-db/
COPY chaos-target-app/build.gradle ./chaos-target-app/

RUN dos2unix ./gradlew && chmod +x ./gradlew
RUN sh gradlew --no-daemon dependencies

COPY . .
RUN dos2unix ./gradlew && sh gradlew :chaos-api:bootJar --no-daemon

FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

RUN addgroup -g 1000 chaos && \
    adduser -D -u 1000 -G chaos chaos

COPY --from=build --chown=chaos:chaos /app/chaos-api/build/libs/chaos-api.jar app.jar

USER chaos:chaos

EXPOSE 8080
ENTRYPOINT [ "java", "-jar", "app.jar" ]
