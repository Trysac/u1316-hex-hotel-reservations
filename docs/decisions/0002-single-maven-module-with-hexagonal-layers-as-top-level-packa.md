# Single Maven module with hexagonal layers as top-level packages

Status: accepted (generated, pending human review)

## Context

The build file is fixed to one Maven module, but the project mandates hexagonal architecture and DDD: a pure domain, use cases with ports, inbound and outbound adapters, and a bootstrap that wires everything. Dependencies must always point inward and the domain must stay free of any framework.

## Decision

Implement the four layers as top-level packages under io.github.trysac.hex_hotel_reservations: domain (pure JDK, aggregates enforce their own invariants and raise sealed domain events), application (use cases plus the outbound ports ReservationRepository, RoomRepository and PaymentGateway as interfaces in application.port), adapters (inbound REST with Spring MVC under /reservations; outbound in-memory and PostgreSQL persistence and an in-memory payment gateway, since real payment providers are out of scope) and bootstrap (a composition root, the only place adapters meet use cases). ArchUnit tests in the local gates enforce: domain free of frameworks, inward dependencies only, ports as interfaces, and adapters never called by domain or application. Aggregates collect their domain events synchronously; there is no outbox because messaging is out of scope.

## Consequences

The domain never breaks when a framework changes; adapters can be swapped (in-memory for tests, PostgreSQL in production) without touching business rules. Adding a framework import to the domain or an outward dependency fails the ArchUnit rules in make ci. Domain events are currently consumed by the caller that mutated the aggregate; introducing messaging later means adding an outbound port and an adapter, not changing the domain.
