package com.example.mvc.model;

import java.time.LocalDateTime;
import java.util.Date;

/**
 * Simple user model returned by the example controller.
 *
 * @author Tang
 */
public class User {

    private long id;
    private String name;
    private String email;
    private Date birth;
    private LocalDateTime createTime;

    /**
     * Creates a new User.
     */
    public User() {
    }

    /**
     * Creates a new User.
     * @param id the id
     * @param name the name
     * @param email the email
     */
    public User(long id, String name, String email) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.birth = new Date();
        this.createTime = LocalDateTime.now();
    }

    /**
     * Returns the id.
     * @return the id
     */
    public long getId() {
        return id;
    }

    /**
     * Sets the id.
     * @param id the id
     */
    public void setId(long id) {
        this.id = id;
    }

    /**
     * Returns the name.
     * @return the name
     */
    public String getName() {
        return name;
    }

    /**
     * Sets the name.
     * @param name the name
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * Returns the email.
     * @return the email
     */
    public String getEmail() {
        return email;
    }

    /**
     * Sets the email.
     * @param email the email
     */
    public void setEmail(String email) {
        this.email = email;
    }

    public Date getBirth() {
        return birth;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }
}
