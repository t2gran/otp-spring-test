package org.example.demo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

// @SpringBootTest boots the full application context so all beans are wired up.
// This verifies that injection actually works end-to-end.
@SpringBootTest
class GreetingServiceTest {

    @Autowired
    private GreetingService greetingService;

    @Test
    void greet_returnsFormattedMessage() {
        String result = greetingService.greet("World");
        assertThat(result).isEqualTo("Hello, World!");
    }

    @Test
    void history_recordsGreetings() {
        greetingService.greet("Alice");
        greetingService.greet("Bob");
        assertThat(greetingService.history()).contains("Hello, Alice!", "Hello, Bob!");
    }
}
