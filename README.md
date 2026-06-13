# Spring Injection & Snapshot Demo

A self-contained Spring Boot project for learning and experimenting with two concepts:

1. **Spring dependency injection** — constructor injection, stereotype annotations, `@Value`
2. **Snapshot-isolated repository access** — a copy-on-write transaction framework ported from OTP, wired into Spring

## Quick start

```bash
mvn spring-boot:run   # server on http://localhost:8080
mvn test              # runs the @SpringBootTest integration test
```

When the server starts, a live demo runs automatically in the background (see [Snapshot demo](#snapshot-demo) below).

---

## Part 1 — Spring dependency injection

A simple REST greeting API that demonstrates the three main Spring DI patterns.

### Endpoints

| Method | Path | Description |
|--------|------|-------------|
| GET | `/greet/{name}` | Returns `"Hello, {name}!"` and stores it |
| GET | `/greet/history` | Returns all past greetings as a JSON array |

### Source files

```
src/main/java/org/example/demo/
├── DemoApplication.java              @SpringBootApplication entry point
├── GreetingController.java           @RestController — constructor injection of GreetingService
├── GreetingService.java              @Service — constructor injection + @Value("${app.default-greeting}")
├── GreetingRepository.java           interface (read contract)
└── InMemoryGreetingRepository.java   @Repository implementation (in-memory List)
```

### Concepts shown

| Concept | Where |
|---------|-------|
| Constructor injection (preferred style) | `GreetingService`, `GreetingController` |
| `@Repository` / `@Service` / `@RestController` stereotypes | Each layer |
| Interface-based injection | `GreetingRepository` → `InMemoryGreetingRepository` |
| `@Value` property injection | `GreetingService.defaultGreeting` from `application.properties` |
| `@SpringBootTest` integration test | `GreetingServiceTest` — boots full context, `@Autowired` |

---

## Part 2 — Snapshot-isolated repository access

### Background

OTP (OpenTripPlanner) uses a copy-on-write transaction framework so that long-running read operations (e.g. route planning) always see a stable, consistent snapshot of the data, even while background updaters are committing new versions. This project ports that framework into a standalone Spring Boot app to make the behaviour observable.

### Transaction framework

Copied from `opentripplanner/framework/transaction` and `opentripplanner/framework/event`, repackaged under `org.example.demo.framework`.

```
framework/
├── event/
│   ├── DomainEvent.java          marker interface for domain events
│   └── EventHandler.java         write-side handler receiving a mutable repo snapshot
└── transaction/
    ├── RepositoryRegistry.java   register repos; create TransactionScope per request
    ├── UpdateManager.java        submit write tasks; commit manually or on a schedule
    ├── api/
    │   ├── RepositoryHandle.java     app-scoped handle; resolves snapshots by scope
    │   ├── RepositoryLifecycle.java  copyOnWrite + freeze strategy per repo type
    │   ├── TransactionScope.java     request-scoped; pins one committed transaction
    │   └── WriteContext.java         task-scoped; only entry point for mutable repos
    └── internal/                 (implementation details — do not use directly)
        ├── TransactionFactory.java   public factory — use this for wiring
        ├── TransactionManager.java   mints Transaction tokens; drives commit
        ├── TransactionalRepository   per-repo copy-on-write + snapshot cache
        ├── RepositorySnapshotCache   WeakHashMap keyed by Transaction token
        └── Default*.java / ...
```

**Key invariant:** a `TransactionScope` holds a strong reference to its `Transaction` token. The `RepositorySnapshotCache` uses a `WeakHashMap`, so a snapshot stays alive exactly as long as a scope referencing it is reachable. Once the scope is released, the old snapshot can be GC'd.

### Demo domain

```
message/
├── MessageSnapshot.java        immutable record — the read-only snapshot type (S)
├── MutableMessageStore.java    mutable ArrayList wrapper — the write type (M)
├── MessageUpdater.java         @Scheduled every 5s: submits a task + commits
├── SlowQueryService.java       captures one scope, reads it every second for 10s
├── SnapshotDemoRunner.java     ApplicationRunner: starts SlowQueryService 3s after boot
└── SnapshotController.java     GET /snapshot/current — latest committed snapshot
```

Spring wiring lives in `TransactionConfig.java` (`@Configuration @EnableScheduling`):
- `RepositoryRegistry` bean — created via `TransactionFactory`
- `RepositoryHandle<MessageSnapshot, MutableMessageStore>` bean — registered with a `RepositoryLifecycle` that calls `MutableMessageStore.freeze()` / `new MutableMessageStore(snapshot)`
- `UpdateManager` bean — no auto-commit; `MessageUpdater` commits manually after each task

### Snapshot demo

Runs automatically on startup. Watch the console output:

```
[Demo]     Waiting 3s for first update to land before starting slow query...
[Updater]  Committed 'Message #1'
[SlowQuery] Started. Snapshot at scope creation: [Message #1]
[SlowQuery] t=1s  — snapshot: [Message #1]
[SlowQuery] t=2s  — snapshot: [Message #1]
[Updater]  Committed 'Message #2'          ← new version committed!
[SlowQuery] t=4s  — snapshot: [Message #1] ← slow query still sees old snapshot
...
[Updater]  Committed 'Message #3'
[SlowQuery] Done. Scope held 1 message(s) constant throughout.
[SlowQuery] Current state (fresh scope): [Message #1, Message #2, Message #3]
```

The slow query captures `registry.scope()` once. Every call to `handle.repositorySnapshot(scope)` resolves against the same pinned transaction for the entire 10-second run, regardless of how many commits the updater makes in parallel.

### Snapshot endpoint

```bash
curl http://localhost:8080/snapshot/current
```

Returns the latest committed snapshot at the moment of the request (creates a fresh scope internally).

---

## Project layout

```
src/
├── main/java/org/example/demo/
│   ├── DemoApplication.java
│   ├── TransactionConfig.java
│   ├── framework/              (OTP transaction framework, repackaged)
│   ├── message/                (snapshot demo domain)
│   ├── GreetingController.java
│   ├── GreetingService.java
│   ├── GreetingRepository.java
│   └── InMemoryGreetingRepository.java
├── main/resources/
│   └── application.properties  (app.default-greeting=Hello, server.port=8080)
└── test/java/org/example/demo/
    └── GreetingServiceTest.java
```
