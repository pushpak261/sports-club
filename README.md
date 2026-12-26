# Sports Club

[Try the interactive browser demo](https://pushpak261.github.io/pushpak261/#sports-club) — a simplified client-side simulation with fictional data; the real backend runs locally.

A sports commerce application: React storefront, Java 21 / Spring Boot API and MySQL. Customers browse products and place cash-on-delivery orders; administrators manage the catalog, inventory and fulfillment.

[![Checkout tests](https://github.com/pushpak261/sports-club/actions/workflows/checkout-tests.yml/badge.svg)](https://github.com/pushpak261/sports-club/actions/workflows/checkout-tests.yml)

## Checkout design

A request must not oversell inventory or reserve stock twice when a customer retries after a timeout.

- The server ignores the browser's total and computes line prices from the catalog.
- Cart quantities are aggregated by product ID. The service locks product rows in ID order and writes the reservation, order and outbox event in one transaction.
- An optional `Idempotency-Key` scopes retries to a customer. A user-row lock serializes concurrent attempts from that customer, and a unique database constraint protects the key. Reusing it for a different cart returns 409.
- Customers may cancel their own pending or confirmed order items. A locked item and its reservation flag ensure that retrying cancellation restores inventory only once. Legacy items that never reserved stock do not increase inventory.
- Fulfillment transitions are constrained. Returns do not automatically restock until a physical return has been verified.

[Checkout service](src/main/java/com/ecommerce/sportshub/service/impl/OrderItemServiceImpl.java) · [Integration tests](src/test/java/com/ecommerce/sportshub/service/impl/InventoryIntegrationTest.java) · [Reproduce a checkout bug](CONTRIBUTING.md)

```mermaid
flowchart TD
    React[React client] --> API[Spring Boot API]
    API --> Redis[(Redis cache and limit)]
    API --> DB[(MySQL)]
    DB --> Relay[Outbox relay]
    Relay --> Kafka[Kafka order events]
    Kafka --> Consumer[Event projection]
    Consumer --> DB
    API --> Prom[Prometheus]
    Prom --> Grafana[Grafana]
```

## Engineering choices

| Concern | Implementation |
| --- | --- |
| Concurrent buyers | JPA pessimistic write locks and atomic inventory updates |
| Retry safety | Customer-scoped idempotency key, canonical cart hash, database unique constraint |
| Asynchronous events | Transactional outbox, Kafka acknowledgment before marking sent, replay-safe event projection |
| Read-heavy catalog | Caffeine locally; optional Redis shared cache with TTL and transaction-aware eviction |
| Traffic protection | Redis Lua fixed-window checkout limit per authenticated customer |
| Access control | JWT and Spring Security; public registration always creates a customer; administrator-only stock changes |
| Order history | Fetch joins; status, date and ID filters with bounded pagination |
| Operations | Actuator, Prometheus metrics, Grafana dashboard, Docker Compose and Kubernetes manifests |
| Schema evolution | Flyway migrations on the platform profile; Hibernate validation instead of auto-DDL |

The event relay delivers at least once, not exactly once. A crash between Kafka acknowledgment and the database commit can cause a duplicate; the consumer persists the event ID as its primary key. The projection is an audit/read model, not payment capture or an external notification service.

## Run the tests

For a single checkout race with no external database, run `./ops/check-checkout.sh` with JDK 21 in a clean shell. Two buyers compete for one racket. Exactly one order should commit, leaving one ball in stock. [Expected results and Windows instructions](CONTRIBUTING.md) · [Report a checkout problem](https://github.com/pushpak261/sports-club/issues/new?template=checkout.md)

For the broader suite, use Java 21 and Maven:

```bash
mvn -B -Dtest=CheckoutTest,RegistrationTest,AccessControlTest,InventoryIntegrationTest,RedisCheckoutLimitTest test
```

The integration suite submits 40 purchase attempts for 10 units with eight concurrent workers and checks that 10 orders commit, 30 are rejected and inventory is zero. It also covers rollback, concurrent retries, cancellation, cross-account access and event replay. It checks that a retry with reordered or split lines returns the original order, the same key can be used by different customers, and competing carts in opposite product order reserve stock for only one complete order. CI runs the database suite against MySQL 8 as well as H2.

The platform workflow boots a disposable MySQL/Redis/Kafka stack, checks Flyway, cache eviction, rate limiting, authorization, outbox delivery, Prometheus and Grafana, runs a k6 retry benchmark and renders Kubernetes configuration. See [CI results](https://github.com/pushpak261/sports-club/actions/workflows/checkout-tests.yml) for execution status.

## Run locally

Use the default profile with a local MySQL database and configure `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD` and a strong `JWT_SECRET` (at least 32 characters). This profile uses Caffeine and Hibernate schema updates; Redis and Kafka polling are disabled. The outbox still records events.

```bash
./mvnw spring-boot:run
cd client
npm ci --legacy-peer-deps
npm start
```

Use a separate terminal for the client. Set `REACT_APP_API_URL` if your API is not at http://localhost:2424.

### Platform profile

[Operations guide](ops/README.md) contains a disposable stack walkthrough, benchmark reproduction and deployment configuration. Do **not** point Flyway at an existing production schema without a reviewed migration plan and backup. New stock starts at zero; an administrator must enter verified quantities before checkout.

| Endpoint | Access |
| --- | --- |
| GET /product/{id}/stock | Public |
| PUT /product/{id}/stock?quantity=10 | Administrator |
| POST /order/create (Idempotency-Key header) | Signed-in user |
| PUT /order/items/{id}/cancel | Item owner |
| GET /actuator/prometheus | Administrator |

## Known limits

- Local Compose provides single-node MySQL, Redis and Kafka. The Kubernetes manifests require externally configured services and secrets; no paid cloud resources are provisioned.
- The Redis limit rejects checkout when Redis is unavailable in platform mode. Fixed windows can allow bursts at window boundaries; the catalog cache can briefly serve stale data during concurrent cache fills. Checkout reads locked database rows, never cached prices.
- Retry keys are retained with orders; deletion/retention policies and outbox archival should be designed for a production system.
- No online payment is collected. Simulated orders are cash-on-delivery only. Returns and physical stock reconciliation are outside the checkout transaction.
- AI assistance was used for parts of implementation, tests and documentation.

Pushpak Rajendra Pandharpatte · [GitHub](https://github.com/pushpak261)

## License

The original project code and documentation are available under the [MIT License](LICENSE). The Maven wrapper scripts (`mvnw` and `mvnw.cmd`) retain their Apache 2.0 notices. Bundled dependencies, generated builds, images, logos and videos are not relicensed by this notice.
