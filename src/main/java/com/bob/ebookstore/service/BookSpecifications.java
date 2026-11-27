package com.bob.ebookstore.service;

import com.bob.ebookstore.entity.Book;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

final class BookSpecifications {

    private BookSpecifications() {
    }

    /** Active books matching the filter; {@code categoryIds} is the category plus its sub-categories. */
    static Specification<Book> matching(BookFilter f, Collection<Long> categoryIds) {
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.isTrue(root.get("active")));
            if (categoryIds != null) {
                p.add(root.get("category").get("id").in(categoryIds));
            }
            if (f.authorId() != null) {
                // subquery instead of a join: no duplicate rows, so paging and counting stay correct
                Subquery<Long> sub = query.subquery(Long.class);
                Root<Book> b2 = sub.from(Book.class);
                Join<Object, Object> authors = b2.join("authors");
                sub.select(b2.get("id")).where(
                        cb.equal(b2.get("id"), root.get("id")),
                        cb.equal(authors.get("id"), f.authorId()));
                p.add(cb.exists(sub));
            }
            if (StringUtils.hasText(f.publisher())) {
                p.add(cb.equal(cb.lower(root.get("publisher")), f.publisher().trim().toLowerCase(Locale.ROOT)));
            }
            if (StringUtils.hasText(f.language())) {
                p.add(cb.equal(cb.lower(root.get("language")), f.language().trim().toLowerCase(Locale.ROOT)));
            }
            if (f.minPrice() != null) {
                p.add(cb.greaterThanOrEqualTo(root.get("salePrice"), f.minPrice()));
            }
            if (f.maxPrice() != null) {
                p.add(cb.lessThanOrEqualTo(root.get("salePrice"), f.maxPrice()));
            }
            return cb.and(p.toArray(Predicate[]::new));
        };
    }
}
