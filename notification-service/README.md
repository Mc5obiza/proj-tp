# Notification Service

## Build the Docker image

From the project root, run:

```powershell
docker build -t notification-service:local .
```

The image is built with Java 21. The credential-bearing configuration at `src/main/java/com/medapp/notification/config/application.yml` is excluded from the Docker build context, so it is not copied into an image layer.

## Run the service

Mount the configuration file read-only at Spring Boot's external configuration location. In PowerShell:

```powershell
$configPath = (Resolve-Path '.\src\main\java\com\medapp\notification\config\application.yml').Path
docker run --rm -p 8085:8085 --mount "type=bind,source=$configPath,target=/app/config/application.yml,readonly" notification-service:local
```

Keep credentials out of the Dockerfile and image. Use a securely managed configuration file or secret store for deployments, and rotate any credentials that have been committed or otherwise exposed.

The application also depends on services such as Redis, RabbitMQ, Eureka, and SMTP. Configure their addresses so they are reachable from the container; `localhost` inside the container refers to the container itself, not the host or another container.