#!/bin/sh
# Run only the two-buyer checkout scenario. Never inherit a shared test database.
set -eu
cd "$(dirname "$0")/.."
for setting in SPORTSHUB_TEST_DB_URL SPORTSHUB_TEST_DB_USER SPORTSHUB_TEST_DB_PASSWORD \
               SPORTSHUB_TEST_DRIVER SPORTSHUB_TEST_DIALECT; do
    if printenv "$setting" >/dev/null; then
        printf 'Refusing to run with %s set. Use a clean shell for the in-memory test.\n' "$setting" >&2
        exit 2
    fi
done

exec ./mvnw -B -Dtest='InventoryIntegrationTest#competingCartsInReverseOrderCommitOnlyOneCompleteReservation' test
