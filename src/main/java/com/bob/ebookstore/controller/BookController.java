package com.bob.ebookstore.controller;

import com.bob.ebookstore.dto.BookDetail;
import com.bob.ebookstore.dto.BookSort;
import com.bob.ebookstore.dto.BookSummary;
import com.bob.ebookstore.dto.PageResponse;
import com.bob.ebookstore.dto.RelatedBook;
import com.bob.ebookstore.service.BookFilter;
import com.bob.ebookstore.service.BookService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Books")
@RestController
@RequestMapping
@RequiredArgsConstructor
@SecurityRequirements
public class BookController {

    private final BookService bookService;

    @Operation(operationId = "getAllBooks", summary = "Get all books (paginated, filterable)")
    @GetMapping("/books")
    public PageResponse<BookSummary> getAll(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "relevance") BookSort sort,
            @RequestParam(required = false) @Min(1) Long categoryId,
            @Parameter(description = "Filter by author id") @RequestParam(name = "author", required = false) Long authorId,
            @Parameter(description = "Filter by publisher (brand) name") @RequestParam(required = false) String publisher,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) @DecimalMin("0") BigDecimal minPrice,
            @RequestParam(required = false) @DecimalMin("0") BigDecimal maxPrice) {
        BookFilter filter = new BookFilter(categoryId, authorId, publisher, language, minPrice, maxPrice);
        return bookService.getAll(filter, sort, page, size);
    }

    @Operation(operationId = "searchBooks", summary = "Full-text search over title and description")
    @GetMapping("/books/search")
    public PageResponse<BookSummary> search(
            @RequestParam @Size(min = 2, max = 100) String q,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return bookService.search(q, page, size);
    }

    @Operation(operationId = "getBookById", summary = "Get book details")
    @GetMapping("/books/{bookId}")
    public BookDetail getById(@PathVariable @Min(1) Long bookId) {
        return bookService.getById(bookId);
    }

    @Operation(operationId = "getRelatedBooks", summary = "Get books related to a book",
            description = "Ranked by recommendation score (same author, same category, co-purchase).")
    @GetMapping("/books/{bookId}/related")
    public List<RelatedBook> related(
            @PathVariable @Min(1) Long bookId,
            @RequestParam(defaultValue = "6") @Min(1) @Max(20) int limit) {
        return bookService.getRelated(bookId, limit);
    }

    @Operation(operationId = "getBooksByCategory", summary = "Get books in a category",
            description = "Includes books of the category's sub-categories.")
    @GetMapping("/categories/{categoryId}/books")
    public PageResponse<BookSummary> byCategory(
            @PathVariable @Min(1) Long categoryId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "relevance") BookSort sort) {
        return bookService.getByCategory(categoryId, sort, page, size);
    }
}
