package org.example.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

// @Service marks this as a Spring-managed bean containing business logic.
// The GreetingRepository is injected via the constructor — the recommended style
// because it makes dependencies explicit and allows final fields.
@Service
public class GreetingService {

    private final GreetingRepository greetingRepository;

    // @Value reads a property from application.properties and injects it as a field.
    @Value("${app.default-greeting}")
    private String defaultGreeting;

    // Constructor injection: Spring resolves GreetingRepository automatically
    // because InMemoryGreetingRepository is the only @Repository implementing that interface.
    public GreetingService(GreetingRepository greetingRepository) {
        this.greetingRepository = greetingRepository;
    }

    public String greet(String name) {
        String message = defaultGreeting + ", " + name + "!";
        greetingRepository.save(message);
        return message;
    }

    public List<String> history() {
        return greetingRepository.findAll();
    }
}
