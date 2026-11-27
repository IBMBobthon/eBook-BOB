package com.bob.ebookstore.repository;

import com.bob.ebookstore.entity.Payment;
import com.bob.ebookstore.entity.PaymentStatus;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    boolean existsByOrderIdAndStatusIn(Long orderId, Collection<PaymentStatus> statuses);

    Optional<Payment> findFirstByOrderIdAndStatusOrderByIdDesc(Long orderId, PaymentStatus status);

    @Query("select p from Payment p where p.id = :id and p.order.user.id = :userId")
    Optional<Payment> findByIdAndUser(@Param("id") Long id, @Param("userId") Long userId);
}
