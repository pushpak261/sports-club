# SportsHub — Sports E-commerce Application

A full-stack sports commerce project with a Java/Spring Boot backend and React frontend. This repository contains the application source, build configuration and deployment manifests.

## Checkout correctness

[Order service](src/main/java/com/ecommerce/sportshub/service/impl/OrderItemServiceImpl.java) · [JUnit and Mockito tests](src/test/java/com/ecommerce/sportshub/service/impl/CheckoutTest.java) · [CI runs](https://github.com/pushpak261/sports-club-deployed/actions/workflows/checkout-tests.yml)

The server prices every line from the catalog. For two lines with quantities 2 and 1 at 12.35 each, the service saves **37.05** even if the browser sends 0.01. The test captures the order passed to the repository and checks that both lines reference it. A missing product aborts the order before save.

Run `mvn -Dtest=CheckoutTest test` with Java 21 and Maven. The suite uses mocked repositories and requires no database. Payment capture and database rollback need separate integration tests.

## Features

- Account registration and authentication using Spring Security and JWT components.
- Product and category management, customer addresses and order workflows.
- Layered REST API with controllers, DTOs, services, repositories and centralized exception handling.
- MySQL persistence through Spring Data JPA.
- React frontend with routing and PayPal UI dependencies.
- Docker configuration and Render deployment manifest. Caffeine caching and Spring Boot Actuator dependencies are included.

## Architecture

```mermaid
flowchart LR
  UI[React client] --> API[Spring Boot REST API]
  API --> S[Service layer]
  S --> R[Spring Data repositories]
  R --> DB[(MySQL)]
```

## Engineering decisions

| Challenge | Implemented approach | Evidence |
| --- | --- | --- |
| Repeated product lookups during checkout | Collect distinct product IDs and retrieve them in one repository call before constructing order items. For 10 distinct IDs this changes the repository-call pattern from 10 calls to 1 (90% fewer calls in that illustration, not a measured latency improvement). | [Order service](src/main/java/com/ecommerce/sportshub/service/impl/OrderItemServiceImpl.java) |
| Customer history retrieval | JPQL fetch joins load customer address, order items and associated products in a single query. | [User repository](src/main/java/com/ecommerce/sportshub/repository/UserRepo.java) |
| Read-heavy product and category data | Caffeine in-process cache with a 200-entry limit per cache, 10-minute write expiry and invalidation on writes. | [Cache configuration](src/main/java/com/ecommerce/sportshub/config/CacheConfig.java) |
| Large order histories | Composable status, date and item-ID filters using Spring Data Specifications and bounded pagination. | [Order specification](src/main/java/com/ecommerce/sportshub/specification/OrderItemSpecification.java) |
| Database access | Index definitions on products, users and order items; evaluate with EXPLAIN on representative data before claiming latency gains. | [SQL definitions](src/main/resources/data.sql) |
| Resource-constrained hosting | Multi-stage Java 21 Docker build and explicit JVM memory configuration. | [Dockerfile](Dockerfile) |

### Trade-offs and next steps

- The application uses a layered monolith rather than claiming a microservice architecture. This keeps local development straightforward; service boundaries can evolve if scaling needs justify it.
- In-process caching is suitable for a single application instance. A multi-instance deployment would need a deliberate cache consistency strategy.
- The repository includes Spring Security and method-level role checks. Additional authorization and integration tests are necessary before production use.
- Future work includes repeatable database migration tooling, load tests, and integration tests against an isolated MySQL instance. No unmeasured performance or availability claims are made.

## Repository structure

| Path | Purpose |
| --- | --- |
| `src/main/java/com/ecommerce/sportshub/` | Backend API, services, security, persistence and configuration |
| `src/main/resources/` | Application configuration and SQL resources |
| `src/test/` | Backend test sources |
| `client/` | React frontend |
| `pom.xml` | Maven build and backend dependencies |
| `Dockerfile`, `render.yaml` | Container and deployment configuration |

## Getting started locally

Prerequisites: Java 21, a compatible Node.js/npm installation, and a local MySQL database.

```bash
git clone https://github.com/pushpak261/sports-club-deployed.git
cd sports-club-deployed
```

Configure database connectivity and application authentication settings for your own local environment before starting the API. Do not commit real credentials or reuse production secrets.

Start the backend using the Maven wrapper:

```bash
./mvnw spring-boot:run
```

On Windows use `mvnw.cmd spring-boot:run`.

In another terminal, install and start the frontend:

```bash
cd client
npm ci
npm start
```

Check the client API configuration points to your local backend. Deployment manifests are included, but the current availability of a hosted instance is not asserted here.

## Author

Pushpak Rajendra Pandharpatte · [GitHub](https://github.com/pushpak261)
