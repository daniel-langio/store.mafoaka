package com.mafoaka.store.endpoint.web;

import com.mafoaka.store.endpoint.CurrentUser;
import com.mafoaka.store.endpoint.SessionCart;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.SiteSettingsService;
import com.mafoaka.store.service.cart.CartService;
import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import org.springframework.stereotype.Component;
import org.springframework.ui.Model;

/** Model attributes every full page needs: user, site settings, nav filters and cart count. */
@Component
class Layout {
    private final CurrentUser currentUser;
    private final SiteSettingsService site;
    private final CartService cart;
    private final SessionCart sessionCart;

    Layout(CurrentUser currentUser, SiteSettingsService site, CartService cart, SessionCart sessionCart) {
        this.currentUser = currentUser; this.site = site; this.cart = cart; this.sessionCart = sessionCart;
    }

    /** Fills the model and returns the signed-in user, or null for a guest. */
    AppUser fill(Model model, HttpSession session, Principal principal) {
        AppUser me = currentUser.find(principal).orElse(null);
        model.addAttribute("me", me);
        model.addAttribute("site", site.get());
        model.addAttribute("featuredFilters", site.featuredFilters());
        model.addAttribute("cartCount", cart.count(sessionCart.of(session), me == null ? null : me.id()));
        return me;
    }
}
