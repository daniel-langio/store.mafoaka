package com.mafoaka.store.model.user;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.util.UUID;

@Entity @Table(name = "app_user")
public class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private final UUID id;
    @Column(unique = true, nullable = false) private final String email;
    @Column(nullable = false) private final String passwordHash;
    @Column(nullable = false) private final String displayName;
    @Column(unique = true, length = 30) private final String handle;
    @JdbcTypeCode(SqlTypes.NAMED_ENUM) @Column(nullable = false) private final Role role;

    protected AppUser() {
        this.id = null;
        this.email = null;
        this.passwordHash = null;
        this.displayName = null;
        this.handle = null;
        this.role = null;
    }

    private AppUser(Builder b) {
        this.id = b.id;
        this.email = b.email;
        this.passwordHash = b.passwordHash;
        this.displayName = b.displayName;
        this.handle = b.handle;
        this.role = b.role;
    }

    public static Builder builder() { return new Builder(); }

    public Builder toBuilder() { return new Builder(this); }

    public UUID id() { return id; }
    public String email() { return email; }
    public String passwordHash() { return passwordHash; }
    public String displayName() { return displayName; }
    public String handle() { return handle; }
    public Role role() { return role; }


    public boolean admin() { return role == Role.ADMIN; }

    @Override public boolean equals(Object o) { return o instanceof AppUser other && id != null && id.equals(other.id); }
    @Override public int hashCode() { return getClass().hashCode(); }

    public static final class Builder {
        private UUID id;
        private String email;
        private String passwordHash;
        private String displayName;
        private String handle;
        private Role role = Role.USER;

        private Builder() { }

        private Builder(AppUser s) {
            this.id = s.id;
            this.email = s.email;
            this.passwordHash = s.passwordHash;
            this.displayName = s.displayName;
            this.handle = s.handle;
            this.role = s.role;
        }

        public Builder id(UUID id) { this.id = id; return this; }
        public Builder email(String email) { this.email = email; return this; }
        public Builder passwordHash(String passwordHash) { this.passwordHash = passwordHash; return this; }
        public Builder displayName(String displayName) { this.displayName = displayName; return this; }
        public Builder handle(String handle) { this.handle = handle; return this; }
        public Builder role(Role role) { this.role = role; return this; }

        public AppUser build() { return new AppUser(this); }
    }
}
