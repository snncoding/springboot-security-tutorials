package com.snncoding.security.formlogin.security;

import com.snncoding.security.formlogin.user.UserAccountService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/**
 * 02.03 Success Handler: what happens right after a correct user name and password.
 * <ol>
 *   <li>Remember the time of the login in the database (shown on the account page).</li>
 *   <li>Forget the user name the failure handler kept for the form (02.04).</li>
 *   <li>Send the user on: to the page they wanted before the login (the saved request), or, when there is
 *       none, to a start page that depends on the role: administrators to /admin, everybody else to
 *       /account.</li>
 * </ol>
 * Extending {@link SavedRequestAwareAuthenticationSuccessHandler} keeps the default behaviour of form login
 * (the saved request); we only add to it.
 */
@Component
public class LoginSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler {

    public static final String ADMIN_START_PAGE = "/admin";
    public static final String USER_START_PAGE = "/account";

    private final UserAccountService userAccountService;

    public LoginSuccessHandler(UserAccountService userAccountService) {
        this.userAccountService = userAccountService;
        setDefaultTargetUrl(USER_START_PAGE);
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws ServletException, IOException {
        userAccountService.recordLogin(authentication.getName());
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.removeAttribute(LoginFailureHandler.LAST_USERNAME);
        }
        // Saved request? Then back to it. Otherwise determineTargetUrl(...) below.
        super.onAuthenticationSuccess(request, response, authentication);
    }

    /** Only asked when there is no saved request. Never read the target from a request parameter. */
    @Override
    protected String determineTargetUrl(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch((Roles.ROLE_PREFIX + Roles.ADMIN)::equals);
        return admin ? ADMIN_START_PAGE : USER_START_PAGE;
    }
}
