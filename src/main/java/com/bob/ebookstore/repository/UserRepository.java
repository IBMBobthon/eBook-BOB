package com.bob.ebookstore.repository;

import com.bob.ebookstore.entity.User;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    /** Direct update so a login does not bump the optimistic-lock version of the user. */
    @Modifying(clearAutomatically = true)
    @Query("update User u set u.lastLoginAt = :at where u.id = :id")
    void updateLastLogin(@Param("id") Long id, @Param("at") Instant at);
}
