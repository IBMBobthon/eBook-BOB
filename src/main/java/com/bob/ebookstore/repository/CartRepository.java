package com.bob.ebookstore.repository;

import com.bob.ebookstore.entity.Cart;
import com.bob.ebookstore.entity.CartStatus;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartRepository extends JpaRepository<Cart, Long> {

    @EntityGraph(attributePaths = {"items", "items.book"})
    Optional<Cart> findByUserIdAndStatus(Long userId, CartStatus status);

    @EntityGraph(attributePaths = {"items", "items.book"})
    Optional<Cart> findBySessionIdAndStatus(String sessionId, CartStatus status);
}
