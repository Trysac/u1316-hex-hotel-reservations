# hex-hotel-reservations

Hotel reservations with hexagonal architecture and DDD, published as the Maven artifact
`io.github.trysac:hex-hotel-reservations` (Java 21, MIT licence).

## Why

Booking systems double-book rooms or leave half-finished reservations when a payment step
fails. This project models availability as aggregate invariants and runs payment as a saga that
always ends completed or compensated.

## What is inside

- A pure-Java domain: `Room` and `Reservation` aggregates, immutable value objects, sealed
  domain events and typed errors with stable machine-readable codes.
- Use cases `ReserveRoom`, `CancelReservation` and `ConfirmPayment` behind the ports
  `ReservationRepository`, `RoomRepository` and `PaymentGateway`.
- A compensating payment saga (hold room, charge, confirm) proven over 200 seeded runs with a
  failure injected at each step.
- Adapters: a REST API under `/reservations`, in-memory and PostgreSQL persistence, and an
  in-memory payment gateway.
- ArchUnit tests that keep the dependency arrows pointing inward.

## How to verify

```bash
mvn test
java scripts/Check.java
```

The PostgreSQL adapter test starts a Testcontainers container when Docker is available and skips
with a visible warning otherwise.

## Documentation

- [dominio.md](dominio.md) - glossary, aggregates, invariants, context map.
- [ARCHITECTURE.md](ARCHITECTURE.md) - layers, rules and decisions.
- [decisions/](decisions/) - architecture decision records.

## Licence

MIT
