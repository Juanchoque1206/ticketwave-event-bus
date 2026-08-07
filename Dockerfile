# syntax=docker/dockerfile:1

# ---- Build stage -----------------------------------------------------------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Resolve and cache dependencies before copying the sources
COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY src ./src
RUN mvn -B package -DskipTests

# ---- Runtime stage ---------------------------------------------------------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Run as a non-root user
RUN useradd --system --uid 10001 appuser

COPY --from=build /build/target/ticketwave-event-bus-0.0.1-SNAPSHOT.jar app.jar

# Overridable via -e at docker run / docker compose
# Empty profile uses the base application.yml (PostgreSQL + in-memory event bus
# and cache). Set SPRING_PROFILES_ACTIVE=local for an all-in-memory (H2) run.
ENV SPRING_PROFILES_ACTIVE=""
ENV DB_URL="jdbc:postgresql://localhost:5432/ticketwave-eb" \
    DB_USERNAME="postgres" \
    DB_PASSWORD="postgres" \
    REDIS_HOST="localhost" \
    REDIS_PORT="6379" \
    JWT_SECRET="ChangeThisSecretKeyInProductionToASecureRandomValueOfAtLeast32BytesLong" \
    JWT_EXPIRATION="86400000"

USER appuser
EXPOSE 8081

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
