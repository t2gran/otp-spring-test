package org.example.demo.message;

import java.util.concurrent.atomic.AtomicInteger;
import org.example.demo.framework.transaction.UpdateManager;
import org.example.demo.framework.transaction.api.RepositoryHandle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically adds a new message to the repository and commits the transaction.
 * Fires every 5 seconds starting 2 seconds after startup.
 */
@Component
public class MessageUpdater {

    private static final Logger log = LoggerFactory.getLogger(MessageUpdater.class);

    private final UpdateManager updateManager;
    private final RepositoryHandle<MessageSnapshot, MutableMessageStore> handle;
    private final AtomicInteger counter = new AtomicInteger(0);

    public MessageUpdater(
        UpdateManager updateManager,
        RepositoryHandle<MessageSnapshot, MutableMessageStore> handle
    ) {
        this.updateManager = updateManager;
        this.handle = handle;
    }

    @Scheduled(fixedDelay = 5_000, initialDelay = 2_000)
    public void addMessage() throws Exception {
        int n = counter.incrementAndGet();
        String msg = "Message #" + n;
        updateManager.submit(ctx -> ctx.repository(handle).add(msg)).get();
        updateManager.commit().get();
        log.info("[Updater] Committed '{}'", msg);
    }
}
