FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

COPY --chmod=755 gradlew ./
COPY build.gradle settings.gradle ./
COPY gradle/ gradle/
COPY src/main/ src/main/

RUN --mount=type=cache,target=/root/.gradle ./gradlew --no-daemon bootJar

FROM eclipse-temurin:21-jre
WORKDIR /app

COPY --from=build /workspace/build/libs/media-portal.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
