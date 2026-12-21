package com.example.data.service;

import com.example.data.mapper.UserMapper;
import com.example.data.model.User;
import com.google.inject.Inject;
import org.tenonframework.aop.mark.Transactional;
import org.tenonframework.ioc.mark.Component;

import java.util.List;

/**
 * Service layer demonstrating MyBatis mapper injection and declarative transactions.
 *
 * @author Tang
 */
@Component
public class UserService {

    @Inject
    private UserMapper userMapper;

    /**
     * Returns all users.
     * @return the users
     */
    public List<User> findAll() {
        return userMapper.findAll();
    }

    /**
     * Saves a user in a transaction.
     * @param user the user
     * @return the affected row count
     */
    @Transactional
    public int save(User user) {
        return userMapper.insert(user);
    }

    /**
     * Saves a user then forces a rollback to demonstrate transaction control.
     * @param user the user
     * @return never returns normally
     */
    @Transactional
    public int saveAndRollback(User user) {
        userMapper.insert(user);
        throw new IllegalStateException("deliberate rollback");
    }
}
