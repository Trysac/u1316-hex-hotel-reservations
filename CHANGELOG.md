# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Security

- Spring Boot 4.1.4, which brings Tomcat 11.0.30 without the RewriteValve advisory (GHSA-hjgg-fgrg-v37h).

### Added

- Added the hotel-reservation core: `Room` and `Reservation` aggregates with availability invariants and lifecycle rules, the `ReserveRoom`, `CancelReservation` and `ConfirmPayment` use cases, a compensating payment saga that always ends `COMPLETED` or `COMPENSATED`, a REST adapter under `/reservations`, and in-memory plus PostgreSQL persistence adapters.
- Initial project structure from the factory utility template.
