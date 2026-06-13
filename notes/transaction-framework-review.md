# Transaction Framework Review

Reviewed 2026-06-13. Covers `org.example.demo.framework` (copied from OTP and repackaged).
The framework is intended for use in a more complex application — findings are evaluated in
that context, not just the current demo.

---

## Bugs

### 1. ~~Failed tasks leave dirty state for subsequent tasks~~ **FIXED**
`TransactionalRepository` / `DefaultUpdateManager`

This is the most serious issue. In `currentRepository()`:

```java
private M currentRepository() {
    if (repository.get() == null) {
        this.repository.set(lifecycle.copyOnWrite(...));
    }
    return repository.get();
}
```

The mutable repository is reset to `null` only inside `commit()`. If a submitted task throws
before completing, the executor catches the exception and propagates it through the `Future`,
but no commit runs, so `repository` still holds the partially-mutated instance. The next
submitted task calls `currentRepository()`, sees a non-null reference, and reuses the corrupted
mutable copy instead of starting fresh from the last clean snapshot. Every subsequent task until
the next successful commit operates on corrupt state.

**Fix:** the task lambda in `submit()` should either commit on failure (rolling forward to
whatever partial state exists), or reset the dirty flag on all `TransactionalRepository`
instances before re-throwing — the latter being a true abort.

---

### 2. `TransactionScope` is a public open interface with a hidden unchecked cast

`DefaultRepositoryHandle.repositorySnapshot()` does:

```java
var transaction = ((DefaultTransactionScope) scope).transaction();
```

`TransactionScope` is a public marker interface with no methods. Any implementation — a
Mockito mock, a test stub, a subclass — causes a `ClassCastException` at runtime rather than
a compile error. This is a latent bug in test code and a trap for anyone extending the
framework.

**Fix:** seal the interface (`sealed interface TransactionScope permits DefaultTransactionScope`),
or make `DefaultTransactionScope` package-private and expose `TransactionScope` as a
package-private abstract class instead.

---

### 3. `TransactionFactory.createUpdateManager()` does an unchecked cast on `RepositoryRegistry`

```java
((DefaultRepositoryRegistry) registry).transactionManager()
```

The factory accepts the public `RepositoryRegistry` interface but immediately casts it to the
internal concrete type. Any `RepositoryRegistry` that isn't `DefaultRepositoryRegistry` —
including test doubles — will `ClassCastException` here. This breaks the abstraction that the
public interface is supposed to provide.

**Fix:** either expose `transactionManager()` at the `RepositoryRegistry` level, or have
`TransactionFactory` own both objects internally and not accept a `RepositoryRegistry`
parameter at all.

---

## Design concerns for more complex applications

### 4. `TransactionManager.repositories` is an unsynchronized `ArrayList`

`register()` appends to it; `commit()` iterates it. The framework's contract is "register at
startup, then run" — but this invariant is nowhere enforced. If a repository is registered
concurrently with or after the first `commit()`, the result is undefined behaviour. For a
complex application where beans might finish initialising at different times, this is a real
risk.

**Fix:** `CopyOnWriteArrayList` is a simple drop-in that handles the write-rarely, read-often
pattern here. Or enforce the lifecycle explicitly (see point 6).

---

### 5. `eventHandlers` `HashMap` has no memory visibility guarantee

`DefaultUpdateManager.register()` writes to a plain `HashMap`; `submit()` tasks read it on
the executor thread. There is no synchronization, `volatile`, or happens-before relationship
between the two. The JMM does not guarantee that the executor thread sees the writes, even if
registration always precedes the first submit in wall-clock time.

**Fix:** `ConcurrentHashMap`, or publish the completed map once (copy to an unmodifiable map
after all registrations are done) and assign it to a `volatile` field before accepting the
first submit.

---

### 6. No enforcement of the registration/operation lifecycle

Repositories should all be registered before any `scope()` or `submit()` call. The framework
has no guard on this. Calling `scope()` during wiring creates a scope that doesn't include
repos registered later, silently giving an inconsistent initial view. For a Dagger or Spring
context where initialisation order is non-obvious, this can produce hard-to-diagnose bugs.

**Fix:** a `freeze()` or `start()` method on `RepositoryRegistry` that locks down registration
and must be called before the first `scope()`. Subsequent `registerRepository` calls throw.
The `UpdateManager` could also require being passed a frozen registry.

