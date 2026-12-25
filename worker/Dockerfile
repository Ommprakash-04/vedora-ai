FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache ffmpeg tini \
    && addgroup -S vidoraworker && adduser -S vidoraworker -G vidoraworker
WORKDIR /app
COPY --from=build /app/target/*.jar worker.jar
RUN mkdir -p /tmp/vidora-worker && chown -R vidoraworker:vidoraworker /app /tmp/vidora-worker
USER vidoraworker
EXPOSE 8081
ENTRYPOINT ["/sbin/tini", "--", "java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/worker.jar"]
