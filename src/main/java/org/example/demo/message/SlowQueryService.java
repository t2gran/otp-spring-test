package org.example.demo.message;

import org.example.demo.framework.transaction.RepositoryRegistry;
import org.example.demo.framework.transaction.api.RepositoryHandle;
import org.example.demo.framework.transaction.api.TransactionScope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Demonstrates snapshot isolation: captures one TransactionScope at the start
 * of a long-running operation and proves that repeated reads always return the
 * same snapshot, even while the updater is committing new versions.
 */
@Service
public class SlowQueryService {

    private static final Logger log = LoggerFactory.getLogger(SlowQueryService.class);

    private final RepositoryRegistry registry;
    private final RepositoryHandle<MessageSnapshot, MutableMessageStore> handle;

    public SlowQueryService(
        RepositoryRegistry registry,
        RepositoryHandle<MessageSnapshot, MutableMessageStore> handle
    ) {
        this.registry = registry;
        this.handle = handle;
    }

    public void runSlowQuery() throws InterruptedException {
        // Capture one scope — this pins a single committed transaction for the lifetime of the call.
        TransactionScope scope = registry.scope();
        MessageSnapshot initial = handle.repositorySnapshot(scope);

        log.info("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        log.info("[SlowQuery] Started. Snapshot at scope creation: {}", initial.messages());
        log.info("[SlowQuery] Will run for 10 seconds — watch Updater commit new messages...");
        log.info("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");

        for (int t = 1; t <= 10; t++) {
            Thread.sleep(1_000);
            // Same scope → same transaction → same snapshot every single time.
            MessageSnapshot current = handle.repositorySnapshot(scope);
            log.info("[SlowQuery] t={}s — snapshot: {}", t, current.messages());
        }

        log.info("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        log.info("[SlowQuery] Done. Scope held {} message(s) constant throughout.", initial.messages().size());

        // Fresh scope → latest committed state.
        MessageSnapshot latest = handle.repositorySnapshot(registry.scope());
        log.info("[SlowQuery] Current state (fresh scope): {}", latest.messages());
        log.info("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
    }
}
