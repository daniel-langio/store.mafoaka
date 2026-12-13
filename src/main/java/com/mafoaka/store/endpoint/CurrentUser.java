package com.mafoaka.store.endpoint;

import com.mafoaka.store.exception.UnauthorizedException;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.user.UserService;
import java.security.Principal;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** The signed-in user behind a request principal. */
@Component
public class CurrentUser {
    private final UserService users;

    CurrentUser(UserService users) { this.users = users; }

    public Optional<AppUser> find(Principal principal) {
        return principal == null ? Optional.empty() : users.findByEmail(principal.getName());
    }

    public AppUser require(Principal principal) {
        return find(principal).orElseThrow(() -> new UnauthorizedException("Sign in to continue."));
    }
}
