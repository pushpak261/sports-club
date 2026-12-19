# SportsHub

SportsHub is a sports store with a React storefront and a Spring Boot API backed by MySQL. Customers can browse products, place orders and look up past purchases.

[![Checkout tests](https://github.com/pushpak261/sports-club-deployed/actions/workflows/checkout-tests.yml/badge.svg)](https://github.com/pushpak261/sports-club-deployed/actions/workflows/checkout-tests.yml)

## Checkout and inventory

[Order service](src/main/java/com/ecommerce/sportshub/service/impl/OrderItemServiceImpl.java) · [JUnit and Mockito tests](src/test/java/com/ecommerce/sportshub/service/impl/CheckoutTest.java) · [CI runs](https://github.com/pushpak261/sports-club-deployed/actions/workflows/checkout-tests.yml)

The server prices every line from the catalog. For two lines with quantities 2 and 1 at 12.35 each, the service saves **37.05** even if the browser sends 0.01. The test captures the order passed to the repository and checks that both lines reference it. A missing product or insufficient stock rejects the entire cart.

Each distinct product is locked in ascending ID order using a pessimistic write lock. Duplicate cart lines are aggregated for the stock check. Stock and the order are committed in the same transaction; an unavailable line returns HTTP 409 and rolls back earlier reservations.

### Verify the behavior

```bash
mvn -Dtest=CheckoutTest,RegistrationTest,AccessControlTest,InventoryIntegrationTest test
```

The database suite runs against H2 by default and MySQL 8 in CI. It submits 40 checkouts for 10 units across eight threads and asserts exactly 10 orders, 10 items, correct catalog totals and zero remaining stock. It also checks rollback when a later cart line cannot be filled. MVC tests exercise guest, customer and admin access; a registration test checks that a submitted ADMIN role cannot elevate a customer.

| Endpoint | Access | Behavior |
| --- | --- | --- |
| `GET /product/{id}/stock` | Public | Current available quantity, bypassing catalog cache |
| `PUT /product/{id}/stock?quantity=10` | Admin | Set a verified absolute inventory count |
| `POST /order/create` | Signed-in customer | Reserve units and save order atomically |

New and existing products start with zero available stock after the schema update. An existing, trusted administrator must set actual counts before checkout is usable. Public registration always creates a USER account. Stock is currently managed through the API; there is no storefront stock editor yet.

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
| Repeated product lookups during checkout | Aggregate duplicate quantities and lock each distinct product once, ordered by ID. This trades a batch query for serialized writes to prevent overselling. | [Order service](src/main/java/com/ecommerce/sportshub/service/impl/OrderItemServiceImpl.java) |
| Customer history retrieval | JPQL fetch joins load customer address, order items and associated products in a single query. | [User repository](src/main/java/com/ecommerce/sportshub/repository/UserRepo.java) |
| Read-heavy product and category data | Caffeine in-process cache with a 200-entry limit per cache, 10-minute write expiry and invalidation on writes. | [Cache configuration](src/main/java/com/ecommerce/sportshub/config/CacheConfig.java) |
| Large order histories | Composable status, date and item-ID filters using Spring Data Specifications and bounded pagination. | [Order specification](src/main/java/com/ecommerce/sportshub/specification/OrderItemSpecification.java) |
| Database access | Index definitions on products, users and order items; evaluate with EXPLAIN on representative data before claiming latency gains. | [SQL definitions](src/main/resources/data.sql) |
| Resource-constrained hosting | Multi-stage Java 21 Docker build and explicit JVM memory configuration. | [Dockerfile](Dockerfile) |

### What still needs testing

The API runs as a single Spring Boot application. Each instance keeps its own Caffeine cache, so an update on one instance can leave another serving an old price until expiry. A useful integration test would update a product through one instance and read it through a second.

Payment capture, cancellation/restocking, duplicate checkout retries, account-level authorization and versioned schema migrations remain future work. The integration tests cover rollback on a rejected cart line, not every possible database failure. No production traffic or load-test throughput is claimed.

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

Point the React client at your local API before placing a test order.

## Author

Pushpak Rajendra Pandharpatte · [GitHub](https://github.com/pushpak261)
