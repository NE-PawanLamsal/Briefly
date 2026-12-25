# syntax=docker/dockerfile:1
# One Dockerfile for all backend modules. docker-compose.yml passes the module name as SERVICE.

# Build stage: same Temurin release as the runtime image, with the JDK
FROM eclipse-temurin:21.0.13_9-jdk-alpine AS build
ARG SERVICE
WORKDIR /build
COPY . .
RUN --mount=type=cache,target=/root/.m2 \
    sh ./mvnw -B -q -pl "${SERVICE}" -am -DskipTests package \
    && cp "${SERVICE}"/target/"${SERVICE}"-*.jar /app.jar

# Runtime stage: pinned JRE image, runs as a non-root user
FROM eclipse-temurin:21.0.13_9-jre-alpine
RUN addgroup -S briefly && adduser -S briefly -G briefly
USER briefly
COPY --from=build /app.jar /app/app.jar
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
