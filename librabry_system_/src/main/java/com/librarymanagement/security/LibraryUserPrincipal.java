package com.librarymanagement.security;

import com.librarymanagement.users.AccountStatus;
import com.librarymanagement.users.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.UUID;

public class LibraryUserPrincipal implements UserDetails {

    private final UUID id;
    private final UUID libraryId;
    private final String username;
    private final String passwordHash;
    private final boolean enabled;
    private final Collection<? extends GrantedAuthority> authorities;

    private LibraryUserPrincipal(
            UUID id,
            UUID libraryId,
            String username,
            String passwordHash,
            boolean enabled,
            Collection<? extends GrantedAuthority> authorities
    ) {
        this.id = id;
        this.libraryId = libraryId;
        this.username = username;
        this.passwordHash = passwordHash;
        this.enabled = enabled;
        this.authorities = authorities;
    }

    public static LibraryUserPrincipal from(User user) {
        var authorities = user.getUserRoles().stream()
                .map(userRole -> new SimpleGrantedAuthority("ROLE_" + userRole.getRole().getName()))
                .toList();

        return new LibraryUserPrincipal(
                user.getId(),
                user.getLibraryId(),
                user.getEmail(),
                user.getPasswordHash(),
                user.getAccountStatus() == AccountStatus.ACTIVE,
                authorities
        );
    }

    public UUID getId() {
        return id;
    }

    public UUID getLibraryId() {
        return libraryId;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
