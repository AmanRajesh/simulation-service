# ==========================================
# Stage 1: Build the application
# ==========================================
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app

# Copy the Maven wrapper and pom.xml first (for dependency caching)
COPY mvnw .
COPY .mvn .mvn
COPY pom.xml .

# Grant execution rights to the wrapper
RUN chmod +x ./mvnw

# Copy the actual source code
COPY src src

# Build the jar file, skipping tests to speed up the build
RUN ./mvnw clean package -DskipTests

# ==========================================
# Stage 2: Run the application
# ==========================================
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Copy the compiled jar from the build stage
COPY --from=build /app/target/*.jar app.jar

# Expose the port configured in application.properties
EXPOSE 8093

# Start the Spring Boot application
ENTRYPOINT ["java", "-jar", "app.jar"]