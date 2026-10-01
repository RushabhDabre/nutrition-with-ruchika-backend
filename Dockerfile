# ===== Build stage =====
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Copy pom.xml first and download dependencies separately - this layer
# only re-runs when pom.xml actually changes, so code-only changes reuse
# Docker's cache and build much faster.
COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn clean package -DskipTests

# ===== Runtime stage =====
# Java 21 has improved TLS 1.3 handling that resolves SSL handshake
# failures with Supabase pooler on cloud platforms like Render.
FROM eclipse-temurin:21-jre-jammy
WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

# Render sets $PORT itself and expects the app to listen on it - your
# application.yml already reads this via server.port: ${PORT:8080}, so
# no extra config needed here, just make sure that env var reaches Java.
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]