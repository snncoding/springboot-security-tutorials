package com.snncoding.security.formlogin.account;

import com.snncoding.security.formlogin.user.UserAccount;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountTokenRepository extends JpaRepository<AccountToken, Long> {

    Optional<AccountToken> findByTokenHashAndPurpose(String tokenHash, TokenPurpose purpose);

    List<AccountToken> findByUserAndPurposeAndUsedAtIsNull(UserAccount user, TokenPurpose purpose);
}
