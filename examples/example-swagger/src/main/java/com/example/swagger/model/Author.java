package com.example.swagger.model;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Nested POJO referenced by {@link Book}; registered automatically under
 * {@code components.schemas}.
 *
 * @author Tang
 */
@Schema(description = "Book author")
public class Author {

    @Schema(description = "Author identifier", example = "42", requiredMode = Schema.RequiredMode.REQUIRED)
    private long id;

    @Schema(description = "Display name", example = "Ada Lovelace",
            minLength = 1, maxLength = 80, requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @Schema(description = "Country code", example = "GB", pattern = "^[A-Z]{2}$")
    private String country;

    /**
     * Returns the author id.
     * @return the author id
     */
    public long getId() {
        return id;
    }

    /**
     * Sets the author id.
     * @param id the author id
     */
    public void setId(long id) {
        this.id = id;
    }

    /**
     * Returns the display name.
     * @return the display name
     */
    public String getName() {
        return name;
    }

    /**
     * Sets the display name.
     * @param name the display name
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * Returns the country code.
     * @return the country code
     */
    public String getCountry() {
        return country;
    }

    /**
     * Sets the country code.
     * @param country the country code
     */
    public void setCountry(String country) {
        this.country = country;
    }
}
