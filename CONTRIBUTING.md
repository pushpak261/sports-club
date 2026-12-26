# Contributing to Sports Club

## Reproduce a checkout problem

Use Java 21 and Maven. From the repository root, run the inventory suite against an isolated in-memory H2 database:

```sh
mvn -B -Dtest=InventoryIntegrationTest test
```

Do not set the `SPORTSHUB_TEST_DB_*` variables to a shared or production database. The tests recreate the schema and delete data. The [checkout workflow](.github/workflows/checkout-tests.yml) also runs the suite against a disposable MySQL 8 instance.

For a targeted run, choose a method in [InventoryIntegrationTest](src/test/java/com/ecommerce/sportshub/service/impl/InventoryIntegrationTest.java):

```sh
mvn -B -Dtest=InventoryIntegrationTest#competingCartsInReverseOrderCommitOnlyOneCompleteReservation test
```

The two buyers request the same two products in opposite orders. There are two balls and one racket. Either buyer can win, but only one complete order may commit. The losing cart must leave the second ball available. No locks are simulated in this test.

## Report a bug or propose a fix

- Use fictional accounts and products. Include initial stock, cart lines, request order, retry keys and expected versus observed stock, orders and events.
- For a checkout change, add a regression case and describe the result on H2 and, if tested, MySQL. Avoid timing assumptions about which buyer wins.
- Keep credentials, tokens, customer data and database dumps out of issues and pull requests. For a security issue, use a private reporting channel rather than a public issue.
