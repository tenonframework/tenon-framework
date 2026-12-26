package com.example.bench.springboot4.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

import java.time.LocalDateTime;
import java.util.Date;

/**
 * Same payload shape as {@code com.example.mvc.model.User} in Tenon example-mvc.
 * Dates are formatted exactly like Tenon's default serialization config so the two
 * benchmarks transfer the same JSON bytes.
 *
 * @author Tang
 */
@JsonPropertyOrder({"id", "name", "email", "birth", "createTime"})
@JsonInclude(JsonInclude.Include.NON_NULL)
public class User {

    private long id;
    private String name;
    private String email;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date birth;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    public User() {
    }

    /**
     * Static factory instead of a 3-arg constructor: Jackson 3 infers property-based
     * creators from constructors, which would initialize birth/createTime on
     * deserialization and make POST responses differ from Tenon's Jackson 2 behavior.
     */
    public static User of(long id, String name, String email) {
        User user = new User();
        user.id = id;
        user.name = name;
        user.email = email;
        user.birth = new Date();
        user.createTime = LocalDateTime.now();
        return user;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Date getBirth() {
        return birth;
    }

    public void setBirth(Date birth) {
        this.birth = birth;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }
}
