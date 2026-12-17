# Stack

## Used

| Tool | Why |
|---|---|
| Java 21 (LTS) | `maven.compiler.release` 21; records (`Stay`, `Money`, `RoomId`, `ReservationId`), sealed interfaces (`DomainEvent`) and pattern matching. |
| Maven | The standard Java build; every plugin pinned to an exact version in `pom.xml`. |
| `spring-boot-starter-web` 3.5.16 | The inbound REST adapter: `@RestController`, `@RequestMapping`, `@PostMapping`, `@GetMapping`. |
| `spring-boot-starter-jdbc` 3.5.16 | `JdbcTemplate` and the Spring JDBC exception hierarchy used by `PostgresReservationRepository`. |
| `org.postgresql:postgresql` 42.7.15 | JDBC driver for the PostgreSQL adapter. |
| JUnit 5 (Jupiter) | The test platform for every test class. |
| Testcontainers 1.21.4 (`postgresql`, `junit-jupiter`) | Starts a real PostgreSQL for the adapter test and skips that test when Docker is missing (`disabledWithoutDocker = true`). |
| ArchUnit 1.5.1 (`archunit-junit5`, test) | Enforces the layer rules of `docs/ARCHITECTURE.md`. |
| google-java-format (Spotless) | One canonical layout, no options to argue about; Spotless runs it from Maven. |
| javac `-Xlint:all` + Error Prone | Compiler warnings and Error Prone's bug patterns, both as errors; doclint on the public API. |
| JaCoCo | Line coverage of the library; the gate reads its CSV report. |
| Semgrep CE + OSV-Scanner | The factory's own rules; OSV advisories over Maven's resolved artifacts and over `pom.xml`. |
| gitleaks | Secret scanning locally and in CI. |
| GitHub Actions + Dependabot | Thin CI wrapper over the local gates; weekly dependency updates. |

## Discarded

| Tool | Why not |
|---|---|
| Gradle | Maven's declarative `pom.xml` is simpler to keep factory-owned; Gradle builds are code. |
| Checkstyle / SpotBugs | google-java-format fixes layout and Error Prone covers the bug patterns at compile time. |
| OWASP dependency-check | Needs the NVD database (a large download with an API key); OSV covers Maven advisories. |
| jqwik | The saga invariant is checked with 200 seeded runs from `java.util.Random`; no property-testing engine is needed. |
| Shell scripts for gates | Not portable to Windows; the gates are a Java program in `scripts/Check.java`. |
