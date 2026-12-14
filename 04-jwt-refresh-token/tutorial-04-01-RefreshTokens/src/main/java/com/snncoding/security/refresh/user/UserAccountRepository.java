package com.snncoding.security.refresh.user;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Since 02.07: the queries the application needs. Spring Data writes the implementations.
 */
public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {

    /** Login: user names are compared exactly. */
    Optional<UserAccount> findByUsername(String username);

    /** The admin endpoint. */
    List<UserAccount> findAllByOrderByUsernameAsc();
}
