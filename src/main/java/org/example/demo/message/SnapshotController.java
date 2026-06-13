package org.example.demo.message;

import java.util.List;
import org.example.demo.framework.transaction.RepositoryRegistry;
import org.example.demo.framework.transaction.api.RepositoryHandle;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/snapshot")
public class SnapshotController {

    private final RepositoryRegistry registry;
    private final RepositoryHandle<MessageSnapshot, MutableMessageStore> handle;

    public SnapshotController(
        RepositoryRegistry registry,
        RepositoryHandle<MessageSnapshot, MutableMessageStore> handle
    ) {
        this.registry = registry;
        this.handle = handle;
    }

    // Returns the latest committed snapshot at the moment of the request.
    @GetMapping("/current")
    public List<String> current() {
        return handle.repositorySnapshot(registry.scope()).messages();
    }
}
