package com.mafoaka.store.service.user;

import com.mafoaka.store.exception.ConflictException;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.model.user.Role;
import com.mafoaka.store.repository.UserRepository;
import com.mafoaka.store.service.slug.Slugs;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService implements UserDetailsService {
    private static final String HOUSE_EMAIL = "house@mafoaka.store";
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final Slugs slugs;

    UserService(UserRepository users, PasswordEncoder encoder, Slugs slugs) { this.users = users; this.encoder = encoder; this.slugs = slugs; }

    /** The handle is set once: a user page keeps its URL. */
    private String handleFor(String displayName) { return slugs.handle(displayName, users::existsByHandle); }

    public Optional<AppUser> findByHandle(String handle) { return users.findByHandle(handle); }

    /** Gives a handle to the users saved before handles existed. */
    public void fillMissingHandles() {
        users.findByHandleIsNull().forEach(user -> users.save(user.toBuilder().handle(handleFor(user.displayName())).build()));
    }

    private String normalize(String email) { return email == null ? "" : email.trim().toLowerCase(); }

    public Optional<AppUser> findById(UUID id) { return users.findById(id); }

    public Optional<AppUser> findByEmail(String email) { return users.findByEmail(email); }

    /** The store's own seller account "MAFOAKA": a normal user whose random password nobody knows, so it cannot be logged into. */
    public AppUser house() {
        return users.findByEmail(HOUSE_EMAIL).orElseGet(() -> register(HOUSE_EMAIL, "MAFOAKA", UUID.randomUUID().toString(), Role.USER));
    }

    public AppUser register(String email, String name, String password, Role role) {
        String normalizedEmail = normalize(email);
        if (users.existsByEmail(normalizedEmail)) throw new ConflictException("That email is already registered.");
        return users.save(AppUser.builder().email(normalizedEmail).displayName(name.trim()).handle(handleFor(name.trim())).passwordHash(encoder.encode(password)).role(role).build());
    }

    /** Operator-supplied admin from the environment: skips the signup rules on purpose (admin/admin on a local run). */
    public void bootstrapAdmin(String email, String password) {
        String normalizedEmail = normalize(email);
        if (!users.existsByEmail(normalizedEmail))
            users.save(AppUser.builder().email(normalizedEmail).displayName("Admin").handle(handleFor("Admin")).passwordHash(encoder.encode(password)).role(Role.ADMIN).build());
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        AppUser user = users.findByEmail(normalize(email)).orElseThrow(() -> new UsernameNotFoundException("unknown user"));
        return User.withUsername(user.email()).password(user.passwordHash()).roles(user.role().name()).build();
    }
}
