package org.example.demo;

import java.util.List;

public interface GreetingRepository {

    List<String> findAll();

    void save(String greeting);
}
