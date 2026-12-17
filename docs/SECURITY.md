# Security notes

## Threat model

`io.github.trysac:hex-hotel-reservations` is a Java 21 library whose default wiring is entirely
in memory. It ships an optional Spring MVC inbound adapter (`ReservationController`) and an
optional PostgreSQL outbound adapter (`PostgresReservationRepository`). The library has no
authentication layer of its own.

### Defended

- **Untrusted identifiers.** `RoomId` and `ReservationId` reject null, blank and values longer
  than 64 characters, so an identifier taken from a path variable cannot grow without bound.
- **Untrusted stays.** `Stay` rejects null dates and a check-out that is not strictly after the
  check-in; `Stay.overlaps` treats the check-out day as free.
- **Untrusted guest names.** `Reservation` trims the guest name and rejects blank names and names
  longer than 100 characters.
- **Amount overflow.** `Money` bounds the amount to `0`..`1_000_000_000` and requires a currency of
  exactly three uppercase letters.
- **Unbounded memory.** The in-memory adapters cap their store: `InMemoryRoomRepository` and
  `InMemoryReservationRepository` at `MAX_ENTRIES = 10_000`, `InMemoryPaymentGateway` at
  `MAX_CHARGES = 10_000`, evicting the eldest entry beyond the cap.
- **Double booking under concurrency.** `ReserveRoom` holds the reservation repository's monitor
  around the availability check and the save; `PostgresReservationRepository` relies on the
  `no_overlap` exclusion constraint over `daterange(check_in, check_out, '[)')` filtered to
  non-cancelled rows, and maps `DataIntegrityViolationException` to `OverlappingStayException`,
  so a rejected write leaves no row behind.
- **Error leakage.** Every `HexHotelException` carries a stable code and a message that avoids
  guest data; the controller limits the reflected part of an unparseable date to its first 30
  characters.
- **SQL injection.** `PostgresReservationRepository` binds every value through `JdbcTemplate`
  placeholders; no SQL is built from caller input.
- **Supply chain.** Spring Boot 3.5.16, `org.postgresql:postgresql` 42.7.15, Testcontainers 1.21.4
  and `archunit-junit5` 1.5.1 are pinned to exact versions, and the factory gates scan secrets
  and resolved artifacts.

### Not defended

- **Authentication and authorization.** The REST adapter exposes every endpoint to any caller that
  can reach it; deploy it behind your own gateway.
- **Transport security.** The controller returns plain objects; TLS is the host's responsibility.
- **Payment realism.** `InMemoryPaymentGateway` never fails a charge; `PaymentFailedException`
  exists so a real adapter can signal failure to the saga.
- **Rate limiting and request size.** The library sets neither; a failed request costs a
  `400`/`404`/`409` response and nothing else.
- **Durability.** The in-memory adapters lose every reservation, room and charge on restart. Only
  `PostgresReservationRepository` persists, and it expects `SCHEMA_SQL` to have created the
  `btree_gist` extension and the `reservations` table.

## Publishing

Releases are git tags; publishing to Maven Central needs a namespace account and a signing key,
which are never stored in the repository.

To report a vulnerability, see [SECURITY.md](../SECURITY.md).
