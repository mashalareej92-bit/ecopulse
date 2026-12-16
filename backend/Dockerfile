# EcoPulse backend: multi-stage build.
# Build from the repo root:   docker build -t ecopulse-backend backend

# ---- Stage 1: build the jar with Maven + Java 21 ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Dependencies first, so this layer is cached until pom.xml changes.
COPY pom.xml .
RUN mvn -q dependency:go-offline

COPY src ./src
RUN mvn -q -DskipTests package

# ---- Stage 2: small Java 21 runtime ----
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Matches only the runnable jar (not the .jar.original Spring Boot leaves next to it).
COPY --from=build /build/target/ecopulse-backend-*.jar /app/app.jar

# Default photo folder (application-prod.yml: PHOTO_DIR, default uploads/photos = /app/uploads/photos).
RUN mkdir -p /app/uploads/photos

ENV SPRING_PROFILES_ACTIVE=prod
# Sized for a 512 MB container: heap up to 75% of the container limit, small thread stacks and
# code cache, serial GC (lowest overhead for one or two CPUs), and exit on OOM so the platform restarts it.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -Xss512k -XX:ReservedCodeCacheSize=64m -XX:+ExitOnOutOfMemoryError"

# Documentation only: the app listens on $PORT (default 8080).
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
