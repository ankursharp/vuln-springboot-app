FROM maven:3.9-eclipse-temurin-21 AS build

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn dependency:go-offline -B

RUN mvn clean package -DskipTests

# Runtime stage
FROM eclipse-temurin:21-jre

# Create non-root user and group for running the app
RUN groupadd -r appgroup && useradd -r -g appgroup appuser

WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

# Ensure files are owned by the non-root user
RUN chown -R appuser:appgroup /app

# Drop privileges before starting the app
USER appuser

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]