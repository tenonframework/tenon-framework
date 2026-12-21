package com.example.data.mapper;

import com.example.data.model.User;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * MyBatis mapper for users, declared with annotations instead of XML.
 *
 * @author Tang
 */
public interface UserMapper {

    /**
     * Inserts a user.
     * @param user the user
     * @return the affected row count
     */
    @Insert("INSERT INTO users(id, name) VALUES(#{id}, #{name})")
    int insert(User user);

    /**
     * Returns a user by id.
     * @param id the id
     * @return the user
     */
    @Select("SELECT id, name FROM users WHERE id = #{id}")
    User findById(long id);

    /**
     * Returns all users.
     * @return the users
     */
    @Select("SELECT id, name FROM users ORDER BY id")
    List<User> findAll();

    /**
     * Deletes a user by id.
     * @param id the id
     * @return the affected row count
     */
    @Delete("DELETE FROM users WHERE id = #{id}")
    int deleteById(long id);
}
