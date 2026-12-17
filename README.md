# petsalud_backend

Spring Boot backend for a pet health clinic ("PetSalud"). Manages clients, pets, appointments, medical records, products/inventory, sales, notifications, and reports, secured with JWT.

## Stack

- Java 17, Spring Boot 4.2.0, Maven
- Spring Data JPA + MySQL, Lombok
- Spring Security + JWT (jjwt 0.13, HS256)
- Spring HATEOAS, springdoc-openapi (Swagger UI)

## Prerequisites

- JDK 17 (e.g. `~/.jdks/corretto-17.0.21.1`)
- MySQL 8 (or Docker)

## Setup

1. Copy `.env.example` to `.env` and fill in the values:

   ```bash
   cp .env.example .env
   ```

   `JWT_SECRET` must be at least 32 bytes (e.g. a 64-char hex string).

2. Start MySQL — either locally or via Docker:

   ```bash
   docker compose up -d db
   ```

3. Run the app:

   ```bash
   JAVA_HOME=/home/kaii/.jdks/corretto-17.0.21.1 PATH=/home/kaii/.jdks/corretto-17.0.21.1/bin:$PATH ./mvnw spring-boot:run
   ```

   The app listens on `http://localhost:8080`.

## API docs

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

## Build & test

```bash
# compile
JAVA_HOME=/home/kaii/.jdks/corretto-17.0.21.1 PATH=/home/kaii/.jdks/corretto-17.0.21.1/bin:$PATH ./mvnw -q -DskipTests compile

# tests (JUnit 6 + Mockito + AssertJ)
./mvnw -q test

# verify (tests + JaCoCo coverage check: 80% line coverage on service/*)
./mvnw verify
```

## Project layout

```
src/main/java/com/duoc/petsalud_backend/
├── controller/    # REST endpoints (HATEOAS EntityModel responses)
├── service/       # business logic, guards, audit timestamps
├── repository/    # JpaRepository per entity
├── entity/        # JPA entities + enums
├── dto/           # request/response records
├── security/      # JWT filter, UsuarioDetails, RolHierarchy, SecurityConfig
└── exception/     # ResourceNotFoundException + GlobalExceptionHandler
```
