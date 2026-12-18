package com.mafoaka.store.service.slug;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import org.springframework.stereotype.Component;

/** Readable path segments: "Voiture télécommandée 🚗" becomes "voiture-telecommandee"; a taken one gets "-2", "-3"... */
@Component
public class Slugs {
    private static final int MAX_HANDLE = 30;
    private static final int MAX_SLUG = 80;
    private static final Set<String> RESERVED_HANDLES = Set.of("admin", "login", "logout", "register", "profile", "products", "articles",
            "cart", "checkout", "download", "img", "v1", "papi", "u", "users", "favorites", "error", "static", "styleguide");

    private String base(String text, int maxLength, String fallback) {
        String ascii = Normalizer.normalize(text == null ? "" : text, Normalizer.Form.NFKD).replaceAll("\\p{M}", "");
        String slug = ascii.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        String cut = slug.length() > maxLength ? slug.substring(0, maxLength).replaceAll("-$", "") : slug;
        return cut.isEmpty() ? fallback : cut;
    }

    private String free(String base, int maxLength, Predicate<String> taken) {
        if (!taken.test(base)) return base;
        for (int suffix = 2; ; suffix++) {
            String end = "-" + suffix;
            String candidate = base.substring(0, Math.min(base.length(), maxLength - end.length())).replaceAll("-$", "") + end;
            if (!taken.test(candidate)) return candidate;
        }
    }

    /** A product slug, unique among the products of its seller. */
    public String productSlug(String name, Predicate<String> taken) {
        return free(base(name, MAX_SLUG, "product"), MAX_SLUG, taken);
    }

    /** A user handle, unique among users and never a path of the site. */
    public String handle(String displayName, Predicate<String> taken) {
        String base = base(displayName, MAX_HANDLE, "user");
        return free(base.length() < 3 ? base + "-user" : base, MAX_HANDLE, candidate -> RESERVED_HANDLES.contains(candidate) || taken.test(candidate));
    }
}
