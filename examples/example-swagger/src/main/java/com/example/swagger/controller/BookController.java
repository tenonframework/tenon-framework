package com.example.swagger.controller;

import com.example.swagger.model.ApiError;
import com.example.swagger.model.Author;
import com.example.swagger.model.Book;
import com.example.swagger.model.BookPage;
import com.example.swagger.model.BookStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.ws.rs.CookieParam;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import org.tenonframework.web.Context;
import org.tenonframework.web.UploadedFile;
import org.tenonframework.web.mark.Controller;
import org.tenonframework.web.mark.UploadFile;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Book catalog controller demonstrating the Swagger / OpenAPI 3.1 annotations supported by
 * {@code tenon-doc-swagger}: {@code @Tag}, {@code @Operation}, {@code @Parameter},
 * {@code @RequestBody}, {@code @ApiResponses} and {@code @Schema}.
 *
 * @author Tang
 */
@Controller
@Path("/api/books")
@Tag(name = "books", description = "Catalog operations for books")
public class BookController {

    private final Map<Long, Book> books = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong(100);

    /**
     * Creates a controller with a few sample books.
     */
    public BookController() {
        Book first = newBook("The Analogical Engine", "978-0-13-110362-7", "Ada Lovelace", "GB");
        Book second = newBook("Designing Data-Intensive Applications", "978-1-449-37332-0",
                "Martin Kleppmann", "US");
        second.setStatus(BookStatus.BORROWED);
        books.put(first.getId(), first);
        books.put(second.getId(), second);
    }

    /**
     * Lists books with pagination and demonstrates query, header and cookie parameters.
     *
     * @param page zero-based page index
     * @param size page size
     * @param requestId optional correlation header
     * @param theme optional UI theme cookie
     * @param context framework context (ignored by the OpenAPI generator)
     * @return a page of books
     */
    @GET
    @Operation(summary = "List books", operationId = "listBooks",
            description = "Returns a paginated slice of the catalog sorted by id.",
            responses = @ApiResponse(responseCode = "200", description = "A page of books"))
    public BookPage list(
            @QueryParam("page") @Parameter(description = "Zero-based page index", example = "0")
            Integer page,
            @QueryParam("size") @Parameter(description = "Number of items per page",
                    schema = @Schema(type = "integer", minimum = "1", maximum = "100",
                            defaultValue = "20"))
            Integer size,
            @HeaderParam("X-Request-Id") @Parameter(description = "Optional correlation id",
                    example = "req-001")
            String requestId,
            @CookieParam("theme") @Parameter(description = "Optional UI theme cookie",
                    example = "dark")
            String theme,
            Context context) {
        int safePage = page == null ? 0 : Math.max(0, page);
        int safeSize = size == null || size <= 0 ? 20 : Math.min(100, size);
        List<Book> sorted = new ArrayList<>(books.values());
        sorted.sort(Comparator.comparingLong(Book::getId));
        int from = Math.min(sorted.size(), safePage * safeSize);
        int to = Math.min(sorted.size(), from + safeSize);

        BookPage result = new BookPage();
        result.setTotal(sorted.size());
        result.setPage(safePage);
        result.setSize(safeSize);
        result.setItems(sorted.subList(from, to));
        return result;
    }

    /**
     * Returns a single book by id, demonstrating path parameters and error responses.
     *
     * @param id the book id
     * @return the book
     */
    @GET
    @Path("/{id}")
    @Operation(summary = "Get book by id", operationId = "getBook",
            responses = {
                    @ApiResponse(responseCode = "200", description = "The matching book"),
                    @ApiResponse(responseCode = "404", description = "Book not found",
                            content = @Content(mediaType = "application/json",
                                    schema = @Schema(implementation = ApiError.class)))
            })
    public Book get(
            @PathParam("id") @Parameter(description = "Book identifier", example = "101")
            long id) {
        Book book = books.get(id);
        if (book == null) {
            throw new IllegalArgumentException("Book " + id + " does not exist");
        }
        return book;
    }

    /**
     * Creates a book from an explicit JSON request body declaration.
     *
     * @param book the book to create
     * @return the created book with its assigned id
     */
    @POST
    @Operation(summary = "Create book", operationId = "createBook",
            requestBody = @RequestBody(required = true, description = "Book to create",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = Book.class))),
            responses = @ApiResponse(responseCode = "200", description = "Created book"))
    public Book create(Book book) {
        Book saved = new Book();
        saved.setId(sequence.incrementAndGet());
        saved.setTitle(book.getTitle());
        saved.setIsbn(book.getIsbn());
        saved.setStatus(book.getStatus() == null ? BookStatus.AVAILABLE : book.getStatus());
        saved.setAuthor(book.getAuthor());
        saved.setTags(book.getTags());
        books.put(saved.getId(), saved);
        return saved;
    }

    /**
     * Updates an existing book. Marked deprecated to show {@code deprecated: true} in the document.
     *
     * @param id the book id
     * @param book the replacement payload
     * @return the updated book
     */
    @PUT
    @Path("/{id}")
    @Operation(summary = "Replace book", operationId = "replaceBook", deprecated = true,
            description = "Deprecated: use POST /api/books to add new titles instead.")
    public Book update(@PathParam("id") long id, Book book) {
        Book existing = books.get(id);
        if (existing == null) {
            throw new IllegalArgumentException("Book " + id + " does not exist");
        }
        book.setId(id);
        books.put(id, book);
        return book;
    }

    /**
     * Deletes a book. Hidden from the generated document via {@code @Operation(hidden = true)}.
     *
     * @param id the book id
     * @return a map containing the removed id
     */
    @DELETE
    @Path("/{id}")
    @Operation(hidden = true)
    public Map<String, Object> delete(@PathParam("id") long id) {
        Book removed = books.remove(id);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("removed", removed != null);
        result.put("id", id);
        return result;
    }

    /**
     * Uploads a cover image, demonstrating {@code multipart/form-data} generation from
     * {@code @UploadFile}, plus an operation-level {@code @Parameter} declaration.
     *
     * @param id the book id
     * @param file the uploaded cover file
     * @return upload metadata
     */
    @POST
    @Path("/{id}/cover")
    @Operation(summary = "Upload book cover", operationId = "uploadCover",
            parameters = @Parameter(name = "X-Upload-Source", in = ParameterIn.HEADER,
                    description = "Origin of the cover image", example = "publisher"))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cover accepted"),
            @ApiResponse(responseCode = "400", description = "Missing or empty file")
    })
    public Map<String, Object> uploadCover(@PathParam("id") long id,
                                           @UploadFile("file") UploadedFile file) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("bookId", id);
        result.put("uploaded", file != null);
        if (file != null) {
            result.put("fileName", file.originalName());
            result.put("contentType", file.contentType());
            result.put("size", file.size());
        }
        return result;
    }

    private Book newBook(String title, String isbn, String authorName, String country) {
        Book book = new Book();
        book.setId(sequence.incrementAndGet());
        book.setTitle(title);
        book.setIsbn(isbn);
        book.setStatus(BookStatus.AVAILABLE);
        Author author = new Author();
        author.setId(sequence.incrementAndGet());
        author.setName(authorName);
        author.setCountry(country);
        book.setAuthor(author);
        book.setTags(List.of("books"));
        return book;
    }
}
