package org.example.demo.message;

import java.util.List;

public record MessageSnapshot(List<String> messages) {

    public MessageSnapshot(List<String> messages) {
        this.messages = List.copyOf(messages);
    }

    public static MessageSnapshot empty() {
        return new MessageSnapshot(List.of());
    }
}
