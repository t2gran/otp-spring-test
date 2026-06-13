package org.example.demo.framework.transaction.internal;

import org.example.demo.framework.event.DomainEvent;
import org.example.demo.framework.event.EventHandler;
import org.example.demo.framework.transaction.api.RepositoryHandle;

/**
 * Pairs a {@link EventHandler} with the {@link RepositoryHandle} whose mutable snapshot it writes
 * to.
 */
record HandlerEntry<E extends DomainEvent, M>(
  EventHandler<E, M> handler,
  RepositoryHandle<?, M> repoHandle
) {}