---

### 7. `commit()` throws if auto-commit is enabled; no way to force a flush

The guard in `commit()` is too strict. Callers sometimes need to eagerly flush before
auto-commit fires (e.g. on shutdown, before a health check, after a critical write). There is
currently no way to do this without reaching into the implementation.

**Fix:** rename the explicit call `flush()` and allow it regardless of auto-commit mode. Or
remove the guard and let both the scheduler and explicit callers drive the same
`performCommit()` — the executor serialises them anyway.

---

### 8. `Future<Void>` from `submit()` completes before the commit

The Javadoc says the returned `Future` "completes after the task has run and changes have been
committed", but it actually only covers task execution. The commit is a separate, subsequent
operation. Code that does `submit(task).get()` and then immediately reads a new scope believes
it sees the committed result — it does not.

This is a real correctness trap for callers. Fix the Javadoc at minimum; ideally have
`submit()` chain the commit and return a future that covers both.

---

### 9. `shutdown()` does not await termination

`executor.shutdown()` initiates shutdown but returns immediately. Callers — including Spring's
`@PreDestroy` context — have no way to know when in-flight tasks have actually completed. In a
clean shutdown this can lose committed work.

**Fix:** expose a `shutdownAndAwait(Duration timeout)` method or at minimum call
`executor.awaitTermination()` internally before returning.

---

### 10. `repositorySnapshot()` can silently return `null`

If a `Transaction` token is somehow queried after its `WeakHashMap` entry has been collected,
`RepositorySnapshotCache.get()` returns `null`, and the null propagates all the way back to
the caller of `handle.repositorySnapshot(scope)` without any indication of what went wrong.
In normal usage (caller holds the scope → scope holds the token → entry stays alive) this
doesn't occur, but it is a silent failure mode rather than a detectable one.

**Fix:** add a null check in `DefaultRepositoryHandle.repositorySnapshot()` and throw
`IllegalStateException` with a clear message.

---

## Minor issues

### 11. Dead field: `DefaultRepositoryRegistry.repositories`
An `ArrayList<TransactionalRepository<?,?>>` is declared but never written to — the actual
registration list lives in `TransactionManager`. Remove it.

### 12. `Transaction.java` Javadoc is inaccurate
States "a new token is minted on every `submit()` call" — tokens are actually minted inside
`TransactionManager.commit()`, not `submit()`.

### 13. Unused import in `TransactionalRepository`
`org.springframework.lang.Nullable` is imported but `@Nullable` is not used in the class body.

### 14. `PeriodicCommitScheduler.warningLimitMillis` looks like shared mutable state
It is only ever accessed from the single scheduler thread so it is safe, but reads like a data
race to a future maintainer. A brief comment would prevent a false alarm.

---

## Summary

| # | Severity | Item |
|---|---|---|
| 1 | ~~**Bug**~~ Fixed | Failed tasks corrupt mutable state for subsequent tasks |
| 2 | **Bug** | Public `TransactionScope` interface + hidden cast = runtime `ClassCastException` |
| 3 | **Bug** | `TransactionFactory` casts `RepositoryRegistry` to internal type |
| 4 | **Design** | Unsynchronized `ArrayList` in `TransactionManager` |
| 5 | **Design** | `eventHandlers` `HashMap` has no visibility guarantee across threads |
| 6 | **Design** | No lifecycle enforcement (register-before-operate) |
| 7 | **Design** | No way to flush when auto-commit is enabled |
| 8 | **Design** | `submit()` `Future` completes before the commit, despite Javadoc claim |
| 9 | **Design** | `shutdown()` doesn't await termination |
| 10 | **Design** | `repositorySnapshot()` can silently return `null` |
| 11 | Minor | Dead field `DefaultRepositoryRegistry.repositories` |
| 12 | Minor | Inaccurate Javadoc in `Transaction` |
| 13 | Minor | Unused import in `TransactionalRepository` |
| 14 | Minor | `warningLimitMillis` looks like a race |

The core snapshot isolation mechanism — `WeakHashMap` keyed on transaction tokens, scopes
holding strong references — is sound. Issues 1, 2, and 3 are the ones to address before
putting this in production; 4–6 are the ones most likely to surface in a complex multi-module
application where initialisation order and concurrent startup are harder to control.
