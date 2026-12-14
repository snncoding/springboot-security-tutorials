package com.snncoding.security.refresh.user;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Set;
import java.util.TreeSet;

/**
 * Since 02.07: one user of the bookshop, one row of {@code app_user}.
 * <p>
 * The application only reads users: at login and at every refresh ({@code JpaUserDetailsService}, 04.04), and
 * on the admin endpoint. Spring Security
 * never sees this class; it sees the {@code UserDetails} built from it.
 */
@Entity
@Table(name = "app_user")
public class UserAccount {

    @Id
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    /** The encoded password, for example {@code {bcrypt}$2a$10$...}. Never the password itself. */
    @Column(nullable = false, length = 100)
    private String password;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "account_locked", nullable = false)
    private boolean accountLocked;

    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** Roles and authorities, written in full ({@code ROLE_USER}). Loaded with the user: login needs them. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "app_user_authority", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "authority", nullable = false, length = 50)
    @OrderBy
    private Set<String> authorities = new TreeSet<>();

    protected UserAccount() {
        // for JPA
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

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Set<String> getAuthorities() {
        return authorities;
    }

    /** May this account log in? Enabled by an administrator AND email verified (02.11). */
    public boolean canLogIn() {
        return enabled && emailVerified;
    }
}
