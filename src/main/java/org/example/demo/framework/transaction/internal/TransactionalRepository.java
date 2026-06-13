package org.example.demo.framework.transaction.internal;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.springframework.lang.Nullable;
import org.example.demo.framework.transaction.api.RepositoryLifecycle;

class TransactionalRepository<S, M> {

  private final RepositoryLifecycle<S, M> lifecycle;
  private final Supplier<Transaction> transactionProvider;
  private final RepositorySnapshotCache<S> repositorySnapshotCache = new RepositorySnapshotCache<>();
  private final AtomicReference<M> repository = new AtomicReference<>();

  TransactionalRepository(
    S initialRepositorySnapshot,
    RepositoryLifecycle<S, M> lifecycle,
    TransactionManager manager
  ) {
    this.lifecycle = Objects.requireNonNull(lifecycle);
    this.transactionProvider = manager.currentTransaction();
    this.repositorySnapshotCache.put(this.transactionProvider.get(), initialRepositorySnapshot);
    manager.register(this);
  }

  S repositorySnapshot(Transaction transaction) {
    return repositorySnapshotCache.get(transaction);
  }

  Supplier<M> repository() {
    return this::currentRepository;
  }

  void reset() {
    repository.set(null);
  }

  void commit(Transaction lastTransaction, Transaction nextTransaction) {
    M repository = this.repository.get();

    S repositorySnapshot = repository == null
      ? repositorySnapshotCache.get(lastTransaction)
      : lifecycle.freeze(repository);
    repositorySnapshotCache.put(nextTransaction, repositorySnapshot);
    this.repository.set(null);
  }

  private M currentRepository() {
    if (repository.get() == null) {
      this.repository.set(lifecycle.copyOnWrite(repositorySnapshot(transactionProvider.get())));
    }
    return repository.get();
  }
}
