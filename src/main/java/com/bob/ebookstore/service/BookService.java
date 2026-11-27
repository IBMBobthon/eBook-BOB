package com.bob.ebookstore.service;

import com.bob.ebookstore.dto.BookDetail;
import com.bob.ebookstore.dto.BookSort;
import com.bob.ebookstore.dto.BookSummary;
import com.bob.ebookstore.dto.PageResponse;
import com.bob.ebookstore.dto.RelatedBook;
import com.bob.ebookstore.entity.Book;
import com.bob.ebookstore.entity.Category;
import com.bob.ebookstore.entity.Recommendation;
import com.bob.ebookstore.entity.RecommendationType;
import com.bob.ebookstore.exception.BadRequestException;
import com.bob.ebookstore.exception.ResourceNotFoundException;
import com.bob.ebookstore.mapper.DtoMapper;
import com.bob.ebookstore.repository.BookRepository;
import com.bob.ebookstore.repository.CategoryRepository;
import com.bob.ebookstore.repository.RecommendationRepository;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BookService {

    private final BookRepository books;
    private final CategoryRepository categories;
    private final RecommendationRepository recommendations;
    private final DtoMapper mapper;

    public PageResponse<BookSummary> getAll(BookFilter filter, BookSort sort, int page, int size) {
        if (filter.minPrice() != null && filter.maxPrice() != null
                && filter.minPrice().compareTo(filter.maxPrice()) > 0) {
            throw new BadRequestException("minPrice must not be greater than maxPrice");
        }
        Set<Long> categoryIds = filter.categoryId() == null ? null : categoryTree(filter.categoryId());
        Pageable pageable = PageRequest.of(page, size, toSort(sort));
        Page<Book> result = books.findAll(BookSpecifications.matching(filter, categoryIds), pageable);
        return PageResponse.of(result, mapper::toBookSummary);
    }

    public PageResponse<BookSummary> getByCategory(Long categoryId, BookSort sort, int page, int size) {
        if (!categories.existsById(categoryId)) {
            throw ResourceNotFoundException.of("Category", categoryId);
        }
        BookFilter filter = new BookFilter(categoryId, null, null, null, null, null);
        return getAll(filter, sort, page, size);
    }

    public PageResponse<BookSummary> search(String query, int page, int size) {
        Page<Long> ids = books.searchIds(query.trim(), PageRequest.of(page, size));
        List<BookSummary> content = List.of();
        if (!ids.isEmpty()) {
            Map<Long, Book> byId = books.findAllWithAuthorsByIdIn(ids.getContent()).stream()
                    .collect(Collectors.toMap(Book::getId, Function.identity()));
            // keep the relevance order given by the search query
            content = ids.getContent().stream().map(byId::get).filter(Objects::nonNull)
                    .map(mapper::toBookSummary).toList();
        }
        return new PageResponse<>(ids.getNumber(), ids.getSize(), ids.getTotalElements(), ids.getTotalPages(),
                content);
    }

    public BookDetail getById(Long bookId) {
        return books.findActiveById(bookId)
                .map(mapper::toBookDetail)
                .orElseThrow(() -> ResourceNotFoundException.of("Book", bookId));
    }

    /** Precomputed recommendations first (best score first), topped up with best sellers of the same category. */
    public List<RelatedBook> getRelated(Long bookId, int limit) {
        Book book = books.findActiveById(bookId)
                .orElseThrow(() -> ResourceNotFoundException.of("Book", bookId));

        List<RelatedBook> result = new ArrayList<>();
        Set<Long> seen = new LinkedHashSet<>();
        seen.add(bookId);

        for (Recommendation r : recommendations.findRelated(RecommendationType.RELATED, bookId,
                PageRequest.of(0, limit))) {
            if (seen.add(r.getBook().getId())) {
                result.add(mapper.toRelated(r.getBook(), r.getScore(), r.getReason()));
            }
        }
        if (result.size() < limit) {
            List<Book> fallback = books.findByCategoryIdAndActiveTrueAndIdNotOrderBySalesCountDescIdAsc(
                    book.getCategory().getId(), bookId, PageRequest.of(0, limit + result.size()));
            for (Book b : fallback) {
                if (result.size() >= limit) {
                    break;
                }
                if (seen.add(b.getId())) {
                    result.add(mapper.toRelated(b, null, "SAME_CATEGORY"));
                }
            }
        }
        return result;
    }

    private static Sort toSort(BookSort sort) {
        BookSort s = sort == null ? BookSort.relevance : sort;
        return switch (s) {
            case relevance, bestselling -> Sort.by(Sort.Order.desc("salesCount"), Sort.Order.asc("id"));
            case price_asc -> Sort.by(Sort.Order.asc("salePrice"), Sort.Order.asc("id"));
            case price_desc -> Sort.by(Sort.Order.desc("salePrice"), Sort.Order.asc("id"));
            case rating_desc -> Sort.by(Sort.Order.desc("avgRating"), Sort.Order.desc("ratingCount"),
                    Sort.Order.asc("id"));
            case newest -> Sort.by(Sort.Order.desc("publishedOn").nullsLast(), Sort.Order.asc("id"));
        };
    }

    /** The category and all of its descendants. */
    private Set<Long> categoryTree(Long rootId) {
        Set<Long> ids = new LinkedHashSet<>();
        Deque<Long> queue = new ArrayDeque<>();
        queue.add(rootId);
        while (!queue.isEmpty()) {
            Long id = queue.poll();
            if (ids.add(id)) {
                categories.findByParentId(id).stream().map(Category::getId).forEach(queue::add);
            }
        }
        return ids;
    }
}
