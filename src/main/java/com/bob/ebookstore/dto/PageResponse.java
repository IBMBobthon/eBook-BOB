package com.bob.ebookstore.dto;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/** Paged result: page info fields plus {@code content}, as in the BookPage / OrderPage schemas. */
public record PageResponse<T>(int page, int size, long totalElements, int totalPages, List<T> content) {

    public static <S, T> PageResponse<T> of(Page<S> page, Function<S, T> mapper) {
        return new PageResponse<>(page.getNumber(), page.getSize(), page.getTotalElements(),
                page.getTotalPages(), page.getContent().stream().map(mapper).toList());
    }
}
