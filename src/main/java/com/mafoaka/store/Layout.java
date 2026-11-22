package com.mafoaka.store;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;

import java.security.Principal;

/** Model attributes every full page needs (header: user, nav filters, cart count). */
@Component
class Layout {
    private final Accounts accounts;
    private final FeaturedFilterRepo filters;
    private final CartService cart;
    private final SiteSettingsRepo settings;

    Layout(Accounts accounts, FeaturedFilterRepo filters, CartService cart, SiteSettingsRepo settings) {
        this.accounts = accounts; this.filters = filters; this.cart = cart; this.settings = settings;
    }

    AppUser fill(Model m, HttpSession s, Principal p) {
        AppUser me = accounts.current(p);
        m.addAttribute("me", me);
        m.addAttribute("site", settings.findById(SiteSettings.ID).orElseGet(SiteSettings::new));
        m.addAttribute("featuredFilters", filters.findAllByOrderByPositionAsc());
        m.addAttribute("cartCount", cart.lines(s, me).values().stream().mapToInt(Integer::intValue).sum());
        return me;
    }
}
