package com.example.swagger.model;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Paginated response model. Its {@code items} property references {@link Book} via
 * {@code #/components/schemas/Book}.
 *
 * @author Tang
 */
@Schema(description = "A page of books")
public class BookPage {

    @Schema(description = "Total number of matching books", example = "128")
    private long total;

    @Schema(description = "Zero-based page index", example = "0")
    private int page;

    @Schema(description = "Page size", example = "20")
    private int size;

    private List<Book> items;

    /**
     * Returns the total count.
     * @return the total count
     */
    public long getTotal() {
        return total;
    }

    /**
     * Sets the total count.
     * @param total the total count
     */
    public void setTotal(long total) {
        this.total = total;
    }

    /**
     * Returns the page index.
     * @return the page index
     */
    public int getPage() {
        return page;
    }

    /**
     * Sets the page index.
     * @param page the page index
     */
    public void setPage(int page) {
        this.page = page;
    }

    /**
     * Returns the page size.
     * @return the page size
     */
    public int getSize() {
        return size;
    }

    /**
     * Sets the page size.
     * @param size the page size
     */
    public void setSize(int size) {
        this.size = size;
    }

    /**
     * Returns the items.
     * @return the items
     */
    public List<Book> getItems() {
        return items;
    }

    /**
     * Sets the items.
     * @param items the items
     */
    public void setItems(List<Book> items) {
        this.items = items;
    }
}
