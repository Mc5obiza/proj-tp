# MedApp API gateway

The gateway serves a small browser interface alongside the service APIs.

## Start the application

Start the discovery server and the auth, doctor, appointment, notification, and gateway services using the project's normal Spring Boot run configuration. Then open `http://localhost:8081/` (or `http://localhost:8081/ui/index.html`) in a browser. The interface uses same-origin requests through the gateway; service-to-service discovery and a shared `JWT_SECRET` must be configured as for the APIs.

## Run with Docker

Build the image from the project root. The build uses Java 21 and runs the Maven test suite before packaging the application:

```powershell
docker build -t api-gateway .
```

Connect the gateway to the Docker network shared by Eureka and the backend services (here, `medapp`). Make sure Eureka is reachable on that network as `eureka`, then run the gateway on port 8081 with the same JWT secret used by the other services:

```powershell
docker run --rm --name api-gateway --network medapp -p 8081:8081 `
  -e EUREKA_URL=http://eureka:8761/eureka `
  -e JWT_SECRET=replace-with-a-shared-secret-of-at-least-32-bytes `
  api-gateway
```

The application defaults to port 8081 (`SERVER_PORT` can change it), and exposes its health endpoint at `http://localhost:8081/actuator/health`. Configure `JWT_SECRET` with a secret of at least 32 UTF-8 bytes and keep it consistent across services; do not use the development default in production. The image runs as a non-root user.

## Interface and access

- Register as a patient or doctor, then sign in. Administrator accounts cannot be created through public registration.
- Find doctors, browse availability, create schedule slots as a doctor or administrator, and reserve or release slots.
- Book, inspect, list, and cancel appointments. The backend remains the source of truth for ownership and role checks.
- Administrator accounts can manage doctor records and view the global notification history with an optional type filter. Other signed-in users see only their own notification history.
- Personal notifications are refreshed every 30 seconds while signed in. Signing out stops polling; expired sessions are cleared when the API returns `401`.

The browser stores the bearer token in `localStorage` for session persistence. Use HTTPS when exposing the gateway outside a trusted local development environment.