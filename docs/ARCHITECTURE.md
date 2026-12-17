# Architecture

## Layers

The build is a single Maven module, so the hexagonal layers are top-level packages under
`io.github.trysac.hex_hotel_reservations`:

| Package | Role | May import |
| --- | --- | --- |
| `domain` | `Room` and `Reservation` aggregates, the `Stay`, `Money`, `RoomId` and `ReservationId` value objects, `ReservationStatus`, the sealed `DomainEvent` interface and the errors rooted at `HexHotelException`. | JDK only. |
| `application` | Use cases `ReserveRoom`, `CancelReservation`, `ConfirmPayment`, `GetReservation`; `PaymentSaga`; the outbound ports `ReservationRepository`, `RoomRepository`, `PaymentGateway` in `application.port`. | Domain only. |
| `adapters` | Inbound REST (`web.ReservationController`, Spring MVC under `/reservations`); outbound persistence (`persistence.InMemoryRoomRepository`, `persistence.InMemoryReservationRepository`, `persistence.PostgresReservationRepository`) and payment (`payment.InMemoryPaymentGateway`). | Application and domain. |
| `bootstrap` | `CompositionRoot`, the only place where adapters meet use cases. | Everything. |

Dependencies always point inward. ArchUnit (`archunit-junit5`, test scope) checks the layer
rules in the test suite.

## Design decisions

- **Single module, layered packages.** The build file is fixed to one Maven module, so the layers
  are packages rather than modules.
- **Chosen adapters.** Inbound: Spring MVC REST under `/reservations` (`201` on creation, `409` on
  an overlapping stay, `404` on an unknown aggregate, `400` on invalid input). Outbound
  persistence: in-memory adapters with a bounded store for tests and embedding, and a PostgreSQL
  adapter for production. Outbound payment: an in-memory gateway, because real payment providers
  are out of scope; the port keeps a real one pluggable.
- **Event handling.** Aggregates raise the sealed `DomainEvent` records `RoomHeld`, `RoomReleased`,
  `ReservationConfirmed` and `ReservationCancelled`, collect them in an immutable list exposed by
  `events()`, and the mutating caller consumes them synchronously. There is no outbox or broker;
  adding one means a new outbound port plus an adapter, not a domain change.
- **Payment saga.** `PaymentSaga.run` executes `HOLD_ROOM`, `CHARGE`, `CONFIRM`. Any failure
  compensates the earlier steps in reverse (refund the charge, release the hold, cancel the
  reservation), so a run always ends `COMPLETED` or `COMPENSATED` with no held room and no charge
  left.
- **Concurrency.** `ReserveRoom` holds the reservation repository's monitor around the
  availability check and the save, which makes the in-memory adapters atomic; the PostgreSQL
  adapter gets the same guarantee from the `no_overlap` exclusion constraint over
  `daterange(check_in, check_out, '[)')` and maps `DataIntegrityViolationException` to
  `OverlappingStayException`.
- **Bounded in-memory stores.** `InMemoryRoomRepository` and `InMemoryReservationRepository` cap
  at `MAX_ENTRIES = 10_000`, `InMemoryPaymentGateway` at `MAX_CHARGES = 10_000`, evicting the
  eldest entry beyond the cap.

## Testing strategy

- Domain and application tests use no Spring and no container; the application tests use
  hand-written fakes of the ports (`TestDoubles`).
- The payment saga is exercised over 200 seeded runs with failures injected at each of its three
  steps.
- `PostgresReservationRepositoryTest` runs against a Testcontainers `postgres:16-alpine` and skips
  with a visible warning when Docker is missing.
- ArchUnit rules enforce the layer table above.
