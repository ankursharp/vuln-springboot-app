FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn dependency:go-offline -B

RUN mvn clean package -DskipTests

# Runtime stage
FROM eclipse-temurin:21-jre

# Create non-root user and group
RUN groupadd -r appuser && useradd -r -g appuser appuser

WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

# Adjust ownership so non-root user can read/execute
RUN chown -R appuser:appuser /app

# Drop privileges for the runtime
USER appuser

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]