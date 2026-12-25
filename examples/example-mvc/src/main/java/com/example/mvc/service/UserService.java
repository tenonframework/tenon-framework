package com.example.mvc.service;

import com.example.mvc.model.User;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.tenonframework.core.log.Log;
import org.tenonframework.core.log.LogFactory;
import org.tenonframework.ioc.mark.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Example service layer component providing in-memory user operations.
 *
 * @author Tang
 */
@Component
public class UserService {

    private static final Log LOG = LogFactory.getLog(UserService.class);

    private final Map<Long, User> store = new ConcurrentHashMap<>();

    /**
     * Creates a new UserService and seeds a couple of sample users.
     */
    public UserService() {
        store.put(1L, new User(1L, "Alice", "alice@example.com"));
        store.put(2L, new User(2L, "Bob", "bob@example.com"));
    }

    /**
     * Finds a user by id.
     * @param id the id
     * @return the user, or {@code null} when not found
     */
    public User find(long id) {
        LOG.info("Find user by id " + id);
        return store.get(id);
    }

    /**
     * Returns all users.
     * @return the users
     */
    public List<User> findAll() {
        return new ArrayList<>(store.values());
    }

    /**
     * Saves a user into the store.
     * @param user the user
     * @return the saved user
     */
    public User save(User user) {
        store.put(user.getId(), user);
        LOG.info("Saved user " + user.getId() + " with name " + user.getName());
        return user;
    }

    @PostConstruct
    public void init() {
        LOG.info("service init....");
    }

    @PreDestroy
    public void destroy() {
        LOG.info("service Destroy....");
    }
}
