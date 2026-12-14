package com.snncoding.security.jwt.web.dto;

import com.snncoding.security.jwt.user.UserAccount;
import java.util.List;

/** The admin endpoint's view of a user: never the password hash. */
public record UserSummaryResponse(String username, List<String> authorities, boolean canLogIn, boolean locked) {

    public static UserSummaryResponse of(UserAccount account) {
        return new UserSummaryResponse(account.getUsername(), List.copyOf(account.getAuthorities()),
                account.canLogIn(), account.isAccountLocked());
    }
}
