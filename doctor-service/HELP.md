# Read Me First
The following was discovered as part of building this project:

* The original package name 'tn.dev.doctor-service' is invalid and this project uses 'tn.dev.doctor_service' instead.

## Docker

Build the image from the project root:

```sh
docker build -t doctor-service .
```

Run the service with a named volume for its H2 database. This standalone example disables Eureka discovery; set `EUREKA_URL` to a reachable Eureka server instead when discovery is needed.

```sh
docker run --rm --name doctor-service \
  -p 8083:8083 \
  -v doctor-service-data:/app/data \
  -e SPRING_CLOUD_DISCOVERY_ENABLED=false \
  -e JWT_SECRET=replace-with-at-least-32-characters \
  doctor-service
```

The service is available at `http://localhost:8083`, and its public health endpoint is `http://localhost:8083/actuator/health`. The database is stored at `/app/data/doctordb`; use the volume mount to retain it when a container is removed. Provide a `JWT_SECRET` of at least 32 bytes for deployments instead of relying on the development default. To register with Eureka, set `EUREKA_URL` to its `/eureka` endpoint and leave discovery enabled.

# Getting Started

### Reference Documentation
For further reference, please consider the following sections:

* [Official Apache Maven documentation](https://maven.apache.org/guides/index.html)
* [Spring Boot Maven Plugin Reference Guide](https://docs.spring.io/spring-boot/4.2.0/maven-plugin)
* [Create an OCI image](https://docs.spring.io/spring-boot/4.2.0/maven-plugin/build-image.html)
* [Spring Web](https://docs.spring.io/spring-boot/4.2.0/reference/web/servlet.html)
* [Spring Data JPA](https://docs.spring.io/spring-boot/4.2.0/reference/data/sql.html#data.sql.jpa-and-spring-data)
* [Validation](https://docs.spring.io/spring-boot/4.2.0/reference/io/validation.html)
* [OAuth2 Resource Server](https://docs.spring.io/spring-boot/4.2.0/reference/web/spring-security.html#web.security.oauth2.server)
* [Eureka Discovery Client](https://docs.spring.io/spring-cloud-netflix/reference/spring-cloud-netflix.html#_service_discovery_eureka_clients)
* [Spring Boot Actuator](https://docs.spring.io/spring-boot/4.2.0/reference/actuator/index.html)

### Guides
The following guides illustrate how to use some features concretely:

* [Building a RESTful Web Service](https://spring.io/guides/gs/rest-service/)
* [Serving Web Content with Spring MVC](https://spring.io/guides/gs/serving-web-content/)
* [Building REST services with Spring](https://spring.io/guides/tutorials/rest/)
* [Accessing Data with JPA](https://spring.io/guides/gs/accessing-data-jpa/)
* [Validation](https://spring.io/guides/gs/validating-form-input/)
* [Service Registration and Discovery with Eureka and Spring Cloud](https://spring.io/guides/gs/service-registration-and-discovery/)
* [Building a RESTful Web Service with Spring Boot Actuator](https://spring.io/guides/gs/actuator-service/)

### Maven Parent overrides

Due to Maven's design, elements are inherited from the parent POM to the project POM.
While most of the inheritance is fine, it also inherits unwanted elements like `<license>` and `<developers>` from the parent.
To prevent this, the project POM contains empty overrides for these elements.
If you manually switch to a different parent and actually want the inheritance, you need to remove those overrides.

