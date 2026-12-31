# Multi-stage Dockerfile for ADOUD Spring Boot Backend (Render Web Service)
FROM maven:3.9.9-eclipse-temurin-17-alpine AS builder
WORKDIR /app
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B clean package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=builder /app/target/adoud-backend-1.0.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java -Xms64m -Xmx320m -XX:+UseSerialGC -Dserver.port=${PORT:-8080} -jar app.jar"]
