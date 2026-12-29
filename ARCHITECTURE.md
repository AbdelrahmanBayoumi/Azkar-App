# Azkar-App Architecture Guide

This guide defines the pragmatic architecture rules for `Azkar-App` (Java 8 / JavaFX 8). It favors reliability, testability, and fast startup over heavy frameworks (no Spring, Guice, Hibernate/JPA, HikariCP, or Logback).

## 1. Layer Boundaries

| Package | Role | Allowed | Prohibited (new / modified code) |
| --- | --- | --- | --- |
| `resources/fxml` + `css` | View | Layout, RTL, theme classes | — |
| `com.bayoumi.controllers.*` | Thin UI Adapter | `@FXML` bindings, user events, calling services, FX updates, dialogs | Raw SQL, `new Thread()` / `new Timer()`, blocking HTTP on FX thread, complex business rules |
| `com.bayoumi.services.*` | Pure Java Business Logic | Domain rules, validation, scheduling, orchestration | Direct imports of `javafx.*`, `com.jfoenix.*`, `org.controlsfx.*`, `com.bayoumi.controllers.*`, `com.bayoumi.util.gui.*` |
| `com.bayoumi.storage.repository.*` | JDBC Repository | Parameterized `PreparedStatement` via `JdbcRepository`, `Supplier<Connection>` | Closing borrowed connections, JavaFX imports, swallowing `SQLException` |
| `com.bayoumi.models.*` | Domain Model / DTO | Pure POJOs, enums, value objects | `DatabaseManager`, UI controls (`TableViewButton`), `Alert`, `new Thread()` |
| `Launcher.java` | Composition Root & Lifecycle | `init()` for dirs/migrations/data prep; `start()` for FXML/Scene; unified shutdown | Creating `Scene` or loading FXML in `Application.init()` |

## 2. Core Engineering Rules

1. **Database Serialization & Transactions**
   - Every access to `data.db` (`JdbcRepository`, `KeyValueStore`, `StatisticsStore`, `DatabaseManager`) must synchronize on the shared `Connection`.
   - Multi-statement mutations (e.g. restore defaults, multi-key location save) must run inside an explicit transaction (`JdbcRepository.inTransaction`) with rollback on failure and restoration of `autoCommit`.
   - Repositories borrow connections and never close them; lifecycle owners close connections at application shutdown.
2. **Scheduling Correctness**
   - Reminder evaluation must tolerate delayed ticks (crossed deadlines), deduplicate fired occurrences, define sleep/resume grace behavior, and accept an injectable `java.time.Clock` for deterministic JUnit 4 tests.
3. **Concurrency & Lifecycle**
   - Use narrowly scoped executors (serialized DB path, bounded network/I/O pool, single scheduler) rather than raw `new Thread()` or `java.util.Timer`.
   - Use `Platform.runLater(...)` only when crossing from a background thread onto the JavaFX Application Thread.
   - Shutdown must be idempotent: stop new work -> cancel scheduled jobs -> drain pending writes -> close connections -> flush logs.
4. **Logging**
   - Keep `Logger` as the project facade; back it with bounded async logging, `DateTimeFormatter`, and `java.util.logging.FileHandler` size-based rotation (no unbounded `debug.txt`).
5. **Selective Manual DI**
   - Use constructor injection for services and repositories.
   - Use `FXMLLoader.setControllerFactory(...)` selectively when a controller needs dependencies during `initialize()`; keep simple no-arg controllers where sufficient.
   - Document whether cached screens in `Loader` reset state between openings.
6. **Safe Persistence & External Resources**
   - Validate before committing/replacing, preserve previous working data on failure, propagate meaningful errors to callers/UI, and persist version/success markers only after confirmed completion.

## 3. Phased Refactoring Roadmap

1. **Phase 1 (Critical):** Unify `data.db` connection synchronization, remove public `DatabaseManager.stat`, extract `AbsoluteZekrRepository`, make `restoreDefaults` transactional with error feedback and regression tests.
2. **Phase 2 (Critical):** Extract deterministic pure-Java reminder scheduler; unify `TimedAzkarService` interactive and silent recovery onto staged downloads and remove synchronous HTTP from FX thread.
3. **Phase 3 (High):** Introduce scoped `AppExecutors`, fix `EditablePeriodTimerTask` timer leak, unify shutdown, migrate `Logger` to JUL `FileHandler`, fix `Launcher.init()` / `start()` lifecycle.
4. **Phase 4 (High):** Complete `AbsoluteZekr` vertical slice (pure domain model, immutable notification snapshot for `AzkarService`, UI presentation row / cell factories).
5. **Phase 5 (Medium):** Atomic location persistence (`saveLocation`) and targeted decomposition of `SelectLocationController` and `HomeController`.
6. **Phase 6 (Low / Opportunistic):** Extract repeated inline CSS to classes, mechanical `notfication` -> `notification` package rename PR, and remaining thread/timer migrations.

> `Notifications.java` (customized ControlsFX fork) is intentionally deferred outside these phases.
