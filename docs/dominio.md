# Domain model (dominio)

## Ubiquitous language

| Term | Meaning |
| --- | --- |
| Room | The aggregate that owns the stays blocking it; it decides availability itself. |
| Stay | An immutable date range from check-in (inclusive) to check-out (exclusive). |
| Hold | A stay that blocks a room; created by `Room.book`, removed by `Room.release`. |
| Reservation | The aggregate representing one guest booking one room for one stay. |
| Guest | The person named on the reservation. |
| Payment saga | The three-step process hold room -> charge -> confirm, with compensation. |
| Compensation | Undoing every step that already succeeded: refund the charge, release the hold, cancel the reservation. |
| Port | An interface the application owns; an adapter implements it. |
| Adapter | An inbound (web) or outbound (persistence, payment) implementation of a port. |
| Composition root | The bootstrap place where adapters are wired to use cases. |

## Aggregates and invariants

### Room

- Identified by an immutable `RoomId`.
- A room is available for a stay when none of its holds overlaps it; two stays overlap when they
  share at least one night, so a check-out on the day of another stay's check-in does not
  overlap.
- `Room.book(stay)` throws `OverlappingStayException` when the stay overlaps an existing hold;
  otherwise it adds the hold and raises a `RoomHeld` event.
- `Room.release(stay)` removes the hold and raises a `RoomReleased` event; releasing a stay that
  is not held is a no-op.

### Reservation

- Identified by an immutable `ReservationId`; holds the `RoomId`, the `Stay`, the guest name and
  the lifecycle state.
- The guest name is trimmed and must be non-blank and at most 100 characters.
- Lifecycle: `PENDING` -> `CONFIRMED` -> `CHECKED_IN` -> `CHECKED_OUT`, plus
  `PENDING`/`CONFIRMED` -> `CANCELLED`. Every other transition throws
  `IllegalReservationTransitionException`.
- `confirm()` raises `ReservationConfirmed`; `cancel()` raises `ReservationCancelled`.

### Value objects

- `Stay` validates that the check-out is strictly after the check-in.
- `Money` validates a non-negative amount and a three-letter uppercase currency code.
- `RoomId` and `ReservationId` validate a non-blank value of at most 64 characters.

## Domain events

`DomainEvent` is a sealed interface of records: `RoomHeld`, `RoomReleased`,
`ReservationConfirmed` and `ReservationCancelled`. Aggregates collect the events they raise and
expose them through `events()`; the caller that mutated the aggregate consumes them
synchronously.

## Context map

```
bootstrap (composition root)
    |
    v
adapters                          application                    domain
  web (REST /reservations)  -->   use cases + ports      <-->   Room, Reservation,
  persistence (in-memory,                                        Stay, Money, events
  PostgreSQL), payment
```

Dependencies always point inward: the domain imports nothing outside the JDK, the application
imports only the domain, adapters implement the ports, and only the bootstrap knows both sides.
ArchUnit tests in `src/test` enforce these rules in every build.
