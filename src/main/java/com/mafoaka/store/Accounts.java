package com.mafoaka.store;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.Principal;

@Service
public class Accounts implements UserDetailsService {
    private final UserRepo users;
    private final PasswordEncoder encoder;

    Accounts(UserRepo users, PasswordEncoder encoder) { this.users = users; this.encoder = encoder; }

    static String norm(String email) { return email == null ? "" : email.trim().toLowerCase(); }

    /** The logged-in user, or null for guests. */
    AppUser current(Principal p) { return p == null ? null : users.findByEmail(p.getName()).orElse(null); }

    static final String HOUSE_EMAIL = "house@mafoaka.store";

    /** The store's own seller account "MAFOAKA": a normal user whose random password nobody knows, so it can't be logged into. */
    AppUser house() {
        return users.findByEmail(HOUSE_EMAIL).orElseGet(() -> register(HOUSE_EMAIL, "MAFOAKA", java.util.UUID.randomUUID().toString(), Role.USER));
    }

    boolean exists(String email) { return users.existsByEmail(norm(email)); }

    /** @throws IllegalArgumentException with a user-facing message */
    AppUser register(String email, String name, String password, Role role) {
        email = norm(email); name = name == null ? "" : name.trim();
        if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$") || email.length() > 254) throw new IllegalArgumentException("Enter a valid email.");
        if (name.isEmpty() || name.length() > 60) throw new IllegalArgumentException("Name must be 1-60 characters.");
        if (password == null || password.length() < 8 || password.length() > 72) throw new IllegalArgumentException("Password must be 8-72 characters.");
        if (users.existsByEmail(email)) throw new IllegalArgumentException("That email is already registered.");
        return users.save(new AppUser(email, name, encoder.encode(password), role));
    }

    /** Operator-supplied admin from env: skips the signup rules on purpose (e.g. admin/admin on a local run). */
    void bootstrapAdmin(String email, String password) {
        if (!users.existsByEmail(norm(email))) users.save(new AppUser(norm(email), "Admin", encoder.encode(password), Role.ADMIN));
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        AppUser u = users.findByEmail(norm(email)).orElseThrow(() -> new UsernameNotFoundException("unknown user"));
        return User.withUsername(u.getEmail()).password(u.passwordHash).roles(u.getRole().name()).build();
    }
}
