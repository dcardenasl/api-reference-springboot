# Production image: build the jar in a JDK stage, run it on a JRE-only runtime as a non-root user.
FROM eclipse-temurin:25-jdk AS build
WORKDIR /build
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN ./mvnw -q -B dependency:go-offline
COPY src/ src/
RUN ./mvnw -q -B -DskipTests package && mv target/api-reference-*.jar app.jar

FROM eclipse-temurin:25-jre
RUN groupadd --system app && useradd --system --gid app --no-create-home app
WORKDIR /app
COPY --from=build --chown=app:app /build/app.jar app.jar
USER app
EXPOSE 8080
# Settings come from the environment: DATABASE_URL, JWT_SECRET, ACCESS_TOKEN_TTL_SECONDS,
# REFRESH_TOKEN_TTL_SECONDS, ADMIN_EMAIL and ADMIN_PASSWORD.
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
