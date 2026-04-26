# Stage 1: Dependencies
FROM maven:3.9-eclipse-temurin-21 AS deps
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Stage 2: Test
FROM deps AS test
COPY src ./src
RUN mvn test -B

# Stage 3: Build
FROM test AS build
RUN mvn package -DskipTests -B

# Stage 4: Runtime
FROM eclipse-temurin:21-jre AS runtime
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]