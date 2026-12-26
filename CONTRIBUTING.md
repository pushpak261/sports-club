# Contributing to Sports Club

## Reproduce a checkout problem

Use JDK 21. From a clean shell at the repository root, run the two-buyer scenario:

```sh
./ops/check-checkout.sh
```

The script refuses to run if a test database setting is present. It runs just one integration test using the Maven wrapper and an in-memory H2 database. The first run downloads Maven and the project dependencies. A successful run reports one test with no failures. On Windows, use a clean shell and run `mvnw.cmd -B -Dtest="InventoryIntegrationTest#competingCartsInReverseOrderCommitOnlyOneCompleteReservation" test`.

To run all inventory cases instead:

```sh
./mvnw -B -Dtest=InventoryIntegrationTest test
```

Do not set the `SPORTSHUB_TEST_DB_*` variables to a shared or production database. The tests recreate the schema and delete data. The [checkout workflow](.github/workflows/checkout-tests.yml) also runs the suite against a disposable MySQL 8 instance.

In the [targeted test](src/test/java/com/ecommerce/sportshub/service/impl/InventoryIntegrationTest.java), the two buyers request the same two products in opposite orders. There are two balls and one racket. Either buyer can win, but only one complete order may commit. The losing cart must leave the second ball available. No locks are simulated in this test.

## Report a bug or propose a fix

[Report a checkout issue](https://github.com/pushpak261/sports-club/issues/new?template=checkout.md) with the command and observed result.

- Use fictional accounts and products. Include initial stock, cart lines, request order, retry keys and expected versus observed stock, orders and events.
- For a checkout change, add a regression case and describe the result on H2 and, if tested, MySQL. Avoid timing assumptions about which buyer wins.
- Keep credentials, tokens, customer data and database dumps out of issues and pull requests. For a security issue, use a private reporting channel rather than a public issue.
