package org.example.demo;

import org.example.demo.framework.transaction.RepositoryRegistry;
import org.example.demo.framework.transaction.UpdateManager;
import org.example.demo.framework.transaction.api.RepositoryHandle;
import org.example.demo.framework.transaction.api.RepositoryLifecycle;
import org.example.demo.framework.transaction.internal.TransactionFactory;
import org.example.demo.message.MessageSnapshot;
import org.example.demo.message.MutableMessageStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class TransactionConfig {

    @Bean
    RepositoryRegistry repositoryRegistry() {
        return TransactionFactory.createRepositoryRegistry();
    }

    @Bean
    RepositoryHandle<MessageSnapshot, MutableMessageStore> messageHandle(RepositoryRegistry registry) {
        RepositoryLifecycle<MessageSnapshot, MutableMessageStore> lifecycle =
            new RepositoryLifecycle<>() {
                @Override
                public MutableMessageStore copyOnWrite(MessageSnapshot snapshot) {
                    return new MutableMessageStore(snapshot);
                }

                @Override
                public MessageSnapshot freeze(MutableMessageStore mutable) {
                    return mutable.freeze();
                }
            };
        return registry.registerRepository(new MutableMessageStore(MessageSnapshot.empty()), lifecycle);
    }

    // No commitInterval → updater commits manually after each task.
    @Bean
    UpdateManager updateManager(RepositoryRegistry registry) {
        return TransactionFactory.createUpdateManager("message-updater", registry, Thread::new, null);
    }
}
