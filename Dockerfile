# Stage 1: Build Java Spring Boot with Maven
FROM maven:3.9-eclipse-temurin-17-alpine AS build
WORKDIR /app

COPY backend/pom.xml ./
COPY backend/src ./src

RUN mvn clean package -DskipTests

# Stage 2: Lightweight JRE runner
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

COPY --from=build /app/target/swapify-1.0.0.jar app.jar

ENV PORT=5000
EXPOSE 5000

ENTRYPOINT ["sh", "-c", "java -Dserver.port=${PORT} -jar app.jar"]
