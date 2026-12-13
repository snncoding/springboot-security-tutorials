package com.snncoding.security.completeapp.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

/**
 * New in 01.09: "give me the logged-in user" as a controller parameter.
 * <p>
 * A meta-annotation: it carries {@link AuthenticationPrincipal}, so Spring MVC resolves the parameter with
 * {@code Authentication.getPrincipal()} from the SecurityContext. Our own name keeps Spring Security out of
 * the controllers' imports and gives us one place to change the behaviour later.
 * <p>
 * If the principal does not fit the parameter type (an API key client is a String, not a UserDetails),
 * the parameter is null.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@AuthenticationPrincipal
public @interface CurrentUser {
}
