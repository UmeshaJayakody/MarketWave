# syntax=docker/dockerfile:1.7
# One Dockerfile for every backend module:
#   docker build --build-arg MODULE=services/identity-service -t marketwave/identity-service backend
# Stage 1 builds the module (and the platform libraries it needs), stage 2 splits the Spring
# Boot jar into layers, stage 3 copies them so dependency layers stay cached between builds.

FROM maven:3.10.0-eclipse-temurin-21-noble AS build
WORKDIR /workspace
COPY . .
ARG MODULE
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -pl "${MODULE}" -am package -DskipTests \
 && cp "${MODULE}"/target/*.jar /workspace/app.jar

FROM eclipse-temurin:21.0.12.1_1-jre-alpine AS layers
WORKDIR /layers
COPY --from=build /workspace/app.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extracted

FROM eclipse-temurin:21.0.12.1_1-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=layers /layers/extracted/dependencies/ ./
COPY --from=layers /layers/extracted/spring-boot-loader/ ./
COPY --from=layers /layers/extracted/snapshot-dependencies/ ./
COPY --from=layers /layers/extracted/application/ ./
USER app
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError -XX:+UseSerialGC"
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
