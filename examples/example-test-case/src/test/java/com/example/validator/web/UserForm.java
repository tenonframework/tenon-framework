package com.example.validator.web;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * Request body used to exercise JSR-303 field constraints with i18n messages.
 *
 * @author Tang
 */
public class UserForm {

    @NotBlank(message = "{user.name.notblank}")
    private String name;

    @Min(value = 18, message = "{user.age.min}")
    private int age;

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
     * Returns the age.
     * @return the age
     */
    public int getAge() {
        return age;
    }

    /**
     * Sets the age.
     * @param age the age
     */
    public void setAge(int age) {
        this.age = age;
    }
}
