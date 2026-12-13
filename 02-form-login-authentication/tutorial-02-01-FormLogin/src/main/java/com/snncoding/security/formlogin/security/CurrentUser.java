package com.snncoding.security.formlogin.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

/**
 * "Give me the logged-in user" as a controller parameter (since 01.09).
 * <p>
 * A meta-annotation for {@link AuthenticationPrincipal}: Spring MVC fills the parameter with
 * {@code Authentication.getPrincipal()}. After a form login and after a remember-me login the principal is the
 * {@code UserDetails} that {@link JpaUserDetailsService} built.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@AuthenticationPrincipal
public @interface CurrentUser {
}
