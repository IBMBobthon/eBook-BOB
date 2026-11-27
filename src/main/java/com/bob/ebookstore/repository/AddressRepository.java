package com.bob.ebookstore.repository;

import com.bob.ebookstore.entity.Address;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AddressRepository extends JpaRepository<Address, Long> {

    @Query("select a from Address a where a.user.id = :userId and a.deleted = false "
            + "order by a.defaultAddress desc, a.id asc")
    List<Address> findActiveByUser(@Param("userId") Long userId);

    @Query("select a from Address a where a.id = :id and a.user.id = :userId and a.deleted = false")
    Optional<Address> findActiveByIdAndUser(@Param("id") Long id, @Param("userId") Long userId);

    boolean existsByUserIdAndDeletedFalse(Long userId);

    /** Does not clear the persistence context; callers only hold the address that is about to become default. */
    @Modifying(flushAutomatically = true)
    @Query("update Address a set a.defaultAddress = false "
            + "where a.user.id = :userId and a.defaultAddress = true and a.deleted = false")
    void clearDefault(@Param("userId") Long userId);
}
