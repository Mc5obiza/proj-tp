FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B package

FROM eclipse-temurin:21-jre
WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && mkdir -p /app/data \
    && chown -R 10001:10001 /app
COPY --from=build --chown=10001:10001 /build/target/auth-service-0.0.1-SNAPSHOT.jar /app/app.jar
USER 10001:10001

EXPOSE 8082
ENTRYPOINT ["java", "-jar", "/app/app.jar"]