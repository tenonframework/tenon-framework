package com.example.data.mapper;

import com.example.data.model.User;

import java.util.List;

/**
 * MyBatis mapper for users. SQL statements live in
 * {@code classpath:mapper/db1/UserMapper.xml}, loaded through the {@code mapper-locations}
 * setting of the db1 datasource, instead of being declared as annotations.
 *
 * @author Tang
 */
public interface UserMapper {

    /**
     * Inserts a user.
     * @param user the user
     * @return the affected row count
     */
    int insert(User user);

    /**
     * Returns a user by id.
     * @param id the id
     * @return the user
     */
    User findById(long id);

    /**
     * Returns all users.
     * @return the users
     */
    List<User> findAll();

    /**
     * Deletes a user by id.
     * @param id the id
     * @return the affected row count
     */
    int deleteById(long id);
}
