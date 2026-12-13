package com.snncoding.security.formlogin.user;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 02.07 JPA Users: the queries the application needs. Spring Data writes the implementations.
 */
public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    /** Login: user names are compared exactly. */
    Optional<UserAccount> findByUsername(String username);

    /** Password reset and resend verification: mail addresses are compared without case. */
    Optional<UserAccount> findByEmailIgnoreCase(String email);

    boolean existsByUsername(String username);

    boolean existsByEmailIgnoreCase(String email);

    /** The admin page. */
    List<UserAccount> findAllByOrderByUsernameAsc();
}
