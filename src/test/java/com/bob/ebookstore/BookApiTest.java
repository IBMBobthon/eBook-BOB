package com.bob.ebookstore;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** Book APIs on the dev sample data (6 books; category 1 Non-Fiction > 2 Self-Help, 3 Lifestyle). */
class BookApiTest extends AbstractIntegrationTest {

    @Test
    void getAllBooksIsPagedAndPublic() throws Exception {
        mvc.perform(get("/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(6))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.content", hasSize(6)))
                .andExpect(jsonPath("$.content[0].title").isNotEmpty())
                .andExpect(jsonPath("$.content[0].authors[0].name").isNotEmpty())
                .andExpect(jsonPath("$.content[0].salePrice").isNumber())
                .andExpect(jsonPath("$.content[0].inStock").isBoolean());

        mvc.perform(get("/books").param("size", "2").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalPages").value(3));
    }

    @Test
    void sortingWorks() throws Exception {
        mvc.perform(get("/books").param("sort", "price_asc"))
                .andExpect(jsonPath("$.content[0].title").value("The Joy of Minimalism"))
                .andExpect(jsonPath("$.content[5].title").value("The Path to Success"));
        mvc.perform(get("/books").param("sort", "price_desc"))
                .andExpect(jsonPath("$.content[0].title").value("The Path to Success"));
        mvc.perform(get("/books").param("sort", "rating_desc"))
                .andExpect(jsonPath("$.content[0].title").value("The Art of Focus"));
        mvc.perform(get("/books").param("sort", "newest"))
                .andExpect(jsonPath("$.content[0].title").value("Beneath the Stars"));
        mvc.perform(get("/books").param("sort", "bestselling"))
                .andExpect(jsonPath("$.content[0].title").value("The Art of Focus"));
    }

    @Test
    void filtersWork() throws Exception {
        mvc.perform(get("/books").param("publisher", "nightshade"))
                .andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get("/books").param("author", "3")) // Arjun Mehta wrote books 2 and 3
                .andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get("/books").param("minPrice", "150").param("maxPrice", "200"))
                .andExpect(jsonPath("$.content[*].salePrice", hasItem(179.0)))
                .andExpect(jsonPath("$.content[*].salePrice").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.allOf(
                                org.hamcrest.Matchers.greaterThanOrEqualTo(150.0), lessThanOrEqualTo(200.0)))));
        mvc.perform(get("/books").param("language", "English")).andExpect(jsonPath("$.totalElements").value(6));
        mvc.perform(get("/books").param("language", "French")).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void invalidParametersReturn400() throws Exception {
        mvc.perform(get("/books").param("size", "1000"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"));
        mvc.perform(get("/books").param("page", "-1")).andExpect(status().isBadRequest());
        mvc.perform(get("/books").param("sort", "nonsense")).andExpect(status().isBadRequest());
        mvc.perform(get("/books").param("minPrice", "300").param("maxPrice", "100"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getBookByIdReturnsDetail() throws Exception {
        mvc.perform(get("/books/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("The Joy of Minimalism"))
                .andExpect(jsonPath("$.isbn").value("978-1-00000-001-1"))
                .andExpect(jsonPath("$.authors[0].name").value("Daniel Reed"))
                .andExpect(jsonPath("$.category.slug").value("lifestyle"))
                .andExpect(jsonPath("$.categoryId").value(3))
                .andExpect(jsonPath("$.publisher").value("Clearwater Press"))
                .andExpect(jsonPath("$.format").value("PAPERBACK"))
                .andExpect(jsonPath("$.mrp").value(199.0))
                .andExpect(jsonPath("$.salePrice").value(149.0))
                .andExpect(jsonPath("$.description").isNotEmpty());
    }

    @Test
    void unknownBookIs404ProblemDetail() throws Exception {
        mvc.perform(get("/books/99999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Book 99999 not found"));
        mvc.perform(get("/books/abc")).andExpect(status().isBadRequest());
        mvc.perform(get("/books/0")).andExpect(status().isBadRequest());
    }

    @Test
    void searchFindsBooksByTitleAndDescription() throws Exception {
        mvc.perform(get("/books/search").param("q", "focus"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("The Art of Focus"));
        mvc.perform(get("/books/search").param("q", "declutter"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("The Joy of Minimalism"));
        mvc.perform(get("/books/search").param("q", "zzzzqqqq"))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.content", hasSize(0)));
        // user input is never interpreted as SQL or tsquery syntax
        mvc.perform(get("/books/search").param("q", "focus'; drop table books;--"))
                .andExpect(status().isOk());
        mvc.perform(get("/books/search").param("q", "& | ! ( )")).andExpect(status().isOk());
        mvc.perform(get("/books").param("size", "1")).andExpect(jsonPath("$.totalElements").value(6));
    }

    @Test
    void searchRequiresAReasonableQuery() throws Exception {
        mvc.perform(get("/books/search")).andExpect(status().isBadRequest());
        mvc.perform(get("/books/search").param("q", "a")).andExpect(status().isBadRequest());
    }

    @Test
    void booksByCategoryIncludeSubCategories() throws Exception {
        // 1 = Non-Fiction (parent of Self-Help and Lifestyle): books 1,2,3,4
        mvc.perform(get("/categories/1/books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4));
        // 2 = Self-Help: books 2,3,4
        mvc.perform(get("/categories/2/books"))
                .andExpect(jsonPath("$.totalElements").value(3));
        // 5 = Mystery: book 5
        mvc.perform(get("/categories/5/books"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("The Midnight Hour"));
        mvc.perform(get("/categories/2/books").param("sort", "price_asc"))
                .andExpect(jsonPath("$.content[0].title").value("The Art of Focus"));
    }

    @Test
    void unknownCategoryIs404() throws Exception {
        mvc.perform(get("/categories/9999/books"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Category 9999 not found"));
    }

    @Test
    void relatedBooksUseRecommendationsThenTopUpFromTheSameCategory() throws Exception {
        // book 1 has two precomputed relations: 3 (0.82), 2 (0.71)
        mvc.perform(get("/books/1/related").param("limit", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].id", contains(3, 2)))
                .andExpect(jsonPath("$[0].score").value(0.82))
                .andExpect(jsonPath("$[0].reason").value("CO_PURCHASE"));

        // book 4 has none precomputed: filled with best sellers of its category (2), never itself
        mvc.perform(get("/books/4/related").param("limit", "6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(3, 2)))
                .andExpect(jsonPath("$[0].reason").value("SAME_CATEGORY"))
                .andExpect(jsonPath("$[*].id", org.hamcrest.Matchers.not(hasItem(4))));

        mvc.perform(get("/books/99999/related")).andExpect(status().isNotFound());
        mvc.perform(get("/books/1/related").param("limit", "0")).andExpect(status().isBadRequest());
    }
}
