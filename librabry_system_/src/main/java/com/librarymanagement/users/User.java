package com.librarymanagement.users;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "users")
public class User {

    @Id
    private UUID id;

    @Column(name = "library_id")
    private UUID libraryId;

    @Column(length = 100)
    private String username;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 255)
    private String fullName;

    @Column(name = "phone_number", length = 30)
    private String phoneNumber;

    @Column(name = "account_status", nullable = false, length = 30)
    private String accountStatus;

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private Set<UserRole> userRoles = new HashSet<>();

    protected User() {
    }

    public static User create(
            UUID libraryId,
            String username,
            String email,
            String passwordHash,
            String fullName,
            String phoneNumber
    ) {
        User user = new User();
        user.id = UUID.randomUUID();
        user.libraryId = libraryId;
        user.username = username;
        user.email = email;
        user.passwordHash = passwordHash;
        user.fullName = fullName;
        user.phoneNumber = phoneNumber;
        user.accountStatus = AccountStatus.ACTIVE.name();
        return user;
    }

    public void addRole(Role role) {
        userRoles.add(new UserRole(this, role));
    }

    public void replaceRoles(Set<Role> roles) {
        userRoles.clear();
        roles.forEach(this::addRole);
    }

    public void recordLogin(LocalDateTime loginTime) {
        this.lastLoginAt = loginTime;
    }

    public void assignLibrary(UUID libraryId) {
        this.libraryId = libraryId;
    }

    public void updateProfile(String email, String fullName, String phoneNumber) {
        this.email = email;
        this.fullName = fullName;
        this.phoneNumber = phoneNumber;
    }

    public void setAccountStatus(AccountStatus accountStatus) {
        this.accountStatus = accountStatus.name();
    }

    public UUID getId() {
        return id;
    }

    public UUID getLibraryId() {
        return libraryId;
    }

    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public AccountStatus getAccountStatus() {
        return AccountStatus.valueOf(accountStatus);
    }

    public Set<UserRole> getUserRoles() {
        return Set.copyOf(userRoles);
    }
}
