# Testing

## Running

```sh
mvn test                  # JUnit 5 suite
java scripts/Check.java   # every gate, as CI and the factory run it
```

`mvn test` runs the suite. `PostgresReservationRepositoryTest` is annotated
`@Testcontainers(disabledWithoutDocker = true)`: it starts `postgres:16-alpine` when Docker is
available and is skipped otherwise, so the suite passes offline.

## Policy

- Tests assert observable effects: returned values, the `PaymentSaga.Outcome`, thrown exceptions
  and their `code()` and message.
- Application tests use hand-written fakes of the ports (`TestDoubles.FakeRoomRepository`,
  `TestDoubles.FakeReservationRepository`, `TestDoubles.FakePaymentGateway`); no Spring context
  and no container is started for them.
- The payment saga is exercised over 200 seeded runs with a failure injected at each of its three
  steps; every run must end `COMPLETED` or `COMPENSATED`, and a compensated run must leave no held
  room and no charge behind.
- The domain and application layers are tested without Spring; only the PostgreSQL adapter test
  needs an external service.
- ArchUnit rules check the layer rules of `docs/ARCHITECTURE.md` from the same suite.

## Tiers

- Local tier: every test that needs no external service, including `PaymentSagaTest` and the
  ArchUnit rules. This is what `mvn test` runs offline.
- Docker-gated tier: `PostgresReservationRepositoryTest`, skipped with a visible warning when
  Docker is missing.

## Layout

Tests live in `src/test/java/` and mirror the package of the code they cover:

- `io.github.trysac.hex_hotel_reservations.application.PaymentSagaTest` - covers
  `PaymentSaga.run`: a run where every step succeeds returns `COMPLETED`, and runs with a failure
  injected at `HOLD_ROOM`, `CHARGE` or `CONFIRM` return `COMPENSATED` with no held room and no
  charge left.
- `io.github.trysac.hex_hotel_reservations.adapters.persistence.PostgresReservationRepositoryTest` -
  covers `PostgresReservationRepository` against a Testcontainers PostgreSQL:
  `savesAndFindsAReservation` (upsert, then read back status and guest name),
  `findsOverlappingStaysAndSkipsCancelledOnes` (overlap query ignores `CANCELLED`),
  `rejectsSavingAnOverlappingActiveStayAtomically` (the `no_overlap` constraint raises
  `OverlappingStayException` with code `OVERLAPPING_STAY` and stores nothing) and `unknownIdIsEmpty`.
