package com.bob.ebookstore.repository;

import com.bob.ebookstore.entity.Order;
import com.bob.ebookstore.entity.OrderStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OrderRepository extends JpaRepository<Order, Long> {

    @Query("select o from Order o where o.id = :id and o.user.id = :userId")
    Optional<Order> findByIdAndUser(@Param("id") Long id, @Param("userId") Long userId);

    /** Row lock, so two payment requests for the same order are processed one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id and o.user.id = :userId")
    Optional<Order> findByIdAndUserForUpdate(@Param("id") Long id, @Param("userId") Long userId);

    /** Locked rows, so a payment arriving at the same time is not overwritten by the expiry job. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Order> findByStatusInAndPlacedAtBefore(Collection<OrderStatus> statuses, Instant placedBefore);

    Optional<Order> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);

    boolean existsByIdempotencyKey(String idempotencyKey);

    /** Order items are loaded afterwards through @BatchSize, so paging happens in the database. */
    Page<Order> findByUserId(Long userId, Pageable pageable);

    Page<Order> findByUserIdAndStatus(Long userId, OrderStatus status, Pageable pageable);

    @Query(value = "select nextval('order_number_seq')", nativeQuery = true)
    long nextOrderSequence();
}
