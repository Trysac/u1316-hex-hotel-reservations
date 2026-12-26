# Project record

## Objective

Hotel reservations with hexagonal architecture and DDD: `Reservation` and `Room` aggregates,
availability invariants and a payment saga with compensation. Booking systems double-book rooms
or leave half-finished reservations when a payment step fails; this library models availability
as aggregate invariants and runs payment as a saga that always ends `COMPLETED` or `COMPENSATED`.

## Scope

In scope:

- The `domain` package: the `Room` and `Reservation` aggregates with their invariants, the
  `Stay`, `Money`, `RoomId` and `ReservationId` value objects, the `ReservationStatus` enum, the
  sealed `DomainEvent` interface and the typed errors rooted at `HexHotelException`.
- The `application` package: the use cases `ReserveRoom`, `CancelReservation`, `ConfirmPayment`
  and `GetReservation`, the outbound ports `RoomRepository`, `ReservationRepository` and
  `PaymentGateway`, and the three-step payment saga with compensation.
- The `adapters` package: the Spring MVC REST controller under `/reservations`, the in-memory and
  PostgreSQL persistence adapters, and the in-memory payment gateway.
- The `bootstrap` package: `CompositionRoot`, which wires the in-memory stack.

Out of scope:

- Real payment providers. `InMemoryPaymentGateway` never contacts one; a real gateway plugs into
  the `PaymentGateway` port from outside this repository.
- Pricing and rates.
- Authentication.
- A UI.

## Timeline

| Date | Event |
|---|---|
| 2026 | Repository created from the factory utility template. |

## Effort metrics

Measured values only; a value that has not been measured stays "pending measurement".

| Metric | Value |
|---|---|
| Tokens (input / output) | 3697577 / 343025 |
| Hours (human) | pending measurement |
| Cost (USD) | 2.4646 |

## Factory run u1316 (measured from API usage)

| Date (UTC) | Phase | Model | Batch | Input | Output | Cache write | Cache read | Cost (USD) |
|---|---|---|---|---|---|---|---|---|
| 2026-12-17 | generation | glm-5.3 | yes | 6514 | 128000 | 0 | 0 | 0.5723 |
| 2026-12-17 | generation | glm-5.3 | yes | 5170 | 55638 | 0 | 1344 | 0.2524 |
| 2026-12-17 | generation | glm-5.3 | yes | 6522 | 72055 | 0 | 0 | 0.3262 |
| 2026-12-17 | fix-1 | glm-5.3 | no | 58788 | 868 | 0 | 186496 | 0.1346 |
| 2026-12-17 | fix-2 | glm-5.3 | no | 95565 | 2574 | 0 | 240576 | 0.2077 |
| 2026-12-17 | fix-3 | glm-5.3 | no | 97007 | 4267 | 0 | 257344 | 0.2215 |
| 2026-12-17 | fix-4 | glm-5.3 | no | 134147 | 11658 | 0 | 207232 | 0.2930 |
| 2026-12-17 | fix-1 | glm-5.3 | no | 50434 | 798 | 0 | 24384 | 0.0805 |
| 2026-12-17 | audit | deepseek-v4.1-flash-1017 | no | 307494 | 37413 | 0 | 1299328 | 0.1449 |
| 2026-12-17 | fix-2 | glm-5.3 | no | 38333 | 5122 | 0 | 141504 | 0.1130 |
| 2026-12-17 | threat-model | deepseek-v4.1-flash-1017 | no | 268637 | 10517 | 0 | 247808 | 0.0947 |
| 2026-12-17 | docs | deepseek-v4.1-flash-1017 | no | 22950 | 14115 | 0 | 0 | 0.0238 |

Total: $2.4646. Prices: huawei line, as measured by its adapter. Providers serve the current version of each model id, so the date tells which version answered; versions, launch stages and price sources per line are in the factory's model register (docs/MODELS.md).

### Run summary

| Field | Value |
|---|---|
| Configuration | config-1 |
| Generation model | glm-5.3 |
| Generation effort | low |
| Fix rounds | 2 |
| Elapsed (queue to ready) | 869.4 min |

| Round | Gate results |
|---|---|
| 0 | format failed, format ok, lint ok, semgrep ok, tests ok, docs ok, secrets ok, audit ok, osv ok |
| 1 | format ok, lint failed, format ok, lint ok, semgrep ok, tests ok, docs ok, secrets ok, audit ok, osv ok |
| 2 | format ok, lint ok, semgrep ok, tests ok, docs ok, secrets ok, audit failed, format ok, lint ok, semgrep ok, tests ok, docs ok, secrets ok, audit ok, osv ok |
| 3 | format ok, lint ok, semgrep ok, tests ok, docs ok, secrets ok, audit failed |
| 4 | format ok, lint ok, semgrep ok, tests ok, docs ok, secrets ok, audit failed |
| 5 | run by hand on 2026-12-26, on Linux: every gate ok |
