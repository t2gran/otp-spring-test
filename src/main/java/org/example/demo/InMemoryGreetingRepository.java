package org.example.demo;

import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

// @Repository marks this as a Spring-managed bean that handles data access.
// Spring will automatically create one instance and make it available for injection.
@Repository
public class InMemoryGreetingRepository implements GreetingRepository {

    private final List<String> store = new ArrayList<>();

    @Override
    public List<String> findAll() {
        return List.copyOf(store);
    }

    @Override
    public void save(String greeting) {
        store.add(greeting);
    }
}
