# syntax=docker/dockerfile:1

# --- Build stage -------------------------------------------------------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Cache dependencies separately from source so `docker build` doesn't
# re-download the world every time application code changes.
COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY src ./src
RUN mvn -B -DskipTests package

# --- Runtime stage -------------------------------------------------------
# JRE-only image: no compiler, no Maven, smaller attack surface and image size.
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Run as a non-root user.
RUN addgroup -S storeflow && adduser -S storeflow -G storeflow
USER storeflow

COPY --from=build /build/target/*.jar app.jar

EXPOSE 8080

# SPRING_PROFILES_ACTIVE must be set to "prod" at deploy time (e.g. via
# `docker run -e SPRING_PROFILES_ACTIVE=prod ...` or compose/orchestrator
# env config). It intentionally has NO default here: application.yml falls
# back to "dev" when unset, which would enable DevAuthController's
# SUPER_ADMIN backdoor endpoint (see its Javadoc) — forcing this to be set
# explicitly at deploy time avoids silently shipping that backdoor open.
ENTRYPOINT ["java", "-jar", "app.jar"]
