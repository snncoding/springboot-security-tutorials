package com.snncoding.security.formlogin.user;

import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Small changes to a user account that are not part of a bigger flow.
 */
@Service
public class UserAccountService {

    private final UserAccountRepository users;
    private final Clock clock;

    public UserAccountService(UserAccountRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    /** 02.03: called by the login success handler after every form login. */
    @Transactional
    public void recordLogin(String username) {
        users.findByUsername(username).ifPresent(user -> user.recordLogin(clock.instant()));
    }
}
