package com.example.bench.springboot4.service;

import com.example.bench.springboot4.model.User;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory user store mirroring Tenon's example-mvc UserService.
 *
 * @author Tang
 */
@Service
public class UserService {

    private final Map<Long, User> store = new ConcurrentHashMap<>();

    public UserService() {
        store.put(1L, User.of(1L, "Alice", "alice@example.com"));
        store.put(2L, User.of(2L, "Bob", "bob@example.com"));
    }

    public User find(long id) {
        return store.get(id);
    }

    public List<User> findAll() {
        return new ArrayList<>(store.values());
    }

    public User save(User user) {
        store.put(user.getId(), user);
        return user;
    }
}
