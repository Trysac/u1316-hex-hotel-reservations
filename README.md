# hex-hotel-reservations

[![CI](https://github.com/Trysac/u1316-hex-hotel-reservations/actions/workflows/ci.yml/badge.svg)](https://github.com/Trysac/u1316-hex-hotel-reservations/actions)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)

Hotel reservations with hexagonal architecture and DDD: `Reservation` and `Room` aggregates,
availability invariants and a payment saga with compensation.

Booking systems double-book rooms or leave half-finished reservations when a payment step fails.
This library models availability as aggregate invariants and runs payment as a saga that always
ends `COMPLETED` or `COMPENSATED`.

## Features

**Aggregates.** `Room.book(Stay)` throws `OverlappingStayException` when the stay overlaps a stay
that already holds the room. A `Stay` runs from check-in (inclusive) to check-out (exclusive), so
`2027-03-01` to `2027-03-03` and `2027-03-02` to `2027-03-04` overlap, while a check-out on
`2027-03-03` and a check-in on `2027-03-03` do not. `Room.release(Stay)` drops a hold and is a
no-op when the room is not held for that stay.

**Reservation lifecycle.** `Reservation` moves only `PENDING` -> `CONFIRMED` -> `CHECKED_IN` ->
`CHECKED_OUT`, or `PENDING`/`CONFIRMED` -> `CANCELLED`; every other transition throws
`IllegalReservationTransitionException`. Aggregates collect the sealed domain events
`DomainEvent.RoomHeld`, `RoomReleased`, `ReservationConfirmed` and `ReservationCancelled`.

**Use cases.** `ReserveRoom`, `CancelReservation`, `ConfirmPayment` and `GetReservation` depend
only on the outbound ports `RoomRepository`, `ReservationRepository` and `PaymentGateway`
(`application.port`).

**Payment saga.** `PaymentSaga.run(reservation, amount)` runs `HOLD_ROOM`, `CHARGE`, `CONFIRM`
and returns `Result(outcome, failedStep, chargeId, failureMessage)`. A failure at any step refunds
the charge, releases the hold and cancels the reservation, so the run returns `COMPENSATED`
instead of throwing.

**Adapters.** A Spring MVC controller under `/reservations`, in-memory
`InMemoryRoomRepository` / `InMemoryReservationRepository` / `InMemoryPaymentGateway`, and
`PostgresReservationRepository` over `JdbcTemplate` with the schema in
`PostgresReservationRepository.SCHEMA_SQL`.

**Wiring.** `CompositionRoot.inMemory()` assembles the in-memory stack and returns a
`CompositionRoot.App` record (`rooms`, `reserveRoom`, `cancelReservation`, `confirmPayment`,
`getReservation`, `controller`). Pass your own adapters to the use cases to replace any of them.

### REST endpoints

| Endpoint | Success | Errors |
| --- | --- | --- |
| `POST /reservations` | `201` with the reservation | `409` overlapping stay, `404` unknown room, `400` invalid input |
| `POST /reservations/{id}/payment` | `200` with `COMPLETED` or `COMPENSATED` | `404` unknown reservation, `400` invalid input |
| `POST /reservations/{id}/cancel` | `200` with the cancelled reservation | `404` unknown reservation, `400` malformed id |
| `GET /reservations/{id}` | `200` with the reservation | `404` unknown reservation, `400` malformed id |

### Errors

Every error extends `HexHotelException` and carries a stable `code()`:

| Exception | Code | Raised when |
| --- | --- | --- |
| `NotFoundException` | `NOT_FOUND` | a room or reservation id is unknown |
| `OverlappingStayException` | `OVERLAPPING_STAY` | a stay overlaps an active reservation, in `ReserveRoom`, `Room.book` or the PostgreSQL exclusion constraint |
| `IllegalReservationTransitionException` | `ILLEGAL_RESERVATION_TRANSITION` | a status change outside the lifecycle |
| `PaymentFailedException` | `PAYMENT_FAILED` | a payment adapter cannot complete a charge |

### Limits

- `RoomId` and `ReservationId`: non-blank, at most 64 characters.
- Guest name: non-blank after trimming, at most 100 characters.
- `Money`: amount from `0` to `1_000_000_000` in the smallest currency unit; currency exactly
  three uppercase letters.
- `Stay`: check-out strictly after check-in.
- In-memory adapters keep at most `10_000` entries and evict the eldest beyond that
  (`MAX_ENTRIES`, `MAX_CHARGES`).
- Error messages avoid guest data; the controller truncates an unparseable date to its first 30
  characters.

## Requirements

- Java 21
- Maven (the quality gates run with `java scripts/Check.java`)
- Docker, optional: only the PostgreSQL adapter test uses it and it skips with a warning without
  Docker.

## Install

The artifact is not on Maven Central yet. Build it from the source (Java 21, Maven 3.9):

```bash
git clone https://github.com/Trysac/u1316-hex-hotel-reservations
cd u1316-hex-hotel-reservations
mvn install -DskipTests
```

```xml
<dependency>
  <groupId>io.github.trysac</groupId>
  <artifactId>hex-hotel-reservations</artifactId>
  <version>0.1.0</version>
</dependency>
```

## Usage

With `CompositionRoot`, `Room` and `RoomId` from `io.github.trysac.hex_hotel_reservations.bootstrap`
and `.domain`, and `ReservationController` from `.adapters.web`:

```java
CompositionRoot.App app = CompositionRoot.inMemory();
app.rooms().save(new Room(RoomId.of("deluxe-1")));
var created = app.controller().create(new ReservationController.CreateReservationRequest(
    "deluxe-1", "2027-03-01", "2027-03-03", "Ada Lovelace"));
var payload = (ReservationController.ReservationResponse) created.getBody();
var paid = (ReservationController.PaymentResponse) app.controller()
    .pay(payload.id(), new ReservationController.PaymentRequest(12000, "EUR")).getBody();
System.out.println(paid.outcome()); // COMPLETED
```

## How to verify

```bash
mvn test
java scripts/Check.java
```

`mvn test` runs the JUnit 5 suite; the PostgreSQL adapter test starts a Testcontainers container
when Docker is available and skips with a visible warning otherwise. `java scripts/Check.java`
runs every gate (format, lint, tests with coverage, documentation, secret scan, dependency scan).

## Documentation

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) - the layers, the dependency rules and the design
  decisions.
- [docs/PROJECT.md](docs/PROJECT.md) - objective, scope and out-of-scope.
- [docs/TESTING.md](docs/TESTING.md) - the test classes that exist and what they cover.
- [docs/SECURITY.md](docs/SECURITY.md) - the threat model, defended and not defended.
- [docs/STACK.md](docs/STACK.md) - tools used and discarded.

The threat model and the vulnerability reporting process are in
[docs/SECURITY.md](docs/SECURITY.md).

## License

MIT
