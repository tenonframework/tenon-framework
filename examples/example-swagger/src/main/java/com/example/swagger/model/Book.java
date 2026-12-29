package com.example.swagger.model;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Request/response model demonstrating {@code @Schema} constraints, nested objects,
 * enums, collections, read-only fields and hidden fields.
 *
 * @author Tang
 */
@Schema(name = "Book", description = "A book in the catalog")
public class Book {

    @Schema(description = "Book identifier", example = "101", accessMode = Schema.AccessMode.READ_ONLY)
    private long id;

    @Schema(description = "Book title", example = "The Analogical Engine",
            minLength = 1, maxLength = 120, requiredMode = Schema.RequiredMode.REQUIRED)
    private String title;

    @Schema(description = "ISBN-13", example = "978-0-13-110362-7", pattern = "^[0-9-]{10,20}$")
    private String isbn;

    @Schema(description = "Availability status", example = "AVAILABLE")
    private BookStatus status;

    private Author author;

    @Schema(description = "Subject tags", example = "[\"computing\",\"history\"]")
    private List<String> tags;

    @Schema(description = "Internal tracking code, never exposed", hidden = true)
    private String internalNote;

    /**
     * Returns the book id.
     * @return the book id
     */
    public long getId() {
        return id;
    }

    /**
     * Sets the book id.
     * @param id the book id
     */
    public void setId(long id) {
        this.id = id;
    }

    /**
     * Returns the title.
     * @return the title
     */
    public String getTitle() {
        return title;
    }

    /**
     * Sets the title.
     * @param title the title
     */
    public void setTitle(String title) {
        this.title = title;
    }

    /**
     * Returns the ISBN.
     * @return the ISBN
     */
    public String getIsbn() {
        return isbn;
    }

    /**
     * Sets the ISBN.
     * @param isbn the ISBN
     */
    public void setIsbn(String isbn) {
        this.isbn = isbn;
    }

    /**
     * Returns the status.
     * @return the status
     */
    public BookStatus getStatus() {
        return status;
    }

    /**
     * Sets the status.
     * @param status the status
     */
    public void setStatus(BookStatus status) {
        this.status = status;
    }

    /**
     * Returns the author.
     * @return the author
     */
    public Author getAuthor() {
        return author;
    }

    /**
     * Sets the author.
     * @param author the author
     */
    public void setAuthor(Author author) {
        this.author = author;
    }

    /**
     * Returns the subject tags.
     * @return the tags
     */
    public List<String> getTags() {
        return tags;
    }

    /**
     * Sets the subject tags.
     * @param tags the tags
     */
    public void setTags(List<String> tags) {
        this.tags = tags;
    }

    /**
     * Returns the internal note.
     * @return the internal note
     */
    public String getInternalNote() {
        return internalNote;
    }

    /**
     * Sets the internal note.
     * @param internalNote the internal note
     */
    public void setInternalNote(String internalNote) {
        this.internalNote = internalNote;
    }
}
