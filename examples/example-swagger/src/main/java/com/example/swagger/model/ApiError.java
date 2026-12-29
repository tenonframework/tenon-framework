package com.example.swagger.model;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Error payload used by {@code @ApiResponse} declarations.
 *
 * @author Tang
 */
@Schema(description = "Standard error response")
public class ApiError {

    @Schema(description = "Error code", example = "BOOK_NOT_FOUND")
    private String code;

    @Schema(description = "Human-readable message", example = "Book 999 does not exist")
    private String message;

    /**
     * Returns the error code.
     * @return the error code
     */
    public String getCode() {
        return code;
    }

    /**
     * Sets the error code.
     * @param code the error code
     */
    public void setCode(String code) {
        this.code = code;
    }

    /**
     * Returns the message.
     * @return the message
     */
    public String getMessage() {
        return message;
    }

    /**
     * Sets the message.
     * @param message the message
     */
    public void setMessage(String message) {
        this.message = message;
    }
}
