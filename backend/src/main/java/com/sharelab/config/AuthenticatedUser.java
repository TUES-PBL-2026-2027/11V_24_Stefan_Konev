package com.sharelab.config;

import com.sharelab.domain.model.User;
import com.sharelab.domain.model.UserRole;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Immutable authenticated principal stored in Spring Security's SecurityContext.
 * Intentionally excludes the password hash so credentials never live in request context.
 */
public final class AuthenticatedUser implements UserDetails {

    private final Long userId;
    private final String email;
    private final String fullName;
    private final UserRole role;
    private final Long organizationId;
    private final String organizationName;
    private final boolean active;
    private final boolean organizationActive;
    private final List<GrantedAuthority> authorities;

    public AuthenticatedUser(
            Long userId,
            String email,
            String fullName,
            UserRole role,
            Long organizationId,
            String organizationName,
            boolean active,
            boolean organizationActive
    ) {
        this.userId = userId;
        this.email = email;
        this.fullName = fullName;
        this.role = role;
        this.organizationId = organizationId;
        this.organizationName = organizationName;
        this.active = active;
        this.organizationActive = organizationActive;
        this.authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    public static AuthenticatedUser from(User user) {
        return new AuthenticatedUser(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.getOrganization().getId(),
                user.getOrganization().getName(),
                user.isActive(),
                user.getOrganization().isActive()
        );
    }

    public Long getUserId() {
        return userId;
    }

    public String getEmail() {
        return email;
    }

    public String getFullName() {
        return fullName;
    }

    public UserRole getRole() {
        return role;
    }

    public Long getOrganizationId() {
        return organizationId;
    }

    public String getOrganizationName() {
        return organizationName;
    }

    public boolean isActive() {
        return active;
    }

    public boolean isOrganizationActive() {
        return organizationActive;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return "";
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        return active && organizationActive;
    }
}
