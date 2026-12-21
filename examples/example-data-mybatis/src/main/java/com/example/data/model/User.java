package com.example.data.model;

/**
 * Simple user entity persisted by MyBatis.
 *
 * @author Tang
 */
public class User {

    private long id;
    private String name;

    /**
     * Creates a new user.
     */
    public User() {
    }

    /**
     * Creates a new user.
     * @param id the id
     * @param name the name
     */
    public User(long id, String name) {
        this.id = id;
        this.name = name;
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
}
