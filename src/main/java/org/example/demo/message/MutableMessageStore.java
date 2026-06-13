package org.example.demo.message;

import java.util.ArrayList;
import java.util.List;

public class MutableMessageStore {

    private final List<String> messages;

    public MutableMessageStore(MessageSnapshot snapshot) {
        this.messages = new ArrayList<>(snapshot.messages());
    }

    public void add(String message) {
        messages.add(message);
    }

    public MessageSnapshot freeze() {
        return new MessageSnapshot(messages);
    }
}
