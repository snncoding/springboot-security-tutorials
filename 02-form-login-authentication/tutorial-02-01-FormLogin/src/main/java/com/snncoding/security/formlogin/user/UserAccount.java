package com.snncoding.security.formlogin.user;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Set;
import java.util.TreeSet;

/**
 * 02.07 JPA Users: one user of the bookshop, one row of {@code app_user}.
 * <p>
 * This is OUR class, shaped by the business: an email address, a verification flag, the time of the last
 * login. Spring Security never sees it. {@code JpaUserDetailsService} translates it into a {@code UserDetails}
 * at login (02.08), so the security code and the database model can change independently.
 */
@Entity
@Table(name = "app_user")
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    /** The encoded password, for example {@code {bcrypt}$2a$10$...}. Never the password itself. */
    @Column(nullable = false, length = 100)
    private String password;

    /** Switched on and off by an administrator. */
    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "account_locked", nullable = false)
    private boolean accountLocked;

    /** 02.11: false until the link of the verification mail is opened. */
    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** 02.03: written by the login success handler. */
    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    /** Roles and authorities, written in full ({@code ROLE_USER}). Loaded with the user: login needs them. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "app_user_authority", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "authority", nullable = false, length = 50)
    @OrderBy
    private Set<String> authorities = new TreeSet<>();

    protected UserAccount() {
        // for JPA
    }

    public UserAccount(String username, String email, String encodedPassword, Set<String> authorities,
                       Instant createdAt) {
        this.username = username;
        this.email = email;
        this.password = encodedPassword;
        this.authorities = new TreeSet<>(authorities);
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }

    public String getPassword() {
        return password;
    }

    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isAccountLocked() {
        return accountLocked;
    }

    public boolean isEmailVerified() {
        return emailVerified;
    }

    public void markEmailVerified() {
        this.emailVerified = true;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public void recordLogin(Instant when) {
        this.lastLoginAt = when;
    }

    public Set<String> getAuthorities() {
        return authorities;
    }

    /** May this account log in? Enabled by an administrator AND email verified (02.11). */
    public boolean canLogIn() {
        return enabled && emailVerified;
    }
}
