# Operations walkthrough

The Compose profile is deliberately local and disposable. It uses MySQL 8, Redis 7, Kafka 3.9, Prometheus and Grafana. Never run the fixture script against an existing catalog.

## Start a fresh stack

Create a local `.env` (ignored by Git) with distinct test-only values for MYSQL_PASSWORD, MYSQL_ROOT_PASSWORD, JWT_SECRET (32+ characters), GRAFANA_PASSWORD and SPORTS_CHECKOUT_LIMIT=500. For CI, environment variables serve the same purpose.

```bash
printf 'setup-placeholder' > ops/metrics-token.txt
docker compose up -d --build mysql redis kafka api
python3 ops/smoke.py
docker compose up -d prometheus grafana
```

The smoke script registers synthetic accounts and provisions a trusted administrator through the disposable database. It inserts one test product, checks the Redis cache, replays an order, cancels it twice, verifies stock, waits for Kafka projection, tests Redis quota rejection and provisions a short-lived local metrics scrape file. In the application's current JWT design tokens expire after six months; delete these test tokens and destroy the stack when done.

Open Prometheus on http://127.0.0.1:9090 and Grafana on http://127.0.0.1:3001. The dashboard shows HTTP requests, 5xx rate, checkout mean latency, outbox backlog, heap usage and active connections. The scrape endpoint requires a trusted admin token; it is not public.

## Reproduce benchmark

```bash
set -a
source ops/benchmark.env
set +a
docker run --rm --network host -v "$PWD/benchmarks:/benchmarks:ro" \
  -e CUSTOMER_TOKEN -e PRODUCT_ID -e RUN_ID=local-$(date +%s) \
  grafana/k6:0.57.0 run /benchmarks/checkout.js
```

80 iterations, four virtual users, two HTTP calls per iteration. A successful run has 160 HTTP requests, 80 accepted new orders and 80 matching receipts. The test threshold is p95 below 1 second; this budget is a test criterion, not a production SLA. Use CI logs for measured numbers. The fixture has 100 stock before the benchmark, so the expected final stock is 20.

```bash
docker compose down -v
rm -f ops/metrics-token.txt ops/benchmark.env
```

## Deployment

Build and push the API image to your chosen container registry. Render the base manifests with `kubectl kustomize ops/k8s`. Set the Deployment image to the registry digest and create a Kubernetes Secret named `sportshub-platform` with DATABASE_URL, DATABASE_USERNAME, DATABASE_PASSWORD, JWT_SECRET, REDIS_HOST, REDIS_PASSWORD and KAFKA_BOOTSTRAP_SERVERS. Supply TLS and authentication configuration appropriate for the external infrastructure before exposing the application. The manifests include probes, two replicas, resource limits and a disruption budget.

For a fresh database, the platform profile applies Flyway V1/V2 and validates JPA mappings. For a legacy deployment, take a backup and reconcile the existing schema, including ordinal enums, indexes and stock fields, before explicitly baselining; do not blindly apply V1. The legacy profile intentionally remains compatible with existing deployments. No actual cloud account or live cluster was changed.
