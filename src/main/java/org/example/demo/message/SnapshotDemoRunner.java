package org.example.demo.message;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Kicks off the slow-query demo 3 seconds after startup so that at least
 * one update has already been committed when the scope is captured.
 */
@Component
public class SnapshotDemoRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SnapshotDemoRunner.class);

    private final SlowQueryService slowQueryService;

    public SnapshotDemoRunner(SlowQueryService slowQueryService) {
        this.slowQueryService = slowQueryService;
    }

    @Override
    public void run(ApplicationArguments args) {
        Thread.ofVirtual().name("slow-query-demo").start(() -> {
            try {
                log.info("[Demo] Waiting 3s for first update to land before starting slow query...");
                Thread.sleep(3_000);
                slowQueryService.runSlowQuery();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
    }
}
