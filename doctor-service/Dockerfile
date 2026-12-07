FROM maven:3.9.9-eclipse-temurin-21-alpine AS build

WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN mvn -B package

FROM eclipse-temurin:21-jre-alpine AS runtime

WORKDIR /app
RUN apk add --no-cache curl \
    && mkdir -p /app/data \
    && chown -R 10001:10001 /app
COPY --from=build --chown=10001:10001 /workspace/target/doctor-service-0.0.1-SNAPSHOT.jar /app/app.jar

USER 10001:10001
EXPOSE 8083
VOLUME ["/app/data"]
ENTRYPOINT ["java", "-jar", "/app/app.jar"]