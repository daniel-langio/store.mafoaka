package com.mafoaka.store;

import jakarta.persistence.*;

@Entity @Table(name = "app_user")
public class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(unique = true, nullable = false) String email;
    @Column(nullable = false) String passwordHash;
    @Column(nullable = false) String displayName;
    @Enumerated(EnumType.STRING) @Column(nullable = false) Role role = Role.USER;

    protected AppUser() {}
    AppUser(String email, String displayName, String passwordHash, Role role) {
        this.email = email; this.displayName = displayName; this.passwordHash = passwordHash; this.role = role;
    }
    public Long getId() { return id; }
    public String getEmail() { return email; }
    public String getDisplayName() { return displayName; }
    public Role getRole() { return role; }
    public boolean isAdmin() { return role == Role.ADMIN; }
}
