package com.bob.ebookstore.repository;

import com.bob.ebookstore.entity.Book;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookRepository extends JpaRepository<Book, Long>, JpaSpecificationExecutor<Book> {

    @EntityGraph(attributePaths = {"authors", "category"})
    @Query("select b from Book b where b.id = :id and b.active = true")
    Optional<Book> findActiveById(@Param("id") Long id);

    @Query(value = "select b.id from books b where b.active "
            + "and to_tsvector('english', coalesce(b.title,'') || ' ' || coalesce(b.description,'')) "
            + "@@ websearch_to_tsquery('english', :q) "
            + "order by ts_rank(to_tsvector('english', coalesce(b.title,'') || ' ' || coalesce(b.description,'')), "
            + "websearch_to_tsquery('english', :q)) desc, b.sales_count desc, b.id",
            countQuery = "select count(*) from books b where b.active "
                    + "and to_tsvector('english', coalesce(b.title,'') || ' ' || coalesce(b.description,'')) "
                    + "@@ websearch_to_tsquery('english', :q)",
            nativeQuery = true)
    Page<Long> searchIds(@Param("q") String query, Pageable pageable);

    @EntityGraph(attributePaths = {"authors"})
    @Query("select b from Book b where b.id in :ids")
    List<Book> findAllWithAuthorsByIdIn(@Param("ids") Collection<Long> ids);

    /**
     * Same category, best selling first. Used to top up "related books" when few are precomputed.
     * No entity graph here: fetching a collection together with paging would page in memory.
     */
    List<Book> findByCategoryIdAndActiveTrueAndIdNotOrderBySalesCountDescIdAsc(
            Long categoryId, Long excludeId, Pageable pageable);

    /**
     * Atomically takes stock. Returns 1 when enough stock was available, 0 otherwise,
     * so two concurrent orders can never oversell a book. The persistence context is not
     * cleared, so entities already loaded by the caller stay attached (their stock value is stale).
     */
    @Modifying(flushAutomatically = true)
    @Query("update Book b set b.stockQty = b.stockQty - :qty, b.salesCount = b.salesCount + :qty, "
            + "b.version = b.version + 1 where b.id = :id and b.stockQty >= :qty")
    int reserveStock(@Param("id") Long id, @Param("qty") int qty);

    @Modifying(flushAutomatically = true)
    @Query("update Book b set b.stockQty = b.stockQty + :qty, "
            + "b.salesCount = case when b.salesCount >= :qty then b.salesCount - :qty else 0 end, "
            + "b.version = b.version + 1 where b.id = :id")
    int releaseStock(@Param("id") Long id, @Param("qty") int qty);
}
