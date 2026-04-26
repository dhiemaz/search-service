# Stage 1: Dependencies
FROM maven:3.9-eclipse-temurin-21 AS deps
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Stage 2: Test
FROM deps AS test
COPY src ./src
RUN mvn test -B

# Stage 3: Vulnerability scan (OWASP dependency-check)
FROM test AS security
ARG NVD_API_KEY=""
ENV NVD_API_KEY=${NVD_API_KEY}
RUN mvn dependency-check:check -P security-check -B \
    || { echo "*** VULNERABILITY CHECK FAILED — see report in target/dependency-check/ ***"; exit 1; }

# Stage 4: Build
FROM security AS build
RUN mvn package -DskipTests -B

# Stage 5: Runtime
FROM eclipse-temurin:21-jre AS runtime
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]