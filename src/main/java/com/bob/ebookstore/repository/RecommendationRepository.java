package com.bob.ebookstore.repository;

import com.bob.ebookstore.entity.Recommendation;
import com.bob.ebookstore.entity.RecommendationType;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecommendationRepository extends JpaRepository<Recommendation, Long> {

    @Query("select r from Recommendation r join fetch r.book b "
            + "where r.type = :type and r.sourceBook.id = :bookId and b.active = true "
            + "order by r.score desc, r.id asc")
    List<Recommendation> findRelated(@Param("type") RecommendationType type,
                                     @Param("bookId") Long bookId, Pageable pageable);
}
