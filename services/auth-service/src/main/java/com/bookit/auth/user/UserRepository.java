package com.bookit.auth.user;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Data access for users. Spring Data generates the implementation at startup,
 * including the SQL for the derived queries below, from their method names.
 *
 * <p>Callers must pass an already-normalized email ({@link User#normalizeEmail}),
 * because emails are stored lower-case.
 */
public interface UserRepository extends JpaRepository<User, UUID> {

    /** Used by login: SELECT ... FROM users WHERE email = ? */
    Optional<User> findByEmail(String email);

    /** Used by register to reject a duplicate email with a clear 409 before inserting. */
    boolean existsByEmail(String email);
}
