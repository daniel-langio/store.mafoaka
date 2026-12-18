package com.mafoaka.store.endpoint.web;

import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.user.UserService;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** The readable URLs of the pages, `${paths.product(p)}` in the templates (see PathsAdvice). A handle never changes, so it is cached by user id. */
@Component("paths")
public class Paths {
    private final UserService users;
    private final String baseUrl;
    private final Map<UUID, String> handleByUserId = new ConcurrentHashMap<>();

    Paths(UserService users, @Value("${app.base-url}") String baseUrl) { this.users = users; this.baseUrl = baseUrl; }

    private String handle(UUID userId) {
        return handleByUserId.computeIfAbsent(userId, id -> users.findById(id).map(AppUser::handle)
                .orElseThrow(() -> new NotFoundException("User " + id + " does not exist.")));
    }

    public String user(UUID userId) { return "/u/" + handle(userId); }

    public String user(AppUser user) { return "/u/" + user.handle(); }

    public String product(Product product) { return user(product.ownerId()) + "/" + product.slug(); }

    /** The absolute URL of a path, for `<link rel="canonical">`. */
    public String absolute(String path) { return baseUrl + path; }
}
