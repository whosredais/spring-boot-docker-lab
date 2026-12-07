# syntax=docker/dockerfile:1
FROM maven:3.9-eclipse-temurin-17@sha256:1a352420f7aba21f5ad08df31bab55f74c013fb491f1ae8ab1dd7ff9ed698584 AS builder
WORKDIR /app
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp dependency:go-offline
COPY src ./src
ARG MAVEN_PROFILE=
RUN --mount=type=cache,target=/root/.m2 \
    if [ -n "$MAVEN_PROFILE" ]; then \
      mvn -B -ntp package -DskipTests -P"$MAVEN_PROFILE"; \
    else \
      mvn -B -ntp package -DskipTests; \
    fi

FROM eclipse-temurin:17-jre-alpine@sha256:2b4113ae80e31f103b284dd3bc3e008add670cf8555417b5b289fa1128f2f0a3 AS runtime
WORKDIR /app
RUN addgroup -S -g 10001 app && adduser -S -u 10001 -G app app
COPY --from=builder --chown=10001:10001 /app/target/demo-0.0.1-SNAPSHOT.jar app.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
