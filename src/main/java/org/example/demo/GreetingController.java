package org.example.demo;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

// @RestController is a composed annotation: @Controller + @ResponseBody.
// Spring injects GreetingService via the constructor.
@RestController
@RequestMapping("/greet")
public class GreetingController {

    private final GreetingService greetingService;

    public GreetingController(GreetingService greetingService) {
        this.greetingService = greetingService;
    }

    // GET /greet/{name}  →  "Hello, {name}!"
    @GetMapping("/{name}")
    public String greet(@PathVariable String name) {
        return greetingService.greet(name);
    }

    // GET /greet/history  →  list of all past greetings
    @GetMapping("/history")
    public List<String> history() {
        return greetingService.history();
    }
}
